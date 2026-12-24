/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import io.github.carlosliszt.seance.client.Windows;
import io.github.carlosliszt.seance.client.Windows.Click;
import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.inventory.Menu;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * The menu of a player. Its state is protected by the lock of the screen.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class OpenMenu implements Menu {

    static final Item NOTHING = Item.empty(new byte[0]);

    private static final int LEFT = 0;
    private static final int RIGHT = 1;
    private static final int START_DRAG = 0;
    private static final int DRAG_OVER = 1;
    private static final int END_DRAG = 2;
    private static final int FIRST_CARRIED = 9;
    private static final int CARRIED = 36;

    private final TestPlayer player;
    private final Screen screen;
    private final int window;
    private final String title;
    private List<Item> items = List.of();
    boolean filled;
    boolean open = true;

    OpenMenu(TestPlayer player, Screen screen, int window, String title) {
        this.player = player;
        this.screen = screen;
        this.window = window;
        this.title = title;
    }

    @Override
    public String getTitle() {
        return Text.plain(title);
    }

    @Override
    public int getSize() {
        synchronized (screen.lock) {
            return items.size();
        }
    }

    @Override
    public boolean isOpen() {
        synchronized (screen.lock) {
            return open;
        }
    }

    @Override
    public Item getItem(int slot) {
        synchronized (screen.lock) {
            if (slot < items.size() || isInventory()) return items.get(slot);
            return screen.inventory.getItem(slot - items.size() + FIRST_CARRIED);
        }
    }

    @Override
    public Item expectItem(String text) {
        return getItem(find(text));
    }

    @Override
    public int findCarried(String text) {
        return screen.await("the item \"" + text + "\"", () -> {
            int first = isInventory() ? FIRST_CARRIED : items.size();
            return findBetween(text, first, first + CARRIED);
        });
    }

    private boolean isInventory() {
        return window == 0;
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
    public void shiftClick(String text) {
        shiftClick(find(text));
    }

    @Override
    public void click(int slot) {
        player.clickMenu(this, slot, LEFT, Click.NORMAL);
    }

    @Override
    public void rightClick(int slot) {
        player.clickMenu(this, slot, RIGHT, Click.NORMAL);
    }

    @Override
    public void shiftClick(int slot) {
        player.clickMenu(this, slot, LEFT, Click.SHIFT);
    }

    @Override
    public void swap(int slot, int hotbar) {
        player.clickMenu(this, slot, hotbar, Click.HOTBAR);
    }

    @Override
    public void drop(int slot) {
        player.clickMenu(this, slot, LEFT, Click.DROP);
    }

    @Override
    public void dropAll(int slot) {
        player.clickMenu(this, slot, RIGHT, Click.DROP);
    }

    @Override
    public void drag(int... slots) {
        player.clickMenu(this, Windows.OUTSIDE, START_DRAG, Click.DRAG);
        for (int slot : slots) player.clickMenu(this, slot, DRAG_OVER, Click.DRAG);
        player.clickMenu(this, Windows.OUTSIDE, END_DRAG, Click.DRAG);
    }

    @Override
    public Item getCursor() {
        synchronized (screen.lock) {
            return screen.cursor;
        }
    }

    @Override
    public Item expectCursor(String text) {
        return screen.await("to hold \"" + text + "\" with the cursor", () -> screen.cursor.hasName(text) ? screen.cursor : null);
    }

    @Override
    public void clickOutside() {
        player.clickMenu(this, Windows.OUTSIDE, LEFT, Click.NORMAL);
    }

    @Override
    public void rename(String name) {
        player.rename(this, name);
    }

    @Override
    public void close() {
        player.closeMenu(this);
    }

    @Override
    public void expectClosed() {
        screen.await("the menu \"" + getTitle() + "\" to close", () -> open ? null : true);
    }

    private int find(String text) {
        return screen.await("an item with \"" + text + "\" in the menu \"" + getTitle() + "\"", () -> findBetween(text, 0, items.size()));
    }

    private Integer findBetween(String text, int from, int to) {
        for (int slot = from; slot < to; slot++) {
            if (getItem(slot).hasText(text)) return slot;
        }
        return null;
    }

    boolean hasTitle(String text) {
        return ColoredText.contains(title, text);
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
        return "\"" + getTitle() + "\" " + found;
    }
}
