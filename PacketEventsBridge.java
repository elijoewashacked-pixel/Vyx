package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.packet.PacketSample;
import com.apexac.violation.CheckSignal;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/** High-confidence malformed movement-packet evidence; never cancels or rewrites packets. */
public final class PacketSanityCheck extends AbstractDetectionCheck {
    private static final double COORDINATE_LIMIT = 33_554_432.0;

    public PacketSanityCheck(Consumer<CheckSignal> sink) {
        super("packet-sanity", "Invalid Movement Packet", CheckCategory.PACKET, sink);
    }

    @Override
    public void onPacket(Player player, PacketSample sample) {
        if (player == null || sample == null || !sample.movementPacket()) return;
        String issue = null;
        if (sample.positionChanged()) {
            if (!Double.isFinite(sample.x()) || !Double.isFinite(sample.y()) || !Double.isFinite(sample.z())) {
                issue = "non-finite position component";
            } else if (Math.abs(sample.x()) > COORDINATE_LIMIT || Math.abs(sample.y()) > COORDINATE_LIMIT
                    || Math.abs(sample.z()) > COORDINATE_LIMIT) {
                issue = "position outside representable vanilla world range";
            }
        }
        if (issue == null && sample.rotationChanged()) {
            if (!Float.isFinite(sample.yaw()) || !Float.isFinite(sample.pitch())) {
                issue = "non-finite rotation component";
            } else if (sample.pitch() < -90.0f || sample.pitch() > 90.0f) {
                issue = "pitch outside protocol range";
            }
        }
        if (issue != null) signal(player.getUniqueId(), 0.99, 3.0,
                "Malformed client movement packet (" + issue + "); packet=" + sample.packetName());
    }
}
