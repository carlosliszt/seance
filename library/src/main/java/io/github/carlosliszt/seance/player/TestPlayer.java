/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import io.github.carlosliszt.seance.SeanceError;
import io.github.carlosliszt.seance.client.EntityState;
import io.github.carlosliszt.seance.client.GameClient;
import io.github.carlosliszt.seance.client.Windows.Click;
import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.inventory.Menu;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.BlockPosition;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;
import io.github.carlosliszt.seance.world.BlockFace;
import io.github.carlosliszt.seance.world.BossBar;
import io.github.carlosliszt.seance.world.Effect;
import io.github.carlosliszt.seance.world.Entity;
import io.github.carlosliszt.seance.world.GameMode;
import io.github.carlosliszt.seance.world.Sound;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * A player connected to a server. For the plugins it is a player like any other.
 *
 * <p>The {@code expect} methods wait for something to arrive. Messages, titles and menus are returned only once, so the
 * same command can be repeated and checked again.
 *
 * <p>Colors are ignored, unless the wanted text has codes: {@code "Hi"} is found in any color, and {@code "§aHi"} only in
 * green. The methods that start with {@code get} return the texts without colors.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class TestPlayer implements AutoCloseable {

    private static final int HOTBAR_SIZE = 9;
    private static final int SIGN_LINES = 4;
    private static final Duration A_MOMENT = Duration.ofMillis(500);
    // A refused block is told as broken first, and comes back right after
    private static final Duration REFUSAL = Duration.ofMillis(100);
    private static final Duration BETWEEN_BOOKS = Duration.ofMillis(1500);

    private final String name;
    private final GameClient client;
    private final Duration timeout;
    private final Screen screen;
    private final Object lock;
    private UUID uniqueId;
    private long lastBook;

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
        screen = new Screen(this, timeout);
        lock = screen.lock;
        try {
            client = new GameClient(name, port, (int) timeout.toMillis(), version, screen);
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
        screen.await("to be in a world", () -> screen.position);
        lastBook = System.nanoTime();
    }

    /**
     * Passes a tick for the player. The server of the tests does it by itself.
     */
    public void tick() {
        synchronized (lock) {
            if (screen.kicked != null) return;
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
            screen.completions = null;
        }
        act(() -> client.complete(text));
        return screen.await("the suggestions for \"" + text + "\"", () -> screen.completions);
    }

    /**
     * Waits for a chat message that has a text.
     */
    public ChatMessage expectMessage(String text) {
        return screen.await("the message \"" + text + "\"", () -> {
            for (ChatMessage message : screen.messages) {
                if (!ColoredText.contains(message.getColoredText(), text)) continue;
                screen.messages.remove(message);
                return message;
            }
            return null;
        });
    }

    /**
     * Checks that a message doesn't arrive in the next half second.
     */
    public void expectNoMessage(String text) {
        ChatMessage found = screen.poll(A_MOMENT, () -> screen.messages.stream()
                .filter(message -> ColoredText.contains(message.getColoredText(), text)).findFirst().orElse(null));
        if (found != null) throw new SeanceError(name + " received \"" + found + "\"");
    }

    /**
     * Forgets the messages that arrived until now.
     */
    public void clearMessages() {
        synchronized (lock) {
            screen.messages.clear();
        }
    }

    /**
     * Waits for a title or subtitle that has a text.
     */
    public String expectTitle(String text) {
        return screen.await("the title \"" + text + "\"", () -> {
            for (String title : screen.titles) {
                if (!ColoredText.contains(title, text)) continue;
                screen.titles.remove(title);
                return Text.plain(title);
            }
            return null;
        });
    }

    /**
     * Waits for a text above the hotbar.
     *
     * @since 1.1.0
     */
    public String expectActionBar(String text) {
        return screen.await("the action bar \"" + text + "\"", () -> {
            for (String actionBar : screen.actionBars) {
                if (!ColoredText.contains(actionBar, text)) continue;
                screen.actionBars.remove(actionBar);
                return Text.plain(actionBar);
            }
            return null;
        });
    }

    /**
     * Waits for the server to open the book that is in the hand.
     *
     * @since 1.1.0
     */
    public Book expectBook() {
        return screen.await("a book", () -> {
            Book opened = screen.book;
            screen.book = null;
            return opened;
        });
    }

    /**
     * Writes in the book that is in the hand.
     *
     * @since 1.1.0
     */
    public void writeBook(List<String> pages) {
        writeBook(pages, null);
    }

    /**
     * Writes in the book that is in the hand and signs it.
     *
     * @since 1.1.0
     */
    public void signBook(String title, List<String> pages) {
        writeBook(pages, title);
    }

    /**
     * Paper kicks who writes twice in a second or right after joining, so this waits for it.
     */
    private void writeBook(List<String> pages, String title) {
        Item book = heldItem();
        if (book.isEmpty()) throw new SeanceError(name + " has no book in the hand");
        Duration passed = Duration.ofNanos(System.nanoTime() - lastBook);
        screen.poll(BETWEEN_BOOKS.minus(passed), () -> screen.kicked);
        lastBook = System.nanoTime();
        int slot;
        synchronized (lock) {
            slot = screen.heldSlot;
        }
        act(() -> client.writing().writeBook(slot, book, pages, title, name));
        // New servers do it later, and would still see the old book in the next action
        screen.poll(timeout, () -> screen.kicked != null || screen.inventory.getItem(Screen.HOTBAR + slot) != book ? true : null);
    }

    /**
     * Waits for the server to open a sign and writes in it. The lines that are missing stay empty.
     *
     * @since 1.1.0
     */
    public void writeSign(String... lines) {
        if (lines.length > SIGN_LINES) throw new SeanceError("A sign has only " + SIGN_LINES + " lines");
        Screen.SignEditor editor = screen.await("a sign to write", () -> {
            Screen.SignEditor opened = screen.signEditor;
            screen.signEditor = null;
            return opened;
        });
        List<String> written = new ArrayList<>(List.of(lines));
        while (written.size() < SIGN_LINES) written.add("");
        act(() -> client.writing().writeSign(editor.position(), editor.front(), written));
    }

    /**
     * Says that the player knows a channel of a plugin. The server only sends the messages of the known ones.
     *
     * @since 1.1.0
     */
    public void listenTo(String channel) {
        act(() -> client.listenTo(channel));
    }

    /**
     * Sends data to a plugin, as mods do.
     *
     * @since 1.1.0
     */
    public void sendPluginMessage(String channel, byte[] data) {
        act(() -> client.sendPluginMessage(channel, data));
    }

    /**
     * Waits for data sent by a plugin in a channel. It needs {@link #listenTo(String)}.
     *
     * @since 1.1.0
     */
    public byte[] expectPluginMessage(String channel) {
        return screen.await("a message in the channel \"" + channel + "\"", () -> {
            for (Screen.PluginMessage message : screen.pluginMessages) {
                if (!message.channel().equals(channel)) continue;
                screen.pluginMessages.remove(message);
                return message.data();
            }
            return null;
        });
    }

    /**
     * Waits for a menu whose title has a text.
     */
    public Menu expectMenu(String title) {
        return screen.await("the menu \"" + title + "\"", () -> {
            OpenMenu opened = screen.unseenMenu;
            if (opened == null || !opened.filled || !opened.hasTitle(title)) return null;
            screen.unseenMenu = null;
            return opened;
        });
    }

    /**
     * Waits for a line of the sidebar that has a text.
     */
    public String expectSidebar(String text) {
        return expectLine("the sidebar line", text, () -> screen.sidebar);
    }

    /**
     * Title and lines of the sidebar, from top to bottom.
     */
    public List<String> getSidebar() {
        synchronized (lock) {
            return screen.sidebar.stream().map(Text::plain).toList();
        }
    }

    private String expectLine(String what, String text, Supplier<List<String>> lines) {
        return screen.await(what + " \"" + text + "\"", () -> lines.get().stream()
                .filter(line -> ColoredText.contains(line, text)).findFirst().map(Text::plain).orElse(null));
    }

    /**
     * Waits for a boss bar whose title has a text.
     *
     * @since 1.2.0
     */
    public BossBar expectBossBar(String text) {
        return screen.await("the boss bar \"" + text + "\"", () -> screen.bossBars.values().stream()
                .filter(bar -> ColoredText.contains(bar.title(), text)).findFirst()
                .map(bar -> new SeenBossBar(screen, bar)).orElse(null));
    }

    /**
     * The boss bars on the screen.
     *
     * @since 1.2.0
     */
    public List<BossBar> getBossBars() {
        synchronized (lock) {
            return screen.bossBars.values().stream().<BossBar>map(bar -> new SeenBossBar(screen, bar)).toList();
        }
    }

    /**
     * Waits for a sound whose name has a text. The names changed in 1.9 and in 1.13, so a part that is in all of them,
     * such as {@code levelup}, works in more versions.
     *
     * @since 1.2.0
     */
    public Sound expectSound(String name) {
        Sound found = screen.poll(timeout, () -> {
            Sound heard = findSound(name);
            screen.sounds.remove(heard);
            return heard;
        });
        if (found != null) return found;
        synchronized (lock) {
            throw screen.failure("the sound \"" + name + "\" and heard "
                    + screen.sounds.stream().map(Sound::name).distinct().toList());
        }
    }

    /**
     * Checks that a sound isn't heard in the next half second.
     *
     * @since 1.2.0
     */
    public void expectNoSound(String name) {
        Sound found = screen.poll(A_MOMENT, () -> findSound(name));
        if (found != null) throw new SeanceError(this.name + " heard " + found.name());
    }

    private Sound findSound(String name) {
        return screen.sounds.stream().filter(sound -> sound.name().contains(name)).findFirst().orElse(null);
    }

    /**
     * Forgets the sounds heard until now.
     *
     * @since 1.2.0
     */
    public void clearSounds() {
        synchronized (lock) {
            screen.sounds.clear();
        }
    }

    /**
     * Waits for a name with a text in the list of players, which is shown when tab is pressed.
     *
     * @return the whole name, with what plugins and teams write around it
     * @since 1.2.0
     */
    public String expectTab(String text) {
        return expectLine("the name in the tab", text, () -> screen.playerList);
    }

    /**
     * The names in the list of players, in the order of the game.
     *
     * @since 1.2.0
     */
    public List<String> getTab() {
        synchronized (lock) {
            return screen.playerList.stream().map(Text::plain).toList();
        }
    }

    /**
     * Waits for a text above the list of players.
     *
     * @return the whole text, which can have more than one line
     * @since 1.2.0
     */
    public String expectTabHeader(String text) {
        return expectLine("the header of the tab", text, () -> List.of(screen.playerListHeader));
    }

    /**
     * Waits for a text below the list of players.
     *
     * @return the whole text, which can have more than one line
     * @since 1.2.0
     */
    public String expectTabFooter(String text) {
        return expectLine("the footer of the tab", text, () -> List.of(screen.playerListFooter));
    }

    /**
     * Waits for an item in the inventory whose name has a text.
     */
    public Item expectItem(String text) {
        int slot = findItem(text, 0, screen.inventory.getSize());
        return screen.inventory.getItem(slot);
    }

    /**
     * Holds the item of the hotbar whose name has a text.
     *
     * @since 1.1.0
     */
    public void hold(String text) {
        holdSlot(findItem(text, Screen.HOTBAR, Screen.HOTBAR + HOTBAR_SIZE) - Screen.HOTBAR);
    }

    /**
     * Holds what is in a slot of the hotbar, even if there is nothing.
     *
     * @param slot from 0 to 8
     * @since 1.1.0
     */
    public void holdSlot(int slot) {
        synchronized (lock) {
            screen.heldSlot = slot;
        }
        act(() -> client.hands().hold(slot));
    }

    private Item heldItem() {
        synchronized (lock) {
            return screen.inventory.getItem(Screen.HOTBAR + screen.heldSlot);
        }
    }

    /**
     * Holds the item of the hotbar whose name has a text and right-clicks with it.
     */
    public void useItem(String text) {
        hold(text);
        useItem();
    }

    /**
     * Right-clicks with the item in the hand.
     *
     * @since 1.1.0
     */
    public void useItem() {
        act(() -> client.hands().use(heldItem()));
    }

    /**
     * Holds the item of the hotbar whose name has a text and throws one on the ground.
     *
     * @since 1.1.0
     */
    public void dropItem(String text) {
        hold(text);
        act(client.hands()::dropItem);
    }

    private int findItem(String text, int from, int to) {
        return screen.await("the item \"" + text + "\"", () -> {
            for (int slot = from; slot < to; slot++) {
                if (screen.inventory.getItem(slot).hasName(text)) return slot;
            }
            return null;
        });
    }

    /**
     * The inventory of the player as a menu, to click its slots. The hotbar goes from 36 to 44, and the armor from 5 to 8.
     *
     * @since 1.1.0
     */
    public Menu openInventory() {
        return screen.inventory;
    }

    /**
     * The items carried by the player, without empty slots.
     */
    public List<Item> getInventory() {
        synchronized (lock) {
            return IntStream.range(0, screen.inventory.getSize()).mapToObj(screen.inventory::getItem)
                    .filter(item -> !item.isEmpty()).toList();
        }
    }

    public float getHealth() {
        synchronized (lock) {
            return screen.health;
        }
    }

    /**
     * The food of the player, from 0 to 20.
     *
     * @since 1.2.0
     */
    public int getFood() {
        synchronized (lock) {
            return screen.food;
        }
    }

    /**
     * Waits to have this much food.
     *
     * @since 1.2.0
     */
    public void expectFood(int food) {
        screen.await("to have " + food + " of food", () -> screen.food == food ? true : null);
    }

    /**
     * The number above the experience bar.
     *
     * @since 1.2.0
     */
    public int getLevel() {
        synchronized (lock) {
            return screen.level;
        }
    }

    /**
     * Waits to be in a level of experience.
     *
     * @since 1.2.0
     */
    public void expectLevel(int level) {
        screen.await("to be in the level " + level, () -> screen.level == level ? true : null);
    }

    /**
     * How full the experience bar is, from 0 to 1.
     *
     * @since 1.2.0
     */
    public float getExperience() {
        synchronized (lock) {
            return screen.experience;
        }
    }

    /**
     * The game mode, which the server tells a little after the player joins.
     *
     * @since 1.2.0
     */
    public GameMode getGameMode() {
        return screen.await("to know its game mode", () -> screen.gameMode);
    }

    /**
     * Waits to be in a game mode.
     *
     * @since 1.2.0
     */
    public void expectGameMode(GameMode gameMode) {
        screen.await("to be in " + gameMode, () -> screen.gameMode == gameMode ? true : null);
    }

    /**
     * Waits for an effect of a potion.
     *
     * @param name as in the commands of the new versions, such as {@code speed} and {@code night_vision}
     * @since 1.2.0
     */
    public Effect expectEffect(String name) {
        return screen.await("the effect " + name, () -> findEffect(name));
    }

    /**
     * Waits for an effect to end or be removed.
     *
     * @since 1.2.0
     */
    public void expectEffectEnd(String name) {
        screen.await("the effect " + name + " to end", () -> findEffect(name) == null ? true : null);
    }

    private Effect findEffect(String name) {
        return screen.effects.stream().filter(effect -> effect.name().equals(name)).findFirst().orElse(null);
    }

    /**
     * The effects that the player has now.
     *
     * @since 1.2.0
     */
    public List<Effect> getEffects() {
        synchronized (lock) {
            return screen.effects;
        }
    }

    /**
     * Comes back after dying. The message of the death can arrive before the death itself, so this waits for it.
     */
    public void respawn() {
        screen.await("to die", () -> screen.died ? true : null);
        synchronized (lock) {
            screen.died = false;
        }
        act(client::respawn);
        screen.await("to respawn", () -> screen.health > 0 ? true : null);
    }

    public double getX() {
        synchronized (lock) {
            return screen.position.x();
        }
    }

    public double getY() {
        synchronized (lock) {
            return screen.position.y();
        }
    }

    public double getZ() {
        synchronized (lock) {
            return screen.position.z();
        }
    }

    /**
     * Walks in a straight line and waits for the end. The player doesn't know the blocks of the world, so it doesn't go
     * around them or fall: the height has to be given.
     *
     * @return whether the player arrived. If not, the server moved it before, because of a wall, a portal or a plugin
     * @since 1.1.0
     */
    public boolean walkTo(double x, double y, double z) {
        double distance;
        synchronized (lock) {
            distance = distanceTo(x, y, z);
            screen.arrived = null;
        }
        act(() -> client.walkTo(x, y, z));
        Duration walk = timeout.plusMillis((long) (distance / client.getSpeed() * 1000));
        return screen.await("to walk to " + place(x, y, z), walk, () -> screen.arrived);
    }

    /**
     * Holds the key to sneak. The player walks slower until {@link #stopSneaking()} or until it respawns.
     *
     * @since 1.2.0
     */
    public void sneak() {
        act(() -> client.sneak(true));
    }

    /**
     * @since 1.2.0
     */
    public void stopSneaking() {
        act(() -> client.sneak(false));
    }

    /**
     * Starts to sprint. The player walks faster until {@link #stopSprinting()} or until it respawns.
     *
     * @since 1.2.0
     */
    public void sprint() {
        act(() -> client.sprint(true));
    }

    /**
     * @since 1.2.0
     */
    public void stopSprinting() {
        act(() -> client.sprint(false));
    }

    /**
     * Jumps in the place and waits to be on the ground again, at the same height.
     *
     * @return whether the player came down by itself. If not, the server moved it before
     * @since 1.2.0
     */
    public boolean jump() {
        synchronized (lock) {
            screen.landed = null;
        }
        act(client::jump);
        return screen.await("to jump", () -> screen.landed);
    }

    /**
     * Turns the head.
     *
     * @param yaw   0 is south and 90 is west
     * @param pitch from -90, which is up, to 90
     * @since 1.1.0
     */
    public void look(float yaw, float pitch) {
        act(() -> client.look(yaw, pitch));
    }

    /**
     * Turns the head to a point of the world.
     *
     * @since 1.1.0
     */
    public void lookAt(double x, double y, double z) {
        act(() -> client.lookAt(x, y, z));
    }

    /**
     * Waits to be less than a block away from a place, such as after a teleport.
     *
     * @since 1.1.0
     */
    public void expectAt(double x, double y, double z) {
        screen.await("to be at " + place(x, y, z) + ", from " + place(getX(), getY(), getZ()), () -> distanceTo(x, y, z) < 1 ? true : null);
    }

    private double distanceTo(double x, double y, double z) {
        return distance(screen.position.x() - x, screen.position.y() - y, screen.position.z() - z);
    }

    private static double distance(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static String place(double x, double y, double z) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", x, y, z);
    }

    /**
     * Waits to see a player, mob, NPC or hologram whose name has a text. The whole name comes first, and then who is
     * closer.
     *
     * @since 1.1.0
     */
    public Entity expectEntity(String text) {
        return screen.await("to see \"" + text + "\"", () -> screen.entities.values().stream()
                .filter(entity -> ColoredText.contains(entity.name(), text))
                .min(Comparator.<EntityState, Boolean>comparing(entity -> !Text.plain(entity.name()).equals(Text.plain(text)))
                        .thenComparing(entity -> distanceTo(entity.x(), entity.y(), entity.z())))
                .map(this::seen).orElse(null));
    }

    /**
     * Waits to see something less than a block away from a place, for entities without a name.
     *
     * @since 1.1.0
     */
    public Entity expectEntityAt(double x, double y, double z) {
        return screen.await("to see an entity at " + place(x, y, z), () -> screen.entities.values().stream()
                .filter(entity -> distance(entity.x() - x, entity.y() - y, entity.z() - z) < 1)
                .min(Comparator.comparing(entity -> distance(entity.x() - x, entity.y() - y, entity.z() - z)))
                .map(this::seen).orElse(null));
    }

    /**
     * Everything the player sees, except itself.
     *
     * @since 1.1.0
     */
    public List<Entity> getEntities() {
        synchronized (lock) {
            return screen.entities.values().stream().map(this::seen).toList();
        }
    }

    private Entity seen(EntityState state) {
        return new SeenEntity(this, screen, state);
    }

    void attack(EntityState entity) {
        lookAt(entity.x(), entity.y() + 1, entity.z());
        act(() -> client.hands().attack(entity.id()));
    }

    void interact(EntityState entity) {
        lookAt(entity.x(), entity.y() + 1, entity.z());
        act(() -> client.hands().interact(entity.id()));
    }

    /**
     * Breaks a block with the item in the hand. This doesn't wait: the server takes the time that the block needs.
     *
     * @see #expectBroken(int, int, int)
     * @since 1.1.0
     */
    public void breakBlock(int x, int y, int z) {
        BlockPosition block = touch(x, y, z);
        act(() -> client.hands().breakBlock(block, BlockFace.UP));
    }

    /**
     * Left-clicks a block without breaking it. In the creative mode it breaks anyway.
     *
     * @since 1.1.0
     */
    public void hitBlock(int x, int y, int z) {
        BlockPosition block = touch(x, y, z);
        act(() -> client.hands().hitBlock(block, BlockFace.UP));
    }

    /**
     * Right-clicks the top of a block with the item in the hand.
     *
     * @since 1.1.0
     */
    public void clickBlock(int x, int y, int z) {
        clickBlock(x, y, z, BlockFace.UP);
    }

    /**
     * Right-clicks a side of a block with the item in the hand. If the item is a block, it is placed on that side.
     *
     * @since 1.1.0
     */
    public void clickBlock(int x, int y, int z, BlockFace face) {
        BlockPosition block = touch(x, y, z);
        act(() -> client.hands().useOn(block, face, heldItem()));
    }

    /**
     * Places the item of the hotbar whose name has a text, on top of the block that is below.
     *
     * @see #expectPlaced(int, int, int)
     * @since 1.1.0
     */
    public void placeBlock(String text, int x, int y, int z) {
        hold(text);
        synchronized (lock) {
            screen.blocks.remove(new BlockPosition(x, y, z));
        }
        clickBlock(x, y - 1, z);
    }

    /**
     * Looks at a block and forgets what happened to it before.
     */
    private BlockPosition touch(int x, int y, int z) {
        BlockPosition block = new BlockPosition(x, y, z);
        synchronized (lock) {
            screen.blocks.remove(block);
        }
        lookAt(x + 0.5, y + 0.5, z + 0.5);
        return block;
    }

    /**
     * Waits for a block to become air and stay like that.
     *
     * @since 1.1.0
     */
    public void expectBroken(int x, int y, int z) {
        BlockPosition block = new BlockPosition(x, y, z);
        do {
            screen.await("the block at " + block + " to be broken", () -> isAir(block, true));
        } while (screen.poll(REFUSAL, () -> isAir(block, false)) != null);
    }

    /**
     * Checks that a block is still there after half a second. Harder blocks need more time than that to break.
     *
     * @since 1.1.0
     */
    public void expectNotBroken(int x, int y, int z) {
        BlockPosition block = new BlockPosition(x, y, z);
        screen.poll(A_MOMENT, () -> screen.kicked);
        synchronized (lock) {
            if (isAir(block, true) != null) throw new SeanceError(name + " broke the block at " + block);
        }
    }

    /**
     * Waits for a block to appear.
     *
     * @since 1.1.0
     */
    public void expectPlaced(int x, int y, int z) {
        BlockPosition block = new BlockPosition(x, y, z);
        screen.await("a block to be placed at " + block, () -> isAir(block, false));
    }

    /**
     * Checks that a block doesn't appear in the next half second.
     *
     * @since 1.1.0
     */
    public void expectNotPlaced(int x, int y, int z) {
        BlockPosition block = new BlockPosition(x, y, z);
        if (screen.poll(A_MOMENT, () -> isAir(block, false)) != null) throw new SeanceError(name + " placed a block at " + block);
    }

    /**
     * @return {@code true} if the last change of the block is the wanted one, or {@code null}
     */
    private Boolean isAir(BlockPosition block, boolean wanted) {
        Integer state = screen.blocks.get(block);
        return state != null && (state == 0) == wanted ? true : null;
    }

    /**
     * Waits to be disconnected by the server.
     *
     * @return the reason
     */
    public String expectKick() {
        String reason = screen.poll(timeout, () -> screen.kicked);
        if (reason == null) throw screen.failure("to be kicked");
        return reason;
    }

    public boolean isOnline() {
        synchronized (lock) {
            return screen.kicked == null;
        }
    }

    void clickMenu(OpenMenu clicked, int slot, int button, Click click) {
        synchronized (lock) {
            requireOpen(clicked);
            screen.clickAnswered = false;
        }
        act(() -> client.windows().click(clicked.window(), slot, button, click));
        if (!client.windows().areClicksAnswered()) return;
        screen.poll(A_MOMENT, () -> screen.clickAnswered || !clicked.open || screen.kicked != null ? true : null);
    }

    void rename(OpenMenu anvil, String text) {
        synchronized (lock) {
            requireOpen(anvil);
        }
        act(() -> client.windows().rename(text));
    }

    private void requireOpen(OpenMenu menu) {
        if (!menu.open) throw new SeanceError("The menu \"" + menu.getTitle() + "\" of " + name + " is closed");
    }

    void closeMenu(OpenMenu closed) {
        synchronized (lock) {
            if (!closed.open) return;
            closed.open = closed == screen.inventory;
            if (screen.menu == closed) screen.menu = null;
            screen.cursor = OpenMenu.NOTHING;
        }
        act(() -> client.windows().close(closed.window()));
    }

    /**
     * Does something after the last teleport is answered, because the server ignores what comes before.
     */
    private void act(Runnable action) {
        screen.poll(timeout, () -> screen.kicked != null || !client.isBeingMoved() ? true : null);
        synchronized (lock) {
            if (screen.kicked != null) throw new SeanceError(name + " is not online: " + screen.kicked);
        }
        action.run();
    }

    /**
     * Everything the player saw, in order.
     */
    public List<String> getHistory() {
        synchronized (lock) {
            return List.copyOf(screen.history);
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
