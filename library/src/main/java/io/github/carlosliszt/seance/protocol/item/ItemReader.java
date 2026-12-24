/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.item;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import io.github.carlosliszt.seance.inventory.Item;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.Nbt;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads item stacks of a version.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class ItemReader {

    private static final Gson GSON = new Gson();

    private final ServerVersion version;
    private final List<String> components;
    private final ComponentShapes shapes;

    public ItemReader(ServerVersion version) {
        this.version = version;
        components = ComponentNames.of(version.protocol());
        shapes = new ComponentShapes(version, this::skipComponent, this::read, this::skipTemplate);
    }

    public Item read(PacketReader in) {
        int start = in.position();
        if (version.isAtLeast(ServerVersion.V1_20_5)) return readComponents(in);

        boolean shortId = !version.isAtLeast(ServerVersion.V1_13_2);
        boolean present = shortId || in.bool();
        int id = !present ? -1 : shortId ? in.int16() : in.varInt();
        if (id < 0) return Item.empty(in.since(start));

        int count = in.int8();
        int data = version.isAtLeast(ServerVersion.V1_13) ? 0 : in.int16();
        Object tag = version.isAtLeast(ServerVersion.V1_20_2) ? Nbt.read(in) : Nbt.readNamed(in);
        Object display = ((Map<?, ?>) tag).get("display");
        Map<?, ?> texts = display instanceof Map ? (Map<?, ?>) display : Map.of();
        String name = texts.get("Name") instanceof String text ? text(text, ServerVersion.V1_13) : "";
        List<String> lore = texts.get("Lore") instanceof List<?> lines
                ? lines.stream().map(line -> text(String.valueOf(line), ServerVersion.V1_14)).toList() : List.of();
        List<JsonElement> pages = ((Map<?, ?>) tag).get("pages") instanceof List<?> written
                ? written.stream().map(page -> page(String.valueOf(page))).toList() : List.of();
        return new Item(id, count, data, name, lore, pages, in.since(start));
    }

    /**
     * Texts of items had only color codes before becoming components.
     */
    private String text(String text, int componentsSince) {
        return version.isAtLeast(componentsSince) ? ColoredText.of(Text.parse(text)) : ColoredText.of(text);
    }

    /**
     * Pages are components after the book is signed and plain texts before it.
     */
    private static JsonElement page(String text) {
        boolean component = text.startsWith("{") || text.startsWith("[") || text.startsWith("\"");
        try {
            return component ? Text.parse(text) : new JsonPrimitive(text);
        } catch (JsonParseException plain) {
            return new JsonPrimitive(text);
        }
    }

    private Item readComponents(PacketReader in) {
        int start = in.position();
        int count = in.varInt();
        if (count <= 0) return Item.empty(in.since(start));

        int id = in.varInt();
        int added = in.varInt();
        int removed = in.varInt();
        String customName = "";
        String itemName = "";
        List<String> lore = new ArrayList<>();
        List<JsonElement> pages = new ArrayList<>();
        for (int i = 0; i < added; i++) {
            String component = component(in.varInt());
            switch (component) {
                case "custom_name" -> customName = component(in);
                case "item_name" -> itemName = component(in);
                case "lore" -> {
                    for (int left = in.varInt(); left > 0; left--) lore.add(component(in));
                }
                case "writable_book_content" -> {
                    for (int left = in.varInt(); left > 0; left--) {
                        pages.add(new JsonPrimitive(in.string()));
                        if (in.bool()) in.string();
                    }
                }
                case "written_book_content" -> readBook(in, pages);
                default -> shapes.get(component).skip(in);
            }
        }
        for (int i = 0; i < removed; i++) in.varInt();
        return new Item(id, count, 0, customName.isEmpty() ? itemName : customName, List.copyOf(lore), List.copyOf(pages),
                in.since(start));
    }

    private static void readBook(PacketReader in, List<JsonElement> pages) {
        in.string();
        if (in.bool()) in.string();
        in.string();
        in.varInt();
        for (int left = in.varInt(); left > 0; left--) {
            pages.add(GSON.toJsonTree(Nbt.read(in)));
            if (in.bool()) Nbt.read(in);
        }
        in.bool();
    }

    private static String component(PacketReader in) {
        return ColoredText.of(GSON.toJsonTree(Nbt.read(in)));
    }

    private String component(int number) {
        if (number >= components.size()) throw new IllegalStateException("Unknown item component " + number);
        return components.get(number);
    }

    private void skipComponent(PacketReader in) {
        shapes.get(component(in.varInt())).skip(in);
    }

    private void skipTemplate(PacketReader in) {
        in.varInt();
        in.varInt();
        int added = in.varInt();
        int removed = in.varInt();
        for (int i = 0; i < added; i++) skipComponent(in);
        for (int i = 0; i < removed; i++) in.varInt();
    }
}
