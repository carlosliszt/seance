/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.packet.Phase;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;

/**
 * Answers what the server asks before the world and, for some packets, also inside it. The phase exists since 1.20.2.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ConfigurationHandler {

    private static final int VIEW_DISTANCE = 4;
    private static final int ALL_SKIN_PARTS = 0x7F;
    private static final int RIGHT_HAND = 1;
    private static final int PACK_ACCEPTED = 3;
    private static final int PACK_LOADED = 0;

    private final Session session;
    private final ServerVersion version;
    private final ChatTypes chatTypes;

    ConfigurationHandler(Session session, ChatTypes chatTypes) {
        this.session = session;
        this.chatTypes = chatTypes;
        version = session.version();
    }

    /**
     * @return false if the packet is not answered here
     */
    boolean handle(Clientbound type, PacketReader data) {
        switch (type) {
            case KEEP_ALIVE -> session.send(Serverbound.KEEP_ALIVE, new PacketWriter().bytes(data.rest()));
            case PING -> session.send(Serverbound.PONG, new PacketWriter().bytes(data.rest()));
            case COOKIE_REQUEST -> session.send(Serverbound.COOKIE_RESPONSE,
                    new PacketWriter().string(data.string()).bool(false));
            case RESOURCE_PACK, RESOURCE_PACK_PUSH -> acceptResourcePack(data);
            case REGISTRY_DATA -> chatTypes.readRegistry(data);
            case SELECT_KNOWN_PACKS -> session.send(Serverbound.SELECT_KNOWN_PACKS, new PacketWriter().varInt(0));
            case CODE_OF_CONDUCT -> session.send(Serverbound.ACCEPT_CODE_OF_CONDUCT, new PacketWriter());
            case FINISH_CONFIGURATION -> session.enter(Phase.PLAY, Serverbound.FINISH_CONFIGURATION);
            case START_CONFIGURATION -> session.enter(Phase.CONFIGURATION, Serverbound.CONFIGURATION_ACKNOWLEDGED);
            default -> {
                return false;
            }
        }
        return true;
    }

    void sendInformation() {
        PacketWriter information = new PacketWriter().string(version.isAtLeast(ServerVersion.V1_11) ? "en_us" : "en_US")
                .int8(VIEW_DISTANCE).varInt(0).bool(true).int8(ALL_SKIN_PARTS);
        if (version.isAtLeast(ServerVersion.V1_9)) information.varInt(RIGHT_HAND);
        if (version.isAtLeast(ServerVersion.V1_17)) information.bool(false);
        if (version.isAtLeast(ServerVersion.V1_18)) information.bool(true);
        if (version.isAtLeast(ServerVersion.V1_21_2)) information.varInt(0);
        session.send(Serverbound.CLIENT_INFORMATION, information);
    }

    private void acceptResourcePack(PacketReader data) {
        PacketWriter pack = new PacketWriter();
        if (version.isAtLeast(ServerVersion.V1_20_3)) {
            pack.uuid(data.uuid());
        } else if (!version.isAtLeast(ServerVersion.V1_10)) {
            data.string();
            pack.string(data.string());
        }
        byte[] id = pack.toByteArray();
        session.send(Serverbound.RESOURCE_PACK, new PacketWriter().bytes(id).varInt(PACK_ACCEPTED));
        session.send(Serverbound.RESOURCE_PACK, new PacketWriter().bytes(id).varInt(PACK_LOADED));
    }
}
