/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.junit;

import io.github.carlosliszt.seance.server.ServerBuilder;
import io.github.carlosliszt.seance.server.TestServer;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ExtensionContext.Store.CloseableResource;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * Runs the server of a test class. Use {@link PluginTest}, or register it in a static field to change how the server is
 * prepared:
 *
 * <pre>{@code
 * @RegisterExtension
 * static final SeanceExtension SERVER = SeanceExtension.with(server -> server.plugin(jar).file("plugins/Clans/config.yml", config));
 * }</pre>
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class SeanceExtension implements ExecutionCondition, BeforeAllCallback, AfterEachCallback, AfterAllCallback,
        ParameterResolver {

    private static final Namespace NAMESPACE = Namespace.create(SeanceExtension.class);

    /**
     * A server that is stopped by JUnit after the last class.
     *
     * @param origin what the server was prepared with, which has to be the same in every class
     */
    private record Shared(TestServer server, Object origin) implements CloseableResource {

        @Override
        public void close() {
            server.close();
        }
    }

    private final String name;
    private final Consumer<ServerBuilder> setup;
    private boolean shared;
    private TestServer server;

    public SeanceExtension() {
        this("", null);
    }

    private SeanceExtension(String name, Consumer<ServerBuilder> setup) {
        this.name = name;
        this.setup = setup;
    }

    public static SeanceExtension with(Consumer<ServerBuilder> setup) {
        return new SeanceExtension("", setup);
    }

    /**
     * Uses the same server in several classes, which is started by the first one and stopped after the last one. Keep the
     * extension in a constant and register it in each class:
     *
     * <pre>{@code
     * @RegisterExtension
     * static final SeanceExtension SERVER = Servers.CLANS;
     * }</pre>
     *
     * <p>Players leave after each test, but the world and the data of the plugins stay for the next class. The classes
     * can't run at the same time.
     *
     * @param name the folder of the server, in {@code build/seance}
     * @since 1.2.0
     */
    public static SeanceExtension shared(String name, Consumer<ServerBuilder> setup) {
        if (name.isBlank()) throw new IllegalArgumentException("A shared server needs a name");
        return new SeanceExtension(name, setup);
    }

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        return ServerBuilder.setting("server") != null ? ConditionEvaluationResult.enabled("A server is set")
                : ConditionEvaluationResult.disabled("Set seance.server to run the tests on a server");
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        Class<?> test = context.getRequiredTestClass();
        PluginTest annotation = test.getAnnotation(PluginTest.class);
        List<String> plugins = annotation == null ? List.of() : List.of(annotation.value());
        String sharedName = annotation == null || annotation.server().isBlank() ? name : annotation.server();
        shared = !sharedName.isBlank();
        if (!shared) {
            server = start(test.getSimpleName(), plugins);
            return;
        }
        Object origin = setup == null ? plugins : setup;
        Shared running = context.getRoot().getStore(NAMESPACE).getOrComputeIfAbsent(sharedName,
                key -> new Shared(start(sharedName, plugins), origin), Shared.class);
        if (!running.origin().equals(origin)) {
            throw new IllegalStateException("The server \"" + sharedName + "\" was started by another class with a different setup");
        }
        server = running.server();
        server.clearLog();
    }

    private TestServer start(String folder, List<String> plugins) {
        ServerBuilder builder = TestServer.builder().directory(Path.of("build", "seance", folder));
        for (String plugin : plugins) builder.plugin(Path.of(plugin));
        if (setup != null) setup.accept(builder);
        return builder.start();
    }

    @Override
    public void afterEach(ExtensionContext context) throws IOException {
        if (context.getExecutionException().isPresent()) {
            Path players = server.getDirectory().resolve("players");
            if (shared) players = players.resolve(context.getRequiredTestClass().getSimpleName());
            server.saveHistory(players.resolve(context.getRequiredTestMethod().getName()));
        }
        server.leaveAll();
    }

    @Override
    public void afterAll(ExtensionContext context) {
        if (server != null && !shared) server.close();
        server = null;
    }

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == TestServer.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        return server;
    }
}
