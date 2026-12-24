/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.scoreboard.Teams;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;
import io.github.carlosliszt.seance.world.GameMode;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Players shown when tab is pressed, with the names and the order seen in the game.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
final class PlayerList {

    private static final int ADD = 0;
    private static final int CHANGE_GAME_MODE = 1;
    private static final int CHANGE_LATENCY = 2;
    private static final int CHANGE_NAME = 3;

    private static final class Player {
        private final String name;
        private String displayName;
        private int gameMode;
        private int order;
        private boolean listed;

        private Player(String name, boolean listed) {
            this.name = name;
            this.listed = listed;
        }
    }

    private final ServerVersion version;
    private final Teams teams;
    private final ClientListener listener;
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<UUID, Player> players = new HashMap<>();
    private UUID self;

    PlayerList(ServerVersion version, Teams teams, ClientListener listener) {
        this.version = version;
        this.teams = teams;
        this.listener = listener;
    }

    void setSelf(UUID id) {
        self = id;
    }

    /**
     * Name of a player, or an empty text. NPCs leave the list right after appearing, so the names are never forgotten.
     */
    String nameOf(UUID id) {
        return names.getOrDefault(id, "");
    }

    void clear() {
        players.clear();
        show();
    }

    void handle(Clientbound type, PacketReader in) {
        switch (type) {
            case PLAYER_INFO -> readOld(in);
            case PLAYER_INFO_UPDATE -> read(in);
            case PLAYER_INFO_REMOVE -> {
                for (int left = in.varInt(); left > 0; left--) players.remove(in.uuid());
            }
            default -> throw new IllegalArgumentException(type + " is not about the list of players");
        }
        show();
    }

    /**
     * Tells the list again, because a team also changes the names.
     */
    void show() {
        listener.onPlayerList(players.values().stream().filter(player -> player.listed)
                .sorted(Comparator.<Player>comparingInt(player -> -player.order)
                        .thenComparing(player -> player.gameMode == GameMode.SPECTATOR.ordinal())
                        .thenComparing(player -> teams.teamOf(player.name))
                        .thenComparing(player -> player.name, String.CASE_INSENSITIVE_ORDER))
                .map(player -> player.displayName != null ? player.displayName : teams.decorate(player.name))
                .toList());
    }

    private void readOld(PacketReader in) {
        int action = in.varInt();
        for (int left = in.varInt(); left > 0; left--) {
            UUID id = in.uuid();
            if (action == ADD) {
                Player player = readProfile(id, in, true);
                setGameMode(id, player, in.varInt());
                in.varInt();
                player.displayName = displayName(in);
                if (version.isAtLeast(ServerVersion.V1_19) && in.bool()) skipKey(in);
                continue;
            }
            Player player = players.getOrDefault(id, new Player("", false));
            switch (action) {
                case CHANGE_GAME_MODE -> setGameMode(id, player, in.varInt());
                case CHANGE_LATENCY -> in.varInt();
                case CHANGE_NAME -> player.displayName = displayName(in);
                default -> players.remove(id);
            }
        }
    }

    /**
     * Since 1.19.3 the packet says which parts of each player it has.
     */
    private void read(PacketReader in) {
        int parts = in.unsigned8();
        for (int left = in.varInt(); left > 0; left--) {
            UUID id = in.uuid();
            Player player = (parts & 1) != 0 ? readProfile(id, in, false) : players.getOrDefault(id, new Player("", false));
            if ((parts & 2) != 0 && in.bool()) {
                in.uuid();
                skipKey(in);
            }
            if ((parts & 4) != 0) setGameMode(id, player, in.varInt());
            if ((parts & 8) != 0) player.listed = in.bool();
            if ((parts & 16) != 0) in.varInt();
            if ((parts & 32) != 0) player.displayName = displayName(in);
            if ((parts & 64) != 0) player.order = in.varInt();
            if ((parts & 128) != 0) in.bool();
        }
    }

    private Player readProfile(UUID id, PacketReader in, boolean listed) {
        Player player = new Player(in.string(), listed);
        names.put(id, player.name);
        players.put(id, player);
        for (int left = in.varInt(); left > 0; left--) {
            in.string();
            in.string();
            if (in.bool()) in.string();
        }
        return player;
    }

    private static void skipKey(PacketReader in) {
        in.int64();
        in.bytes(in.varInt());
        in.bytes(in.varInt());
    }

    private String displayName(PacketReader in) {
        return in.bool() ? ColoredText.of(Text.read(in, version)) : null;
    }

    private void setGameMode(UUID id, Player player, int gameMode) {
        player.gameMode = gameMode;
        if (id.equals(self) && gameMode >= 0 && gameMode < GameMode.values().length) {
            listener.onGameMode(GameMode.values()[gameMode]);
        }
    }
}
