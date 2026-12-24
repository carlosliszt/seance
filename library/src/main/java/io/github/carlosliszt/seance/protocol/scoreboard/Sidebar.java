/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.scoreboard;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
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

    private record Affix(String prefix, String suffix) {
    }

    /**
     * @param display the text shown instead of the entry, or {@code null}
     */
    private record Score(int value, String display) {
    }

    private final ServerVersion version;
    private final Map<String, String> titles = new HashMap<>();
    private final Map<String, Map<String, Score>> scores = new HashMap<>();
    private final Map<String, Affix> affixes = new HashMap<>();
    private final Map<String, String> teams = new HashMap<>();
    private String shown = "";

    public Sidebar(ServerVersion version) {
        this.version = version;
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

    public void team(PacketReader in) {
        String name = in.string();
        int mode = in.int8();
        if (mode == 1) {
            affixes.remove(name);
            teams.values().removeIf(name::equals);
            return;
        }
        if (mode == 0 || mode == 2) affixes.put(name, affix(in));
        if (mode == 2) return;
        for (int left = in.varInt(); left > 0; left--) {
            if (mode == 4) teams.remove(in.string(), name);
            else teams.put(in.string(), name);
        }
    }

    private Affix affix(PacketReader in) {
        text(in);
        Affix affix;
        if (version.isAtLeast(ServerVersion.V26_2)) {
            affix = new Affix(text(in), text(in));
            in.varInt();
            in.varInt();
            if (in.bool()) in.varInt();
            in.int8();
        } else if (version.isAtLeast(ServerVersion.V1_13)) {
            in.int8();
            skipRules(in);
            in.varInt();
            affix = new Affix(text(in), text(in));
        } else {
            affix = new Affix(text(in), text(in));
            in.int8();
            skipRules(in);
            in.int8();
        }
        return affix;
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

    /**
     * Texts of the scoreboard had only color codes before 1.13. They are kept because they can continue in the next part.
     */
    private String text(PacketReader in) {
        return version.isAtLeast(ServerVersion.V1_13) ? Text.of(Text.read(in, version)) : in.string();
    }

    /**
     * Title and lines, from top to bottom.
     */
    public List<String> lines() {
        List<String> lines = new ArrayList<>();
        if (!titles.containsKey(shown)) return lines;
        lines.add(Text.plain(titles.get(shown)));
        scores.getOrDefault(shown, Map.of()).entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.comparingInt(Score::value).reversed()))
                .forEach(score -> {
                    Affix affix = affixes.getOrDefault(teams.getOrDefault(score.getKey(), ""), new Affix("", ""));
                    String display = score.getValue().display();
                    lines.add(Text.plain(display != null ? display : affix.prefix() + score.getKey() + affix.suffix()));
                });
        return lines;
    }
}
