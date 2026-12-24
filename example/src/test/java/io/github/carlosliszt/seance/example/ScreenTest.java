/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.example;

import io.github.carlosliszt.seance.junit.PluginTest;
import io.github.carlosliszt.seance.player.TestPlayer;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.server.TestServer;
import io.github.carlosliszt.seance.world.BossBar;
import io.github.carlosliszt.seance.world.Effect;
import io.github.carlosliszt.seance.world.GameMode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests what appears around the screen, the colors of the texts and the state of the player.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
@PluginTest(value = "build/libs/clans.jar", server = "clans")
class ScreenTest {

    private static final int GROUND = 101;

    private static boolean isNew(TestServer server) {
        return server.getVersion().isAtLeast(ServerVersion.V1_13);
    }

    private static TestPlayer visit(TestServer server, String name) {
        TestPlayer player = server.join(name);
        player.run("/clan base");
        player.expectMessage("This is the base");
        player.expectAt(0.5, GROUND, 0.5);
        return player;
    }

    @Test
    void comparesColors(TestServer server) {
        TestPlayer bob = server.join("Bob");
        TestPlayer ana = server.join("Ana");
        assertEquals("§eInvitations", bob.expectItem("§eInvitations").getColoredName());

        bob.run("/clan create ABC");
        assertEquals("§aClan §lABC§a created.", bob.expectMessage("§aClan §lABC").getColoredText());
        bob.run("/clan create ABC");
        assertThrows(AssertionError.class, () -> bob.expectNoMessage("§cYou already have"));

        bob.run("/clan invite Ana");
        assertEquals("Invitation", ana.expectTitle("§6Invitation"));
        ana.run("/clan menu");
        ana.expectMenu("Clan invitation").click("§aAccept");
        ana.expectSidebar("§6CLAN");
    }

    @Test
    void showsTheClanInTheTab(TestServer server) {
        TestPlayer bob = server.join("Bob");
        TestPlayer ana = server.join("Ana");
        bob.expectTab("Ana");
        assertEquals(List.of("Ana", "Bob"), bob.getTab());

        bob.run("/clan create ABC");
        assertEquals("[ABC] Bob", ana.expectTab("§6[ABC] §fBob"));
        bob.close();
        ana.expectMessage("left");
        assertEquals(List.of("Ana"), ana.getTab());
    }

    @Test
    void showsTheHealthOfTheBoss(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.run("/clan event");
        BossBar bar = bob.expectBossBar("§cEvent");
        bar.expectProgress(0.5f);
        assertEquals("purple", bar.getColor());

        bob.run("/clan event");
        bar.expectGone();
        assertTrue(bob.getBossBars().isEmpty());
    }

    @Test
    void followsTheChangesOfABossBar(TestServer server) {
        // The command came with 1.13
        if (!isNew(server)) return;
        TestPlayer bob = server.join("Bob");
        server.console("bossbar add clans:war {\"text\":\"War\",\"color\":\"red\"}");
        server.console("bossbar set clans:war players Bob");
        BossBar bar = bob.expectBossBar("§cWar");
        server.console("bossbar set clans:war color green");
        server.console("bossbar set clans:war value 25");
        bar.expectProgress(0.25f);
        assertEquals("green", bar.getColor());
        server.console("bossbar remove clans:war");
        bar.expectGone();
    }

    @Test
    void hearsSounds(TestServer server) {
        TestPlayer ana = visit(server, "Ana");
        server.console(server.getVersion().isAtLeast(ServerVersion.V1_9)
                ? "playsound minecraft:entity.player.levelup player Ana 0 101 0 1 2"
                : "playsound random.levelup Ana 0 101 0 1 2");
        assertEquals(2, ana.expectSound("levelup").pitch(), 0.05);
        ana.expectNoSound("levelup");

        TestPlayer bob = visit(server, "Bob");
        // Who has just joined can't be hurt for some seconds
        for (int hits = 0; hits < 100 && ana.getHealth() == 20; hits++) {
            bob.expectEntity("Ana").attack();
            ana.expectNoMessage("death");
        }
        bob.expectSound("player.hurt");
    }

    @Test
    void knowsTheStateOfThePlayer(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.expectLevel(30);
        assertEquals(0.5, bob.getExperience(), 0.01);
        bob.expectFood(15);
        assertEquals(GameMode.SURVIVAL, bob.getGameMode());
        server.console("gamemode adventure Bob");
        bob.expectGameMode(GameMode.ADVENTURE);

        server.console(isNew(server) ? "effect give Bob night_vision 30 1" : "effect Bob night_vision 30 1");
        assertEquals(new Effect("night_vision", 2, 30), bob.expectEffect("night_vision"));
        server.console(isNew(server) ? "effect clear Bob" : "effect Bob clear");
        bob.expectEffectEnd("night_vision");
        assertTrue(bob.getEffects().isEmpty());
    }

    @Test
    void sneaksAndSprints(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.sneak();
        bob.expectMessage("You are hidden");
        assertTrue(bob.walkTo(1.5, GROUND, 0.5));
        bob.stopSneaking();
        bob.expectMessage("You are visible");

        bob.sprint();
        bob.expectMessage("You are running");
        assertTrue(bob.walkTo(-3.5, GROUND, 0.5));
        bob.stopSprinting();
        bob.expectMessage("You are walking");
    }

    @Test
    void jumps(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        assertTrue(bob.jump());
        bob.expectMessage("You see over the wall");
        assertEquals(GROUND, bob.getY());
        assertTrue(bob.walkTo(2.5, GROUND, 0.5));
        assertFalse(bob.getX() < 2);
    }
}
