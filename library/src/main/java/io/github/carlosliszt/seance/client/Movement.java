/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Where the player is. Walks one step in each tick, until arriving or being moved by the server.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
final class Movement {

    private static final int TICKS = 20;
    private static final double WALK = 0.2;
    private static final double SPRINT = 0.26;
    private static final double SNEAK = 0.06;
    private static final double JUMP = 0.42;
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;
    private static final double EYES = 1.62;
    private static final int ANSWER_TICKS = 4;
    private static final int LOADING_TICKS = 2;

    private final Session session;
    private final ClientListener listener;
    private Position position = Position.ORIGIN;
    private Position target;
    private int waited;
    private boolean interrupted;
    private boolean inWorld;
    private volatile boolean ordered;
    private int loading = LOADING_TICKS;
    private final Queue<Order> orders = new ArrayDeque<>();
    private final Keys keys;
    private boolean jumping;
    private double height;
    private double rise;

    Movement(Session session, ClientListener listener) {
        this.session = session;
        this.listener = listener;
        keys = new Keys(session);
    }

    /**
     * Whether the server already said where the player is.
     */
    synchronized boolean isInWorld() {
        return inWorld;
    }

    /**
     * Whether there is an order of the server without an answer. Until then, it ignores what the player does.
     */
    boolean isOrdered() {
        return ordered;
    }

    synchronized Position position() {
        return position;
    }

    /**
     * Starts to walk in a straight line. The listener is told when it ends.
     */
    synchronized void walkTo(double x, double y, double z) {
        double toX = x - position.x();
        double toZ = z - position.z();
        float yaw = toX == 0 && toZ == 0 ? position.yaw() : yaw(toX, toZ);
        target = new Position(x, y, z, yaw, position.pitch());
        waited = 0;
    }

    void setSelf(int entity) {
        keys.setSelf(entity);
        stand();
    }

    /**
     * A new body, which is not sneaking or sprinting.
     */
    synchronized void stand() {
        if (keys.isSneaking()) keys.sneak(false);
        if (keys.isSprinting()) keys.sprint(false);
    }

    synchronized void sneak(boolean pressed) {
        keys.sneak(pressed);
    }

    synchronized void sprint(boolean pressed) {
        keys.sprint(pressed);
    }

    /**
     * Starts to jump, also while walking. The listener is told when it ends.
     */
    synchronized void jump() {
        if (jumping) return;
        jumping = true;
        rise = JUMP;
        height = 0;
        keys.jump(true);
    }

    synchronized void look(float yaw, float pitch) {
        position = new Position(position.x(), position.y(), position.z(), yaw, pitch);
        session.sendInGame(Serverbound.MOVE_PLAYER_ROT, new PacketWriter().float32(yaw).float32(pitch).bool(true));
        listener.onMove(position);
    }

    synchronized void lookAt(double x, double y, double z) {
        double toX = x - position.x();
        double toY = y - position.y() - EYES;
        double toZ = z - position.z();
        double distance = Math.hypot(toX, toZ);
        float yaw = distance == 0 ? position.yaw() : yaw(toX, toZ);
        look(yaw, (float) -Math.toDegrees(Math.atan2(toY, distance)));
    }

    private static float yaw(double toX, double toZ) {
        return (float) Math.toDegrees(Math.atan2(-toX, toZ));
    }

    synchronized void tick() {
        if (!orders.isEmpty()) {
            // The game takes a while to load the world, and new servers only accept the first answer after their own tick
            if (loading > 0) loading--;
            else answer();
            return;
        }
        boolean walking = target != null && !position.equals(target);
        if (walking) position = position.towards(target, step());
        if (jumping) {
            height = Math.max(0, height + rise);
            rise = (rise - GRAVITY) * DRAG;
        }
        if (walking || jumping) {
            Position place = position.raised(height);
            session.sendInGame(Serverbound.MOVE_PLAYER_POS_ROT, place.write(new PacketWriter()).bool(height == 0));
            listener.onMove(place);
            if (jumping && height == 0) land(true);
            return;
        }
        session.sendInGame(Serverbound.MOVE_PLAYER_STATUS_ONLY, new PacketWriter().bool(true));
        // The server still has to answer the last step, and can send the player back
        if (target != null && ++waited >= ANSWER_TICKS) finish(true);
    }

    /**
     * Keeps where the server wants the player, to be answered in the next tick like the game does. A server that receives
     * the answer in the same tick compares it with the old place, and orders everything again.
     */
    synchronized void teleport(int number, Teleport change) {
        inWorld = true;
        ordered = true;
        orders.add(new Order(number, change));
        if (jumping) land(false);
        if (target != null) interrupted = true;
        target = null;
    }

    private void answer() {
        ServerVersion version = session.version();
        boolean withPosition = version.isAtLeast(ServerVersion.V26_3);
        for (Order order = orders.poll(); order != null; order = orders.poll()) {
            position = order.change().from(position);
            if (version.isAtLeast(ServerVersion.V1_9)) {
                PacketWriter accepted = new PacketWriter().varInt(order.number());
                session.sendInGame(Serverbound.ACCEPT_TELEPORTATION, withPosition ? position.write(accepted) : accepted);
            }
            if (!withPosition) {
                session.sendInGame(Serverbound.MOVE_PLAYER_POS_ROT, position.write(new PacketWriter()).bool(false));
            }
        }
        ordered = false;
        listener.onMove(position);
        if (interrupted) finish(false);
        else if (target != null) walkTo(target.x(), target.y(), target.z());
    }

    private double step() {
        return keys.isSneaking() ? SNEAK : keys.isSprinting() ? SPRINT : WALK;
    }

    /**
     * Blocks walked in a second.
     */
    synchronized double getSpeed() {
        return step() * TICKS;
    }

    private void land(boolean finished) {
        jumping = false;
        height = 0;
        keys.jump(false);
        listener.onLand(finished);
    }

    private void finish(boolean arrived) {
        target = null;
        interrupted = false;
        listener.onWalkEnd(arrived);
    }

    private record Order(int number, Teleport change) {
    }
}
