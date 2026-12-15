package com.apex.client.render;

import com.apex.client.ApexClient;
import com.apex.client.module.ModuleRegistry;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/** World overlays for entity ESP, block ESP, container ESP, ore highlighting and tracers. */
public final class ApexWorldRenderer {
    private static final List<BlockMark> BLOCKS = new ArrayList<>();

    // Same vertex format/shaders as vanilla lines, but with depth testing disabled.
    // The stock linesTranslucent pipeline only disables depth writes; it still hides
    // geometry behind blocks, which is not enough for ESP/Xray overlays.
    private static final RenderPipeline.Snippet THROUGH_WALL_LINE_SNIPPET = RenderPipeline.builder()
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("Globals", UniformType.UNIFORM_BUFFER)
            .withVertexShader("core/rendertype_lines")
            .withFragmentShader("core/rendertype_lines")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, VertexFormat.Mode.LINES)
            .buildSnippet();

    private static final RenderPipeline THROUGH_WALL_LINE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(THROUGH_WALL_LINE_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("apex", "pipeline/lines_through_walls"))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .build()
    );
    private static final RenderType THROUGH_WALL_LINES = RenderType.create(
            "apex:lines_through_walls",
            RenderSetup.builder(THROUGH_WALL_LINE_PIPELINE).createRenderSetup()
    );
    private static long lastScanTick = Long.MIN_VALUE;
    private static BlockPos lastScanCenter;
    private static int lastScanRadius = -1;
    private static int scanNextX;
    private static int scanMaxX;
    private static int activeScanRadius;
    private static BlockPos scanCenter;
    private static ClientLevel cachedLevel;
    private static int scanMinY;
    private static int scanMaxY;
    private static int scanMinZ;
    private static int scanMaxZ;
    private static double scanPlayerX;
    private static double scanPlayerY;
    private static double scanPlayerZ;
    private static double scanRadiusSq;
    private static PriorityQueue<BlockMark> scanCandidates;

    private record BlockMark(BlockPos pos, int color, boolean throughWalls, double distanceSq) {}

    private ApexWorldRenderer() {}

    public static void register() {
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(ApexWorldRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        if (cachedLevel != client.level) {
            cachedLevel = client.level;
            BLOCKS.clear();
            scanCandidates = null;
            lastScanCenter = null;
            lastScanTick = Long.MIN_VALUE;
        }

        boolean blockEsp = ApexClient.isEnabled("Block ESP");
        boolean xray = ApexClient.isEnabled("Xray");
        boolean containers = ApexClient.isEnabled("Container ESP");
        if (blockEsp || xray || containers) {
            refreshBlockCache(client);
        } else {
            BLOCKS.clear();
            lastScanTick = Long.MIN_VALUE;
            lastScanCenter = null;
            lastScanRadius = -1;
            scanCandidates = null;
        }

        boolean entityEsp = ApexClient.isEnabled("ESP");
        boolean tracers = ApexClient.isEnabled("Tracers");
        if (!entityEsp && !tracers && BLOCKS.isEmpty()) return;

        // Some renderer implementations may not expose consumers at this phase.
        if (context.consumers() == null || context.matrices() == null) return;
        Vec3 camera = context.gameRenderer().getMainCamera().position();
        PoseStack matrices = context.matrices();
        matrices.pushPose();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        PoseStack.Pose pose = matrices.last();

        VertexConsumer visibleLines = context.consumers().getBuffer(RenderTypes.lines());
        VertexConsumer seeThroughLines = context.consumers().getBuffer(THROUGH_WALL_LINES);
        float lineWidth = Math.max(0.5f, Math.min(8.0f, ModuleRegistry.outlineWidth));
        if (entityEsp || tracers) {
            for (Entity entity : client.level.entitiesForRendering()) {
                if (entity == client.player || !(entity instanceof LivingEntity living)
                        || !living.isAlive() || entity.isRemoved()) continue;
                double entityRange = Math.max(8.0, Math.min(128.0, ModuleRegistry.renderDistance));
                if (entity.distanceToSqr(client.player) > entityRange * entityRange) continue;

                int color = ModuleRegistry.entityEspColor;
                VertexConsumer out = entityEsp ? seeThroughLines : visibleLines;
                if (entityEsp) drawBox(out, pose, entity.getBoundingBox(), color, lineWidth);
                if (tracers) {
                    Vec3 target = entity.getBoundingBox().getCenter();
                    drawLine(seeThroughLines, pose, camera.x, camera.y, camera.z,
                            target.x, target.y, target.z, color, lineWidth);
                }
            }
        }

        for (BlockMark mark : BLOCKS) {
            AABB box = new AABB(mark.pos.getX(), mark.pos.getY(), mark.pos.getZ(),
                    mark.pos.getX() + 1.0, mark.pos.getY() + 1.0, mark.pos.getZ() + 1.0);
            drawBox(mark.throughWalls ? seeThroughLines : visibleLines, pose, box, mark.color, lineWidth);
            // The Tracers module also links the camera to each cached Block ESP/Xray/
            // container target. Previously it only drew entity tracers.
            if (tracers) {
                Vec3 target = new Vec3(mark.pos.getX() + 0.5, mark.pos.getY() + 0.5, mark.pos.getZ() + 0.5);
                drawLine(seeThroughLines, pose, camera.x, camera.y, camera.z,
                        target.x, target.y, target.z, mark.color, lineWidth);
            }
        }

        matrices.popPose();
    }

    private static void refreshBlockCache(Minecraft client) {
        long tick = client.level.getGameTime();
        BlockPos currentCenter = client.player.blockPosition();
        int radius = Math.max(8, Math.min(48, ModuleRegistry.renderDistance));

        if (scanCandidates == null) {
            boolean sameArea = lastScanCenter != null
                    && lastScanCenter.distSqr(currentCenter) < 64.0
                    && radius == lastScanRadius;
            if (sameArea && tick - lastScanTick < 20) return;
            beginBlockScan(client, currentCenter, radius, tick);
        }

        // Scan one X slice per render call to avoid a large frame hitch. The last
        // completed cache remains visible until the new scan has finished.
        scanOneXSlice(client);
        if (scanNextX > scanMaxX) {
            BLOCKS.clear();
            BLOCKS.addAll(scanCandidates);
            scanCandidates = null;
            lastScanTick = tick;
            lastScanCenter = scanCenter;
            lastScanRadius = activeScanRadius;
        }
    }

    private static void beginBlockScan(Minecraft client, BlockPos center, int radius, long tick) {
        lastScanTick = tick;
        scanCenter = center.immutable();
        activeScanRadius = radius;
        scanNextX = center.getX() - radius;
        scanMaxX = center.getX() + radius;
        scanMinZ = center.getZ() - radius;
        scanMaxZ = center.getZ() + radius;
        scanMinY = Math.max(client.level.getMinY(), center.getY() - radius / 2);
        scanMaxY = Math.min(client.level.getMaxY() - 1, center.getY() + radius / 2);
        scanPlayerX = client.player.getX();
        scanPlayerY = client.player.getY();
        scanPlayerZ = client.player.getZ();
        scanRadiusSq = (double) radius * radius;
        scanCandidates = new PriorityQueue<>(Comparator.comparingDouble(BlockMark::distanceSq).reversed());
    }

    private static void scanOneXSlice(Minecraft client) {
        int x = scanNextX++;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int maxEntries = 550;

        for (int z = scanMinZ; z <= scanMaxZ; z++) {
            for (int y = scanMinY; y <= scanMaxY; y++) {
                double dx = x + 0.5 - scanPlayerX;
                double dy = y + 0.5 - scanPlayerY;
                double dz = z + 0.5 - scanPlayerZ;
                double distanceSq = dx * dx + dy * dy + dz * dz;
                if (distanceSq > scanRadiusSq) continue;

                cursor.set(x, y, z);
                if (!client.level.hasChunkAt(cursor)) continue;
                BlockState state = client.level.getBlockState(cursor);
                if (state.isAir()) continue;
                Block block = state.getBlock();
                String id = BuiltInRegistries.BLOCK.getKey(block).toString();
                boolean selected = ApexClient.isEnabled("Block ESP") && isSelectedBlock(id);
                boolean ore = ApexClient.isEnabled("Xray") && isOre(id);
                boolean container = ApexClient.isEnabled("Container ESP") && isContainer(id, state);
                if (!selected && !ore && !container) continue;

                int color = container ? ModuleRegistry.containerEspColor : ModuleRegistry.blockEspColor;
                BlockMark mark = new BlockMark(cursor.immutable(), color, selected || ore || container, distanceSq);
                if (scanCandidates.size() < maxEntries) {
                    scanCandidates.add(mark);
                } else if (distanceSq < scanCandidates.peek().distanceSq()) {
                    scanCandidates.poll();
                    scanCandidates.add(mark);
                }
            }
        }
    }

    private static boolean isOre(String id) {
        return id.endsWith("_ore") || id.endsWith(":ancient_debris");
    }

    private static boolean isSelectedBlock(String id) {
        if (ModuleRegistry.selectedBlocks.contains(id)) return true;
        // The UI stores one generic shulker entry, while vanilla has 16 colored IDs.
        return ModuleRegistry.selectedBlocks.contains("minecraft:shulker_box")
                && id.endsWith("_shulker_box");
    }

    private static boolean isContainer(String id, BlockState state) {
        if (!state.hasBlockEntity()) return false;
        return id.endsWith(":chest") || id.endsWith(":trapped_chest") || id.endsWith(":ender_chest")
                || id.endsWith(":barrel") || id.endsWith("_shulker_box")
                || id.endsWith(":hopper") || id.endsWith(":furnace")
                || id.endsWith(":blast_furnace") || id.endsWith(":smoker")
                || id.endsWith(":dropper") || id.endsWith(":dispenser")
                || id.endsWith(":brewing_stand") || id.endsWith(":beehive")
                || id.endsWith(":bee_nest");
    }

    private static void drawBox(VertexConsumer out, PoseStack.Pose pose, AABB box, int color, float lineWidth) {
        double x1 = box.minX, y1 = box.minY, z1 = box.minZ;
        double x2 = box.maxX, y2 = box.maxY, z2 = box.maxZ;
        // Bottom rectangle
        drawLine(out, pose, x1, y1, z1, x2, y1, z1, color, lineWidth);
        drawLine(out, pose, x2, y1, z1, x2, y1, z2, color, lineWidth);
        drawLine(out, pose, x2, y1, z2, x1, y1, z2, color, lineWidth);
        drawLine(out, pose, x1, y1, z2, x1, y1, z1, color, lineWidth);
        // Top rectangle
        drawLine(out, pose, x1, y2, z1, x2, y2, z1, color, lineWidth);
        drawLine(out, pose, x2, y2, z1, x2, y2, z2, color, lineWidth);
        drawLine(out, pose, x2, y2, z2, x1, y2, z2, color, lineWidth);
        drawLine(out, pose, x1, y2, z2, x1, y2, z1, color, lineWidth);
        // Vertical edges
        drawLine(out, pose, x1, y1, z1, x1, y2, z1, color, lineWidth);
        drawLine(out, pose, x2, y1, z1, x2, y2, z1, color, lineWidth);
        drawLine(out, pose, x2, y1, z2, x2, y2, z2, color, lineWidth);
        drawLine(out, pose, x1, y1, z2, x1, y2, z2, color, lineWidth);
    }

    private static void drawLine(VertexConsumer out, PoseStack.Pose pose,
                                 double x1, double y1, double z1,
                                 double x2, double y2, double z2, int color, float lineWidth) {
        float dx = (float) (x2 - x1);
        float dy = (float) (y2 - y1);
        float dz = (float) (z2 - z1);
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.0001f) return;
        float nx = dx / length, ny = dy / length, nz = dz / length;
        out.addVertex(pose, (float) x1, (float) y1, (float) z1)
                .setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
        out.addVertex(pose, (float) x2, (float) y2, (float) z2)
                .setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
    }
}
