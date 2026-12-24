/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.scoreboard;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.text.Text;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Lines of the sidebar in each format of the scoreboard.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class SidebarTest {

    private int protocol;
    private Teams teams;
    private Sidebar sidebar;

    @ParameterizedTest
    @ValueSource(ints = {47, 107, 340, 393, 763, 764, 765, 769, 770, 775, 776, 779})
    void ordersTheLinesAndJoinsTheTeams(int protocol) {
        show(protocol, "GAME");
        score("a", 1);
        score("b", 2);
        teams.update(new PacketReader(team()));
        assertEquals(List.of("GAME", "b", "Kills: a5"), sidebar.lines().stream().map(Text::plain).toList());
        String color = protocol < ServerVersion.V1_13 ? "§a" : "§3";
        assertEquals(color + "Kills: a5", sidebar.lines().get(2).replaceAll("(?<=.)§a", ""));
    }

    @ParameterizedTest
    @ValueSource(ints = {47, 764, 765, 779})
    void forgetsRemovedLines(int protocol) {
        show(protocol, "GAME");
        score("a", 1);
        if (protocol < ServerVersion.V1_20_3) {
            sidebar.score(new PacketReader(new PacketWriter().string("a").int8(1).string("main").toByteArray()));
        } else {
            sidebar.resetScore(new PacketReader(new PacketWriter().string("a").bool(true).string("main").toByteArray()));
        }
        assertEquals(1, sidebar.lines().size());
    }

    private void show(int protocol, String title) {
        this.protocol = protocol;
        ServerVersion version = new ServerVersion("test", protocol);
        teams = new Teams(version);
        sidebar = new Sidebar(version, teams);
        PacketWriter objective = new PacketWriter().string("main").int8(0).bytes(text(title));
        if (protocol < ServerVersion.V1_13) objective.string("integer");
        else objective.varInt(0);
        sidebar.objective(new PacketReader(objective.toByteArray()));
        sidebar.display(new PacketReader(new PacketWriter().int8(1).string("main").toByteArray()));
    }

    private void score(String entry, int value) {
        PacketWriter score = new PacketWriter().string(entry);
        if (protocol < ServerVersion.V1_20_3) score.int8(0).string("main").varInt(value);
        else score.string("main").varInt(value).bool(false).bool(false);
        sidebar.score(new PacketReader(score.toByteArray()));
    }

    private byte[] team() {
        PacketWriter team = new PacketWriter().string("team").int8(0).bytes(text("team"));
        if (protocol >= ServerVersion.V26_2) {
            team.bytes(text("Kills: ")).bytes(text("5")).varInt(0).varInt(0).bool(true).varInt(3).int8(0);
        } else if (protocol >= ServerVersion.V1_13) {
            team.int8(0);
            if (protocol >= ServerVersion.V1_21_5) team.varInt(0).varInt(0);
            else team.string("always").string("always");
            team.varInt(3).bytes(text("Kills: ")).bytes(text("5"));
        } else {
            team.bytes(text("Kills: ")).bytes(text("5")).int8(0).string("always");
            if (protocol >= ServerVersion.V1_9) team.string("always");
            team.int8(3);
        }
        return team.varInt(1).string("a").toByteArray();
    }

    /**
     * A text of the scoreboard: with color codes, JSON or NBT.
     */
    private byte[] text(String text) {
        if (protocol < ServerVersion.V1_13) return new PacketWriter().string("§a" + text).toByteArray();
        if (protocol < ServerVersion.V1_20_3) return new PacketWriter().string("{\"text\":\"" + text + "\"}").toByteArray();
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return new PacketWriter().int8(8).int16(bytes.length).bytes(bytes).toByteArray();
    }
}
