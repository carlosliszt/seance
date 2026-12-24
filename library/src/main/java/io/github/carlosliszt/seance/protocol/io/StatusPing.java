/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.io;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.carlosliszt.seance.protocol.ServerVersion;

import java.io.IOException;

/**
 * Asks a server for its version, as the server list does. The answer has the same format in every version.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class StatusPing {

    private static final int ANY_PROTOCOL = -1;
    private static final int STATUS = 1;

    private StatusPing() {
    }

    public static ServerVersion ping(int port, int timeoutMillis) throws IOException {
        try (Connection connection = new Connection(port, timeoutMillis)) {
            connection.setTimeout(timeoutMillis);
            connection.send(0x00, new PacketWriter().varInt(ANY_PROTOCOL).string("127.0.0.1").int16(port).varInt(STATUS));
            connection.send(0x00, new PacketWriter());
            JsonObject version = JsonParser.parseString(connection.receive().data().string()).getAsJsonObject()
                    .getAsJsonObject("version");
            return new ServerVersion(version.get("name").getAsString(), version.get("protocol").getAsInt());
        }
    }
}
