/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.io;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reading and writing of the protocol types.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class PacketTest {

    @Test
    void readsWhatItWrites() {
        UUID id = UUID.randomUUID();
        PacketReader in = new PacketReader(new PacketWriter().varInt(-1).varInt(300).string("olá").bool(true).int16(-7)
                .int32(70_000).int64(-1).float32(1.5F).float64(2.25).uuid(id).toByteArray());
        assertEquals(-1, in.varInt());
        assertEquals(300, in.varInt());
        assertEquals("olá", in.string());
        assertTrue(in.bool());
        assertEquals(-7, in.int16());
        assertEquals(70_000, in.int32());
        assertEquals(-1, in.int64());
        assertEquals(1.5F, in.float32());
        assertEquals(2.25, in.float64());
        assertEquals(id, in.uuid());
    }

    @Test
    void readsNbtWithAndWithoutTheNameOfTheRoot() {
        byte[] content = new PacketWriter().int8(1).int16(1).int8('a').int8(5).int8(0).toByteArray();
        Map<String, Byte> expected = Map.of("a", (byte) 5);
        assertEquals(expected, Nbt.readNamed(new PacketReader(new PacketWriter().int8(10).int16(0).bytes(content).toByteArray())));
        assertEquals(expected, Nbt.read(new PacketReader(new PacketWriter().int8(10).bytes(content).toByteArray())));
        assertEquals("b", Nbt.read(new PacketReader(new PacketWriter().int8(8).int16(1).int8('b').toByteArray())));
        assertEquals(Map.of(), Nbt.read(new PacketReader(new byte[]{0})));
    }

    @Test
    void readsListsOfNbt() {
        byte[] list = new PacketWriter().int8(9).int8(3).int32(2).int32(7).int32(8).toByteArray();
        assertEquals(List.of(7, 8), Nbt.read(new PacketReader(list)));
    }

    @Test
    void writesTheNbtThatItReads() {
        Map<String, Object> root = Map.of("a", (byte) 1, "b", List.of("x", "y"), "c", Map.of("d", 5L, "e", 2.5), "f", (short) 3);
        PacketWriter out = new PacketWriter();
        Nbt.writeNamed(out, root);
        assertEquals(root, Nbt.readNamed(new PacketReader(out.toByteArray())));
    }
}
