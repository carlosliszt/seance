/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.example;

import io.github.carlosliszt.seance.TestPlayer;
import io.github.carlosliszt.seance.TestServer;
import io.github.carlosliszt.seance.junit.SeanceExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A server prepared by the test, which only accepts players that come from a proxy.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class ProxiedServerTest {

    @RegisterExtension
    static final SeanceExtension SERVER = SeanceExtension.with(server -> server
            .plugin(Path.of("build/libs/clans.jar"))
            .file("plugins/Clans/config.yml", "max-members: 2")
            .property("max-players", "1")
            .behindBungeeCord());

    @Test
    void acceptsForwardedPlayers(TestServer server) throws Exception {
        TestPlayer bob = server.join("Bob");
        bob.run("/clan create ABC");
        bob.expectMessage("Clan ABC created");

        assertTrue(Files.readString(server.getDirectory().resolve("spigot.yml")).contains("bungeecord: true"));
        assertEquals("max-members: 2", Files.readString(server.getDirectory().resolve("plugins/Clans/config.yml")));
    }
}
