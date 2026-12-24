/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import com.google.gson.JsonElement;
import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.io.BlockPosition;
import io.github.carlosliszt.seance.world.Effect;
import io.github.carlosliszt.seance.world.GameMode;
import io.github.carlosliszt.seance.world.Sound;

import java.util.List;
import java.util.UUID;

/**
 * Receives what the server shows to a player. Called by the thread that reads the packets. Texts keep their color codes.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface ClientListener {

    void onMessage(JsonElement message);

    void onActionBar(String text);

    void onTitle(String text);

    void onBossBar(BossBarState bar);

    void onBossBarRemoved(UUID id);

    void onSound(Sound sound);

    void onHealth(float health, int food);

    /**
     * @param progress from 0 to 1, until the next level
     */
    void onExperience(int level, float progress);

    void onGameMode(GameMode gameMode);

    /**
     * All the effects that the player has now.
     */
    void onEffects(List<Effect> effects);

    void onMove(Position position);

    /**
     *  arrived whether the player went all the way, without being moved by the server
     */
    void onWalkEnd(boolean arrived);

    /**
     * @param finished whether the player came down by itself, without being moved by the server
     */
    void onLand(boolean finished);

    /**
     * An entity appeared or changed.
     */
    void onEntity(EntityState entity);

    void onEntityRemoved(int id);

    /**
     *  state number of the new block, which is 0 only for air
     */
    void onBlock(BlockPosition position, int state);

    void onSignEditor(BlockPosition sign, boolean front);

    /**
     * The book in the hand was opened.
     */
    void onBook();

    void onPluginMessage(String channel, byte[] data);

    void onMenuOpen(int window, String title);

    void onMenuClose();

    /**
     * All the slots of a window, which include the ones of the inventory. Window 0 is the inventory itself.
     */
    void onItems(int window, List<Item> items);

    void onItem(int window, int slot, Item item);

    /**
     * The item that follows the mouse in a window.
     */
    void onCursor(Item item);

    /**
     * The answer of a click, which only exists before 1.17.
     */
    void onClickAnswered();

    /**
     * The server chose a slot of the hotbar.
     */
    void onHeldSlot(int slot);

    void onSuggestions(List<String> suggestions);

    void onSidebar(List<String> lines);

    /**
     * Names shown when tab is pressed, in order.
     */
    void onPlayerList(List<String> names);

    /**
     * What is written above and below the list of players.
     */
    void onPlayerListTexts(String header, String footer);

    void onDisconnect(String reason);
}
