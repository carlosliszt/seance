/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import com.google.gson.JsonElement;
import io.github.carlosliszt.seance.SeanceError;
import io.github.carlosliszt.seance.client.BossBarState;
import io.github.carlosliszt.seance.client.ClientListener;
import io.github.carlosliszt.seance.client.EntityState;
import io.github.carlosliszt.seance.client.Position;
import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.io.BlockPosition;
import io.github.carlosliszt.seance.protocol.text.Text;
import io.github.carlosliszt.seance.world.Effect;
import io.github.carlosliszt.seance.world.GameMode;
import io.github.carlosliszt.seance.world.Sound;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Keeps what a player sees and wakes up who waits for it. The fields are protected by the lock, and their
 * texts keep the color codes.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
final class Screen implements ClientListener {

    static final int HOTBAR = 36;
    private static final int INVENTORY = 46;
    private static final int CARRIED = 36;
    private static final int FIRST_CARRIED = 9;
    private static final int HISTORY = 15;

    record PluginMessage(String channel, byte[] data) {
    }

    record SignEditor(BlockPosition position, boolean front) {
    }

    final Object lock = new Object();
    final List<ChatMessage> messages = new ArrayList<>();
    final List<String> titles = new ArrayList<>();
    final List<String> actionBars = new ArrayList<>();
    final List<Sound> sounds = new ArrayList<>();
    final List<PluginMessage> pluginMessages = new ArrayList<>();
    final List<String> history = new ArrayList<>();
    final Map<Integer, EntityState> entities = new LinkedHashMap<>();
    final Map<BlockPosition, Integer> blocks = new HashMap<>();
    final Map<UUID, BossBarState> bossBars = new LinkedHashMap<>();
    final OpenMenu inventory;
    Item cursor = OpenMenu.NOTHING;
    int heldSlot;
    List<String> completions;
    OpenMenu menu;
    OpenMenu unseenMenu;
    private OpenMenu lastMenu;
    private boolean opensBook;
    Book book;
    SignEditor signEditor;
    List<String> sidebar = List.of();
    List<String> playerList = List.of();
    String playerListHeader = "";
    String playerListFooter = "";
    List<Effect> effects = List.of();
    GameMode gameMode;
    int level;
    float experience;
    int food = 20;
    Position position;
    Boolean arrived;
    Boolean landed;
    boolean clickAnswered;
    String kicked;
    float health = 20;
    boolean died;

    private final TestPlayer player;
    private final Duration timeout;

    Screen(TestPlayer player, Duration timeout) {
        this.player = player;
        this.timeout = timeout;
        inventory = new OpenMenu(player, this, 0, "Inventory");
        Item[] empty = new Item[INVENTORY];
        Arrays.fill(empty, OpenMenu.NOTHING);
        inventory.fill(List.of(empty));
    }

    <T> T await(String what, Supplier<T> condition) {
        return await(what, timeout, condition);
    }

    /**
     * Waits for something to be seen, and fails if it takes too long or the player is disconnected.
     */
    <T> T await(String what, Duration limit, Supplier<T> condition) {
        T result = poll(limit, () -> {
            T found = condition.get();
            if (found == null && kicked != null) throw failure(what);
            return found;
        });
        if (result == null) throw failure(what);
        return result;
    }

    <T> T poll(Duration limit, Supplier<T> condition) {
        long end = System.nanoTime() + limit.toNanos();
        synchronized (lock) {
            while (true) {
                T result = condition.get();
                long left = end - System.nanoTime();
                if (result != null || left <= 0) return result;
                try {
                    lock.wait(left / 1_000_000 + 1);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new SeanceError(player.getName() + " was interrupted");
                }
            }
        }
    }

    SeanceError failure(String what) {
        StringBuilder text = new StringBuilder(player.getName()).append(" expected ").append(what);
        synchronized (lock) {
            if (kicked != null) text.append(", but was disconnected: ").append(kicked);
            if (menu != null) text.append("\nOpen menu: ").append(menu);
            text.append(history.isEmpty() ? "\nNothing was received" : "\nLast received:");
            history.subList(Math.max(0, history.size() - HISTORY), history.size()).forEach(line -> text.append("\n  ").append(line));
        }
        return new SeanceError(text.toString());
    }

    private void update(Runnable change) {
        synchronized (lock) {
            change.run();
            lock.notifyAll();
        }
    }

    @Override
    public void onMessage(JsonElement component) {
        ChatMessage message = new ChatMessage(player, component);
        update(() -> {
            history.add(message.getText());
            messages.add(message);
        });
    }

    @Override
    public void onActionBar(String text) {
        update(() -> {
            actionBars.add(text);
            history.add("[action bar] " + Text.plain(text));
        });
    }

    @Override
    public void onTitle(String text) {
        if (text.isBlank()) return;
        update(() -> {
            titles.add(text);
            history.add("[title] " + Text.plain(text));
        });
    }

    @Override
    public void onHealth(float value, int newFood) {
        update(() -> {
            health = value;
            food = newFood;
            if (value <= 0) died = true;
        });
    }

