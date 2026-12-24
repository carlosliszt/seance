/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.world;

/**
 * An effect of a potion on a player.
 *
 * @param name    as in the commands of the game, such as {@code speed} and {@code night_vision}
 * @param level   1 for the weakest
 * @param seconds how long it lasted when it began, or -1 if it doesn't end
 * @author Carlos Miguel
 * @since 1.2.0
 */
public record Effect(String name, int level, int seconds) {
}
