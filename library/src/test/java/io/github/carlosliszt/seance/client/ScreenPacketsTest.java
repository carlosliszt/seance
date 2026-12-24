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
import io.github.carlosliszt.seance.protocol.sound.SoundNames;
import io.github.carlosliszt.seance.world.Effect;
import io.github.carlosliszt.seance.world.GameMode;
import io.github.carlosliszt.seance.world.Sound;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Boss bars, sounds, effects and the list of players, in the format of each version.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
class ScreenPacketsTest {

    private static final UUID ANA = new UUID(1, 1);
    private static final UUID BOB = new UUID(2, 2);

    private final List<Object> seen = new ArrayList<>();
    private final ClientListener listener = (ClientListener) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{ClientListener.class}, (proxy, method, values) -> seen.add(values[0]) ? null : null);

    private static ServerVersion version(int protocol) {
        return new ServerVersion("test", protocol);
    }

    private static PacketReader reader(PacketWriter data) {
        return new PacketReader(data.toByteArray());
    }

    private Object last() {
        return seen.get(seen.size() - 1);
    }

    @Test
    void followsABossBar() {
        BossBars bars = new BossBars(version(ServerVersion.V1_9), listener);
        bars.read(reader(new PacketWriter().uuid(BOB).varInt(0).string("{\"text\":\"Event\",\"color\":\"red\"}")
                .float32(1).varInt(2).varInt(0).int8(0)));
        assertEquals(new BossBarState(BOB, "§cEvent", 1, "red"), last());
        bars.read(reader(new PacketWriter().uuid(BOB).varInt(2).float32(0.25f)));
        bars.read(reader(new PacketWriter().uuid(BOB).varInt(4).varInt(3).varInt(0)));
        bars.read(reader(new PacketWriter().uuid(BOB).varInt(3).string("\"End\"")));
        assertEquals(new BossBarState(BOB, "End", 0.25f, "green"), last());
        bars.read(reader(new PacketWriter().uuid(BOB).varInt(1)));
        assertEquals(BOB, last());
    }

    @Test
    void readsSoundsByName() {
        SoundReader old = new SoundReader(version(ServerVersion.V1_8));
        assertEquals(new Sound("random.levelup", 1, 1), old.read(Clientbound.CUSTOM_SOUND,
                reader(new PacketWriter().string("random.levelup").bytes(new byte[12]).float32(1).int8(63))));

        SoundReader recent = new SoundReader(version(ServerVersion.V1_19_3));
        assertEquals(new Sound("clans:horn", 1, 2), recent.read(Clientbound.SOUND, reader(new PacketWriter().varInt(0)
                .string("clans:horn").bool(true).float32(16).varInt(0).bytes(new byte[12]).float32(1).float32(2).int64(0))));
    }

    @ParameterizedTest
    @ValueSource(ints = {107, 340, 477, 760, 761, 779})
    void readsSoundsByNumber(int protocol) {
        int number = SoundNames.of(protocol).indexOf("entity.player.levelup");
        PacketWriter sound = new PacketWriter().varInt(protocol < ServerVersion.V1_19_3 ? number : number + 1)
                .varInt(7).bytes(new byte[12]).float32(0.5f);
        if (protocol < ServerVersion.V1_10) sound.int8(63);
        else sound.float32(1).int64(0);
        assertEquals(new Sound("entity.player.levelup", 0.5f, 1),
                new SoundReader(version(protocol)).read(Clientbound.SOUND, reader(sound)));
    }

    @ParameterizedTest
    @ValueSource(ints = {47, 758, 763, 764, 766, 779})
    void followsTheEffectsOfThePlayer(int protocol) {
        Effects effects = new Effects(version(protocol), listener);
        effects.setSelf(5);
        int speed = protocol < ServerVersion.V1_20_2 ? 1 : 0;
        effects.update(reader(new PacketWriter().varInt(6).varInt(speed).varInt(0).varInt(20).int8(0)));
        assertTrue(seen.isEmpty(), "Read the effect of another entity");
        effects.update(reader(new PacketWriter().varInt(5).varInt(speed).varInt(1).varInt(600).int8(0)));
        assertEquals(List.of(new Effect("speed", 2, 30)), last());
        effects.remove(reader(new PacketWriter().varInt(5).varInt(speed)));
        assertEquals(List.of(), last());
    }

    @Test
    void ordersThePlayersByTeam() {
        ServerVersion version = version(ServerVersion.V1_8);
        Teams teams = new Teams(version);
        PlayerList list = new PlayerList(version, teams, listener);
        list.setSelf(BOB);
        list.handle(Clientbound.PLAYER_INFO, reader(new PacketWriter().varInt(0).varInt(2)
                .uuid(ANA).string("Ana").varInt(0).varInt(0).varInt(10).bool(false)
                .uuid(BOB).string("Bob").varInt(0).varInt(1).varInt(10).bool(false)));
        assertTrue(seen.contains(GameMode.CREATIVE));
        assertEquals(List.of("Ana", "Bob"), last());

        teams.update(reader(new PacketWriter().string("a").int8(0).string("a").string("§c[A] ").string("").int8(0)
                .string("always").int8(0).varInt(1).string("Ana")));
        list.show();
        assertEquals(List.of("Bob", "§c[A] Ana"), last());

        list.handle(Clientbound.PLAYER_INFO, reader(new PacketWriter().varInt(3).varInt(1)
                .uuid(ANA).bool(true).string("{\"text\":\"Queen\",\"color\":\"gold\"}")));
        assertEquals(List.of("Bob", "§6Queen"), last());
        list.handle(Clientbound.PLAYER_INFO, reader(new PacketWriter().varInt(4).varInt(1).uuid(ANA)));
        assertEquals(List.of("Bob"), last());
    }

    @Test
    void ordersThePlayersByNumber() {
        ServerVersion version = version(ServerVersion.V26_4);
        PlayerList list = new PlayerList(version, new Teams(version), listener);
        list.handle(Clientbound.PLAYER_INFO_UPDATE, reader(new PacketWriter().int8(1 | 8 | 64).varInt(2)
                .uuid(ANA).string("Ana").varInt(0).bool(true).varInt(1)
                .uuid(BOB).string("Bob").varInt(0).bool(true).varInt(2)));
        assertEquals(List.of("Bob", "Ana"), last());

        list.handle(Clientbound.PLAYER_INFO_UPDATE, reader(new PacketWriter().int8(8).varInt(1).uuid(BOB).bool(false)));
        assertEquals(List.of("Ana"), last());
        list.handle(Clientbound.PLAYER_INFO_REMOVE, reader(new PacketWriter().varInt(1).uuid(ANA)));
        assertEquals(List.of(), last());
        assertEquals("Ana", list.nameOf(ANA));
    }
}
