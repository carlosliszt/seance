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

import java.util.Map;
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

    /**
     * Texts of the game used in the chat. Servers send only their key.
     */
    private static final Map<String, String> TRANSLATIONS = Map.of(
            "chat.type.text", "<%s> %s",
            "chat.type.announcement", "[%s] %s",
            "chat.type.emote", "* %s %s",
            "chat.type.team.text", "%s <%s> %s",
            "commands.message.display.incoming", "%s whispers to you: %s",
            "commands.message.display.outgoing", "You whisper to %s: %s");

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
        StringBuilder text = new StringBuilder();
        append(component, text);
        return plain(text.toString());
    }

    private static void append(JsonElement component, StringBuilder text) {
        if (component.isJsonPrimitive()) {
            text.append(component.getAsString());
        } else if (component.isJsonArray()) {
            component.getAsJsonArray().forEach(part -> append(part, text));
        } else if (component.isJsonObject()) {
            JsonObject object = component.getAsJsonObject();
            if (object.has("text")) text.append(object.get("text").getAsString());
            // Lists of NBT with different types keep each text in an object without a key
            if (object.has("")) append(object.get(""), text);
            if (object.has("translate")) translate(object.get("translate").getAsString(), array(object, "with"), text);
            for (JsonElement part : array(object, "extra")) append(part, text);
        }
    }

    private static void translate(String key, JsonArray values, StringBuilder text) {
        String pattern = TRANSLATIONS.getOrDefault(key, key);
        int from = 0;
        for (JsonElement value : values) {
            int place = pattern.indexOf("%s", from);
            text.append(pattern, from, place < 0 ? pattern.length() : place);
            if (place < 0) text.append(' ');
            from = place < 0 ? pattern.length() : place + 2;
            append(value, text);
        }
        text.append(pattern.substring(from));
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

    private static JsonArray array(JsonObject object, String name) {
        return object.has(name) ? object.getAsJsonArray(name) : new JsonArray();
    }
}
