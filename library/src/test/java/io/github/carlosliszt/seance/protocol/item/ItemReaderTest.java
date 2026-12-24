/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.item;

import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The same item in the format of each version.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class ItemReaderTest {

    private static final int STRING = 8;
    private static final int LIST = 9;
    private static final int COMPOUND = 10;

    @ParameterizedTest
    @ValueSource(ints = {47, 340, 393, 401, 404, 477, 754, 763, 764, 765})
    void readsTheNameAndLore(int protocol) {
        boolean shortId = protocol < ServerVersion.V1_13_2;
        PacketWriter out = new PacketWriter();
        if (shortId) out.int16(388);
        else out.bool(true).varInt(388);
        out.int8(3);
        if (protocol < ServerVersion.V1_13) out.int16(2);

        String name = protocol < ServerVersion.V1_13 ? "§aAccept" : "{\"text\":\"Accept\",\"color\":\"green\"}";
        String lore = protocol < ServerVersion.V1_14 ? "§7Join" : "{\"text\":\"Join\"}";
        out.int8(COMPOUND);
        if (protocol < ServerVersion.V1_20_2) out.bytes(text(""));
        out.int8(COMPOUND).bytes(text("display"));
        out.int8(STRING).bytes(text("Name")).bytes(text(name));
        out.int8(LIST).bytes(text("Lore")).int8(STRING).int32(1).bytes(text(lore));
        out.int8(0).int8(0);

        Item item = check(protocol, out);
        assertEquals(protocol < ServerVersion.V1_13 ? 2 : 0, item.getData());
    }

    @ParameterizedTest
    @ValueSource(ints = {766, 767, 768, 769, 770, 774, 775, 776, 777, 778, 779})
    void readsTheNameAndLoreAsComponents(int protocol) {
        List<String> components = ComponentNames.of(protocol);
        PacketWriter out = new PacketWriter().varInt(3).varInt(388).varInt(4).varInt(1);
        out.varInt(components.indexOf("max_stack_size")).varInt(16);
        out.varInt(components.indexOf("item_name")).int8(STRING).bytes(text("Emerald"));
        out.varInt(components.indexOf("custom_name")).int8(COMPOUND).int8(STRING).bytes(text("text")).bytes(text("Accept")).int8(0);
        out.varInt(components.indexOf("lore")).varInt(1).int8(STRING).bytes(text("Join"));
        out.varInt(components.indexOf("damage"));
        check(protocol, out);
    }

    private static Item check(int protocol, PacketWriter out) {
        byte[] bytes = out.toByteArray();
        Item item = reader(protocol).read(new PacketReader(new PacketWriter().bytes(bytes).int8(99).toByteArray()));
        assertEquals(388, item.getId());
        assertEquals(3, item.getCount());
        assertEquals("Accept", item.getName());
        assertEquals(List.of("Join"), item.getLore());
        assertArrayEquals(bytes, item.encoded());
        return item;
    }

    @Test
    void readsEmptySlots() {
        assertTrue(reader(ServerVersion.V1_8).read(new PacketReader(new byte[]{-1, -1})).isEmpty());
        assertTrue(reader(ServerVersion.V1_13_2).read(new PacketReader(new byte[]{0})).isEmpty());
        assertTrue(reader(ServerVersion.V1_20_5).read(new PacketReader(new byte[]{0})).isEmpty());
    }

    private static ItemReader reader(int protocol) {
        return new ItemReader(new ServerVersion("test", protocol));
    }

    private static byte[] text(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return new PacketWriter().int16(bytes.length).bytes(bytes).toByteArray();
    }

    @Test
    void readsThePagesOfBooks() {
        PacketWriter old = new PacketWriter().int16(387).int8(1).int16(0).int8(COMPOUND).bytes(text(""));
        old.int8(LIST).bytes(text("pages")).int8(STRING).int32(2).bytes(text("{\"text\":\"One\"}")).bytes(text("Page two")).int8(0);
        assertEquals(List.of("One", "Page two"), reader(ServerVersion.V1_8).read(new PacketReader(old.toByteArray())).getPages());

        List<String> components = ComponentNames.of(ServerVersion.V1_21_4);
        PacketWriter book = new PacketWriter().varInt(1).varInt(9).varInt(1).varInt(0);
        book.varInt(components.indexOf("written_book_content")).string("Title").bool(false).string("Bob").varInt(0);
        book.varInt(1).int8(STRING).bytes(text("One")).bool(false).bool(true);
        assertEquals(List.of("One"), reader(ServerVersion.V1_21_4).read(new PacketReader(book.toByteArray())).getPages());
    }
}
