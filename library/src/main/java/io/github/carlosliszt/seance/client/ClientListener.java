/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import com.google.gson.JsonElement;
import io.github.carlosliszt.seance.inventory.Item;

import java.util.List;

/**
 * Receives what the server shows to a player. Called by the thread that reads the packets.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface ClientListener {

    void onMessage(JsonElement message);

    void onActionBar(String text);

    void onTitle(String text);

    void onHealth(float health);

    void onMove(Position position);

    void onMenuOpen(int window, String title);

    void onMenuClose();

    /**
     * All the slots of a window, which include the ones of the inventory. Window 0 is the inventory itself.
     */
    void onItems(int window, List<Item> items);

    void onItem(int window, int slot, Item item);

    void onSuggestions(List<String> suggestions);

    void onSidebar(List<String> lines);

    void onDisconnect(String reason);
}
