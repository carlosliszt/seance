/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.BlockPosition;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.packet.Serverbound;
import io.github.carlosliszt.seance.world.BlockFace;

/**
 * What a player does with the hands: uses items, hits entities, breaks and places blocks.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
public final class Hands {

    private static final int INTERACT = 0;
    private static final int ATTACK = 1;
    private static final int INTERACT_AT = 2;
    private static final int START_BREAKING = 0;
    private static final int STOP_BREAKING = 1;
    private static final int FINISH_BREAKING = 2;
    private static final int DROP_ITEM = 4;
    private static final BlockPosition NOWHERE = new BlockPosition(0, 0, 0);

    private final Session session;
    private final ServerVersion version;
    private final Movement movement;
    private int sequence;

    Hands(Session session, Movement movement) {
        this.session = session;
        this.movement = movement;
        version = session.version();
    }

    /**
     * Chooses a slot of the hotbar.
     */
    public void hold(int slot) {
        session.sendInGame(Serverbound.SET_CARRIED_ITEM, new PacketWriter().int16(slot));
    }

    /**
     * Right-clicks in the air.
     *
     * @param item the one in the hand
     */
    public void use(Item item) {
        if (!version.isAtLeast(ServerVersion.V1_9)) {
            session.sendInGame(Serverbound.USE_ITEM_ON, new PacketWriter().int64(-1).int8(-1).bytes(encoded(item))
                    .int8(0).int8(0).int8(0));
            return;
        }
        PacketWriter use = new PacketWriter().varInt(0);
        if (version.isAtLeast(ServerVersion.V1_19)) use.varInt(++sequence);
        if (version.isAtLeast(ServerVersion.V1_21)) {
            Position position = movement.position();
            use.float32(position.yaw()).float32(position.pitch());
        }
        session.sendInGame(Serverbound.USE_ITEM, use);
    }

    /**
     * Right-clicks the middle of a side of a block.
     *
     * @param item the one in the hand
     */
    public void useOn(BlockPosition block, BlockFace face, Item item) {
        PacketWriter use = new PacketWriter();
        if (version.isAtLeast(ServerVersion.V1_14)) {
            block.write(use.varInt(0), version).varInt(face.ordinal());
        } else if (version.isAtLeast(ServerVersion.V1_9)) {
            block.write(use, version).varInt(face.ordinal()).varInt(0);
        } else {
            block.write(use, version).int8(face.ordinal()).bytes(encoded(item));
        }

        if (version.isAtLeast(ServerVersion.V1_11)) {
            use.float32((float) face.getX()).float32((float) face.getY()).float32((float) face.getZ());
        } else {
            use.int8((int) (face.getX() * 16)).int8((int) (face.getY() * 16)).int8((int) (face.getZ() * 16));
        }
        if (version.isAtLeast(ServerVersion.V1_14)) use.bool(false);
        if (version.isAtLeast(ServerVersion.V1_21_2)) use.bool(false);
        if (version.isAtLeast(ServerVersion.V1_19)) use.varInt(++sequence);
        session.sendInGame(Serverbound.USE_ITEM_ON, use);
        swing();
    }

    private static byte[] encoded(Item item) {
        return item.isEmpty() ? new PacketWriter().int16(-1).toByteArray() : item.encoded();
    }

    /**
     * Starts to break a block and says right away that it ended. The server waits for the time that is left and breaks
     * it by itself.
     */
    public void breakBlock(BlockPosition block, BlockFace face) {
        act(START_BREAKING, block, face);
        swing();
        act(FINISH_BREAKING, block, face);
    }

    /**
     * Hits a block once.
     */
    public void hitBlock(BlockPosition block, BlockFace face) {
        act(START_BREAKING, block, face);
        swing();
        act(STOP_BREAKING, block, face);
    }

    public void dropItem() {
        act(DROP_ITEM, NOWHERE, BlockFace.DOWN);
    }

    private void act(int action, BlockPosition block, BlockFace face) {
        // In 26.3 an action entered after the first one
        int number = version.isAtLeast(ServerVersion.V26_3) && action > START_BREAKING ? action + 1 : action;
        PacketWriter data = block.write(new PacketWriter().varInt(number), version).int8(face.ordinal());
        if (version.isAtLeast(ServerVersion.V1_19)) data.varInt(action == DROP_ITEM ? 0 : ++sequence);
        session.sendInGame(Serverbound.PLAYER_ACTION, data);
    }

    public void attack(int entity) {
        if (version.isAtLeast(ServerVersion.V26_1)) {
            session.sendInGame(Serverbound.ATTACK, new PacketWriter().varInt(entity));
        } else {
            interact(new PacketWriter().varInt(entity).varInt(ATTACK));
        }
        swing();
    }

    /**
     * Right-clicks an entity. Until 1.21.11 the game told it twice, first with the clicked point.
     */
    public void interact(int entity) {
        if (version.isAtLeast(ServerVersion.V26_1)) {
            // The first zero is the hand, and the second is the clicked point: the feet of the entity
            session.sendInGame(Serverbound.INTERACT, new PacketWriter().varInt(entity).varInt(0).int8(0).bool(false));
            return;
        }
        PacketWriter at = new PacketWriter().varInt(entity).varInt(INTERACT_AT).float32(0).float32(1).float32(0);
        PacketWriter plain = new PacketWriter().varInt(entity).varInt(INTERACT);
        if (version.isAtLeast(ServerVersion.V1_9)) {
            at.varInt(0);
            plain.varInt(0);
        }
        interact(at);
        interact(plain);
    }

    private void interact(PacketWriter data) {
        if (version.isAtLeast(ServerVersion.V1_16)) data.bool(false);
        session.sendInGame(Serverbound.INTERACT, data);
    }

    private void swing() {
        if (session.has(Serverbound.PUNCH)) {
            session.sendInGame(Serverbound.PUNCH, new PacketWriter());
        } else {
            PacketWriter hand = new PacketWriter();
            session.sendInGame(Serverbound.SWING, version.isAtLeast(ServerVersion.V1_9) ? hand.varInt(0) : hand);
        }
    }
}
