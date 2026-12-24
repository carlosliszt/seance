/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.item.ItemReader;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;
import io.github.carlosliszt.seance.protocol.scoreboard.Sidebar;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads what happens in the world and tells the listener.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class PlayHandler {

    private static final float CHUNKS_PER_TICK = 20;
    private static final int HOTBAR = 9;
    private static final int INVENTORY = 36;

    private final Session session;
    private final ServerVersion version;
    private final ClientListener listener;
    private final ChatTypes chatTypes;
    private final ChatReader chat;
    private final ConfigurationHandler configuration;
    private final ItemReader items;
    private final Sidebar sidebar;
    private Position position = Position.ORIGIN;
    private boolean loaded;
    private volatile int windowState;
    private volatile String suggestionsFor = "";

    PlayHandler(Session session, ChatTypes chatTypes, ConfigurationHandler configuration, ClientListener listener) {
        this.session = session;
        this.chatTypes = chatTypes;
        this.configuration = configuration;
        this.listener = listener;
        version = session.version();
        chat = new ChatReader(version, chatTypes, listener);
        items = new ItemReader(version);
        sidebar = new Sidebar(version);
    }

    /**
     * Number of the last change in the open window. Clicks send it back since 1.17.1.
     */
    int windowState() {
        return windowState;
    }

    void expectSuggestionsFor(String text) {
        suggestionsFor = text;
    }

    void handle(Clientbound type, PacketReader data) {
        switch (type) {
            case LOGIN -> login(data);
            case RESPAWN -> loaded = false;
            case CHAT -> chat.chat(data);
            case SYSTEM_CHAT -> chat.system(data);
            case PLAYER_CHAT -> chat.player(data);
            case DISGUISED_CHAT -> chat.disguised(data);
            case SET_ACTION_BAR_TEXT -> listener.onActionBar(text(data));
            case SET_TITLE_TEXT, SET_SUBTITLE_TEXT -> listener.onTitle(text(data));
            case SET_TITLES -> title(data);
            case SET_HEALTH -> listener.onHealth(data.float32());
            case PLAYER_POSITION -> move(data);
            case OPEN_SCREEN -> openMenu(data);
            case CONTAINER_CLOSE -> listener.onMenuClose();
            case CONTAINER_SET_CONTENT -> setContent(data);
            case CONTAINER_SET_SLOT -> setSlot(data);
            case SET_PLAYER_INVENTORY -> setInventorySlot(data);
            case CONTAINER_ACK -> confirm(data);
            case COMMAND_SUGGESTIONS -> suggest(data);
            case SET_OBJECTIVE, SET_SCORE, RESET_SCORE, SET_DISPLAY_OBJECTIVE, SET_PLAYER_TEAM -> updateSidebar(type, data);
            case SET_COMPRESSION -> session.connection().setCompression(data.varInt());
            case CHUNK_BATCH_FINISHED -> session.send(Serverbound.CHUNK_BATCH_RECEIVED,
                    new PacketWriter().float32(CHUNKS_PER_TICK));
            default -> configuration.handle(type, data);
        }
    }

    private String text(PacketReader data) {
        return Text.of(Text.read(data, version));
    }

    private void login(PacketReader data) {
        loaded = false;
        if (version.isAtLeast(ServerVersion.V1_20_2)) return;
        if (version.isAtLeast(ServerVersion.V1_19)) chatTypes.readLogin(data);
        configuration.sendInformation();
    }

    private void title(PacketReader data) {
        int action = data.varInt();
        boolean hasActionBar = version.isAtLeast(ServerVersion.V1_11);
        if (action <= 1) listener.onTitle(text(data));
        else if (action == 2 && hasActionBar) listener.onActionBar(text(data));
    }

    private void move(PacketReader data) {
        boolean numberedFirst = version.isAtLeast(ServerVersion.V1_21_2);
        int teleport = numberedFirst ? data.varInt() : 0;
        position = position.teleport(data, version);
        if (!numberedFirst && version.isAtLeast(ServerVersion.V1_9)) teleport = data.varInt();

        boolean withPosition = version.isAtLeast(ServerVersion.V26_3);
        if (version.isAtLeast(ServerVersion.V1_9)) {
            PacketWriter accepted = new PacketWriter().varInt(teleport);
            session.send(Serverbound.ACCEPT_TELEPORTATION, withPosition ? position.write(accepted) : accepted);
        }
        if (!withPosition) session.send(Serverbound.MOVE_PLAYER_POS_ROT, position.write(new PacketWriter()).bool(false));

        // Until it is told that the world was loaded, the server ignores clicks and doesn't hurt the player
        if (!loaded && session.has(Serverbound.PLAYER_LOADED)) session.send(Serverbound.PLAYER_LOADED, new PacketWriter());
        loaded = true;
        listener.onMove(position);
    }

    private void openMenu(PacketReader data) {
        boolean named = !version.isAtLeast(ServerVersion.V1_14);
        int window = data.varInt();
        if (named) data.string();
        else data.varInt();
        listener.onMenuOpen(window, text(data));
    }

    private void setContent(PacketReader data) {
        int window = data.varInt();
        boolean numbered = version.isAtLeast(ServerVersion.V1_17_1);
        int state = numbered ? data.varInt() : 0;
        int count = numbered ? data.varInt() : data.int16();
        List<Item> content = new ArrayList<>();
        for (int i = 0; i < count; i++) content.add(items.read(data));
        windowState = state;
        listener.onItems(window, content);
    }

    private void setSlot(PacketReader data) {
        int window = version.isAtLeast(ServerVersion.V1_21_2) ? data.varInt() : data.int8();
        if (version.isAtLeast(ServerVersion.V1_17_1)) windowState = data.varInt();
        int slot = data.int16();
        Item item = items.read(data);
        if (window == -2) listener.onItem(0, inventorySlot(slot), item);
        else if (window >= 0) listener.onItem(window, slot, item);
    }

    private void setInventorySlot(PacketReader data) {
        int slot = data.varInt();
        listener.onItem(0, inventorySlot(slot), items.read(data));
    }

    /**
     * The server counts the inventory from the hotbar, but its window starts with the crafting and the armor.
     */
    private static int inventorySlot(int slot) {
        if (slot < HOTBAR) return slot + INVENTORY;
        if (slot < INVENTORY) return slot;
        if (slot < INVENTORY + 4) return 8 - (slot - INVENTORY);
        return 45;
    }

    /**
     * Before 1.17, a refused click stops the next ones until the player confirms it.
     */
    private void confirm(PacketReader data) {
        int window = data.int8();
        int action = data.int16();
        if (!data.bool()) {
            session.send(Serverbound.CONTAINER_ACK, new PacketWriter().int8(window).int16(action).bool(true));
        }
    }

    private void suggest(PacketReader data) {
        List<String> suggestions = new ArrayList<>();
        if (!version.isAtLeast(ServerVersion.V1_13)) {
            for (int left = data.varInt(); left > 0; left--) suggestions.add(data.string());
        } else {
            data.varInt();
            int start = data.varInt();
            data.varInt();
            // Since 1.13 the names of the commands come without the slash
            int commands = version.isAtLeast(ServerVersion.V1_13_1) ? 1 : 0;
            String prefix = start == commands && suggestionsFor.startsWith("/") ? "/" : "";
            for (int left = data.varInt(); left > 0; left--) {
                suggestions.add(prefix + data.string());
                if (data.bool()) Text.read(data, version);
            }
        }
        listener.onSuggestions(suggestions);
    }

    private void updateSidebar(Clientbound type, PacketReader data) {
        switch (type) {
            case SET_OBJECTIVE -> sidebar.objective(data);
            case SET_SCORE -> sidebar.score(data);
            case RESET_SCORE -> sidebar.resetScore(data);
            case SET_DISPLAY_OBJECTIVE -> sidebar.display(data);
            default -> sidebar.team(data);
        }
        listener.onSidebar(sidebar.lines());
    }
}
