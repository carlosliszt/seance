/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.item;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Names of the item components of a version by number, read from {@code components.txt}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ComponentNames {

    private ComponentNames() {
    }

    static List<String> of(int protocol) {
        List<String> names = List.of();
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                ComponentNames.class.getResourceAsStream("components.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = lines.readLine()) != null; ) {
                if (line.startsWith("#")) continue;
                List<String> words = List.of(line.split(" "));
                if (Integer.parseInt(words.get(0)) > protocol) break;
                names = words.subList(1, words.size());
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return names;
    }
}
