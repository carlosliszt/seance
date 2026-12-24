/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.internal;

import io.github.carlosliszt.seance.Item;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
        PacketReader in = new PacketReader(new PacketWriter().varInt(-1).varInt(300).string("olá").bool(true).int16(-7)
                .int32(70_000).int64(-1).float32(1.5F).float64(2.25).toByteArray());
        assertEquals(-1, in.varInt());
        assertEquals(300, in.varInt());
        assertEquals("olá", in.string());
        assertTrue(in.bool());
        assertEquals(-7, in.int16());
        assertEquals(70_000, in.int32());
        assertEquals(-1, in.int64());
        assertEquals(1.5F, in.float32());
        assertEquals(2.25, in.float64());
    }

    @Test
    void readsTheNameAndLoreOfAnItem() {
        PacketWriter out = new PacketWriter().int16(388).int8(3).int16(0);
        out.int8(10).bytes(text(""));
        out.int8(10).bytes(text("display"));
        out.int8(8).bytes(text("Name")).bytes(text("§aAccept"));
        out.int8(9).bytes(text("Lore")).int8(8).int32(1).bytes(text("§7Join"));
        out.int8(0).int8(0);
        byte[] bytes = out.toByteArray();

        Item item = ItemReader.read(new PacketReader(bytes));
        assertEquals(388, item.getId());
        assertEquals(3, item.getCount());
        assertEquals("Accept", item.getName());
        assertEquals(List.of("Join"), item.getLore());
        assertArrayEquals(bytes, item.encoded());
    }

    @Test
    void readsEmptySlots() {
        assertTrue(ItemReader.read(new PacketReader(new byte[]{-1, -1})).isEmpty());
    }

    private static byte[] text(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return new PacketWriter().int16(bytes.length).bytes(bytes).toByteArray();
    }
}
