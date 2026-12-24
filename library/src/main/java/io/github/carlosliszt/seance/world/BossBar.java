/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.world;

/**
 * A bar on the top of the screen of a player. The values follow what the server changes.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
public interface BossBar {

    /**
     * The title without colors.
     */
    String getTitle();

    /**
     * The title with color codes.
     */
    String getColoredTitle();

    /**
     * How full it is, from 0 to 1.
     */
    float getProgress();

    /**
     * Name of the color of the bar, such as {@code red}. Always {@code purple} in 1.8.
     */
    String getColor();

    /**
     * Whether the player still sees it.
     */
    boolean isVisible();

    /**
     * Waits for the bar to be this full, with a difference of up to 1%.
     *
     * @param progress from 0 to 1
     */
    void expectProgress(float progress);

    /**
     * Waits for it to leave the screen.
     */
    void expectGone();
}
