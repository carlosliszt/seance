/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.BlockPosition;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Places of blocks and their changes.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
class BlockReaderTest {

    private final Map<BlockPosition, Integer> changes = new HashMap<>();

    private void read(int protocol, Clientbound type, PacketWriter data) {
        ClientListener listener = (ClientListener) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{ClientListener.class}, (proxy, method, values) -> {
                    changes.put((BlockPosition) values[0], (Integer) values[1]);
                    return null;
                });
        new BlockReader(new ServerVersion("test", protocol), listener).handle(type, new PacketReader(data.toByteArray()));
    }

    @ParameterizedTest
    @ValueSource(ints = {47, 404, 477, 779})
    void readsThePositionThatItWrites(int protocol) {
        ServerVersion version = new ServerVersion("test", protocol);
        BlockPosition position = new BlockPosition(-30_000_000, 200, -5);
        assertEquals(position, BlockPosition.read(new PacketReader(position.write(new PacketWriter(), version).toByteArray()), version));
    }

    @Test
    void readsManyBlocksOfAChunk() {
        read(ServerVersion.V1_8, Clientbound.CHUNK_BLOCKS_UPDATE, new PacketWriter().int32(-1).int32(2).varInt(1)
                .int16(3 << 12 | 4 << 8 | 70).varInt(16));
        assertEquals(Map.of(new BlockPosition(-13, 70, 36), 16), changes);
    }

    @ParameterizedTest
    @ValueSource(ints = {751, 763})
    void readsManyBlocksOfASection(int protocol) {
        PacketWriter data = new PacketWriter().int64(-1L << 42 | 2L << 20 | -4 & 0xFFFFFL);
        if (protocol < ServerVersion.V1_20) data.bool(false);
        read(protocol, Clientbound.SECTION_BLOCKS_UPDATE, data.varInt(1).varInt(16 << 12 | 3 << 8 | 4 << 4 | 5));
        assertEquals(Map.of(new BlockPosition(-13, -59, 36), 16), changes);
    }
}
