/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.example;

import io.github.carlosliszt.seance.Menu;
import io.github.carlosliszt.seance.SeanceError;
import io.github.carlosliszt.seance.TestPlayer;
import io.github.carlosliszt.seance.TestServer;
import io.github.carlosliszt.seance.junit.PluginTest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the plugin with real players.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@PluginTest("build/libs/clans.jar")
class ClansTest {

    @Test
    void acceptsAnInvitation(TestServer server) {
        TestPlayer bob = server.join("Bob");
        TestPlayer ana = server.join("Ana");

        bob.run("/clan create ABC");
        bob.expectMessage("Clan ABC created");
        bob.run("/clan invite Ana");
        ana.expectMessage("Bob invited you to ABC");
        ana.expectTitle("Invitation");

        ana.run("/clan menu");
        Menu menu = ana.expectMenu("Clan invitation");
        assertEquals(List.of("Join ABC"), menu.expectItem("Accept").getLore());
        menu.click("Accept");

        bob.expectMessage("Ana joined the clan");
        ana.expectSidebar("Tag: ABC");
        assertFalse(menu.isOpen());
    }

    @Test
    void declinesAnInvitation(TestServer server) {
        TestPlayer bob = server.join("Bob");
        TestPlayer ana = server.join("Ana");
        bob.run("/clan create ABC");
        bob.run("/clan invite Ana");
        ana.expectMessage("Bob invited you");

        ana.useItem("Invitations");
        ana.expectMenu("Clan invitation").click("Decline");

        bob.expectNoMessage("joined the clan");
        ana.run("/clan menu");
        ana.expectMessage("Nobody invited you");
    }

    @Test
    void refusesASecondClan(TestServer server) {
        TestPlayer bob = server.join("Bob");
        bob.run("/clan create ABC");
        bob.run("/clan create DEF");
        bob.expectMessage("You already have a clan");
    }

    @Test
    void doesNotTakeItemsFromTheMenu(TestServer server) {
        TestPlayer bob = server.join("Bob");
        TestPlayer ana = server.join("Ana");
        bob.run("/clan create ABC");
        bob.run("/clan invite Ana");
        ana.expectMessage("Bob invited you");
        ana.run("/clan menu");
        ana.expectMenu("Clan invitation").click("Accept");
        ana.expectSidebar("ABC");

        assertTrue(ana.getInventory().stream().noneMatch(item -> item.getName().equals("Accept")));
    }

    @Test
    void completesCommandsForOperators(TestServer server) {
        TestPlayer bob = server.join("Bob");
        server.op(bob);
        assertTrue(bob.complete("/cla").contains("/clan"));
    }

    @Test
    void clicksTextsInTheChat(TestServer server) {
        TestPlayer bob = server.join("Bob");
        server.console("tellraw Bob {\"text\":\"Want a clan? \",\"extra\":[{\"text\":\"[Create]\","
                + "\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/clan create ABC\"}}]}");
        bob.expectMessage("Want a clan?").click("Create");
        bob.expectMessage("Clan ABC created");
    }

    @Test
    void saysWhyAPlayerWasKicked(TestServer server) {
        TestPlayer bob = server.join("Bob");
        server.console("kick Bob See you");
        assertEquals("See you", bob.expectKick());
    }

    @Test
    void comesBackAfterDying(TestServer server) {
        TestPlayer bob = server.join("Bob");
        server.console("kill Bob");
        bob.expectMessage("death");
        bob.respawn();
        assertEquals(20, bob.getHealth());
    }

    @Test
    void showsWhatArrivedWhenAnExpectationFails(TestServer server) {
        TestPlayer bob = server.join("Bob");
        bob.run("/clan create ABC");
        SeanceError error = assertThrows(SeanceError.class, () -> bob.expectMessage("Clan DEF created"));
        assertTrue(error.getMessage().contains("Clan ABC created"), error.getMessage());
    }
}
