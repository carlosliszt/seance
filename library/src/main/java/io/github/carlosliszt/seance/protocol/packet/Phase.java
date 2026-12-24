/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.packet;

/**
 * Stage of a connection. Each one has its own packet numbers.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public enum Phase {

    LOGIN,
    CONFIGURATION,
    PLAY
}
