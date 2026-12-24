/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.server;

import io.github.carlosliszt.seance.client.GameClient;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.StatusPing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Prepares a {@link TestServer}.
 *
 * <p>The server jar, its Java and the acceptance of the EULA can come from the system properties {@code seance.server},
 * {@code seance.java} and {@code seance.eula}, or from {@code SEANCE_SERVER}, {@code SEANCE_JAVA} and
 * {@code SEANCE_EULA}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class ServerBuilder {

    private final List<Path> plugins = new ArrayList<>();
    private final Map<String, Object> files = new LinkedHashMap<>();
    private final Map<String, String> properties = new LinkedHashMap<>();
    private final Map<String, String> environment = new LinkedHashMap<>();
    private final List<String> jvmArguments = new ArrayList<>();
    private String jar = setting("server");
    private String java = setting("java");
    private boolean eula = Boolean.parseBoolean(setting("eula"));
    private Path directory = Path.of("build", "seance", "server");
    private Duration startTimeout = Duration.ofSeconds(90);
    private Duration timeout = Duration.ofSeconds(5);
    private boolean forwarding;

    ServerBuilder() {
    }

    /**
     * Value of a setting, or {@code null}.
     */
    public static String setting(String name) {
        String value = System.getProperty("seance." + name);
        return value != null ? value : System.getenv("SEANCE_" + name.toUpperCase());
    }

    public ServerBuilder jar(Path jar) {
        this.jar = jar.toString();
        return this;
    }

    /**
     * Java used by the server, which can be different from the one running the tests.
     *
     * @param java the installation folder or the executable
     */
    public ServerBuilder java(Path java) {
        this.java = java.toString();
        return this;
    }

    /**
     * Says that you accept the <a href="https://aka.ms/MinecraftEULA">Minecraft EULA</a>. Without it servers don't start.
     */
    public ServerBuilder acceptEula() {
        eula = true;
        return this;
    }

    public ServerBuilder plugin(Path plugin) {
        plugins.add(plugin);
        return this;
    }

    /**
     * Writes a file before the server starts.
     *
     * @param path relative to the folder of the server
     */
    public ServerBuilder file(String path, String content) {
        files.put(path, content.getBytes(StandardCharsets.UTF_8));
        return this;
    }

    /**
     * Copies a file or a folder before the server starts.
     */
    public ServerBuilder copy(Path source, String path) {
        files.put(path, source);
        return this;
    }

    /**
     * Changes a line of {@code server.properties}.
     */
    public ServerBuilder property(String name, String value) {
        properties.put(name, value);
        return this;
    }

    public ServerBuilder environment(String name, String value) {
        environment.put(name, value);
        return this;
    }

    public ServerBuilder jvmArguments(String... arguments) {
        jvmArguments.addAll(List.of(arguments));
        return this;
    }

    /**
     * Folder of the server. It is emptied on each start and kept afterwards, with the logs.
     */
    public ServerBuilder directory(Path directory) {
        this.directory = directory;
        return this;
    }

    /**
     * Longest wait for the server to start.
     */
    public ServerBuilder startTimeout(Duration timeout) {
        startTimeout = timeout;
        return this;
    }

    /**
     * Longest wait of the {@code expect} methods.
     */
    public ServerBuilder timeout(Duration timeout) {
        this.timeout = timeout;
        return this;
    }

    /**
     * Players join as if they came from a BungeeCord proxy.
     */
    public ServerBuilder behindBungeeCord() {
        forwarding = true;
        return this;
    }

    public TestServer start() {
        if (jar == null) throw new IllegalStateException("Set seance.server to the jar of the server");
        if (!eula) throw new IllegalStateException("Set seance.eula to true if you accept https://aka.ms/MinecraftEULA");
        Path server = Path.of(jar).toAbsolutePath();
        if (!Files.isRegularFile(server)) throw new IllegalStateException("There is no server at " + server);
        try {
            ServerFiles folder = new ServerFiles(directory.toAbsolutePath(), server,
                    Path.of(System.getProperty("user.home"), ".seance"));
            int port = folder.prepare(plugins, files, properties, forwarding);
            ServerVersion version;
            ServerProcess process = new ServerProcess(folder.getDirectory(), port, command(server), environment);
            try {
                folder.setOwner(process.getHandle());
                process.awaitStart(startTimeout);
                version = StatusPing.ping(port, (int) timeout.toMillis());
                if (!version.isSupported()) throw new IllegalStateException("There is no support for " + version + ". Use a server from 1.8 to 26.4.1");
            } catch (Throwable error) {
                process.close();
                throw error;
            }
            folder.keepCache();
            return new TestServer(process, version, timeout, forwarding);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not start the server", exception);
        }
    }

    private List<String> command(Path server) {
        List<String> command = new ArrayList<>();
        Path home = Path.of(java == null ? System.getProperty("java.home") : java);
        command.add((Files.isDirectory(home) ? home.resolve("bin").resolve("java") : home).toString());
        command.add("-Xmx1G");
        command.add("-Dfile.encoding=UTF-8");
        command.add("-Djline.terminal=jline.UnsupportedTerminal");
        command.add("-Dterminal.jline=false");
        // Old builds wait 20 seconds before starting without it
        command.add("-DIReallyKnowWhatIAmDoingISwear=true");
        command.addAll(jvmArguments);
        command.addAll(List.of("-jar", server.toString(), "nogui"));
        return command;
    }

    static String forwardedAddress(String name) {
        return String.join("\0", "127.0.0.1", "127.0.0.1", GameClient.offlineId(name).toString().replace("-", ""));
    }
}
