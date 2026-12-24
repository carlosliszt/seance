/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance;

import io.github.carlosliszt.seance.internal.Connection;
import io.github.carlosliszt.seance.internal.ItemReader;
import io.github.carlosliszt.seance.internal.PacketReader;
import io.github.carlosliszt.seance.internal.PacketWriter;
import io.github.carlosliszt.seance.internal.Sidebar;
import io.github.carlosliszt.seance.internal.Text;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * A player connected to a {@link TestServer}. For the plugins it is a player like any other.
 *
 * <p>The {@code expect} methods wait for something to arrive. Messages, titles and menus are returned only once, so the
 * same command can be repeated and checked again.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class TestPlayer implements AutoCloseable {

    static final Item NOTHING = ItemReader.empty();
    private static final int PROTOCOL = 47;
    private static final int INVENTORY = 45;
    private static final int HOTBAR = 36;
    private static final int HISTORY = 15;

    final Object lock = new Object();
    private final String name;
    private final Connection connection;
    private final Duration timeout;
    private final List<ChatMessage> messages = new ArrayList<>();
    private final List<String> titles = new ArrayList<>();
    private final List<String> history = new ArrayList<>();
    private final Item[] inventory = new Item[INVENTORY];
    private final Sidebar sidebar = new Sidebar();
    private UUID uniqueId;
    private List<String> completions;
    private Menu menu;
    private Menu unseenMenu;
    private boolean inWorld;
    private String kicked;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;
    private float health = 20;
    private int slot;
    private short transaction;

    TestPlayer(String name, int port, Duration timeout) {
        this.name = name;
        this.timeout = timeout;
        Arrays.fill(inventory, NOTHING);
        try {
            connection = new Connection(port, (int) timeout.toMillis());
        } catch (IOException exception) {
            throw new SeanceError(name + " could not connect to the server", exception);
        }
    }

    /**
     * Logs in and waits to be in a world.
     */
    void join(int port, String address) {
        try {
            connection.setTimeout((int) timeout.toMillis());
            connection.send(0x00, new PacketWriter().varInt(PROTOCOL).string(address).int16(port).varInt(2));
            connection.send(0x00, new PacketWriter().string(name));
            login();
            connection.setTimeout(0);
        } catch (IOException exception) {
            connection.close();
            throw new SeanceError(name + " could not log in", exception);
        }

        Thread reader = new Thread(this::read, "seance-" + name);
        reader.setDaemon(true);
        reader.start();
        await("to be in a world", () -> inWorld ? true : null);
    }

    private void login() throws IOException {
        while (true) {
            Connection.Packet packet = connection.receive();
            PacketReader data = packet.data();
            switch (packet.id()) {
                case 0x00 -> {
                    connection.close();
                    throw new SeanceError(name + " could not join: " + Text.of(Text.parse(data.string())));
                }
                case 0x01 -> {
                    connection.close();
                    throw new SeanceError("The server is in online mode");
                }
                case 0x02 -> {
                    uniqueId = UUID.fromString(data.string());
                    return;
                }
                case 0x03 -> connection.setCompression(data.varInt());
                default -> throw new IOException("Unknown login packet " + packet.id());
            }
        }
    }

    private void read() {
        try {
            while (true) {
                Connection.Packet packet = connection.receive();
                synchronized (lock) {
                    handle(packet.id(), packet.data());
                    lock.notifyAll();
                }
            }
        } catch (IOException exception) {
            disconnected("connection closed");
        } catch (RuntimeException exception) {
            disconnected("could not read a packet: " + exception);
        }
    }

    private void disconnected(String reason) {
        connection.close();
        synchronized (lock) {
            if (kicked == null) kicked = reason;
            lock.notifyAll();
        }
    }

    private void handle(int id, PacketReader data) {
        switch (id) {
            case 0x00 -> connection.send(0x00, new PacketWriter().varInt(data.varInt()));
            case 0x01 -> connection.send(0x15, new PacketWriter().string("en_US").int8(4).int8(0).bool(true).int8(0x7F));
            case 0x02 -> {
                ChatMessage message = new ChatMessage(this, data.string());
                boolean actionBar = data.int8() == 2;
                history.add((actionBar ? "[action bar] " : "") + message.getText());
                if (!actionBar) messages.add(message);
            }
            case 0x06 -> health = data.float32();
            case 0x08 -> move(data);
            case 0x09 -> slot = data.int8();
            case 0x2D -> openMenu(data);
            case 0x2E -> {
                if (menu != null) menu.open = false;
                menu = null;
            }
            case 0x2F -> setItem(data.int8(), data.int16(), ItemReader.read(data));
            case 0x30 -> {
                int window = data.unsigned8();
                int count = data.int16();
                for (int i = 0; i < count; i++) setItem(window, i, ItemReader.read(data));
                if (menu != null && menu.window() == window) menu.filled = true;
            }
            case 0x32 -> {
                int window = data.int8();
                int action = data.int16();
                if (!data.bool()) connection.send(0x0F, new PacketWriter().int8(window).int16(action).bool(true));
            }
            case 0x3A -> {
                completions = new ArrayList<>();
                for (int left = data.varInt(); left > 0; left--) completions.add(data.string());
            }
            case 0x3B -> sidebar.objective(data);
            case 0x3C -> sidebar.score(data);
            case 0x3D -> sidebar.display(data);
            case 0x3E -> sidebar.team(data);
            case 0x40 -> kicked = Text.of(Text.parse(data.string()));
            case 0x45 -> {
                int action = data.varInt();
                if (action > 1) return;
                String title = Text.of(Text.parse(data.string()));
                if (title.isBlank()) return;
                titles.add(title);
                history.add("[title] " + title);
            }
            case 0x46 -> connection.setCompression(data.varInt());
            default -> {
            }
        }
    }

    private void move(PacketReader data) {
        double newX = data.float64();
        double newY = data.float64();
        double newZ = data.float64();
        float newYaw = data.float32();
        float newPitch = data.float32();
        int relative = data.int8();
        x = (relative & 1) == 0 ? newX : x + newX;
        y = (relative & 2) == 0 ? newY : y + newY;
        z = (relative & 4) == 0 ? newZ : z + newZ;
        yaw = (relative & 8) == 0 ? newYaw : yaw + newYaw;
        pitch = (relative & 16) == 0 ? newPitch : pitch + newPitch;
        connection.send(0x06, new PacketWriter().float64(x).float64(y).float64(z).float32(yaw).float32(pitch).bool(false));
        inWorld = true;
    }

    private void openMenu(PacketReader data) {
        int window = data.unsigned8();
        data.string();
        String title = Text.of(Text.parse(data.string()));
        if (menu != null) menu.open = false;
        menu = unseenMenu = new Menu(this, window, title, data.unsigned8());
        history.add("[menu] " + title);
    }

    private void setItem(int window, int index, Item item) {
        if (window == 0) {
            if (index >= 0 && index < INVENTORY) inventory[index] = item;
        } else if (menu != null && menu.window() == window && index >= 0) {
            int size = menu.getSize();
            if (index < size) menu.set(index, item);
            else if (index - size + 9 < INVENTORY) inventory[index - size + 9] = item;
        }
    }

    /**
     * Sent every tick, like the game does. Without it the server doesn't update the player.
     */
    void tick() {
        synchronized (lock) {
            if (!inWorld || kicked != null) return;
        }
        try {
            connection.send(0x03, new PacketWriter().bool(true));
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
        send(0x01, new PacketWriter().string(message));
    }

    /**
     * What the server suggests for a text, as when the player presses tab.
     */
    public List<String> complete(String text) {
        synchronized (lock) {
            completions = null;
        }
        send(0x14, new PacketWriter().string(text).bool(false));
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
            Menu opened = unseenMenu;
            if (opened == null || !opened.filled || !opened.getTitle().contains(title)) return null;
            unseenMenu = null;
            return opened;
        });
    }

    /**
     * Waits for a line of the sidebar that has a text.
     */
    public String expectSidebar(String text) {
        return await("the sidebar line \"" + text + "\"", () -> sidebar.lines().stream()
                .filter(line -> line.contains(text)).findFirst().orElse(null));
    }

    /**
     * Title and lines of the sidebar, from top to bottom.
     */
    public List<String> getSidebar() {
        synchronized (lock) {
            return sidebar.lines();
        }
    }

    /**
     * Waits for an item in the inventory whose name has a text.
     */
    public Item expectItem(String text) {
        return inventory[findItem(text, 0)];
    }

    /**
     * Holds the item of the hotbar whose name has a text and right-clicks with it.
     */
    public void useItem(String text) {
        int index = findItem(text, HOTBAR) - HOTBAR;
        Item item;
        synchronized (lock) {
            slot = index;
            item = inventory[HOTBAR + index];
        }
        send(0x09, new PacketWriter().int16(index));
        send(0x08, new PacketWriter().int64(-1).int8(-1).bytes(item.encoded()).int8(0).int8(0).int8(0));
    }

    private int findItem(String text, int from) {
        return await("the item \"" + text + "\"", () -> {
            for (int index = from; index < INVENTORY; index++) {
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
     * Waits to be alive again after dying.
     */
    public void respawn() {
        send(0x16, new PacketWriter().varInt(0));
        await("to respawn", () -> health > 0 ? true : null);
    }

    public double getX() {
        synchronized (lock) {
            return x;
        }
    }

    public double getY() {
        synchronized (lock) {
            return y;
        }
    }

    public double getZ() {
        synchronized (lock) {
            return z;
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

    void clickWindow(Menu clicked, int index, int button) {
        PacketWriter click;
        synchronized (lock) {
            if (!clicked.open) throw new SeanceError("The menu \"" + clicked.getTitle() + "\" of " + name + " is closed");
            click = new PacketWriter().int8(clicked.window()).int16(index).int8(button).int16(++transaction).int8(0)
                    .bytes(clicked.getItem(index).encoded());
        }
        send(0x0E, click);
    }

    void closeMenu(Menu closed) {
        synchronized (lock) {
            if (!closed.open) return;
            closed.open = false;
            if (menu == closed) menu = null;
        }
        send(0x0D, new PacketWriter().int8(closed.window()));
    }

    private void send(int id, PacketWriter data) {
        synchronized (lock) {
            if (kicked != null) throw new SeanceError(name + " is not online: " + kicked);
        }
        connection.send(id, data);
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
        disconnected("left the server");
    }
}
