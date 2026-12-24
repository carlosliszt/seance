/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.example;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A clan and who is in it.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Clan {

    final String tag;
    final Set<UUID> members = new LinkedHashSet<>();

    Clan(String tag) {
        this.tag = tag;
    }
}
