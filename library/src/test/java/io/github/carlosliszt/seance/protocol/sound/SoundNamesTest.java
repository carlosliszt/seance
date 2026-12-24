/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.sound;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The list of sounds of each version.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
class SoundNamesTest {

    @Test
    void hasNoNumbersIn1_8() {
        assertEquals(List.of(), SoundNames.of(47));
    }

    @ParameterizedTest
    @ValueSource(ints = {107, 340, 393, 477, 754, 758, 762, 769, 774, 779})
    void knowsTheSoundsOfAVersion(int protocol) {
        List<String> names = SoundNames.of(protocol);
        assertTrue(names.contains("entity.player.levelup"));
        assertEquals(names.size(), new HashSet<>(names).size());
    }
}
