/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;

/**
 * The keys to sneak, sprint and jump. Until 1.21.1 the server was only told what the player started or stopped doing.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
final class Keys {

    private static final int START_SNEAKING = 0;
    private static final int STOP_SNEAKING = 1;
    private static final int START_SPRINTING = 3;
    private static final int STOP_SPRINTING = 4;
    private static final int JUMP = 16;
    private static final int SNEAK = 32;
    private static final int SPRINT = 64;

    private final Session session;
    private final ServerVersion version;
    private int self;
    private int pressed;

    Keys(Session session) {
        this.session = session;
        version = session.version();
    }

    void setSelf(int entity) {
        self = entity;
    }

    boolean isSneaking() {
        return (pressed & SNEAK) != 0;
    }

    boolean isSprinting() {
        return (pressed & SPRINT) != 0;
    }

    void sneak(boolean press) {
        change(SNEAK, press);
        if (!version.isAtLeast(ServerVersion.V1_21_6)) command(press ? START_SNEAKING : STOP_SNEAKING);
    }

    /**
     * The commands to sneak left in 1.21.6, and the numbers of the others changed.
     */
    void sprint(boolean press) {
        change(SPRINT, press);
        int command = press ? START_SPRINTING : STOP_SPRINTING;
        command(version.isAtLeast(ServerVersion.V1_21_6) ? command - 2 : command);
    }

    void jump(boolean press) {
        change(JUMP, press);
    }

    private void change(int key, boolean press) {
        pressed = press ? pressed | key : pressed & ~key;
        if (version.isAtLeast(ServerVersion.V1_21_2)) {
            session.sendInGame(Serverbound.PLAYER_INPUT, new PacketWriter().int8(pressed));
        }
    }

    private void command(int action) {
        session.sendInGame(Serverbound.PLAYER_COMMAND, new PacketWriter().varInt(self).varInt(action).varInt(0));
    }
}
