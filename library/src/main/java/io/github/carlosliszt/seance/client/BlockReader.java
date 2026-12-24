/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.BlockPosition;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;

/**
 * Tells which blocks changed. The ones that the player already saw in the world are not read.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
final class BlockReader {

    private final ServerVersion version;
    private final ClientListener listener;

    BlockReader(ServerVersion version, ClientListener listener) {
        this.version = version;
        this.listener = listener;
    }

    void handle(Clientbound type, PacketReader data) {
        switch (type) {
            case BLOCK_UPDATE -> listener.onBlock(BlockPosition.read(data, version), data.varInt());
            case CHUNK_BLOCKS_UPDATE -> readChunk(data);
            case SECTION_BLOCKS_UPDATE -> readSection(data);
            default -> throw new IllegalArgumentException(type + " is not about blocks");
        }
    }

    private void readChunk(PacketReader data) {
        int x = data.int32() << 4;
        int z = data.int32() << 4;
        for (int left = data.varInt(); left > 0; left--) {
            int place = data.unsigned16();
            BlockPosition position = new BlockPosition(x + (place >> 12), place & 0xFF, z + (place >> 8 & 0xF));
            listener.onBlock(position, data.varInt());
        }
    }

    private void readSection(PacketReader data) {
        long section = data.int64();
        int x = (int) (section >> 42) << 4;
        int y = (int) (section << 44 >> 44) << 4;
        int z = (int) (section << 22 >> 42) << 4;
        if (!version.isAtLeast(ServerVersion.V1_20)) data.bool();
        for (int left = data.varInt(); left > 0; left--) {
            long change = data.varLong();
            int place = (int) change & 0xFFF;
            BlockPosition position = new BlockPosition(x + (place >> 8), y + (place & 0xF), z + (place >> 4 & 0xF));
            listener.onBlock(position, (int) (change >>> 12));
        }
    }
}
