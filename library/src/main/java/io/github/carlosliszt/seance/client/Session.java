/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.Connection;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.packet.PacketNumbers;
import io.github.carlosliszt.seance.protocol.packet.Phase;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;

import java.io.IOException;

/**
 * A connection that knows the packet numbers of its version and phase.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Session {

    /**
     * @param type the packet, or {@code null} if it doesn't matter to a player
     */
    record Packet(Clientbound type, PacketReader data) {
    }

    private final Connection connection;
    private final ServerVersion version;
    private final PacketNumbers numbers;
    private volatile Phase phase = Phase.LOGIN;

    Session(Connection connection, ServerVersion version) {
        this.connection = connection;
        this.version = version;
        numbers = new PacketNumbers(version.protocol());
    }

    Connection connection() {
        return connection;
    }

    ServerVersion version() {
        return version;
    }

    Phase phase() {
        return phase;
    }

    /**
     * Changes the phase. The packet that asks for the change still belongs to the last one.
     */
    void enter(Phase next, Serverbound confirmation) {
        synchronized (this) {
            if (confirmation != null) send(confirmation, new PacketWriter());
            phase = next;
        }
    }

    Packet receive() throws IOException {
        Connection.Packet packet = connection.receive();
        return new Packet(numbers.clientbound(phase, packet.id()), packet.data());
    }

    boolean has(Serverbound packet) {
        return numbers.has(phase, packet);
    }

    synchronized void send(Serverbound packet, PacketWriter data) {
        connection.send(numbers.number(phase, packet), data);
    }

    /**
     * Sends a packet that only exists while playing. It is ignored if the server went back to the configuration.
     */
    synchronized void sendInGame(Serverbound packet, PacketWriter data) {
        if (phase == Phase.PLAY) send(packet, data);
    }
}
