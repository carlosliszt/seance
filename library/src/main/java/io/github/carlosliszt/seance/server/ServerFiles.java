/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.server;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The folder of a server.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ServerFiles {

    private static final String MARKER = ".seance";

    /**
     * Folders where servers keep what they download or build on the first start.
     */
    private static final List<String> BUILT = List.of("cache", "versions", "libraries", "bundler");

    private final Path directory;
    private final Path cache;

    ServerFiles(Path directory, Path jar, Path caches) throws IOException {
        this.directory = directory;
        cache = caches.resolve(hash(jar));
    }

    Path getDirectory() {
        return directory;
    }

    /**
     * Creates the folder again with everything the server needs.
     *
     * @return the port of the server
     */
    int prepare(List<Path> plugins, Map<String, Object> files, Map<String, String> properties, boolean forwarding)
            throws IOException {
        clean();
        Files.createDirectories(directory.resolve("plugins"));
        Files.createFile(directory.resolve(MARKER));
        for (String name : BUILT) {
            if (Files.isDirectory(cache.resolve(name))) copy(cache.resolve(name), directory.resolve(name));
        }

        int port = freePort();
        Map<String, String> lines = new LinkedHashMap<>();
        lines.put("server-ip", "127.0.0.1");
        lines.put("online-mode", "false");
        lines.put("level-type", "FLAT");
        lines.put("generate-structures", "false");
        lines.put("spawn-monsters", "false");
        lines.put("spawn-animals", "false");
        lines.put("spawn-npcs", "false");
        lines.put("spawn-protection", "0");
        lines.put("allow-nether", "false");
        lines.put("view-distance", "3");
        lines.put("allow-flight", "true");
        lines.put("snooper-enabled", "false");
        lines.put("white-list", "false");
        lines.put("enforce-secure-profile", "false");
        lines.put("pause-when-empty-seconds", "-1");
        lines.putAll(properties);
        lines.put("server-port", String.valueOf(port));

        write("server.properties", lines.entrySet().stream().map(line -> line.getKey() + "=" + line.getValue())
                .collect(Collectors.joining("\n")));
        write("eula.txt", "eula=true");
        write("bukkit.yml", "settings:\n  allow-end: false\n  connection-throttle: -1\n");
        // Without the version, Paper 26.4 converts the file as an old one and turns BungeeCord off
        write("spigot.yml", "config-version: 12\nsettings:\n  bungeecord: " + forwarding + "\ncommands:\n  spam-exclusions:\n  - /\n");

        for (Path plugin : plugins) {
            if (!Files.isRegularFile(plugin)) throw new IllegalStateException("There is no plugin at " + plugin.toAbsolutePath());
            copy(plugin, directory.resolve("plugins").resolve(plugin.getFileName()));
        }
        for (Map.Entry<String, Object> file : files.entrySet()) {
            Path target = directory.resolve(file.getKey()).normalize();
            if (!target.startsWith(directory)) throw new IllegalArgumentException(file.getKey() + " is outside the server");
            Files.createDirectories(target.getParent());
            if (file.getValue() instanceof Path source) copy(source, target);
            else Files.write(target, (byte[]) file.getValue());
        }
        return port;
    }

    /**
     * Keeps what the first start downloaded or built, to make the next ones faster.
     */
    void keepCache() throws IOException {
        for (String name : BUILT) {
            Path built = directory.resolve(name);
            Path kept = cache.resolve(name);
            if (!Files.isDirectory(built) || Files.exists(kept)) continue;
            Files.createDirectories(cache);
            Path copy = Files.createTempDirectory(cache, name);
            copy(built, copy);
            try {
                Files.move(copy, kept);
            } catch (IOException exception) {
                // Another server kept it first
                delete(copy);
            }
        }
    }

    /**
     * Notes which process uses the folder, to stop it later if the tests are killed before they can do it.
     */
    void setOwner(ProcessHandle process) throws IOException {
        Files.writeString(directory.resolve(MARKER), identify(process));
    }

    private static String identify(ProcessHandle process) {
        return process.pid() + " " + process.info().startInstant().map(String::valueOf).orElse("");
    }

    private void stopOwner() throws IOException {
        String owner = Files.readString(directory.resolve(MARKER));
        if (owner.isEmpty()) return;
        ProcessHandle process = ProcessHandle.of(Long.parseLong(owner.substring(0, owner.indexOf(' ')))).orElse(null);
        if (process == null || !identify(process).equals(owner)) return;
        process.destroyForcibly();
        try {
            process.onExit().get(10, TimeUnit.SECONDS);
        } catch (Exception exception) {
            throw new IOException("The last server in " + directory + " is still running", exception);
        }
    }

    private void write(String name, String content) throws IOException {
        Files.writeString(directory.resolve(name), content + "\n");
    }

    /**
     * Deletes the last run. A folder that was not created here is never deleted.
     */
    private void clean() throws IOException {
        if (!Files.exists(directory)) return;
        try (Stream<Path> content = Files.list(directory)) {
            if (content.findAny().isEmpty()) return;
        }
        if (!Files.exists(directory.resolve(MARKER))) {
            throw new IllegalStateException(directory + " has files that are not from a test server");
        }
        stopOwner();
        List<Path> old;
        try (Stream<Path> tree = Files.walk(directory)) {
            old = tree.sorted(Comparator.reverseOrder()).filter(path -> !path.equals(directory.resolve(MARKER))).toList();
        }
        for (Path path : old) {
            if (!path.equals(directory)) Files.delete(path);
        }
        Files.delete(directory.resolve(MARKER));
    }

    private static void delete(Path folder) throws IOException {
        List<Path> tree;
        try (Stream<Path> paths = Files.walk(folder)) {
            tree = paths.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path path : tree) Files.delete(path);
    }

    private static void copy(Path source, Path target) throws IOException {
        List<Path> tree;
        try (Stream<Path> paths = Files.walk(source)) {
            tree = paths.toList();
        }
        for (Path path : tree) {
            Path copy = target.resolve(source.relativize(path).toString());
            if (Files.isDirectory(path)) {
                Files.createDirectories(copy);
            } else {
                Files.createDirectories(copy.getParent());
                Files.copy(path, copy, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    private static String hash(Path jar) throws IOException {
        try (InputStream in = Files.newInputStream(jar)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] block = new byte[1 << 16];
            for (int read; (read = in.read(block)) > 0; ) digest.update(block, 0, read);
            return HexFormat.of().formatHex(digest.digest(), 0, 8);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
