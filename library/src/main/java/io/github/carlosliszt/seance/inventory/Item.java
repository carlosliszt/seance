/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.inventory;

import com.google.gson.JsonElement;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.List;

/**
 * An item seen by a player.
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
    private final List<JsonElement> pages;
    private final byte[] encoded;

    /**
     * @param name    with color codes
     * @param lore    with color codes
     * @param encoded the item as it came from the server, sent back when it is clicked
     */
    public Item(int id, int count, int data, String name, List<String> lore, byte[] encoded) {
        this(id, count, data, name, lore, List.of(), encoded);
    }

    /**
     * @param pages   what is written, if it is a book
     * @param encoded the item as it came from the server
     * @since 1.1.0
     */
    public Item(int id, int count, int data, String name, List<String> lore, List<JsonElement> pages, byte[] encoded) {
        this.id = id;
        this.count = count;
        this.data = data;
        this.name = name;
        this.lore = lore;
        this.pages = pages;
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
     * The name given by a plugin without colors, or an empty text.
     */
    public String getName() {
        return Text.plain(name);
    }

    /**
     * The name with color codes.
     *
     * @since 1.2.0
     */
    public String getColoredName() {
        return name;
    }

    /**
     * The lines below the name, without colors.
     */
    public List<String> getLore() {
        return lore.stream().map(Text::plain).toList();
    }

    /**
     * The lines below the name, with color codes.
     *
     * @since 1.2.0
     */
    public List<String> getColoredLore() {
        return lore;
    }

    /**
     * What is written in a book, or an empty list for other items.
     *
     * @since 1.1.0
     */
    public List<String> getPages() {
        return pages.stream().map(Text::of).toList();
    }

    /**
     * The pages with their colors and clicks.
     */
    public List<JsonElement> pages() {
        return pages;
    }

    /**
     * Whether the name or a line of the lore has a text, with its colors if it has codes.
     *
     * @since 1.2.0
     */
    public boolean hasText(String text) {
        return hasName(text) || lore.stream().anyMatch(line -> ColoredText.contains(line, text));
    }

    /**
     * Whether the name has a text, with its colors if it has codes.
     *
     * @since 1.2.0
     */
    public boolean hasName(String text) {
        return ColoredText.contains(name, text);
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
        return isEmpty() ? "empty" : count + "x " + (name.isEmpty() ? "#" + id : getName()) + (lore.isEmpty() ? "" : " " + getLore());
    }
}
