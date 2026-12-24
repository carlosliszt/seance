/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.text;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.Nbt;
import io.github.carlosliszt.seance.protocol.io.PacketReader;

import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Reads chat components.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Text {

    private static final Pattern COLOR = Pattern.compile("(?i)§[0-9a-fk-orx]");
    private static final Gson GSON = new Gson();

    private Text() {
    }

    /**
     * Removes the color codes.
     */
    public static String plain(String text) {
        return COLOR.matcher(text).replaceAll("");
    }

    public static JsonElement parse(String json) {
        return JsonParser.parseString(json);
    }

    /**
     * Reads a component of a packet, which became NBT in 1.20.3.
     */
    public static JsonElement read(PacketReader in, ServerVersion version) {
        return version.isAtLeast(ServerVersion.V1_20_3) ? GSON.toJsonTree(Nbt.read(in)) : parse(in.string());
    }

    /**
     * What is written in a component, without colors. Translated texts that are not from the chat become their key and
     * values.
     */
    public static String of(JsonElement component) {
        return plain(ColoredText.of(component));
    }

    /**
     * Visits a component and everything inside it.
     */
    public static void walk(JsonElement component, Consumer<JsonObject> visitor) {
        if (component.isJsonArray()) {
            component.getAsJsonArray().forEach(part -> walk(part, visitor));
        } else if (component.isJsonObject()) {
            JsonObject object = component.getAsJsonObject();
            visitor.accept(object);
            for (JsonElement part : array(object, "extra")) walk(part, visitor);
            for (JsonElement part : array(object, "with")) walk(part, visitor);
        }
    }

    static JsonArray array(JsonObject object, String name) {
        return object.has(name) ? object.getAsJsonArray(name) : new JsonArray();
    }
}
