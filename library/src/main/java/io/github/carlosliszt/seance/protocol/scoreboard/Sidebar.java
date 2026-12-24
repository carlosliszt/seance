/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.scoreboard;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Follows the scoreboard to know what is written on the sidebar.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Sidebar {

    private static final int POSITION = 1;

    /**
     * @param display the text shown instead of the entry, or {@code null}
     */
    private record Score(int value, String display) {
    }

    private final ServerVersion version;
    private final Map<String, String> titles = new HashMap<>();
    private final Map<String, Map<String, Score>> scores = new HashMap<>();
    private final Teams teams;
    private String shown = "";

    public Sidebar(ServerVersion version, Teams teams) {
        this.version = version;
        this.teams = teams;
    }

    public void objective(PacketReader in) {
        String name = in.string();
        if (in.int8() == 1) {
            titles.remove(name);
            scores.remove(name);
        } else {
            titles.put(name, text(in));
        }
    }

    public void score(PacketReader in) {
        String entry = in.string();
        if (version.isAtLeast(ServerVersion.V1_20_3)) {
            String objective = in.string();
            int value = in.varInt();
            put(objective, entry, new Score(value, in.bool() ? text(in) : null));
            return;
        }
        boolean remove = in.int8() == 1;
        String objective = in.string();
        if (remove) remove(objective, entry);
        else put(objective, entry, new Score(in.varInt(), null));
    }

    /**
     * Removal of a score, which has its own packet since 1.20.3.
     */
    public void resetScore(PacketReader in) {
        String entry = in.string();
        remove(in.bool() ? in.string() : "", entry);
    }

    private void put(String objective, String entry, Score score) {
        scores.computeIfAbsent(objective, key -> new LinkedHashMap<>()).put(entry, score);
    }

    private void remove(String objective, String entry) {
        if (objective.isEmpty()) scores.values().forEach(entries -> entries.remove(entry));
        else scores.getOrDefault(objective, new HashMap<>()).remove(entry);
    }

    public void display(PacketReader in) {
        int position = version.isAtLeast(ServerVersion.V1_20_2) ? in.varInt() : in.int8();
        String objective = in.string();
        if (position == POSITION) shown = objective;
    }

    private String text(PacketReader in) {
        return version.isAtLeast(ServerVersion.V1_13) ? ColoredText.of(Text.read(in, version)) : ColoredText.of(in.string());
    }

    /**
     * Title and lines, from top to bottom, with color codes.
     */
    public List<String> lines() {
        List<String> lines = new ArrayList<>();
        if (!titles.containsKey(shown)) return lines;
        lines.add(titles.get(shown));
        scores.getOrDefault(shown, Map.of()).entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.comparingInt(Score::value).reversed()))
                .forEach(score -> {
                    String display = score.getValue().display();
                    lines.add(display != null ? display : teams.decorate(score.getKey()));
                });
        return lines;
    }
}
