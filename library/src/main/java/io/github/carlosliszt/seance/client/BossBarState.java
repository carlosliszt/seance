/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import java.util.UUID;

/**
 * A boss bar as the server last described it.
 *
 * @param title    with color codes
 * @param progress from 0 to 1
 * @param color    name of the color in the game
 * @author Carlos Miguel
 * @since 1.2.0
 */
public record BossBarState(UUID id, String title, float progress, String color) {

    BossBarState titled(String newTitle) {
        return new BossBarState(id, newTitle, progress, color);
    }

    BossBarState at(float newProgress) {
        return new BossBarState(id, title, newProgress, color);
    }

    BossBarState colored(String newColor) {
        return new BossBarState(id, title, progress, newColor);
    }
}
