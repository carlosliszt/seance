/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.scoreboard;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.HashMap;
import java.util.Map;

/**
 * Teams of the scoreboard, which write before and after the names of their members.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
public final class Teams {

    private static final String CODES = "0123456789abcdefklmno";

    private record Team(String prefix, String suffix, String color) {
    }

    private final ServerVersion version;
    private final Map<String, Team> teams = new HashMap<>();
    private final Map<String, String> members = new HashMap<>();

    public Teams(ServerVersion version) {
        this.version = version;
    }

    public void update(PacketReader in) {
        String name = in.string();
        int mode = in.int8();
        if (mode == 1) {
            teams.remove(name);
            members.values().removeIf(name::equals);
            return;
        }
        if (mode == 0 || mode == 2) teams.put(name, read(in));
        if (mode == 2) return;
        for (int left = in.varInt(); left > 0; left--) {
            if (mode == 4) members.remove(in.string(), name);
            else members.put(in.string(), name);
        }
    }

    private Team read(PacketReader in) {
        text(in);
        if (version.isAtLeast(ServerVersion.V26_2)) {
            String prefix = text(in);
            String suffix = text(in);
            in.varInt();
            in.varInt();
            String color = in.bool() ? color(in.varInt()) : "";
            in.int8();
            return new Team(prefix, suffix, color);
        }
        if (version.isAtLeast(ServerVersion.V1_13)) {
            in.int8();
            skipRules(in);
            String color = color(in.varInt());
            return new Team(text(in), text(in), color);
        }
        Team team = new Team(text(in), text(in), "");
        in.int8();
        skipRules(in);
        in.int8();
        return team;
    }

    /**
     * Who sees the names and who is pushed, which are numbers since 1.21.5. The second one came in 1.9.
     */
    private void skipRules(PacketReader in) {
        if (version.isAtLeast(ServerVersion.V1_21_5)) {
            in.varInt();
            in.varInt();
            return;
        }
        in.string();
        if (version.isAtLeast(ServerVersion.V1_9)) in.string();
    }

    private String text(PacketReader in) {
        return version.isAtLeast(ServerVersion.V1_13) ? ColoredText.of(Text.read(in, version)) : in.string();
    }

    private static String color(int number) {
        return number >= 0 && number < CODES.length() ? "§" + CODES.charAt(number) : "";
    }

    /**
     * A name as it is shown, with color codes. Before 1.13 the color of the prefix continues in the name.
     */
    public String decorate(String name) {
        Team team = teams.get(teamOf(name));
        if (team == null) return ColoredText.of(name);
        if (!version.isAtLeast(ServerVersion.V1_13)) return ColoredText.of(team.prefix() + name + team.suffix());
        String start = "§r" + team.color();
        return ColoredText.of(start + team.prefix() + start + name + start + team.suffix());
    }

    /**
     * Name of the team of a player, or an empty text.
     */
    public String teamOf(String name) {
        return members.getOrDefault(name, "");
    }
}
