/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Follows the entities around a player: who they are, where they go and when they leave.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
final class EntityTracker {

    private static final double OLD_UNITS = 32;
    private static final double UNITS = 4096;

    private final ServerVersion version;
    private final ClientListener listener;
    private final EntityNames customNames;
    private final Map<UUID, String> players = new HashMap<>();
    private final Map<Integer, EntityState> entities = new HashMap<>();

    EntityTracker(ServerVersion version, ClientListener listener) {
        this.version = version;
        this.listener = listener;
        customNames = new EntityNames(version);
    }

    void handle(Clientbound type, PacketReader data) {
        switch (type) {
            case ADD_ENTITY -> add(data, version.isAtLeast(ServerVersion.V1_14));
            case ADD_MOB -> addMob(data);
            case ADD_PLAYER -> addPlayer(data);
            case MOVE_ENTITY_POS, MOVE_ENTITY_POS_ROT -> move(data);
            case TELEPORT_ENTITY -> teleport(data);
            case ENTITY_POSITION_SYNC -> synchronize(data);
            case SET_ENTITY_DATA -> rename(data.varInt(), data);
            case REMOVE_ENTITY -> remove(data.varInt());
            case REMOVE_ENTITIES -> {
                for (int left = data.varInt(); left > 0; left--) remove(data.varInt());
            }
            case PLAYER_INFO -> readPlayers(data);
            case PLAYER_INFO_UPDATE -> readPlayerUpdate(data);
            default -> throw new IllegalArgumentException(type + " is not about entities");
        }
    }

    /**
     * Forgets everyone, as when the player changes worlds.
     */
    void clear() {
        for (int id : List.copyOf(entities.keySet())) remove(id);
    }

    private int add(PacketReader data, boolean longType) {
        int id = data.varInt();
        String name = hasUniqueIds() ? playerName(data.uuid()) : "";
        if (longType) data.varInt();
        else data.int8();
        place(id, name, data);
        return id;
    }

    private void addMob(PacketReader data) {
        int id = add(data, version.isAtLeast(ServerVersion.V1_11));
        data.bytes(3 + 3 * Short.BYTES);
        if (!version.isAtLeast(ServerVersion.V1_15)) rename(id, data);
    }

    private void addPlayer(PacketReader data) {
        int id = data.varInt();
        place(id, playerName(data.uuid()), data);
        data.bytes(hasUniqueIds() ? 2 : 4);
        if (!version.isAtLeast(ServerVersion.V1_15)) rename(id, data);
    }

    private boolean hasUniqueIds() {
        return version.isAtLeast(ServerVersion.V1_9);
    }

    /**
     * NPCs leave the list of players right after appearing, so the names are never forgotten.
     */
    private String playerName(UUID id) {
        return players.getOrDefault(id, "");
    }

    private void place(int id, String name, PacketReader data) {
        update(new EntityState(id, name, coordinate(data), coordinate(data), coordinate(data)));
    }

    private double coordinate(PacketReader data) {
        return hasUniqueIds() ? data.float64() : data.int32() / OLD_UNITS;
    }

    private void move(PacketReader data) {
        int id = data.varInt();
        if (!version.isAtLeast(ServerVersion.V26_3)) {
            step(id, data);
            return;
        }
        int steps = data.varInt() >> 1;
        if (steps == 0) step(id, data);
        else if (version.isAtLeast(ServerVersion.V26_4)) data.bool();
        for (int left = steps; left > 0; left--) {
            data.varInt();
            step(id, data);
        }
    }

    private void step(int id, PacketReader data) {
        double x = difference(data);
        double y = difference(data);
        double z = difference(data);
        EntityState entity = entities.get(id);
        if (entity != null) update(entity.at(entity.x() + x, entity.y() + y, entity.z() + z));
    }

    private double difference(PacketReader data) {
        return hasUniqueIds() ? data.int16() / UNITS : data.int8() / OLD_UNITS;
    }

    private void teleport(PacketReader data) {
        EntityState entity = entities.get(data.varInt());
        if (entity == null) return;
        if (version.isAtLeast(ServerVersion.V1_21_2)) {
            Position position = Teleport.read(data, version)
                    .from(new Position(entity.x(), entity.y(), entity.z(), 0, 0));
            update(entity.at(position.x(), position.y(), position.z()));
        } else {
            update(entity.at(coordinate(data), coordinate(data), coordinate(data)));
        }
    }

    /**
     * Since 26.3 it can bring the whole way of the entity, and only its end matters.
     */
    private void synchronize(PacketReader data) {
        EntityState entity = entities.get(data.varInt());
        if (entity == null) return;
        boolean inSteps = version.isAtLeast(ServerVersion.V26_3) && data.varInt() == 1;
        for (int left = inSteps ? data.varInt() : 1; left > 0; left--) {
            entity = entity.at(data.float64(), data.float64(), data.float64());
            if (inSteps) data.varInt();
        }
        update(entity);
    }

    private void rename(int id, PacketReader data) {
        EntityState entity = entities.get(id);
        String name = customNames.read(data);
        if (entity != null && name != null && !name.isEmpty()) update(entity.named(name));
    }

    private void update(EntityState entity) {
        entities.put(entity.id(), entity);
        listener.onEntity(entity);
    }

    private void remove(int id) {
        if (entities.remove(id) != null) listener.onEntityRemoved(id);
    }

    private void readPlayers(PacketReader data) {
        if (data.varInt() != 0) return;
        for (int left = data.varInt(); left > 0; left--) {
            readProfile(data.uuid(), data);
            data.varInt();
            data.varInt();
            if (data.bool()) Text.read(data, version);
            if (version.isAtLeast(ServerVersion.V1_19) && data.bool()) {
                data.int64();
                data.bytes(data.varInt());
                data.bytes(data.varInt());
            }
        }
    }

    private void readProfile(UUID id, PacketReader data) {
        players.put(id, data.string());
        for (int left = data.varInt(); left > 0; left--) {
            data.string();
            data.string();
            if (data.bool()) data.string();
        }
    }

    /**
     * Since 1.19.3 the packet says which parts of each player it has.
     */
    private void readPlayerUpdate(PacketReader data) {
        int parts = data.unsigned8();
        for (int left = data.varInt(); left > 0; left--) {
            UUID id = data.uuid();
            if ((parts & 1) != 0) readProfile(id, data);
            if ((parts & 2) != 0 && data.bool()) {
                data.uuid();
                data.int64();
                data.bytes(data.varInt());
                data.bytes(data.varInt());
            }
            if ((parts & 4) != 0) data.varInt();
            if ((parts & 8) != 0) data.bool();
            if ((parts & 16) != 0) data.varInt();
            if ((parts & 32) != 0 && data.bool()) Text.read(data, version);
            if ((parts & 64) != 0) data.varInt();
            if ((parts & 128) != 0) data.bool();
        }
    }
}
