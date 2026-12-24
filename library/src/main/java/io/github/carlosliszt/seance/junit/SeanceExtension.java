/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.junit;

import io.github.carlosliszt.seance.ServerBuilder;
import io.github.carlosliszt.seance.TestPlayer;
import io.github.carlosliszt.seance.TestServer;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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

    private final Consumer<ServerBuilder> setup;
    private TestServer server;

    public SeanceExtension() {
        this(null);
    }

    private SeanceExtension(Consumer<ServerBuilder> setup) {
        this.setup = setup;
    }

    public static SeanceExtension with(Consumer<ServerBuilder> setup) {
        return new SeanceExtension(setup);
    }

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        return ServerBuilder.setting("server") != null ? ConditionEvaluationResult.enabled("A server is set")
                : ConditionEvaluationResult.disabled("Set seance.server to run the tests on a server");
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        Class<?> test = context.getRequiredTestClass();
        ServerBuilder builder = TestServer.builder().directory(Path.of("build", "seance", test.getSimpleName()));
        PluginTest annotation = test.getAnnotation(PluginTest.class);
        if (annotation != null) {
            for (String plugin : annotation.value()) builder.plugin(Path.of(plugin));
        }
        if (setup != null) setup.accept(builder);
        server = builder.start();
    }

    @Override
    public void afterEach(ExtensionContext context) throws IOException {
        if (context.getExecutionException().isPresent()) {
            Path folder = server.getDirectory().resolve("players").resolve(context.getRequiredTestMethod().getName());
            Files.createDirectories(folder);
            for (TestPlayer player : server.getPlayers()) Files.write(folder.resolve(player.getName() + ".txt"), player.getHistory());
        }
        server.leaveAll();
    }

    @Override
    public void afterAll(ExtensionContext context) {
        if (server != null) server.close();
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
