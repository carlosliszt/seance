/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Texts with colors, from components and from codes.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
class ColoredTextTest {

    private static String colored(String json) {
        return ColoredText.of(Text.parse(json));
    }

    @Test
    void writesTheColorsOfAComponent() {
        assertEquals("§aHi §lBob§r!", colored("{\"text\":\"\",\"extra\":[{\"text\":\"Hi \",\"color\":\"green\"},"
                + "{\"text\":\"Bob\",\"color\":\"green\",\"bold\":true},\"!\"]}"));
        assertEquals("§x§f§f§8§0§0§0Hi", colored("{\"text\":\"Hi\",\"color\":\"#FF8000\",\"italic\":false}"));
    }

    @Test
    void inheritsTheStyle() {
        assertEquals("§c§lab§ac", colored("{\"text\":\"a\",\"color\":\"red\",\"bold\":1,"
                + "\"extra\":[\"b\",{\"text\":\"c\",\"color\":\"green\",\"bold\":0}]}"));
        assertEquals("§cab", colored("[{\"text\":\"a\",\"color\":\"red\"},\"b\"]"));
    }

    @Test
    void writesCodesAlwaysInTheSameWay() {
        assertEquals("§aab", ColoredText.of("§c§Aa§ab"));
        assertEquals("§a§lHi", ColoredText.of("§a§l§lHi§r"));
        assertEquals("§x§1§2§3§4§5§6Hi", ColoredText.of("§x§1§2§3§4§5§6Hi"));
        assertEquals("§z 5§", ColoredText.of("§z 5§"));
    }

    @Test
    void ignoresColorsThatWereNotAsked() {
        assertTrue(ColoredText.contains("§aHi §lBob", "Hi Bob"));
        assertTrue(ColoredText.contains("§aHi §lBob", "Hi §a§lBob"));
        assertTrue(ColoredText.contains("§aHi§c Bob", "§aHi §cBob"));
        assertTrue(ColoredText.contains("Hi §aBob", "§aBob"));
    }

    @Test
    void comparesTheColorsThatWereAsked() {
        assertFalse(ColoredText.contains("§aHi Bob", "§cHi"));
        assertFalse(ColoredText.contains("§aHi §lBob", "§aHi Bob"));
        assertFalse(ColoredText.contains("§aHi", "§aHi Bob"));
        assertFalse(ColoredText.contains("§aHi", "§rHi"));
    }
}
