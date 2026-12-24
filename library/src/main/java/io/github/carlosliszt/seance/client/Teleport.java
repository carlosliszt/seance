/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;

/**
 * A move ordered by the server, whose values can be relative to where the player or entity is.
 *
 * @param relative a bit for each value that is relative, in the order of the fields
 * @author Carlos Miguel
 * @since 1.1.0
 */
record Teleport(double x, double y, double z, float yaw, float pitch, int relative) {

    static Teleport read(PacketReader in, ServerVersion version) {
        double x = in.float64();
        double y = in.float64();
        double z = in.float64();
        boolean withSpeed = version.isAtLeast(ServerVersion.V1_21_2);
        if (withSpeed) in.bytes(3 * Double.BYTES);
        return new Teleport(x, y, z, in.float32(), in.float32(), withSpeed ? in.int32() : in.int8());
    }

    Position from(Position position) {
        return new Position(
                (relative & 1) == 0 ? x : position.x() + x,
                (relative & 2) == 0 ? y : position.y() + y,
                (relative & 4) == 0 ? z : position.z() + z,
                (relative & 8) == 0 ? yaw : position.yaw() + yaw,
                (relative & 16) == 0 ? pitch : position.pitch() + pitch);
    }
}
