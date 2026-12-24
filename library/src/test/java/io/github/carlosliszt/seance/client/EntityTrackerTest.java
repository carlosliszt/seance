/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.scoreboard.Teams;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Entities that appear, move, get a name and leave, in the format of each version.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
class EntityTrackerTest {

    private final List<Object> seen = new ArrayList<>();
    private PlayerList players;

    private EntityTracker tracker(int protocol) {
        ClientListener listener = (ClientListener) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{ClientListener.class}, (proxy, method, values) -> seen.add(values[0]) ? null : null);
        ServerVersion version = new ServerVersion("test", protocol);
        players = new PlayerList(version, new Teams(version), listener);
        return new EntityTracker(version, players, new BossBars(version, listener), listener);
    }

    private static void send(EntityTracker tracker, Clientbound type, PacketWriter data) {
        tracker.handle(type, new PacketReader(data.toByteArray()));
    }

    private Object last() {
        return seen.get(seen.size() - 1);
    }

    @Test
    void followsAnEntityOf1_8() {
        EntityTracker tracker = tracker(ServerVersion.V1_8);
        send(tracker, Clientbound.ADD_MOB, new PacketWriter().varInt(7).int8(30).int32(32).int32(64).int32(-48)
                .bytes(new byte[9]).int8(0).int8(0).int8(4 << 5 | 2).string("§aShop").int8(0x7F));
        assertEquals(new EntityState(7, "§aShop", 1, 2, -1.5), last());
        send(tracker, Clientbound.MOVE_ENTITY_POS, new PacketWriter().varInt(7).int8(16).int8(0).int8(-32).bool(true));
        assertEquals(new EntityState(7, "§aShop", 1.5, 2, -2.5), last());
        send(tracker, Clientbound.REMOVE_ENTITIES, new PacketWriter().varInt(1).varInt(7));
        assertEquals(7, last());
    }

    @ParameterizedTest
    @ValueSource(ints = {477, 755, 762, 766, 774, 776, 777, 778, 779})
    void followsAnEntity(int protocol) {
        EntityTracker tracker = tracker(protocol);
        send(tracker, Clientbound.ADD_ENTITY, new PacketWriter().varInt(7).uuid(UUID.randomUUID()).varInt(1)
                .float64(1).float64(2).float64(3).bytes(new byte[12]));

        PacketWriter move = new PacketWriter().varInt(7);
        if (protocol >= ServerVersion.V26_3) {
            move.varInt(1 | 2 << 1);
            if (protocol >= ServerVersion.V26_4) move.bool(false);
            move.varInt(1).int16(2048).int16(0).int16(0).varInt(2).int16(2048).int16(4096).int16(0);
        } else {
            move.int16(4096).int16(4096).int16(0).bool(true);
        }
        send(tracker, Clientbound.MOVE_ENTITY_POS, move);
        assertEquals(new EntityState(7, "", 2, 3, 3), last());

        send(tracker, Clientbound.SET_ENTITY_DATA, new PacketWriter().varInt(7).int8(0).varInt(0).int8(0)
                .int8(1).varInt(1).varInt(300).int8(2).varInt(protocol >= ServerVersion.V1_19_3 ? 6 : 5).bool(true)
                .bytes(text(protocol)).int8(0xFF));
        assertEquals(new EntityState(7, "Shop", 2, 3, 3), last());
    }

    @Test
    void readsTheWayOfAnEntity() {
        EntityTracker tracker = tracker(ServerVersion.V26_4);
        send(tracker, Clientbound.ADD_ENTITY, new PacketWriter().varInt(7).uuid(UUID.randomUUID()).varInt(1)
                .bytes(new byte[24 + 12]));
        send(tracker, Clientbound.ENTITY_POSITION_SYNC, new PacketWriter().varInt(7).varInt(1).varInt(2)
                .float64(1).float64(1).float64(1).varInt(1).float64(4).float64(5).float64(6).varInt(1).bool(true)
                .bytes(new byte[12]));
        assertEquals(new EntityState(7, "", 4, 5, 6), last());
    }

    @Test
    void remembersTheNameOfNpcsOutOfTheList() {
        UUID id = UUID.randomUUID();
        EntityTracker tracker = tracker(ServerVersion.V1_21_4);
        players.handle(Clientbound.PLAYER_INFO_UPDATE, new PacketReader(new PacketWriter().int8(1 | 8).varInt(1).uuid(id).string("Shop")
                .varInt(1).string("textures").string("skin").bool(false).bool(true).toByteArray()));
        send(tracker, Clientbound.ADD_ENTITY, new PacketWriter().varInt(9).uuid(id).varInt(1).bytes(new byte[24 + 12]));
        assertEquals(new EntityState(9, "Shop", 0, 0, 0), last());
    }

    @Test
    void showsTheBossesOf1_8AsBars() {
        EntityTracker tracker = tracker(ServerVersion.V1_8);
        send(tracker, Clientbound.ADD_MOB, new PacketWriter().varInt(7).int8(64).bytes(new byte[12 + 3 + 6])
                .int8(4 << 5 | 2).string("§cEvent").int8(3 << 5 | 6).float32(150).int8(0x7F));
        assertEquals(new BossBarState(new UUID(0, 7), "§cEvent", 0.5f, "purple"), last());
        send(tracker, Clientbound.REMOVE_ENTITIES, new PacketWriter().varInt(1).varInt(7));
        assertEquals(new UUID(0, 7), last());
    }

    @Test
    void stopsAtDataThatItDoesNotKnow() {
        EntityNames names = new EntityNames(new ServerVersion("test", ServerVersion.V1_21_4));
        assertNull(names.read(new PacketReader(new PacketWriter().int8(8).varInt(7).varInt(3).toByteArray())).name());
    }

    private static byte[] text(int protocol) {
        if (protocol < ServerVersion.V1_20_3) return new PacketWriter().string("{\"text\":\"Shop\"}").toByteArray();
        byte[] bytes = "Shop".getBytes(StandardCharsets.UTF_8);
        return new PacketWriter().int8(8).int16(bytes.length).bytes(bytes).toByteArray();
    }
}
