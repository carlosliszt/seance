/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.packet;

/**
 * Packets sent by the server that matter to a player.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public enum Clientbound {

    APPLY_OPTIONS,
    CHAT,
    CHUNK_BATCH_FINISHED,
    CODE_OF_CONDUCT,
    COMMAND_SUGGESTIONS,
    CONTAINER_ACK,
    CONTAINER_CLOSE,
    CONTAINER_SET_CONTENT,
    CONTAINER_SET_SLOT,
    COOKIE_REQUEST,
    CUSTOM_QUERY,
    DISCONNECT,
    DISGUISED_CHAT,
    ENCRYPTION,
    FINISH_CONFIGURATION,
    KEEP_ALIVE,
    LOGIN,
    LOGIN_SUCCESS,
    OPEN_SCREEN,
    PING,
    PLAYER_CHAT,
    PLAYER_POSITION,
    REGISTRY_DATA,
    RESET_SCORE,
    RESOURCE_PACK,
    RESOURCE_PACK_PUSH,
    RESPAWN,
    SELECT_KNOWN_PACKS,
    SET_ACTION_BAR_TEXT,
    SET_COMPRESSION,
    SET_DISPLAY_OBJECTIVE,
    SET_HEALTH,
    SET_OBJECTIVE,
    SET_PLAYER_INVENTORY,
    SET_PLAYER_TEAM,
    SET_SCORE,
    SET_SUBTITLE_TEXT,
    SET_TITLES,
    SET_TITLE_TEXT,
    START_CONFIGURATION,
    SYSTEM_CHAT
}
