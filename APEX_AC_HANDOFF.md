package com.apexac.packet;

/** Immutable, primitive-only packet observation copied off the network callback thread. */
public record PacketSample(
        long sequence,
        long timestampNanos,
        String packetName,
        boolean attack,
        int targetEntityId,
        boolean movementPacket,
        boolean positionChanged,
        boolean rotationChanged,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        boolean clientReportedOnGround
) {
    public PacketSample {
        packetName = packetName == null ? "UNKNOWN" : packetName;
    }

    public PacketSample withSequence(long nextSequence) {
        return new PacketSample(nextSequence, timestampNanos, packetName, attack, targetEntityId,
                movementPacket, positionChanged, rotationChanged, x, y, z, yaw, pitch, clientReportedOnGround);
    }
}
