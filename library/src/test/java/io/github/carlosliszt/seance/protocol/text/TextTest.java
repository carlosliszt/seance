/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.text;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Reading of chat components.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class TextTest {

    @Test
    void joinsThePartsWithoutColors() {
        assertEquals("Hi Bob!", Text.of(Text.parse("{\"text\":\"§aHi \",\"extra\":[\"§lBob\",{\"text\":\"!\",\"color\":\"red\"}]}")));
        assertEquals("plain", Text.of(Text.parse("\"plain\"")));
    }

    @Test
    void keepsTheValuesOfTranslatedTexts() {
        assertEquals("death.attack.outOfWorld Bob",
                Text.of(Text.parse("{\"translate\":\"death.attack.outOfWorld\",\"with\":[{\"text\":\"Bob\"}]}")));
    }

    @Test
    void writesTheTextsOfTheChat() {
        assertEquals("<Bob> 100%s sure",
                Text.of(Text.parse("{\"translate\":\"chat.type.text\",\"with\":[\"Bob\",\"100%s sure\"]}")));
    }

    @Test
    void readsListsOfDifferentParts() {
        assertEquals("ab", Text.of(Text.parse("{\"text\":\"\",\"extra\":[{\"\":\"a\"},{\"text\":\"b\"}]}")));
    }

    @Test
    void visitsEveryPart() {
        List<String> found = new ArrayList<>();
        Text.walk(Text.parse("{\"text\":\"a\",\"extra\":[{\"text\":\"b\",\"extra\":[{\"text\":\"c\"}]}]}"),
                part -> found.add(part.get("text").getAsString()));
        assertEquals(List.of("a", "b", "c"), found);
    }
}
