/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.inventory;

/**
 * A menu opened by the server, or the inventory of the player. It follows the changes made by the plugin while it is
 * open.
 *
 * <p>As in the game, the slots of the player come after the ones of the menu.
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
     * Waits for an item in the slots of the player, to be clicked with the menu open.
     *
     * @return the slot
     * @since 1.1.0
     */
    int findCarried(String text);

    /**
     * Clicks the item whose name or lore has a text, waiting for it if needed.
     */
    void click(String text);

    void rightClick(String text);

    /**
     * Clicks holding shift, which moves the item to the other side.
     *
     * @since 1.1.0
     */
    void shiftClick(String text);

    void click(int slot);

    void rightClick(int slot);

    /**
     * @since 1.1.0
     */
    void shiftClick(int slot);

    /**
     * Presses a number of the keyboard on a slot, which changes its item with the one of the hotbar.
     *
     * @param hotbar slot of the hotbar, from 0 to 8
     * @since 1.1.0
     */
    void swap(int slot, int hotbar);

    /**
     * Throws one item of a slot on the ground.
     *
     * @since 1.1.0
     */
    void drop(int slot);

    /**
     * Throws all the items of a slot on the ground.
     *
     * @since 1.1.0
     */
    void dropAll(int slot);

    /**
     * Drags the item of the cursor over some slots, which divides it between them.
     *
     * @since 1.1.0
     */
    void drag(int... slots);

    /**
     * The item that follows the mouse.
     *
     * @since 1.1.0
     */
    Item getCursor();

    /**
     * Waits for the cursor to have an item whose name has a text.
     *
     * @since 1.1.0
     */
    Item expectCursor(String text);

    /**
     * Clicks outside of the menu, which throws the item of the cursor on the ground.
     *
     * @since 1.1.0
     */
    void clickOutside();

    /**
     * Writes a name in an anvil. The first slot needs an item.
     *
     * @since 1.1.0
     */
    void rename(String name);

    void close();

    /**
     * Waits for the server to close it.
     */
    void expectClosed();
}
