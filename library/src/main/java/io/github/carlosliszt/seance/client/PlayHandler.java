/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.BlockPosition;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.item.ItemReader;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;
import io.github.carlosliszt.seance.protocol.scoreboard.Sidebar;
import io.github.carlosliszt.seance.protocol.scoreboard.Teams;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
    private final Movement movement;
    private final EntityTracker entities;
    private final BlockReader blocks;
    private final Teams teams;
    private final PlayerList players;
    private final BossBars bossBars;
    private final Effects effects;
    private final SoundReader sounds;
    private boolean loaded;
    private boolean refused;
    private volatile int windowState;
    private volatile String suggestionsFor = "";

    PlayHandler(Session session, ChatTypes chatTypes, ConfigurationHandler configuration, Movement movement,
                ClientListener listener) {
        this.session = session;
        this.chatTypes = chatTypes;
        this.configuration = configuration;
        this.movement = movement;
        this.listener = listener;
        version = session.version();
        chat = new ChatReader(version, chatTypes, listener);
        items = new ItemReader(version);
        teams = new Teams(version);
        sidebar = new Sidebar(version, teams);
        players = new PlayerList(version, teams, listener);
        bossBars = new BossBars(version, listener);
        entities = new EntityTracker(version, players, bossBars, listener);
        effects = new Effects(version, listener);
        sounds = new SoundReader(version);
        blocks = new BlockReader(version, listener);
    }

    /**
     * @param id the id given to the player in the login
     */
    void setSelf(UUID id) {
        players.setSelf(id);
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
            case RESPAWN -> {
                loaded = false;
                entities.clear();
                effects.clear();
                movement.stand();
            }
            case CHAT -> chat.chat(data);
            case SYSTEM_CHAT -> chat.system(data);
            case PLAYER_CHAT -> chat.player(data);
            case DISGUISED_CHAT -> chat.disguised(data);
            case SET_ACTION_BAR_TEXT -> listener.onActionBar(text(data));
            case SET_TITLE_TEXT, SET_SUBTITLE_TEXT -> listener.onTitle(text(data));
            case SET_TITLES -> title(data);
            case SET_HEALTH -> listener.onHealth(data.float32(), data.varInt());
            case SET_EXPERIENCE -> {
                float progress = data.float32();
                listener.onExperience(data.varInt(), progress);
            }
            case UPDATE_MOB_EFFECT -> effects.update(data);
            case REMOVE_MOB_EFFECT -> effects.remove(data);
            case BOSS_EVENT -> bossBars.read(data);
            case SOUND, SOUND_ENTITY, CUSTOM_SOUND -> listener.onSound(sounds.read(type, data));
            case PLAYER_INFO, PLAYER_INFO_UPDATE, PLAYER_INFO_REMOVE -> players.handle(type, data);
            case TAB_LIST -> listener.onPlayerListTexts(text(data), text(data));
            case PLAYER_POSITION -> move(data);
            case OPEN_SCREEN -> openMenu(data);
            case CONTAINER_CLOSE -> listener.onMenuClose();
            case CONTAINER_SET_CONTENT -> setContent(data);
            case CONTAINER_SET_SLOT -> setSlot(data);
            case SET_PLAYER_INVENTORY -> setInventorySlot(data);
            case SET_CURSOR_ITEM -> listener.onCursor(items.read(data));
            case SET_CARRIED_ITEM, SET_HELD_SLOT -> listener.onHeldSlot(data.int8());
            case CONTAINER_ACK -> confirm(data);
            case ADD_ENTITY, ADD_MOB, ADD_PLAYER, MOVE_ENTITY_POS, MOVE_ENTITY_POS_ROT, TELEPORT_ENTITY, ENTITY_POSITION_SYNC,
                    SET_ENTITY_DATA, REMOVE_ENTITY, REMOVE_ENTITIES -> entities.handle(type, data);
            case BLOCK_UPDATE, CHUNK_BLOCKS_UPDATE, SECTION_BLOCKS_UPDATE -> blocks.handle(type, data);
            case OPEN_SIGN_EDITOR -> openSign(data);
            case OPEN_BOOK -> listener.onBook();
            case CUSTOM_PAYLOAD -> receive(data.string(), data.rest());
            case COMMAND_SUGGESTIONS -> suggest(data);
            case SET_OBJECTIVE, SET_SCORE, RESET_SCORE, SET_DISPLAY_OBJECTIVE, SET_PLAYER_TEAM -> updateSidebar(type, data);
            case SET_COMPRESSION -> session.connection().setCompression(data.varInt());
            case CHUNK_BATCH_FINISHED -> session.send(Serverbound.CHUNK_BATCH_RECEIVED,
                    new PacketWriter().float32(CHUNKS_PER_TICK));
            default -> configuration.handle(type, data);
        }
    }

    private String text(PacketReader data) {
        return ColoredText.of(Text.read(data, version));
    }

    private void login(PacketReader data) {
        loaded = false;
        entities.clear();
        effects.clear();
        bossBars.clear();
        players.clear();
        int self = data.int32();
        effects.setSelf(self);
        movement.setSelf(self);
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
        int first = numberedFirst ? data.varInt() : 0;
        Teleport change = Teleport.read(data, version);
        int teleport = !numberedFirst && version.isAtLeast(ServerVersion.V1_9) ? data.varInt() : first;
        // Until it is told that the world was loaded, the server ignores clicks and doesn't hurt the player
        if (!loaded && session.has(Serverbound.PLAYER_LOADED)) session.send(Serverbound.PLAYER_LOADED, new PacketWriter());
        loaded = true;
        movement.teleport(teleport, change);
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
        if (numbered) listener.onCursor(items.read(data));
    }

    private void setSlot(PacketReader data) {
        int window = version.isAtLeast(ServerVersion.V1_21_2) ? data.varInt() : data.int8();
        if (version.isAtLeast(ServerVersion.V1_17_1)) windowState = data.varInt();
        int slot = data.int16();
        Item item = items.read(data);
        if (window == -1) setCursor(item);
        else if (window == -2) listener.onItem(0, inventorySlot(slot), item);
        else if (window >= 0) listener.onItem(window, slot, item);
    }

    private void setCursor(Item item) {
        listener.onCursor(item);
        if (refused) listener.onClickAnswered();
        refused = false;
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
     * Before 1.17, a refused click stops the next ones until the player confirms it. All the items come after it,
     * and the one of the cursor is the last.
     */
    private void confirm(PacketReader data) {
        int window = data.int8();
        int action = data.int16();
        refused = !data.bool();
        if (refused) {
            session.send(Serverbound.CONTAINER_ACK, new PacketWriter().int8(window).int16(action).bool(true));
        } else {
            listener.onClickAnswered();
        }
    }

    private void openSign(PacketReader data) {
        BlockPosition sign = BlockPosition.read(data, version);
        listener.onSignEditor(sign, !version.isAtLeast(ServerVersion.V1_20) || data.bool());
    }

    /**
     * Until 1.13 the game used the same messages of the plugins to open books.
     */
    private void receive(String channel, byte[] data) {
        if (channel.equals("MC|BOpen") || channel.equals("minecraft:book_open")) listener.onBook();
        else listener.onPluginMessage(channel, data);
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
            default -> {
                teams.update(data);
                players.show();
            }
        }
        listener.onSidebar(sidebar.lines());
    }
}
