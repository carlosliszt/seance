/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.internal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Reads chat components.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Text {

    private static final Pattern COLOR = Pattern.compile("(?i)§[0-9a-fk-or]");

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
     * What is written in a component, without colors. Translated texts become their key and values.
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
            if (object.has("translate")) {
                text.append(object.get("translate").getAsString());
                for (JsonElement value : array(object, "with")) {
                    text.append(' ');
                    append(value, text);
                }
            }
            for (JsonElement part : array(object, "extra")) append(part, text);
        }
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