    @Override
    public void onExperience(int newLevel, float progress) {
        update(() -> {
            level = newLevel;
            experience = progress;
        });
    }

    @Override
    public void onGameMode(GameMode value) {
        update(() -> gameMode = value);
    }

    @Override
    public void onEffects(List<Effect> value) {
        update(() -> effects = value);
    }

    @Override
    public void onSound(Sound sound) {
        update(() -> sounds.add(sound));
    }

    @Override
    public void onBossBar(BossBarState bar) {
        update(() -> {
            BossBarState before = bossBars.put(bar.id(), bar);
            if (before == null || !before.title().equals(bar.title())) history.add("[boss bar] " + Text.plain(bar.title()));
        });
    }

    @Override
    public void onBossBarRemoved(UUID id) {
        update(() -> bossBars.remove(id));
    }

    @Override
    public void onMove(Position value) {
        update(() -> position = value);
    }

    @Override
    public void onWalkEnd(boolean value) {
        update(() -> arrived = value);
    }

    @Override
    public void onLand(boolean finished) {
        update(() -> landed = finished);
    }

    @Override
    public void onEntity(EntityState entity) {
        update(() -> entities.put(entity.id(), entity));
    }

    @Override
    public void onEntityRemoved(int id) {
        update(() -> entities.remove(id));
    }

    @Override
    public void onBlock(BlockPosition block, int state) {
        update(() -> blocks.put(block, state));
    }

    @Override
    public void onSignEditor(BlockPosition sign, boolean front) {
        update(() -> {
            signEditor = new SignEditor(sign, front);
            history.add("[sign] " + sign);
        });
    }

    @Override
    public void onBook() {
        update(() -> {
            opensBook = true;
            openBook(inventory.getItem(HOTBAR + heldSlot));
        });
    }

    /**
     * The server can open a book before telling what is written in it.
     */
    private void openBook(Item item) {
        if (!opensBook || item.pages().isEmpty()) return;
        opensBook = false;
        book = new Book(player, item.pages());
        history.add("[book] " + book);
    }

    @Override
    public void onPluginMessage(String channel, byte[] data) {
        update(() -> {
            pluginMessages.add(new PluginMessage(channel, data));
            history.add("[plugin message] " + channel + ", " + data.length + " bytes");
        });
    }

    @Override
    public void onMenuOpen(int window, String title) {
        update(() -> {
            if (menu != null) menu.open = false;
            menu = unseenMenu = lastMenu = new OpenMenu(player, this, window, title);
            history.add("[menu] " + Text.plain(title));
        });
    }

    @Override
    public void onMenuClose() {
        update(() -> {
            cursor = OpenMenu.NOTHING;
            if (menu != null) menu.open = false;
            menu = null;
        });
    }

    // The last changes of a menu can arrive after it is closed, and the server doesn't repeat the ones of the inventory
    @Override
    public void onItems(int window, List<Item> items) {
        update(() -> {
            if (window == 0) {
                for (int slot = 0; slot < items.size(); slot++) setItem(slot, items.get(slot));
            } else if (lastMenu != null && lastMenu.window() == window) {
                int size = items.size() > CARRIED ? items.size() - CARRIED : items.size();
                lastMenu.fill(items.subList(0, size));
                for (int slot = size; slot < items.size(); slot++) setItem(slot - size + FIRST_CARRIED, items.get(slot));
            }
        });
    }

    @Override
    public void onItem(int window, int slot, Item item) {
        update(() -> {
            if (window == 0) {
                setItem(slot, item);
            } else if (lastMenu != null && lastMenu.window() == window && lastMenu.filled && slot >= 0) {
                int size = lastMenu.getSize();
                if (slot < size) lastMenu.set(slot, item);
                else setItem(slot - size + FIRST_CARRIED, item);
            }
        });
    }

    private void setItem(int slot, Item item) {
        if (slot < 0 || slot >= INVENTORY) return;
        inventory.set(slot, item);
        if (slot == HOTBAR + heldSlot) openBook(item);
    }

    @Override
    public void onCursor(Item item) {
        update(() -> cursor = item);
    }

    @Override
    public void onClickAnswered() {
        update(() -> clickAnswered = true);
    }

    @Override
    public void onHeldSlot(int slot) {
        update(() -> heldSlot = slot);
    }

    @Override
    public void onSuggestions(List<String> suggestions) {
        update(() -> completions = suggestions);
    }

    @Override
    public void onSidebar(List<String> lines) {
        update(() -> sidebar = lines);
    }

    @Override
    public void onPlayerList(List<String> names) {
        update(() -> playerList = names);
    }

    @Override
    public void onPlayerListTexts(String header, String footer) {
        update(() -> {
            playerListHeader = header;
            playerListFooter = footer;
        });
    }

    @Override
    public void onDisconnect(String reason) {
        update(() -> {
            if (kicked != null) return;
            kicked = reason;
            history.add("[disconnected] " + reason);
        });
    }
}
