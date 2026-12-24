/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Steps and moves ordered by the server.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
class PositionTest {

    @Test
    void walksUntilTheTarget() {
        Position target = new Position(0, 0, 1, 90, 0);
        Position position = Position.ORIGIN;
        int steps = 0;
        while (!position.equals(target)) {
            position = position.towards(target, 0.3);
            steps++;
        }
        assertEquals(4, steps);
    }

    @Test
    void addsOnlyTheRelativeValues() {
        Position from = new Position(10, 20, 30, 40, 50);
        assertEquals(new Position(11, 2, 33, 4, 55), new Teleport(1, 2, 3, 4, 5, 1 | 4 | 16).from(from));
    }
}
