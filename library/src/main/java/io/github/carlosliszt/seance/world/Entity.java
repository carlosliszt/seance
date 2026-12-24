/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.world;

/**
 * Something seen by a player: another player, a mob, an NPC or a hologram. It follows the changes made by the server.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
public interface Entity {

    int getId();

    /**
     * Name of the player or the one given by a plugin, without colors. Empty if there is none.
     */
    String getName();

    double getX();

    double getY();

    double getZ();

    /**
     * Whether the player still sees it.
     */
    boolean isVisible();

    /**
     * Looks at it and hits it with the item in the hand. It needs to be close, as in the game.
     */
    void attack();

    /**
     * Looks at it and right-clicks it with the item in the hand.
     */
    void interact();

    /**
     * Waits for it to die, be removed or go too far.
     */
    void expectGone();
}
