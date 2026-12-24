/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.world;

/**
 * A sound heard by a player.
 *
 * @param name   as in the version of the server: what is {@code random.levelup} in 1.8 is
 *               {@code entity.player.levelup} since 1.9
 * @param volume 1 is the usual
 * @param pitch  from 0.5 to 2, where 1 is the usual
 * @author Carlos Miguel
 * @since 1.2.0
 */
public record Sound(String name, float volume, float pitch) {
}
