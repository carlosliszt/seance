/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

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
     * A step in a straight line, looking to where the target looks.
     */
    Position towards(Position target, double step) {
        double distance = Math.sqrt(Math.pow(target.x - x, 2) + Math.pow(target.y - y, 2) + Math.pow(target.z - z, 2));
        if (distance <= step) return target;
        double part = step / distance;
        return new Position(x + (target.x - x) * part, y + (target.y - y) * part, z + (target.z - z) * part,
                target.yaw, target.pitch);
    }

    Position raised(double height) {
        return new Position(x, y + height, z, yaw, pitch);
    }

    PacketWriter write(PacketWriter out) {
        return out.float64(x).float64(y).float64(z).float32(yaw).float32(pitch);
    }
}
