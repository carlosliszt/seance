/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.example;

import io.github.carlosliszt.seance.inventory.Menu;
import io.github.carlosliszt.seance.junit.PluginTest;
import io.github.carlosliszt.seance.player.TestPlayer;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.server.TestServer;
import io.github.carlosliszt.seance.world.Entity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests what players do in the world: walking, fighting, building, writing and moving items.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
@PluginTest(value = "build/libs/clans.jar", server = "clans")
class ClanBaseTest {

    private static final int GROUND = 101;

    private static TestPlayer visit(TestServer server, String name) {
        TestPlayer player = server.join(name);
        player.run("/clan base");
        player.expectMessage("This is the base");
        player.expectAt(0.5, GROUND, 0.5);
        return player;
    }

    @Test
    void opensTheVaultOnlyToMembers(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        assertFalse(bob.walkTo(7.5, GROUND, 0.5));
        bob.expectMessage("Only members enter the vault");
        assertTrue(bob.getX() < 5, "Bob entered: " + bob.getX());

        bob.run("/clan create ABC");
        bob.expectMessage("Clan ABC created");
        assertTrue(bob.walkTo(7.5, GROUND, 0.5));
        bob.expectMessage("Welcome to the vault");
        assertEquals(7.5, bob.getX());
    }

    @Test
    void doesNotCrossWalls(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        assertFalse(bob.walkTo(-7.5, GROUND, 0.5));
        assertTrue(bob.getX() > -5, "Bob crossed the wall: " + bob.getX());
    }

    @Test
    void talksToTheRecruiter(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        Entity recruiter = bob.expectEntity("Recruiter");
        assertEquals("Recruiter", recruiter.getName());
        recruiter.interact();
        bob.expectMessage("Do you want to join a clan?");
        recruiter.attack();
        bob.expectMessage("The recruiter is a friend");
    }

    @Test
    void fightsWithAnotherPlayer(TestServer server) {
        TestPlayer ana = visit(server, "Ana");
        TestPlayer bob = visit(server, "Bob");
        Entity target = bob.expectEntity("Ana");
        assertTrue(ana.walkTo(2.5, GROUND, 0.5));

        // Who has just joined can't be hurt for some seconds
        for (int hits = 0; hits < 100 && ana.getHealth() == 20; hits++) {
            target.attack();
            ana.expectNoMessage("death");
        }
        assertTrue(ana.getHealth() < 20, "Ana was not hurt");
        assertEquals(2.5, target.getX(), 0.1);

        ana.close();
        target.expectGone();
    }

    @Test
    void protectsTheSafe(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        server.console("gamemode creative Bob");
        bob.expectMessage("gameMode.changed");
        bob.holdSlot(8);
        bob.breakBlock(1, GROUND, 2);
        bob.expectMessage("The safe can't be broken");
        bob.expectNotBroken(1, GROUND, 2);

        bob.placeBlock("Wall", 1, GROUND + 1, 2);
        bob.expectMessage("Nothing goes on the safe");
        bob.expectNotPlaced(1, GROUND + 1, 2);
    }

    @Test
    void breaksAndPlacesBlocks(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.holdSlot(8);
        bob.breakBlock(2, GROUND, 1);
        bob.expectBroken(2, GROUND, 1);

        bob.placeBlock("Wall", 2, GROUND, 1);
        bob.expectPlaced(2, GROUND, 1);
    }

    @Test
    void storesItemsInTheChest(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.holdSlot(8);
        bob.clickBlock(-1, GROUND, 2);
        Menu chest = bob.expectMenu("hest");

        chest.shiftClick(chest.findCarried("Wall"));
        assertEquals(4, chest.expectItem("Wall").getCount());

        chest.click("Wall");
        chest.drag(9, 10);
        chest.click(9);
        chest.click(11);
        chest.drop(11);
        chest.rightClick(10);
        chest.clickOutside();
        chest.swap(10, 3);
        chest.close();

        assertEquals(1, bob.expectItem("Wall").getCount());
        assertEquals(1, bob.openInventory().getItem(39).getCount());
    }

    @Test
    void renamesAnItemInTheAnvil(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.holdSlot(8);
        bob.clickBlock(-1, GROUND, -2);
        Menu anvil = bob.expectMenu("");
        anvil.shiftClick(anvil.findCarried("Notice"));
        anvil.expectItem("Notice");
        anvil.rename("Warning");
        anvil.click("Warning");
        anvil.expectCursor("Warning");

        int empty = anvil.getSize() + 27 + 8;
        anvil.click(empty);
        anvil.close();
        assertEquals("Warning", bob.expectItem("Warning").getName());
    }

    @Test
    void writesASign(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.placeBlock("Notice", 2, GROUND, -1);
        bob.writeSign("Clan ABC", "is \"open\"");
        bob.expectMessage("Sign: Clan ABC, is \"open\", , ");
    }

    @Test
    void writesInABook(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.hold("Rules");
        bob.writeBook(List.of("Be nice", "Say \"hi\""));
        bob.expectMessage("Book: Be nice, Say \"hi\"");
    }

    @Test
    void signsAndReadsABook(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.hold("Rules");
        bob.signBook("The rules", List.of("Be nice", "Say \"hello\""));
        bob.useItem();
        assertEquals(List.of("Be nice", "Say \"hello\""), bob.expectBook().getPages());
    }

    @Test
    void talksToMods(TestServer server) {
        TestPlayer bob = visit(server, "Bob");
        bob.run("/clan create ABC");
        bob.expectMessage("Clan ABC created");
        bob.listenTo("clans:members");
        bob.sendPluginMessage("clans:members", new byte[]{0});
        assertArrayEquals(new byte[]{1}, bob.expectPluginMessage("clans:members"));
    }

    @Test
    void showsTextsAroundTheScreen(TestServer server) {
        TestPlayer bob = server.join("Bob");
        String text = "\"action\":\"show_text\",\"value\":\"Tag: ABC\"";
        server.console("tellraw Bob {\"text\":\"Your clan: \",\"extra\":[{\"text\":\"[Info]\","
                + "\"hoverEvent\":{" + text + "},\"hover_event\":{" + text + "}}]}");
        assertEquals("Tag: ABC", bob.expectMessage("Your clan").getHover("Info"));

        // The command came with 1.11
        if (!server.getVersion().isAtLeast(ServerVersion.V1_11)) return;
        server.console("title Bob actionbar {\"text\":\"3 members online\"}");
        bob.expectActionBar("3 members");
    }
}
