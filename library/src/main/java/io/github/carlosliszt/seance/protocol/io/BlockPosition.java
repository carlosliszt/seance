/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.io;

import io.github.carlosliszt.seance.protocol.ServerVersion;

/**
 * Place of a block, written in 64 bits whose order changed in 1.14.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
public record BlockPosition(int x, int y, int z) {

    public static BlockPosition read(PacketReader in, ServerVersion version) {
        long value = in.int64();
        int x = (int) (value >> 38);
        return version.isAtLeast(ServerVersion.V1_14)
                ? new BlockPosition(x, (int) (value << 52 >> 52), (int) (value << 26 >> 38))
                : new BlockPosition(x, (int) (value << 26 >> 52), (int) (value << 38 >> 38));
    }

    public PacketWriter write(PacketWriter out, ServerVersion version) {
        long high = (long) x << 38;
        return version.isAtLeast(ServerVersion.V1_14)
                ? out.int64(high | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL)
                : out.int64(high | (y & 0xFFFL) << 26 | z & 0x3FFFFFFL);
    }

    @Override
    public String toString() {
        return x + " " + y + " " + z;
    }
}
