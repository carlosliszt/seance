/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.inventory;

import java.util.List;

/**
 * An item seen by a player. Names and lore come without colors.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Item {

    private final int id;
    private final int count;
    private final int data;
    private final String name;
    private final List<String> lore;
    private final byte[] encoded;

    /**
     * @param encoded the item as it came from the server, sent back when it is clicked
     */
    public Item(int id, int count, int data, String name, List<String> lore, byte[] encoded) {
        this.id = id;
        this.count = count;
        this.data = data;
        this.name = name;
        this.lore = lore;
        this.encoded = encoded;
    }

    /**
     * An empty slot.
     *
     * @param encoded the slot as it came from the server
     */
    public static Item empty(byte[] encoded) {
        return new Item(0, 0, 0, "", List.of(), encoded);
    }

    /**
     * Numeric id of the material, or 0 for an empty slot. The ids change between versions of the game.
     */
    public int getId() {
        return id;
    }

    public int getCount() {
        return count;
    }

    /**
     * Color, damage or variation. Always 0 since 1.13, which has a material for each one.
     */
    public int getData() {
        return data;
    }

    /**
     * The name given by a plugin, or an empty text.
     */
    public String getName() {
        return name;
    }

    public List<String> getLore() {
        return lore;
    }

    public boolean isEmpty() {
        return id == 0;
    }

    /**
     * The item as it came from the server.
     */
    public byte[] encoded() {
        return encoded;
    }

    @Override
    public String toString() {
        return isEmpty() ? "empty" : count + "x " + (name.isEmpty() ? "#" + id : name) + (lore.isEmpty() ? "" : " " + lore);
    }
}
