/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;

/**
 * What a player does in the windows of the game, including the inventory, which is the window 0.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
public final class Windows {

    /**
     * How a slot is clicked. The order is the one of the game.
     */
    public enum Click {
        NORMAL,
        SHIFT,
        HOTBAR,
        MIDDLE,
        DROP,
        DRAG
    }

    public static final int OUTSIDE = -999;

    private final Session session;
    private final ServerVersion version;
    private final PlayHandler play;
    private int transaction;

    Windows(Session session, PlayHandler play) {
        this.session = session;
        this.play = play;
        version = session.version();
    }

    /**
     * Whether the server answers each click. If it refuses one, the next ones are ignored until the answer is confirmed.
     */
    public boolean areClicksAnswered() {
        return !version.isAtLeast(ServerVersion.V1_17);
    }

    /**
     * Clicks a slot. In the game the player also says what should change. Saying something wrong on purpose makes the
     * server send all the items again.
     *
     * @param button button of the mouse, slot of the hotbar or step of the drag
     */
    public void click(int window, int slot, int button, Click click) {
        PacketWriter data = new PacketWriter().varInt(window);
        if (version.isAtLeast(ServerVersion.V1_17_1)) data.varInt(play.windowState());
        data.int16(slot).int8(button);
        if (areClicksAnswered()) data.int16(++transaction).varInt(click.ordinal()).bytes(wrongItem());
        else data.varInt(click.ordinal()).varInt(0).int8(0);
        session.sendInGame(Serverbound.CONTAINER_CLICK, data);
    }

    /**
     * An amount of stones that doesn't exist in the game.
     */
    private byte[] wrongItem() {
        PacketWriter item = new PacketWriter();
        if (version.isAtLeast(ServerVersion.V1_13_2)) item.bool(true).varInt(1);
        else item.int16(1);
        item.int8(77);
        if (!version.isAtLeast(ServerVersion.V1_13)) item.int16(0);
        return item.int8(0).toByteArray();
    }

    /**
     * Writes a name in the anvil that is open.
     */
    public void rename(String name) {
        if (session.has(Serverbound.RENAME_ITEM)) {
            session.sendInGame(Serverbound.RENAME_ITEM, new PacketWriter().string(name));
        } else {
            session.sendInGame(Serverbound.CUSTOM_PAYLOAD, new PacketWriter().string("MC|ItemName").string(name));
        }
    }

    public void close(int window) {
        session.sendInGame(Serverbound.CONTAINER_CLOSE, new PacketWriter().varInt(window));
    }
}
