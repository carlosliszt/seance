/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A menu opened by the server. It follows the changes made by the plugin while it is open.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Menu {

    private final TestPlayer player;
    private final int window;
    private final String title;
    private final Item[] items;
    boolean filled;
    boolean open = true;

    Menu(TestPlayer player, int window, String title, int size) {
        this.player = player;
        this.window = window;
        this.title = title;
        this.items = new Item[size];
        Arrays.fill(items, TestPlayer.NOTHING);
    }

    public String getTitle() {
        return title;
    }

    public int getSize() {
        return items.length;
    }

    public boolean isOpen() {
        synchronized (player.lock) {
            return open;
        }
    }

    public Item getItem(int slot) {
        synchronized (player.lock) {
            return items[slot];
        }
    }

    /**
     * Waits for an item whose name or lore has a text.
     */
    public Item expectItem(String text) {
        return getItem(find(text));
    }

    /**
     * Clicks the item whose name or lore has a text, waiting for it if needed.
     */
    public void click(String text) {
        click(find(text));
    }

    public void rightClick(String text) {
        rightClick(find(text));
    }

    public void click(int slot) {
        player.clickWindow(this, slot, 0);
    }

    public void rightClick(int slot) {
        player.clickWindow(this, slot, 1);
    }

    public void close() {
        player.closeMenu(this);
    }

    private int find(String text) {
        return player.await("an item with \"" + text + "\" in the menu \"" + title + "\"", () -> {
            for (int slot = 0; slot < items.length; slot++) {
                Item item = items[slot];
                if (item.getName().contains(text) || item.getLore().stream().anyMatch(line -> line.contains(text))) return slot;
            }
            return null;
        });
    }

    int window() {
        return window;
    }

    void set(int slot, Item item) {
        items[slot] = item;
    }

    @Override
    public String toString() {
        List<String> found = new ArrayList<>();
        for (int slot = 0; slot < items.length; slot++) {
            if (!items[slot].isEmpty()) found.add(slot + ": " + items[slot]);
        }
        return "\"" + title + "\" " + found;
    }
}
