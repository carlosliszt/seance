/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import io.github.carlosliszt.seance.client.BossBarState;
import io.github.carlosliszt.seance.protocol.text.Text;
import io.github.carlosliszt.seance.world.BossBar;

/**
 * A boss bar of the screen, which keeps its last values after leaving it.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
final class SeenBossBar implements BossBar {

    private static final float TOLERANCE = 0.01f;

    private final Screen screen;
    private BossBarState last;

    SeenBossBar(Screen screen, BossBarState state) {
        this.screen = screen;
        last = state;
    }

    private BossBarState state() {
        synchronized (screen.lock) {
            last = screen.bossBars.getOrDefault(last.id(), last);
            return last;
        }
    }

    @Override
    public String getTitle() {
        return Text.plain(getColoredTitle());
    }

    @Override
    public String getColoredTitle() {
        return state().title();
    }

    @Override
    public float getProgress() {
        return state().progress();
    }

    @Override
    public String getColor() {
        return state().color();
    }

    @Override
    public boolean isVisible() {
        synchronized (screen.lock) {
            return screen.bossBars.containsKey(last.id());
        }
    }

    @Override
    public void expectProgress(float progress) {
        screen.await("the boss bar " + this + " to be at " + progress,
                () -> Math.abs(getProgress() - progress) <= TOLERANCE ? true : null);
    }

    @Override
    public void expectGone() {
        screen.await("the boss bar " + this + " to leave", () -> isVisible() ? null : true);
    }

    @Override
    public String toString() {
        return "\"" + getTitle() + "\" at " + getProgress();
    }
}
