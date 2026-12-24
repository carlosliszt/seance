/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.internal;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Lines of the sidebar.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class SidebarTest {

    private final Sidebar sidebar = new Sidebar();

    @Test
    void ordersTheLinesAndJoinsTheTeams() {
        show("§6GAME");
        score("a", 1);
        score("b", 2);
        sidebar.team(new PacketReader(new PacketWriter().string("team").int8(0).string("team").string("§aKills: ").string("5")
                .int8(0).string("always").int8(0).varInt(1).string("a").toByteArray()));
        assertEquals(List.of("GAME", "b", "Kills: a5"), sidebar.lines());
    }

    @Test
    void forgetsRemovedLines() {
        show("GAME");
        score("a", 1);
        sidebar.score(new PacketReader(new PacketWriter().string("a").int8(1).string("main").toByteArray()));
        assertEquals(List.of("GAME"), sidebar.lines());
    }

    private void show(String title) {
        sidebar.objective(new PacketReader(new PacketWriter().string("main").int8(0).string(title).string("integer").toByteArray()));
        sidebar.display(new PacketReader(new PacketWriter().int8(1).string("main").toByteArray()));
    }

    private void score(String entry, int value) {
        sidebar.score(new PacketReader(new PacketWriter().string(entry).int8(0).string("main").varInt(value).toByteArray()));
    }
}
