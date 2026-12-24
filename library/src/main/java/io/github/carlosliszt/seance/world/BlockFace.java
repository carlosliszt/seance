/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.world;

/**
 * Side of a block.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
public enum BlockFace {

    DOWN(0.5, 0, 0.5),
    UP(0.5, 1, 0.5),
    NORTH(0.5, 0.5, 0),
    SOUTH(0.5, 0.5, 1),
    WEST(0, 0.5, 0.5),
    EAST(1, 0.5, 0.5);

    private final double x;
    private final double y;
    private final double z;

    /**
     * @param x the middle of the side, from the corner of the block
     */
    BlockFace(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }
}
