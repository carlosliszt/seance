/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.Connection;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.packet.Phase;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
    private final Movement movement;
    private final Hands hands;
    private final Windows windows;
    private final Writing writing;
    private int suggestions;

    public GameClient(String name, int port, int timeoutMillis, ServerVersion version, ClientListener listener) throws IOException {
        this.name = name;
        this.port = port;
        this.version = version;
        this.listener = listener;
        session = new Session(new Connection(port, timeoutMillis), version);
        ChatTypes chatTypes = new ChatTypes(version);
        configuration = new ConfigurationHandler(session, chatTypes);
        movement = new Movement(session, listener);
        play = new PlayHandler(session, chatTypes, configuration, movement, listener);
        hands = new Hands(session, movement);
        windows = new Windows(session, play);
        writing = new Writing(session);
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
        play.setSelf(id);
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
        if (!movement.isInWorld()) return;
        movement.tick();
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
     * Sends data to the plugins. Its format is up to them.
     */
    public void sendPluginMessage(String channel, byte[] data) {
        session.sendInGame(Serverbound.CUSTOM_PAYLOAD, new PacketWriter().string(channel).bytes(data));
    }

    /**
     * Asks for the messages that plugins send in a channel. Without it, the server doesn't send them.
     */
    public void listenTo(String channel) {
        String register = version.isAtLeast(ServerVersion.V1_13) ? "minecraft:register" : "REGISTER";
        sendPluginMessage(register, channel.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Whether the server moved the player and still waits for the answer, which is sent in the next tick.
     */
    public boolean isBeingMoved() {
        return movement.isOrdered();
    }

    /**
     * Walks in a straight line, without checking if there is something in the way.
     */
    public void walkTo(double x, double y, double z) {
        movement.walkTo(x, y, z);
    }

    /**
     * Blocks walked in a second.
     */
    public double getSpeed() {
        return movement.getSpeed();
    }

    public void sneak(boolean pressed) {
        movement.sneak(pressed);
    }

    public void sprint(boolean pressed) {
        movement.sprint(pressed);
    }

    /**
     * Jumps in the place or while walking.
     */
    public void jump() {
        movement.jump();
    }

    public void look(float yaw, float pitch) {
        movement.look(yaw, pitch);
    }

    public void lookAt(double x, double y, double z) {
        movement.lookAt(x, y, z);
    }

    public Hands hands() {
        return hands;
    }

    public Windows windows() {
        return windows;
    }

    public Writing writing() {
        return writing;
    }

    public void respawn() {
        session.sendInGame(Serverbound.CLIENT_COMMAND, new PacketWriter().varInt(0));
    }
}
