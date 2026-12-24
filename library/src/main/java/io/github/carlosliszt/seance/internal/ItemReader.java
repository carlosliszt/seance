/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.internal;

import io.github.carlosliszt.seance.Item;

import java.util.List;
import java.util.Map;

/**
 * Reads item stacks.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class ItemReader {

    private static final byte[] EMPTY = {-1, -1};

    private ItemReader() {
    }

    public static Item read(PacketReader in) {
        int start = in.position();
        int id = in.int16();
        if (id < 0) return empty();

        int count = in.int8();
        int data = in.int16();
        Object display = Nbt.read(in).get("display");
        Map<?, ?> texts = display instanceof Map ? (Map<?, ?>) display : Map.of();
        String name = texts.get("Name") instanceof String text ? Text.plain(text) : "";
        List<String> lore = texts.get("Lore") instanceof List<?> lines
                ? lines.stream().map(line -> Text.plain(String.valueOf(line))).toList() : List.of();
        return new Item(id, count, data, name, lore, in.since(start));
    }

    public static Item empty() {
        return new Item(0, 0, 0, "", List.of(), EMPTY);
    }
}
