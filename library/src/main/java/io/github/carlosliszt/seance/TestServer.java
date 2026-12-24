/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance;

import io.github.carlosliszt.seance.internal.ServerProcess;

import java.nio.file.Path;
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
    private final Duration timeout;
    private final boolean forwarding;
    private final List<TestPlayer> players = new ArrayList<>();
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "seance-ticker");
        thread.setDaemon(true);
        return thread;
    });

    TestServer(ServerProcess process, Duration timeout, boolean forwarding) {
        this.process = process;
        this.timeout = timeout;
        this.forwarding = forwarding;
        ticker.scheduleAtFixedRate(() -> getPlayers().forEach(TestPlayer::tick), 50, 50, TimeUnit.MILLISECONDS);
    }

    public static ServerBuilder builder() {
        return new ServerBuilder();
    }

    /**
     * Connects a player and waits for it to be in the world.
     */
    public TestPlayer join(String name) {
        TestPlayer player = new TestPlayer(name, process.getPort(), timeout);
        player.join(process.getPort(), forwarding ? ServerBuilder.forwardedAddress(name) : "127.0.0.1");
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
        expectLog("Opped " + player.getName());
    }

    /**
     * Waits for a line of the console that has a text. Each line is returned only once.
     */
    public String expectLog(String text) {
        return process.expect(text, timeout);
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
