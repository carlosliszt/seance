/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.inventory.Menu;

import java.util.ArrayList;
import java.util.List;

/**
 * The menu of a player. Its state is protected by the lock of the player.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class OpenMenu implements Menu {

    private static final int LEFT = 0;
    private static final int RIGHT = 1;

    private final TestPlayer player;
    private final int window;
    private final String title;
    private List<Item> items = List.of();
    boolean filled;
    boolean open = true;

    OpenMenu(TestPlayer player, int window, String title) {
        this.player = player;
        this.window = window;
        this.title = title;
    }

    @Override
    public String getTitle() {
        return title;
    }

    @Override
    public int getSize() {
        synchronized (player.lock) {
            return items.size();
        }
    }

    @Override
    public boolean isOpen() {
        synchronized (player.lock) {
            return open;
        }
    }

    @Override
    public Item getItem(int slot) {
        synchronized (player.lock) {
            return items.get(slot);
        }
    }

    @Override
    public Item expectItem(String text) {
        return getItem(find(text));
    }

    @Override
    public void click(String text) {
        click(find(text));
    }

    @Override
    public void rightClick(String text) {
        rightClick(find(text));
    }

    @Override
    public void click(int slot) {
        player.clickMenu(this, slot, LEFT);
    }

    @Override
    public void rightClick(int slot) {
        player.clickMenu(this, slot, RIGHT);
    }

    @Override
    public void close() {
        player.closeMenu(this);
    }

    @Override
    public void expectClosed() {
        player.await("the menu \"" + title + "\" to close", () -> open ? null : true);
    }

    private int find(String text) {
        return player.await("an item with \"" + text + "\" in the menu \"" + title + "\"", () -> {
            for (int slot = 0; slot < items.size(); slot++) {
                Item item = items.get(slot);
                if (item.getName().contains(text) || item.getLore().stream().anyMatch(line -> line.contains(text))) return slot;
            }
            return null;
        });
    }

    int window() {
        return window;
    }

    void fill(List<Item> content) {
        items = new ArrayList<>(content);
        filled = true;
    }

    void set(int slot, Item item) {
        items.set(slot, item);
    }

    @Override
    public String toString() {
        List<String> found = new ArrayList<>();
        for (int slot = 0; slot < items.size(); slot++) {
            if (!items.get(slot).isEmpty()) found.add(slot + ": " + items.get(slot));
        }
        return "\"" + title + "\" " + found;
    }
}
