/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.sound;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Names of the sounds in the order of their numbers, read from {@code sounds.txt}.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
public final class SoundNames {

    private SoundNames() {
    }

    /**
     * The sounds of a protocol version. Before 1.9 the server already sent names, so there are none.
     */
    public static List<String> of(int protocol) {
        List<String> names = List.of();
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                SoundNames.class.getResourceAsStream("sounds.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = lines.readLine()) != null; ) {
                if (line.startsWith("#")) continue;
                String[] changes = line.split(" ");
                if (Integer.parseInt(changes[0]) > protocol) break;
                names = change(names, changes);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return names;
    }

    private static List<String> change(List<String> before, String[] changes) {
        List<String> names = new ArrayList<>();
        int next = 0;
        for (int i = 1; i < changes.length; i++) {
            char kind = changes[i].charAt(0);
            if (kind != '=' && kind != '-') {
                names.add(changes[i]);
                continue;
            }
            int end = next + Integer.parseInt(changes[i].substring(1));
            if (kind == '=') names.addAll(before.subList(next, end));
            next = end;
        }
        return names;
    }
}
