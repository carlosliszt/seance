/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.inventory;

/**
 * A menu opened by the server. It follows the changes made by the plugin while it is open.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface Menu {

    String getTitle();

    /**
     * Number of slots, without the ones of the player.
     */
    int getSize();

    boolean isOpen();

    Item getItem(int slot);

    /**
     * Waits for an item whose name or lore has a text.
     */
    Item expectItem(String text);

    /**
     * Clicks the item whose name or lore has a text, waiting for it if needed.
     */
    void click(String text);

    void rightClick(String text);

    void click(int slot);

    void rightClick(int slot);

    void close();

    /**
     * Waits for the server to close it.
     */
    void expectClosed();
}
