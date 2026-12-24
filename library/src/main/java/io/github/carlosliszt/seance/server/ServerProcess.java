/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.server;

import io.github.carlosliszt.seance.SeanceError;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * The process of a server and its console.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ServerProcess implements AutoCloseable {

    private static final int LAST_LINES = 40;

    private final Path directory;
    private final int port;
    private final Process process;
    private final Writer input;
    private final Thread hook;
    private final List<String> lines = new ArrayList<>();
    private final List<String> unseen = new ArrayList<>();
    private boolean ended;

    ServerProcess(Path directory, int port, List<String> command, Map<String, String> environment) throws IOException {
        this.directory = directory;
        this.port = port;
        ProcessBuilder builder = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true);
        builder.environment().putAll(environment);
        process = builder.start();
        input = new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8);
        hook = new Thread(process::destroyForcibly);
        Runtime.getRuntime().addShutdownHook(hook);

        Thread reader = new Thread(this::read, "seance-console");
        reader.setDaemon(true);
        reader.start();
    }

    private void read() {
        try (BufferedReader output = process.inputReader(StandardCharsets.UTF_8);
             Writer log = Files.newBufferedWriter(directory.resolve("console.log"))) {
            for (String line; (line = output.readLine()) != null; ) {
                log.write(line + "\n");
                log.flush();
                synchronized (lines) {
                    lines.add(line);
                    unseen.add(line);
                    lines.notifyAll();
                }
            }
        } catch (IOException ignored) {
            // The process ended
        }
        synchronized (lines) {
            ended = true;
            lines.notifyAll();
        }
    }

    /**
     * Waits for the server to run commands. Old versions write "Done" before they know their own version or let players
     * in, which takes long on a busy computer.
     */
    void awaitStart(Duration timeout) {
        long end = System.nanoTime() + timeout.toNanos();
        expect(timeout, "Done (");
        write("minecraft:list");
        expect(Duration.ofNanos(end - System.nanoTime()), "players online");
    }

    /**
     * Forgets the lines that nobody waited for.
     */
    void skipLines() {
        synchronized (lines) {
            unseen.clear();
        }
    }

    String expect(Duration timeout, String... texts) {
        long end = System.nanoTime() + timeout.toNanos();
        synchronized (lines) {
            while (true) {
                for (String line : unseen) {
                    if (Arrays.stream(texts).noneMatch(line::contains)) continue;
                    unseen.remove(line);
                    return line;
                }
                long left = end - System.nanoTime();
                if (ended || left <= 0) {
                    throw new SeanceError((ended ? "The server stopped" : "The server took too long") + " before \"" + texts[0]
                            + "\". Its files are in " + directory + "\n"
                            + String.join("\n", lines.subList(Math.max(0, lines.size() - LAST_LINES), lines.size())));
                }
                try {
                    lines.wait(left / 1_000_000 + 1);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new SeanceError("Interrupted while waiting for \"" + texts[0] + "\"");
                }
            }
        }
    }

    void write(String command) {
        try {
            input.write(command + "\n");
            input.flush();
        } catch (IOException exception) {
            throw new UncheckedIOException("The server is not running", exception);
        }
    }

    ProcessHandle getHandle() {
        return process.toHandle();
    }

    Path getDirectory() {
        return directory;
    }

    int getPort() {
        return port;
    }

    /**
     * Stops the server, by force if it doesn't stop in 20 seconds.
     */
    @Override
    public void close() {
        try {
            if (process.isAlive()) write("stop");
        } catch (UncheckedIOException ignored) {
            // It stopped in the meantime
        }
        try {
            if (!process.waitFor(20, TimeUnit.SECONDS)) process.destroyForcibly().waitFor();
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        }
        try {
            Runtime.getRuntime().removeShutdownHook(hook);
        } catch (IllegalStateException ignored) {
            // The hook is already running
        }
    }
}
