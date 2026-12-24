/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.internal;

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

    private record Affix(String prefix, String suffix) {
    }

    private final Map<String, String> titles = new HashMap<>();
    private final Map<String, Map<String, Integer>> scores = new HashMap<>();
    private final Map<String, Affix> affixes = new HashMap<>();
    private final Map<String, String> teams = new HashMap<>();
    private String shown = "";

    public void objective(PacketReader in) {
        String name = in.string();
        if (in.int8() == 1) {
            titles.remove(name);
            scores.remove(name);
        } else {
            titles.put(name, Text.plain(in.string()));
        }
    }

    public void score(PacketReader in) {
        String entry = in.string();
        boolean remove = in.int8() == 1;
        String objective = in.string();
        if (!remove) scores.computeIfAbsent(objective, key -> new LinkedHashMap<>()).put(entry, in.varInt());
        else if (objective.isEmpty()) scores.values().forEach(entries -> entries.remove(entry));
        else scores.getOrDefault(objective, new HashMap<>()).remove(entry);
    }

    public void display(PacketReader in) {
        int position = in.int8();
        String objective = in.string();
        if (position == POSITION) shown = objective;
    }

    public void team(PacketReader in) {
        String name = in.string();
        int mode = in.int8();
        if (mode == 1) {
            affixes.remove(name);
            teams.values().removeIf(name::equals);
            return;
        }
        if (mode == 0 || mode == 2) {
            in.string();
            affixes.put(name, new Affix(in.string(), in.string()));
            in.int8();
            in.string();
            in.int8();
        }
        if (mode == 2) return;
        for (int left = in.varInt(); left > 0; left--) {
            if (mode == 4) teams.remove(in.string(), name);
            else teams.put(in.string(), name);
        }
    }

    /**
     * Title and lines, from top to bottom.
     */
    public List<String> lines() {
        List<String> lines = new ArrayList<>();
        if (!titles.containsKey(shown)) return lines;
        lines.add(titles.get(shown));
        scores.getOrDefault(shown, Map.of()).entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .forEach(score -> {
                    Affix affix = affixes.getOrDefault(teams.getOrDefault(score.getKey(), ""), new Affix("", ""));
                    lines.add(Text.plain(affix.prefix() + score.getKey() + affix.suffix()));
                });
        return lines;
    }
}
