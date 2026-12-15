package com.apex.client.render;

import com.apex.client.ApexClient;
import com.apex.client.module.ModuleRegistry;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

/** World overlays for entity ESP, Block ESP, Xray, Container ESP and block/entity tracers. */
public final class ApexWorldRenderer {
    private static final List<BlockMark> BLOCKS = new ArrayList<>();
    // Keep the nearest targets only; this bounds draw calls for common selections such as stone.
    private static final int MAX_BLOCK_MARKS = 1_400;
    private static final int MAX_BLOCK_TRACERS = 96;
    // Scan a bounded number of matching sections each frame to avoid a long enable-time hitch.
    private static final int SECTIONS_PER_RENDER = 64;
    private static final long RESCAN_INTERVAL_TICKS = 80L;

    /* Clone vanilla's exact line pipeline (including its uniforms and LineWidth vertex element),
       overriding only depth testing so ESP and tracer lines remain visible through blocks. */
    private static final RenderPipeline.Snippet THROUGH_WALL_LINE_SNIPPET = createThroughWallLineSnippet();
    private static final RenderPipeline THROUGH_WALL_LINE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(THROUGH_WALL_LINE_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("apex", "pipeline/lines_through_walls"))
                    .build()
    );
    private static final RenderType THROUGH_WALL_LINES = RenderType.create(
            "apex:lines_through_walls",
            RenderSetup.builder(THROUGH_WALL_LINE_PIPELINE).createRenderSetup()
    );

    private static ClientLevel cachedLevel;
    private static List<SectionScan> scanSections = List.of();
    private static int scanSectionIndex;
    private static PriorityQueue<BlockMark> scanCandidates;
    private static Set<Block> scanSelectedBlocks = Set.of();
    private static Set<Block> scanOreBlocks = Set.of();
    private static Set<Block> scanContainerBlocks = Set.of();
    private static int scanSignature = Integer.MIN_VALUE;
    private static double scanPlayerX;
    private static double scanPlayerY;
    private static double scanPlayerZ;
    private static double scanRadiusSq;
    private static long lastCompletedScanTick = Long.MIN_VALUE;
    private static boolean scanInitialized;

    private record SectionScan(int chunkX, int chunkZ, int sectionIndex, double distanceSq) {}
    private record BlockMark(BlockPos pos, boolean selected, boolean ore,
                             boolean container, double distanceSq) {}

    private ApexWorldRenderer() {}

    private static RenderPipeline.Snippet createThroughWallLineSnippet() {
        RenderPipeline base = RenderPipelines.LINES;
        return new RenderPipeline.Snippet(
                Optional.of(base.getVertexShader()),
                Optional.of(base.getFragmentShader()),
                Optional.of(base.getShaderDefines()),
                Optional.of(base.getSamplers()),
                Optional.of(base.getUniforms()),
                base.getBlendFunction(),
                Optional.of(DepthTestFunction.NO_DEPTH_TEST),
                Optional.of(base.getPolygonMode()),
                Optional.of(base.isCull()),
                Optional.of(base.isWriteColor()),
                Optional.of(base.isWriteAlpha()),
                Optional.of(false),
                Optional.of(base.getColorLogic()),
                Optional.of(base.getVertexFormat()),
                Optional.of(base.getVertexFormatMode())
        );
    }

    public static void register() {
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(ApexWorldRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        if (cachedLevel != client.level) {
            cachedLevel = client.level;
            resetBlockScan();
        }

        boolean blockEsp = ApexClient.isEnabled("Block ESP");
        boolean xray = ApexClient.isEnabled("Xray");
        boolean containers = ApexClient.isEnabled("Container ESP");
        boolean tracers = ApexClient.isEnabled("Tracers");
        boolean entityEsp = ApexClient.isEnabled("ESP");
        boolean blockLines = tracers && ModuleRegistry.blockEspTracers;
        boolean needBlockCache = blockEsp || xray || containers || blockLines;

        if (needBlockCache) {
            refreshBlockCache(client, blockEsp || blockLines, xray, containers);
        } else if (!BLOCKS.isEmpty() || scanCandidates != null || scanInitialized) {
            resetBlockScan();
        }

        if (!entityEsp && !tracers && !needBlockCache) return;
        if (context.consumers() == null || context.matrices() == null || context.gameRenderer() == null) return;

        Vec3 camera = context.gameRenderer().getMainCamera().position();
        PoseStack matrices = context.matrices();
        matrices.pushPose();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        PoseStack.Pose pose = matrices.last();
        VertexConsumer lines = context.consumers().getBuffer(THROUGH_WALL_LINES);
        float outlineWidth = Math.max(0.5f, Math.min(8.0f, ModuleRegistry.outlineWidth));
        float tracerWidth = Math.max(1.25f, Math.min(5.0f, outlineWidth * 0.9f));

        if (entityEsp || tracers) {
            double entityRange = Math.max(8.0, Math.min(128.0, ModuleRegistry.renderDistance));
            for (Entity entity : client.level.entitiesForRendering()) {
                if (entity == client.player || !(entity instanceof LivingEntity living)
                        || !living.isAlive() || entity.isRemoved()) continue;
                if (entity.distanceToSqr(client.player) > entityRange * entityRange) continue;

                int color = ModuleRegistry.entityEspColor;
                if (entityEsp) drawBox(lines, pose, entity.getBoundingBox(), color, outlineWidth);
                if (tracers) {
                    drawTracer(lines, pose, camera, entity.getBoundingBox().getCenter(), color, tracerWidth);
                }
            }
        }

        int blockTracersDrawn = 0;
        int blockEspColor = ModuleRegistry.currentBlockEspColor();
        for (BlockMark mark : BLOCKS) {
            BlockState current = client.level.getBlockState(mark.pos());
            if (current.isAir()) continue;

            boolean outlineSelected = blockEsp && mark.selected();
            boolean outlineOre = xray && mark.ore();
            boolean outlineContainer = containers && mark.container();
            boolean shouldOutline = outlineSelected || outlineOre || outlineContainer;
            boolean shouldTrace = blockLines && (mark.selected() || mark.ore() || mark.container())
                    && blockTracersDrawn < MAX_BLOCK_TRACERS;
            if (!shouldOutline && !shouldTrace) continue;

            // The tracer inherits the target's outline color: selected blocks/ores use the
            // Block ESP color (including animated Rainbow), containers use their own color.
            int color = mark.container() && !mark.selected() && !mark.ore()
                    ? ModuleRegistry.containerEspColor : blockEspColor;
            Vec3 target = new Vec3(mark.pos().getX() + 0.5,
                    mark.pos().getY() + 0.5, mark.pos().getZ() + 0.5);
            if (shouldOutline) {
                AABB box = new AABB(mark.pos().getX(), mark.pos().getY(), mark.pos().getZ(),
                        mark.pos().getX() + 1.0, mark.pos().getY() + 1.0, mark.pos().getZ() + 1.0);
                drawBox(lines, pose, box, color, outlineWidth);
            }
            if (shouldTrace) {
                drawTracer(lines, pose, camera, target, color, tracerWidth);
                blockTracersDrawn++;
            }
        }

        matrices.popPose();
    }

    private static void refreshBlockCache(Minecraft client, boolean includeSelected,
                                          boolean xray, boolean containers) {
        long tick = client.level.getGameTime();
        BlockPos current = client.player.blockPosition();
        int radius = Math.max(16, Math.min(128, ModuleRegistry.blockEspRange));
        int signature = scanSettingsSignature(includeSelected, xray, containers, radius);
        boolean movedFar = scanInitialized
                && horizontalDistanceSq(current.getX(), current.getZ()) > 64.0;
        boolean completed = scanInitialized && scanCandidates == null;
        boolean periodicRefresh = completed && tick - lastCompletedScanTick >= RESCAN_INTERVAL_TICKS;

        if (!scanInitialized || signature != scanSignature || movedFar || periodicRefresh) {
            beginBlockScan(client, includeSelected, xray, containers, radius, signature);
        }

        int processed = 0;
        while (scanSectionIndex < scanSections.size() && processed < SECTIONS_PER_RENDER) {
            SectionScan next = scanSections.get(scanSectionIndex++);
            // Entries are ordered by the nearest point in each 16-cube. Once the closest
            // retained mark is nearer than the next section's lower bound, later sections
            // cannot improve the capped result.
            if (scanCandidates.size() >= MAX_BLOCK_MARKS
                    && next.distanceSq() > scanCandidates.peek().distanceSq()) {
                scanSectionIndex = scanSections.size();
                break;
            }
            processed++;
            LevelChunk chunk = client.level.getChunkSource().getChunkNow(next.chunkX(), next.chunkZ());
            if (chunk == null) continue;
            LevelChunkSection[] sections = chunk.getSections();
            if (next.sectionIndex() < 0 || next.sectionIndex() >= sections.length) continue;
            LevelChunkSection section = sections[next.sectionIndex()];
            if (section != null && !section.hasOnlyAir()) scanSection(chunk, next.sectionIndex(), section);
        }

        if (processed > 0) publishScanCandidates();
        if (scanSectionIndex >= scanSections.size() && scanCandidates != null) {
            publishScanCandidates();
            scanCandidates = null;
            lastCompletedScanTick = tick;
        }
    }

    private static double horizontalDistanceSq(int x, int z) {
        double dx = x + 0.5 - scanPlayerX;
        double dz = z + 0.5 - scanPlayerZ;
        return dx * dx + dz * dz;
    }

    private static int scanSettingsSignature(boolean selectedTargets, boolean xray,
                                             boolean containers, int radius) {
        int result = radius;
        result = 31 * result + Boolean.hashCode(selectedTargets);
        result = 31 * result + Boolean.hashCode(xray);
        result = 31 * result + Boolean.hashCode(containers);
        result = 31 * result + (selectedTargets ? ModuleRegistry.selectedBlocks.hashCode() : 0);
        return result;
    }

    private static void beginBlockScan(Minecraft client, boolean includeSelected, boolean xray,
                                       boolean containers, int radius, int signature) {
        scanSignature = signature;
        scanPlayerX = client.player.getX();
        scanPlayerY = client.player.getY();
        scanPlayerZ = client.player.getZ();
        scanRadiusSq = (double) radius * radius;
        scanSectionIndex = 0;
        scanInitialized = true;
        BLOCKS.clear();
        scanCandidates = new PriorityQueue<>(Comparator.comparingDouble(BlockMark::distanceSq).reversed());

        Set<Block> selected = new HashSet<>();
        Set<Block> ores = new HashSet<>();
        Set<Block> containerBlocks = new HashSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            if (includeSelected && isSelectedBlock(id)) selected.add(block);
            if (xray && isOre(id)) ores.add(block);
            if (containers && isContainerId(id)) containerBlocks.add(block);
        }
        scanSelectedBlocks = selected;
        scanOreBlocks = ores;
        scanContainerBlocks = containerBlocks;

        int centerChunkX = Math.floorDiv(client.player.blockPosition().getX(), 16);
        int centerChunkZ = Math.floorDiv(client.player.blockPosition().getZ(), 16);
        int chunkRadius = (radius + 15) / 16;
        List<SectionScan> ordered = new ArrayList<>();
        for (int cx = centerChunkX - chunkRadius; cx <= centerChunkX + chunkRadius; cx++) {
            for (int cz = centerChunkZ - chunkRadius; cz <= centerChunkZ + chunkRadius; cz++) {
                LevelChunk chunk = client.level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null || chunk.isEmpty()) continue;
                LevelChunkSection[] sections = chunk.getSections();
                double minX = cx * 16.0;
                double minZ = cz * 16.0;
                double nearX = clamp(scanPlayerX, minX, minX + 16.0);
                double nearZ = clamp(scanPlayerZ, minZ, minZ + 16.0);
                double dx = nearX - scanPlayerX;
                double dz = nearZ - scanPlayerZ;

                for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
                    LevelChunkSection section = sections[sectionIndex];
                    if (section == null || section.hasOnlyAir() || !section.maybeHas(ApexWorldRenderer::isRelevantState)) {
                        continue;
                    }
                    double minY = chunk.getMinY() + (sectionIndex << 4);
                    double nearY = clamp(scanPlayerY, minY, minY + 16.0);
                    double dy = nearY - scanPlayerY;
                    double distanceSq = dx * dx + dy * dy + dz * dz;
                    if (distanceSq <= scanRadiusSq) {
                        ordered.add(new SectionScan(cx, cz, sectionIndex, distanceSq));
                    }
                }
            }
        }
        ordered.sort(Comparator.comparingDouble(SectionScan::distanceSq));
        scanSections = ordered;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static boolean isRelevantState(BlockState state) {
        Block block = state.getBlock();
        return scanSelectedBlocks.contains(block) || scanOreBlocks.contains(block)
                || (state.hasBlockEntity() && scanContainerBlocks.contains(block));
    }

    private static void scanSection(LevelChunk chunk, int sectionIndex, LevelChunkSection section) {
        if (scanCandidates == null) return;
        int baseX = chunk.getPos().x * 16;
        int baseZ = chunk.getPos().z * 16;
        int baseY = chunk.getMinY() + (sectionIndex << 4);

        for (int localY = 0; localY < 16; localY++) {
            int y = baseY + localY;
            double dy = y + 0.5 - scanPlayerY;
            double dySq = dy * dy;
            if (dySq > scanRadiusSq) continue;
            double remainingAfterY = scanRadiusSq - dySq;

            for (int localZ = 0; localZ < 16; localZ++) {
                int z = baseZ + localZ;
                double dz = z + 0.5 - scanPlayerZ;
                double dzSq = dz * dz;
                if (dzSq > remainingAfterY) continue;
                double remainingAfterZ = remainingAfterY - dzSq;

                for (int localX = 0; localX < 16; localX++) {
                    int x = baseX + localX;
                    double dx = x + 0.5 - scanPlayerX;
                    double dxSq = dx * dx;
                    if (dxSq > remainingAfterZ) continue;

                    BlockState state = section.getBlockState(localX, localY, localZ);
                    Block block = state.getBlock();
                    boolean selected = scanSelectedBlocks.contains(block);
                    boolean ore = scanOreBlocks.contains(block);
                    boolean container = state.hasBlockEntity() && scanContainerBlocks.contains(block);
                    if (!selected && !ore && !container) continue;

                    double distanceSq = dxSq + dySq + dzSq;
                    BlockMark mark = new BlockMark(new BlockPos(x, y, z), selected, ore, container, distanceSq);
                    if (scanCandidates.size() < MAX_BLOCK_MARKS) {
                        scanCandidates.add(mark);
                    } else if (distanceSq < scanCandidates.peek().distanceSq()) {
                        scanCandidates.poll();
                        scanCandidates.add(mark);
                    }
                }
            }
        }
    }

    private static void publishScanCandidates() {
        if (scanCandidates == null) return;
        List<BlockMark> nearest = new ArrayList<>(scanCandidates);
        nearest.sort(Comparator.comparingDouble(BlockMark::distanceSq));
        BLOCKS.clear();
        BLOCKS.addAll(nearest);
    }

    private static void resetBlockScan() {
        BLOCKS.clear();
        scanSections = List.of();
        scanSectionIndex = 0;
        scanCandidates = null;
        scanSelectedBlocks = Set.of();
        scanOreBlocks = Set.of();
        scanContainerBlocks = Set.of();
        lastCompletedScanTick = Long.MIN_VALUE;
        scanSignature = Integer.MIN_VALUE;
        scanInitialized = false;
    }

    private static boolean isOre(String id) {
        return id.endsWith("_ore") || id.endsWith(":ancient_debris");
    }

    private static boolean isSelectedBlock(String id) {
        if (ModuleRegistry.selectedBlocks.contains(id)) return true;
        return ModuleRegistry.selectedBlocks.contains("minecraft:shulker_box") && id.endsWith("_shulker_box");
    }

    private static boolean isContainerId(String id) {
        return id.endsWith(":chest") || id.endsWith(":trapped_chest") || id.endsWith(":ender_chest")
                || id.endsWith(":barrel") || id.endsWith("_shulker_box")
                || id.endsWith(":hopper") || id.endsWith(":furnace")
                || id.endsWith(":blast_furnace") || id.endsWith(":smoker")
                || id.endsWith(":dropper") || id.endsWith(":dispenser")
                || id.endsWith(":brewing_stand") || id.endsWith(":beehive")
                || id.endsWith(":bee_nest");
    }

    private static void drawTracer(VertexConsumer out, PoseStack.Pose pose, Vec3 camera,
                                   Vec3 target, int color, float lineWidth) {
        Vec3 direction = target.subtract(camera);
        double length = direction.length();
        if (length < 0.25) return;
        Vec3 start = camera.add(direction.scale(Math.min(0.35, 0.35 / length)));
        drawLine(out, pose, start.x, start.y, start.z,
                target.x, target.y, target.z, color, lineWidth);
        double tick = 0.12;
        drawLine(out, pose, target.x - tick, target.y, target.z,
                target.x + tick, target.y, target.z, color, lineWidth);
        drawLine(out, pose, target.x, target.y - tick, target.z,
                target.x, target.y + tick, target.z, color, lineWidth);
    }

    private static void drawBox(VertexConsumer out, PoseStack.Pose pose,
                                AABB box, int color, float lineWidth) {
        double x1 = box.minX, y1 = box.minY, z1 = box.minZ;
        double x2 = box.maxX, y2 = box.maxY, z2 = box.maxZ;
        drawLine(out, pose, x1, y1, z1, x2, y1, z1, color, lineWidth);
        drawLine(out, pose, x2, y1, z1, x2, y1, z2, color, lineWidth);
        drawLine(out, pose, x2, y1, z2, x1, y1, z2, color, lineWidth);
        drawLine(out, pose, x1, y1, z2, x1, y1, z1, color, lineWidth);
        drawLine(out, pose, x1, y2, z1, x2, y2, z1, color, lineWidth);
        drawLine(out, pose, x2, y2, z1, x2, y2, z2, color, lineWidth);
        drawLine(out, pose, x2, y2, z2, x1, y2, z2, color, lineWidth);
        drawLine(out, pose, x1, y2, z2, x1, y2, z1, color, lineWidth);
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
