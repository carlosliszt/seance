/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import io.github.carlosliszt.seance.client.EntityState;
import io.github.carlosliszt.seance.protocol.text.Text;
import io.github.carlosliszt.seance.world.Entity;

import java.util.Locale;

/**
 * An entity on the screen of a player. After leaving, it keeps its last place.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
final class SeenEntity implements Entity {

    private final TestPlayer player;
    private final Screen screen;
    private EntityState last;

    SeenEntity(TestPlayer player, Screen screen, EntityState state) {
        this.player = player;
        this.screen = screen;
        last = state;
    }

    private EntityState state() {
        synchronized (screen.lock) {
            last = screen.entities.getOrDefault(last.id(), last);
            return last;
        }
    }

    @Override
    public int getId() {
        return state().id();
    }

    @Override
    public String getName() {
        return Text.plain(state().name());
    }

    @Override
    public double getX() {
        return state().x();
    }

    @Override
    public double getY() {
        return state().y();
    }

    @Override
    public double getZ() {
        return state().z();
    }

    @Override
    public boolean isVisible() {
        synchronized (screen.lock) {
            return screen.entities.containsKey(last.id());
        }
    }

    @Override
    public void attack() {
        player.attack(state());
    }

    @Override
    public void interact() {
        player.interact(state());
    }

    @Override
    public void expectGone() {
        screen.await(this + " to leave", () -> isVisible() ? null : true);
    }

    @Override
    public String toString() {
        EntityState state = state();
        String name = Text.plain(state.name());
        return (name.isEmpty() ? "#" + state.id() : name)
                + String.format(Locale.ROOT, " at %.1f %.1f %.1f", state.x(), state.y(), state.z());
    }
}
