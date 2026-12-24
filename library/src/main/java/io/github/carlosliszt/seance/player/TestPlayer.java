/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import com.google.gson.JsonElement;
import io.github.carlosliszt.seance.SeanceError;
import io.github.carlosliszt.seance.client.ClientListener;
import io.github.carlosliszt.seance.client.GameClient;
import io.github.carlosliszt.seance.client.Position;
import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.inventory.Menu;
import io.github.carlosliszt.seance.protocol.ServerVersion;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A player connected to a server. For the plugins it is a player like any other.
 *
 * <p>The {@code expect} methods wait for something to arrive. Messages, titles and menus are returned only once, so the
 * same command can be repeated and checked again.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class TestPlayer implements AutoCloseable {

    private static final Item NOTHING = Item.empty(new byte[0]);
    private static final int INVENTORY = 46;
    private static final int CARRIED = 36;
    private static final int FIRST_CARRIED = 9;
    private static final int HOTBAR = 36;
    private static final int HOTBAR_END = 45;
    private static final int HISTORY = 15;

    final Object lock = new Object();
    private final String name;
    private final GameClient client;
    private final Duration timeout;
    private final List<ChatMessage> messages = new ArrayList<>();
    private final List<String> titles = new ArrayList<>();
    private final List<String> history = new ArrayList<>();
    private final Item[] inventory = new Item[INVENTORY];
    private UUID uniqueId;
    private List<String> completions;
    private OpenMenu menu;
    private OpenMenu unseenMenu;
    private List<String> sidebar = List.of();
    private Position position;
    private String kicked;
    private float health = 20;
    private boolean died;

    /**
     * Connects a player and waits to be in a world. Use the {@code join} of the server instead.
     *
     * @param address the address typed by the player, where proxies put their own data
     * @param joining receives the player before the login, even if the server refuses it
     */
    public static TestPlayer join(String name, String address, int port, ServerVersion version, Duration timeout,
                                  Consumer<TestPlayer> joining) {
        TestPlayer player = new TestPlayer(name, port, version, timeout);
        joining.accept(player);
        player.login(address);
        return player;
    }

    private TestPlayer(String name, int port, ServerVersion version, Duration timeout) {
        this.name = name;
        this.timeout = timeout;
        Arrays.fill(inventory, NOTHING);
        try {
            client = new GameClient(name, port, (int) timeout.toMillis(), version, new Screen());
        } catch (IOException exception) {
            throw new SeanceError(name + " could not connect to the server", exception);
        }
    }

    private void login(String address) {
        try {
            uniqueId = client.login(address, (int) timeout.toMillis());
        } catch (IOException exception) {
            client.disconnect("could not log in");
            throw new SeanceError(name + " could not log in", exception);
        }
        await("to be in a world", () -> position);
    }

    /**
     * Keeps what the player sees and wakes up who waits for it.
     */
    private final class Screen implements ClientListener {

        private void update(Runnable change) {
            synchronized (lock) {
                change.run();
                lock.notifyAll();
            }
        }

        @Override
        public void onMessage(JsonElement component) {
            ChatMessage message = new ChatMessage(TestPlayer.this, component);
            update(() -> {
                history.add(message.getText());
                messages.add(message);
            });
        }

        @Override
        public void onActionBar(String text) {
            update(() -> history.add("[action bar] " + text));
        }

        @Override
        public void onTitle(String text) {
            if (text.isBlank()) return;
            update(() -> {
                titles.add(text);
                history.add("[title] " + text);
            });
        }

        @Override
        public void onHealth(float value) {
            update(() -> {
                health = value;
                if (value <= 0) died = true;
            });
        }

        @Override
        public void onMove(Position value) {
            update(() -> position = value);
        }

        @Override
        public void onMenuOpen(int window, String title) {
            update(() -> {
                if (menu != null) menu.open = false;
                menu = unseenMenu = new OpenMenu(TestPlayer.this, window, title);
                history.add("[menu] " + title);
            });
        }

        @Override
        public void onMenuClose() {
            update(() -> {
                if (menu != null) menu.open = false;
                menu = null;
            });
        }

        @Override
        public void onItems(int window, List<Item> items) {
            update(() -> {
                if (window == 0) {
                    for (int slot = 0; slot < items.size(); slot++) setItem(slot, items.get(slot));
                } else if (menu != null && menu.window() == window) {
                    int size = items.size() > CARRIED ? items.size() - CARRIED : items.size();
                    menu.fill(items.subList(0, size));
                    for (int slot = size; slot < items.size(); slot++) setItem(slot - size + FIRST_CARRIED, items.get(slot));
                }
            });
        }

        @Override
        public void onItem(int window, int slot, Item item) {
            update(() -> {
                if (window == 0) {
                    setItem(slot, item);
                } else if (menu != null && menu.window() == window && menu.filled && slot >= 0) {
                    int size = menu.getSize();
                    if (slot < size) menu.set(slot, item);
                    else setItem(slot - size + FIRST_CARRIED, item);
                }
            });
        }

        private void setItem(int slot, Item item) {
            if (slot >= 0 && slot < INVENTORY) inventory[slot] = item;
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
        public void onDisconnect(String reason) {
            update(() -> {
                if (kicked != null) return;
                kicked = reason;
                history.add("[disconnected] " + reason);
            });
        }
    }

    /**
     * Passes a tick for the player. The server of the tests does it by itself.
     */
    public void tick() {
        synchronized (lock) {
            if (position == null || kicked != null) return;
        }
        try {
            client.tick();
        } catch (RuntimeException closed) {
            // The reader reports it
        }
    }

    public String getName() {
        return name;
    }

    public UUID getUniqueId() {
        return uniqueId;
    }

    /**
     * Runs a command, with or without the slash.
     */
    public void run(String command) {
        say(command.startsWith("/") ? command : "/" + command);
    }

    public void say(String message) {
        act(() -> client.chat(message));
    }

    /**
     * What the server suggests for a text, as when the player presses tab.
     */
    public List<String> complete(String text) {
        synchronized (lock) {
            completions = null;
        }
        act(() -> client.complete(text));
        return await("the suggestions for \"" + text + "\"", () -> completions);
    }

    /**
     * Waits for a chat message that has a text. Colors are ignored.
     */
    public ChatMessage expectMessage(String text) {
        return await("the message \"" + text + "\"", () -> {
            for (ChatMessage message : messages) {
                if (!message.getText().contains(text)) continue;
                messages.remove(message);
                return message;
            }
            return null;
        });
    }

    /**
     * Checks that a message doesn't arrive in the next half second.
     */
    public void expectNoMessage(String text) {
        ChatMessage found = poll(Duration.ofMillis(500), () -> messages.stream()
                .filter(message -> message.getText().contains(text)).findFirst().orElse(null));
        if (found != null) throw new SeanceError(name + " received \"" + found + "\"");
    }

    /**
     * Forgets the messages that arrived until now.
     */
    public void clearMessages() {
        synchronized (lock) {
            messages.clear();
        }
    }

    /**
     * Waits for a title or subtitle that has a text.
     */
    public String expectTitle(String text) {
        return await("the title \"" + text + "\"", () -> {
            for (String title : titles) {
                if (!title.contains(text)) continue;
                titles.remove(title);
                return title;
            }
            return null;
        });
    }

    /**
     * Waits for a menu whose title has a text.
     */
    public Menu expectMenu(String title) {
        return await("the menu \"" + title + "\"", () -> {
            OpenMenu opened = unseenMenu;
            if (opened == null || !opened.filled || !opened.getTitle().contains(title)) return null;
            unseenMenu = null;
            return opened;
        });
    }

    /**
     * Waits for a line of the sidebar that has a text.
     */
    public String expectSidebar(String text) {
        return await("the sidebar line \"" + text + "\"", () -> sidebar.stream()
                .filter(line -> line.contains(text)).findFirst().orElse(null));
    }

    /**
     * Title and lines of the sidebar, from top to bottom.
     */
    public List<String> getSidebar() {
        synchronized (lock) {
            return sidebar;
        }
    }

    /**
     * Waits for an item in the inventory whose name has a text.
     */
    public Item expectItem(String text) {
        int index = findItem(text, 0, INVENTORY);
        synchronized (lock) {
            return inventory[index];
        }
    }

    /**
     * Holds the item of the hotbar whose name has a text and right-clicks with it.
     */
    public void useItem(String text) {
        int index = findItem(text, HOTBAR, HOTBAR_END);
        Item item;
        synchronized (lock) {
            item = inventory[index];
        }
        act(() -> client.useItem(index - HOTBAR, item));
    }

    private int findItem(String text, int from, int to) {
        return await("the item \"" + text + "\"", () -> {
            for (int index = from; index < to; index++) {
                if (!inventory[index].isEmpty() && inventory[index].getName().contains(text)) return index;
            }
            return null;
        });
    }

    /**
     * The items carried by the player, without empty slots.
     */
    public List<Item> getInventory() {
        synchronized (lock) {
            return Arrays.stream(inventory).filter(item -> !item.isEmpty()).toList();
        }
    }

    public float getHealth() {
        synchronized (lock) {
            return health;
        }
    }

    /**
     * Comes back after dying. The message of the death can arrive before the death itself, so this waits for it.
     */
    public void respawn() {
        await("to die", () -> died ? true : null);
        synchronized (lock) {
            died = false;
        }
        act(client::respawn);
        await("to respawn", () -> health > 0 ? true : null);
    }

    public double getX() {
        synchronized (lock) {
            return position.x();
        }
    }

    public double getY() {
        synchronized (lock) {
            return position.y();
        }
    }

    public double getZ() {
        synchronized (lock) {
            return position.z();
        }
    }

    /**
     * Waits to be disconnected by the server.
     *
     * @return the reason
     */
    public String expectKick() {
        String reason = poll(timeout, () -> kicked);
        if (reason == null) throw failure("to be kicked");
        return reason;
    }

    public boolean isOnline() {
        synchronized (lock) {
            return kicked == null;
        }
    }

    void clickMenu(OpenMenu clicked, int slot, int button) {
        Item item;
        synchronized (lock) {
            if (!clicked.open) throw new SeanceError("The menu \"" + clicked.getTitle() + "\" of " + name + " is closed");
            item = clicked.getItem(slot);
        }
        act(() -> client.click(clicked.window(), slot, button, item));
    }

    void closeMenu(OpenMenu closed) {
        synchronized (lock) {
            if (!closed.open) return;
            closed.open = false;
            if (menu == closed) menu = null;
        }
        act(() -> client.closeWindow(closed.window()));
    }

    private void act(Runnable action) {
        synchronized (lock) {
            if (kicked != null) throw new SeanceError(name + " is not online: " + kicked);
        }
        action.run();
    }

    <T> T await(String what, Supplier<T> condition) {
        T result = poll(timeout, () -> {
            T found = condition.get();
            if (found == null && kicked != null) throw failure(what);
            return found;
        });
        if (result == null) throw failure(what);
        return result;
    }

    private <T> T poll(Duration limit, Supplier<T> condition) {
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
                    throw new SeanceError(name + " was interrupted");
                }
            }
        }
    }

    private SeanceError failure(String what) {
        StringBuilder text = new StringBuilder(name).append(" expected ").append(what);
        synchronized (lock) {
            if (kicked != null) text.append(", but was disconnected: ").append(kicked);
            if (menu != null) text.append("\nOpen menu: ").append(menu);
            text.append(history.isEmpty() ? "\nNothing was received" : "\nLast received:");
            history.subList(Math.max(0, history.size() - HISTORY), history.size()).forEach(line -> text.append("\n  ").append(line));
        }
        return new SeanceError(text.toString());
    }

    /**
     * Everything the player saw, in order.
     */
    public List<String> getHistory() {
        synchronized (lock) {
            return List.copyOf(history);
        }
    }

    /**
     * Leaves the server.
     */
    @Override
    public void close() {
        client.disconnect("left the server");
    }
}
