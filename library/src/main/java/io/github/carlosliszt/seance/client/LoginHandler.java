/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.SeanceError;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Phase;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Enters a server in offline mode.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class LoginHandler {

    private static final int LOGIN = 2;
    private static final int COMPRESSION = 2;

    private final Session session;
    private final ServerVersion version;
    private int threshold = -1;

    LoginHandler(Session session) {
        this.session = session;
        version = session.version();
    }

    static UUID offlineId(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @param refused receives the reason when the server doesn't accept the player
     * @return the id given by the server
     */
    UUID login(String name, String address, int port, Consumer<String> refused) throws IOException {
        session.connection().send(0x00, new PacketWriter().varInt(version.protocol()).string(address).int16(port).varInt(LOGIN));
        session.send(Serverbound.HELLO, hello(name));
        while (true) {
            Session.Packet packet = session.receive();
            if (packet.type() == null) throw new IOException("Unknown login packet");
            PacketReader data = packet.data();
            switch (packet.type()) {
                case DISCONNECT -> {
                    String reason = Text.of(Text.parse(data.string()));
                    refused.accept(reason);
                    throw new SeanceError(name + " could not join: " + reason);
                }
                case ENCRYPTION -> {
                    session.connection().close();
                    throw new SeanceError("The server is in online mode");
                }
                case SET_COMPRESSION -> {
                    threshold = data.varInt();
                    if (!version.isAtLeast(ServerVersion.V26_4)) session.connection().setCompression(threshold);
                }
                case APPLY_OPTIONS -> {
                    session.send(Serverbound.OPTIONS_APPLIED, new PacketWriter());
                    applyOptions(data.int8());
                }
                case CUSTOM_QUERY -> session.send(Serverbound.CUSTOM_QUERY_ANSWER,
                        new PacketWriter().varInt(data.varInt()).bool(false));
                case COOKIE_REQUEST -> session.send(Serverbound.COOKIE_RESPONSE,
                        new PacketWriter().string(data.string()).bool(false));
                case LOGIN_SUCCESS -> {
                    return success(data);
                }
                default -> throw new IOException("Unexpected login packet " + packet.type());
            }
        }
    }

    private PacketWriter hello(String name) {
        PacketWriter hello = new PacketWriter().string(name);
        if (version.isAtLeast(ServerVersion.V1_20_2)) return hello.uuid(offlineId(name));
        boolean signs = version.isAtLeast(ServerVersion.V1_19) && !version.isAtLeast(ServerVersion.V1_19_3);
        if (signs) hello.bool(false);
        if (version.isAtLeast(ServerVersion.V1_19_1)) hello.bool(true).uuid(offlineId(name));
        return hello;
    }

    private UUID success(PacketReader data) {
        UUID id = version.isAtLeast(ServerVersion.V1_16) ? data.uuid() : UUID.fromString(data.string());
        if (!version.isAtLeast(ServerVersion.V1_20_2)) {
            session.enter(Phase.PLAY, null);
            return id;
        }
        session.enter(Phase.CONFIGURATION, Serverbound.LOGIN_ACKNOWLEDGED);
        if (version.isAtLeast(ServerVersion.V26_4)) {
            byte[] rest = data.rest();
            applyOptions(rest[rest.length - 1]);
        }
        return id;
    }

    /**
     * Since 26.4 the compression starts only after the answer to the packet that asks for it.
     */
    private void applyOptions(int options) {
        if ((options & COMPRESSION) != 0) session.connection().setCompression(threshold);
    }
}
