/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.server;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The folder of a server, which is deleted on each start.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class ServerFilesTest {

    @TempDir
    Path root;
    private Path server;
    private ServerFiles files;
    private Process process;

    @BeforeEach
    void prepareFolder() throws IOException {
        Path jar = Files.writeString(root.resolve("server.jar"), "not a server");
        server = root.resolve("server");
        files = new ServerFiles(server, jar, root.resolve("cache"));
    }

    @AfterEach
    void stopProcess() {
        if (process != null) process.destroyForcibly();
    }

    @Test
    void deletesTheLastRun() throws IOException {
        prepare(Map.of());
        Files.createDirectories(server.resolve("world/region"));
        Files.writeString(server.resolve("world/region/r.0.0.mca"), "old");

        prepare(Map.of());
        assertFalse(Files.exists(server.resolve("world")));
        assertTrue(Files.exists(server.resolve("server.properties")));
    }

    @Test
    void neverDeletesAFolderItDidNotCreate() throws IOException {
        Files.createDirectories(server);
        Path file = Files.writeString(server.resolve("important.txt"), "mine");

        assertThrows(IllegalStateException.class, () -> prepare(Map.of()));
        assertEquals("mine", Files.readString(file));
    }

    @Test
    void doesNotWriteOutsideTheFolder() {
        assertThrows(IllegalArgumentException.class, () -> prepare(Map.of("../outside.txt", new byte[0])));
        assertFalse(Files.exists(root.resolve("outside.txt")));
    }

    @Test
    void turnsBungeeCordOnWhenAsked() throws IOException {
        files.prepare(List.of(), Map.of(), Map.of(), true);
        assertTrue(Files.readString(server.resolve("spigot.yml")).contains("bungeecord: true"));
    }

    @Test
    void keepsWhatTheFirstStartBuilt() throws IOException {
        prepare(Map.of());
        Files.createDirectories(server.resolve("versions/1.21"));
        Files.writeString(server.resolve("versions/1.21/server.jar"), "built");
        files.keepCache();

        prepare(Map.of());
        assertEquals("built", Files.readString(server.resolve("versions/1.21/server.jar")));
    }

    @Test
    void stopsAServerLeftRunning() throws Exception {
        prepare(Map.of());
        process = sleeper();
        files.setOwner(process.toHandle());

        prepare(Map.of());
        assertTrue(process.waitFor(5, TimeUnit.SECONDS));
    }

    @Test
    void doesNotStopAnotherProcessWithTheSameNumber() throws Exception {
        prepare(Map.of());
        process = sleeper();
        Files.writeString(server.resolve(".seance"), process.pid() + " 2001-01-01T00:00:00Z");

        prepare(Map.of());
        assertTrue(process.isAlive());
    }

    private void prepare(Map<String, Object> content) throws IOException {
        files.prepare(List.of(), content, Map.of(), false);
    }

    private static Process sleeper() throws IOException {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        return new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), Sleeper.class.getName()).start();
    }

    /**
     * A process that waits to be stopped.
     */
    static final class Sleeper {

        public static void main(String[] args) throws InterruptedException {
            Thread.sleep(60_000);
        }
    }
}
