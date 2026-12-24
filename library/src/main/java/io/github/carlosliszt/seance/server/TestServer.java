/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.server;

import io.github.carlosliszt.seance.player.TestPlayer;
import io.github.carlosliszt.seance.protocol.ServerVersion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * A server running for the tests, on this computer and only reachable from it.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class TestServer implements AutoCloseable {

    private final ServerProcess process;
    private final ServerVersion version;
    private final Duration timeout;
    private final boolean forwarding;
    private final List<TestPlayer> players = new ArrayList<>();
    private final List<TestPlayer> seen = new ArrayList<>();
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "seance-ticker");
        thread.setDaemon(true);
        return thread;
    });

    TestServer(ServerProcess process, ServerVersion version, Duration timeout, boolean forwarding) {
        this.process = process;
        this.version = version;
        this.timeout = timeout;
        this.forwarding = forwarding;
        ticker.scheduleAtFixedRate(this::tick, 50, 50, TimeUnit.MILLISECONDS);
    }

    /**
     * Also counts for who is still joining, since the first position is answered in a tick.
     */
    private void tick() {
        List<TestPlayer> ticked;
        synchronized (players) {
            ticked = List.copyOf(seen);
        }
        ticked.forEach(TestPlayer::tick);
    }

    public static ServerBuilder builder() {
        return new ServerBuilder();
    }

    /**
     * Connects a player and waits for it to be in the world.
     */
    public TestPlayer join(String name) {
        String address = forwarding ? ServerBuilder.forwardedAddress(name) : "127.0.0.1";
        TestPlayer player = TestPlayer.join(name, address, process.getPort(), version, timeout, joining -> {
            synchronized (players) {
                seen.add(joining);
            }
        });
        synchronized (players) {
            players.add(player);
        }
        return player;
    }

    /**
     * Everyone who joined and didn't leave.
     */
    public List<TestPlayer> getPlayers() {
        synchronized (players) {
            players.removeIf(player -> !player.isOnline());
            return List.copyOf(players);
        }
    }

    /**
     * Disconnects everyone. Done after each test when used with JUnit.
     */
    public void leaveAll() {
        getPlayers().forEach(TestPlayer::close);
        synchronized (players) {
            seen.clear();
        }
    }

    /**
     * Writes a file with everything each player saw since the last {@link #leaveAll()}, including who already left. A
     * player who joined again continues in the same file.
     */
    public void saveHistory(Path folder) throws IOException {
        List<TestPlayer> everyone;
        synchronized (players) {
            everyone = List.copyOf(seen);
        }
        Files.createDirectories(folder);
        for (TestPlayer player : everyone) Files.deleteIfExists(folder.resolve(player.getName() + ".txt"));
        for (TestPlayer player : everyone) {
            Files.write(folder.resolve(player.getName() + ".txt"), player.getHistory(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
    }

    /**
     * Runs a command on the console.
     */
    public void console(String command) {
        process.write(command);
    }

    /**
     * Makes a player an operator and waits for it to happen.
     */
    public void op(TestPlayer player) {
        console("op " + player.getName());
        process.expect(timeout, "Opped " + player.getName(), "Made " + player.getName() + " a server operator");
    }

    /**
     * Waits for a line of the console that has a text. Each line is returned only once.
     */
    public String expectLog(String text) {
        return process.expect(timeout, text);
    }

    /**
     * Ignores what the console has written until now, so that {@link #expectLog} only finds new lines.
     *
     * @since 1.2.0
     */
    public void clearLog() {
        process.skipLines();
    }

    /**
     * The version that the server says it is, with the number of its protocol.
     */
    public ServerVersion getVersion() {
        return version;
    }

    public Path getDirectory() {
        return process.getDirectory();
    }

    public int getPort() {
        return process.getPort();
    }

    @Override
    public void close() {
        leaveAll();
        ticker.shutdownNow();
        process.close();
    }
}
