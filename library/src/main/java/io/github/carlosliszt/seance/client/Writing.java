/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.BlockPosition;
import io.github.carlosliszt.seance.protocol.io.Nbt;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;
import com.google.gson.JsonPrimitive;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a player writes in signs and books.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
public final class Writing {

    private static final int WRITTEN_BOOK = 387;

    private final Session session;
    private final ServerVersion version;

    Writing(Session session) {
        this.session = session;
        version = session.version();
    }

    /**
     * Writes the four lines of a sign.
     */
    public void writeSign(BlockPosition sign, boolean front, List<String> lines) {
        PacketWriter data = sign.write(new PacketWriter(), version);
        boolean sideAtTheEnd = version.isAtLeast(ServerVersion.V26_3);
        if (version.isAtLeast(ServerVersion.V1_20) && !sideAtTheEnd) data.bool(front);
        boolean plain = version.isAtLeast(ServerVersion.V1_9);
        for (String line : lines) data.string(plain ? line : new JsonPrimitive(line).toString());
        if (sideAtTheEnd) data.varInt(front ? 1 : 0);
        session.sendInGame(Serverbound.SIGN_UPDATE, data);
    }

    /**
     * Writes in a book, and signs it if there is a title.
     *
     * @param slot slot of the hotbar with the book, which has to be in the hand
     * @param book the book as it is now
     */
    public void writeBook(int slot, Item book, List<String> pages, String title, String author) {
        if (version.isAtLeast(ServerVersion.V1_17_1)) {
            PacketWriter data = new PacketWriter().varInt(slot).varInt(pages.size());
            pages.forEach(data::string);
            data.bool(title != null);
            session.sendInGame(Serverbound.EDIT_BOOK, title == null ? data : data.string(title));
            return;
        }

        PacketWriter data = new PacketWriter();
        if (version.isAtLeast(ServerVersion.V1_13)) {
            data.bytes(written(book, pages, title, author)).bool(title != null);
            if (version.isAtLeast(ServerVersion.V1_13_1)) data.varInt(version.isAtLeast(ServerVersion.V1_16_2) ? slot : 0);
            session.sendInGame(Serverbound.EDIT_BOOK, data);
        } else {
            data.string(title == null ? "MC|BEdit" : "MC|BSign").bytes(written(book, pages, title, author));
            session.sendInGame(Serverbound.CUSTOM_PAYLOAD, data);
        }
    }

    /**
     * The whole book, as old servers want it. In 1.8 the player also turns it into the signed book.
     */
    private byte[] written(Item book, List<String> pages, String title, String author) {
        boolean signsAlone = title != null && !version.isAtLeast(ServerVersion.V1_9);
        Map<String, Object> tag = tag(book);
        tag.put("pages", signsAlone ? pages.stream().map(page -> new JsonPrimitive(page).toString()).toList() : pages);
        if (title != null) {
            tag.put("title", title);
            tag.put("author", author);
        }
        PacketWriter item = new PacketWriter();
        writeStart(item, signsAlone ? WRITTEN_BOOK : book.getId());
        Nbt.writeNamed(item, tag);
        return item.toByteArray();
    }

    private Map<String, Object> tag(Item book) {
        PacketWriter start = new PacketWriter();
        writeStart(start, book.getId());
        PacketReader encoded = new PacketReader(book.encoded());
        encoded.bytes(start.toByteArray().length);
        Map<String, Object> tag = new LinkedHashMap<>();
        Nbt.readNamed(encoded).forEach((name, value) -> tag.put((String) name, value));
        return tag;
    }

    /**
     * What comes before the data of an item.
     */
    private void writeStart(PacketWriter item, int id) {
        if (version.isAtLeast(ServerVersion.V1_13_2)) item.bool(true).varInt(id);
        else item.int16(id);
        item.int8(1);
        if (!version.isAtLeast(ServerVersion.V1_13)) item.int16(0);
    }
}
