/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

/**
 * Something that a player sees, as it was when the server told.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
public record EntityState(int id, String name, double x, double y, double z) {

    EntityState at(double newX, double newY, double newZ) {
        return new EntityState(id, name, newX, newY, newZ);
    }

    EntityState named(String newName) {
        return new EntityState(id, newName, x, y, z);
    }
}
