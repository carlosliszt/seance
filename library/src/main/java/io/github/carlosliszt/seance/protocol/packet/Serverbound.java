/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.packet;

/**
 * Packets sent by a player.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public enum Serverbound {

    ACCEPT_CODE_OF_CONDUCT,
    ACCEPT_TELEPORTATION,
    CHAT,
    CHAT_COMMAND,
    CHUNK_BATCH_RECEIVED,
    CLIENT_COMMAND,
    CLIENT_INFORMATION,
    CLIENT_TICK_END,
    COMMAND_SUGGESTION,
    CONFIGURATION_ACKNOWLEDGED,
    CONTAINER_ACK,
    CONTAINER_CLICK,
    CONTAINER_CLOSE,
    COOKIE_RESPONSE,
    CUSTOM_QUERY_ANSWER,
    FINISH_CONFIGURATION,
    HELLO,
    KEEP_ALIVE,
    LOGIN_ACKNOWLEDGED,
    MOVE_PLAYER_POS_ROT,
    MOVE_PLAYER_STATUS_ONLY,
    OPTIONS_APPLIED,
    PLAYER_LOADED,
    PONG,
    RESOURCE_PACK,
    SELECT_KNOWN_PACKS,
    SET_CARRIED_ITEM,
    USE_ITEM,
    USE_ITEM_ON
}
