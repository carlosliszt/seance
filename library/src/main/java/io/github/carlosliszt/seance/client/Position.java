/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;

/**
 * Where a player is and where they look.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public record Position(double x, double y, double z, float yaw, float pitch) {

    static final Position ORIGIN = new Position(0, 0, 0, 0, 0);

    /**
     * Reads a teleport, whose values can be relative to this position.
     */
    Position teleport(PacketReader in, ServerVersion version) {
        double newX = in.float64();
        double newY = in.float64();
        double newZ = in.float64();
        boolean withSpeed = version.isAtLeast(ServerVersion.V1_21_2);
        if (withSpeed) in.bytes(3 * Double.BYTES);
        float newYaw = in.float32();
        float newPitch = in.float32();
        int relative = withSpeed ? in.int32() : in.int8();
        return new Position(
                (relative & 1) == 0 ? newX : x + newX,
                (relative & 2) == 0 ? newY : y + newY,
                (relative & 4) == 0 ? newZ : z + newZ,
                (relative & 8) == 0 ? newYaw : yaw + newYaw,
                (relative & 16) == 0 ? newPitch : pitch + newPitch);
    }

    PacketWriter write(PacketWriter out) {
        return out.float64(x).float64(y).float64(z).float32(yaw).float32(pitch);
    }
}
