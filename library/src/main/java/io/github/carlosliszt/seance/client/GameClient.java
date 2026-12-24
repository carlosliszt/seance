/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.Connection;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.packet.Phase;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.io.IOException;
import java.util.UUID;

/**
 * The game of a player: connects, tells what the server shows and sends what the player does, in the format of the
 * version of the server.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class GameClient {

    private static final int ACKNOWLEDGED_MESSAGES = 3;

    private final String name;
    private final int port;
    private final Session session;
    private final ServerVersion version;
    private final ClientListener listener;
    private final ConfigurationHandler configuration;
    private final PlayHandler play;
    private int transaction;
    private int sequence;
    private int suggestions;

    public GameClient(String name, int port, int timeoutMillis, ServerVersion version, ClientListener listener) throws IOException {
        this.name = name;
        this.port = port;
        this.version = version;
        this.listener = listener;
        session = new Session(new Connection(port, timeoutMillis), version);
        ChatTypes chatTypes = new ChatTypes(version);
        configuration = new ConfigurationHandler(session, chatTypes);
        play = new PlayHandler(session, chatTypes, configuration, listener);
    }

    /**
     * Id of a player in a server without authentication.
     */
    public static UUID offlineId(String name) {
        return LoginHandler.offlineId(name);
    }

    /**
     * Logs in and starts to read what the server sends.
     *
     * @param address the address typed by the player, where proxies put their own data
     * @return the id given by the server
     */
    public UUID login(String address, int timeoutMillis) throws IOException {
        session.connection().setTimeout(timeoutMillis);
        UUID id = new LoginHandler(session).login(name, address, port, this::disconnect);
        if (session.phase() == Phase.CONFIGURATION) configuration.sendInformation();
        session.connection().setTimeout(0);

        Thread reader = new Thread(this::read, "seance-" + name);
        reader.setDaemon(true);
        reader.start();
        return id;
    }

    private void read() {
        try {
            while (true) {
                Session.Packet packet = session.receive();
                Clientbound type = packet.type();
                if (type == null) continue;
                if (type == Clientbound.DISCONNECT) {
                    disconnect(Text.of(Text.read(packet.data(), version)));
                    return;
                }
                if (session.phase() == Phase.PLAY) play.handle(type, packet.data());
                else configuration.handle(type, packet.data());
            }
        } catch (IOException exception) {
            disconnect("connection closed");
        } catch (RuntimeException exception) {
            disconnect("could not read a packet: " + exception);
        }
    }

    /**
     * Closes the connection. Only the first reason is told.
     */
    public void disconnect(String reason) {
        session.connection().close();
        listener.onDisconnect(reason);
    }

    /**
     * Sent every tick, like the game does. Without it, old servers don't update the player.
     */
    public void tick() {
        session.sendInGame(Serverbound.MOVE_PLAYER_STATUS_ONLY, new PacketWriter().bool(true));
        if (version.isAtLeast(ServerVersion.V1_21_2)) session.sendInGame(Serverbound.CLIENT_TICK_END, new PacketWriter());
    }

    /**
     * Writes in the chat. Texts that start with a slash are commands.
     */
    public void chat(String text) {
        boolean command = text.startsWith("/") && version.isAtLeast(ServerVersion.V1_19);
        PacketWriter message = new PacketWriter().string(command ? text.substring(1) : text);
        if (version.isAtLeast(ServerVersion.V1_19) && !(command && version.isAtLeast(ServerVersion.V1_20_5))) {
            writeSignature(message, command);
        }
        session.sendInGame(command ? Serverbound.CHAT_COMMAND : Serverbound.CHAT, message);
    }

    /**
     * What comes after a message since 1.19, saying that it is not signed.
     */
    private void writeSignature(PacketWriter message, boolean command) {
        message.int64(System.currentTimeMillis()).int64(0);
        boolean optional = !command && version.isAtLeast(ServerVersion.V1_19_3);
        if (optional) message.bool(false);
        else message.varInt(0);

        if (version.isAtLeast(ServerVersion.V1_19_3)) {
            message.varInt(0).bytes(new byte[ACKNOWLEDGED_MESSAGES]);
            if (version.isAtLeast(ServerVersion.V1_21_5)) message.int8(0);
        } else {
            message.bool(false);
            if (version.isAtLeast(ServerVersion.V1_19_1)) message.varInt(0).bool(false);
        }
    }

    public void complete(String text) {
        play.expectSuggestionsFor(text);
        PacketWriter request = new PacketWriter();
        if (version.isAtLeast(ServerVersion.V1_13)) {
            // Only the first version of 1.13 asks for commands without the slash
            boolean slash = version.isAtLeast(ServerVersion.V1_13_1) || !text.startsWith("/");
            request.varInt(++suggestions).string(slash ? text : text.substring(1));
        } else {
            request.string(text);
            if (version.isAtLeast(ServerVersion.V1_9)) request.bool(false);
            request.bool(false);
        }
        session.sendInGame(Serverbound.COMMAND_SUGGESTION, request);
    }

    /**
     * Holds a slot of the hotbar and right-clicks with its item.
     */
    public void useItem(int slot, Item item) {
        session.sendInGame(Serverbound.SET_CARRIED_ITEM, new PacketWriter().int16(slot));
        if (!version.isAtLeast(ServerVersion.V1_9)) {
            session.sendInGame(Serverbound.USE_ITEM_ON, new PacketWriter().int64(-1).int8(-1).bytes(item.encoded())
                    .int8(0).int8(0).int8(0));
            return;
        }
        PacketWriter use = new PacketWriter().varInt(0);
        if (version.isAtLeast(ServerVersion.V1_19)) use.varInt(++sequence);
        if (version.isAtLeast(ServerVersion.V1_21)) use.float32(0).float32(0);
        session.sendInGame(Serverbound.USE_ITEM, use);
    }

    /**
     * Clicks a slot of a window. Since 1.17 the player also says what should change, and saying nothing makes the
     * server send the items again.
     */
    public void click(int window, int slot, int button, Item item) {
        PacketWriter click = new PacketWriter().varInt(window);
        if (version.isAtLeast(ServerVersion.V1_17_1)) click.varInt(play.windowState());
        click.int16(slot).int8(button);
        if (version.isAtLeast(ServerVersion.V1_17)) click.varInt(0).varInt(0).int8(0);
        else click.int16(++transaction).varInt(0).bytes(item.encoded());
        session.sendInGame(Serverbound.CONTAINER_CLICK, click);
    }

    public void closeWindow(int window) {
        session.sendInGame(Serverbound.CONTAINER_CLOSE, new PacketWriter().varInt(window));
    }

    public void respawn() {
        session.sendInGame(Serverbound.CLIENT_COMMAND, new PacketWriter().varInt(0));
    }
}
