/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.carlosliszt.seance.SeanceError;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds what happens when the player clicks a part of a text or leaves the mouse on it.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
final class TextEvents {

    private TextEvents() {
    }

    /**
     * The command that runs when a part with a text is clicked.
     */
    static String command(JsonElement component, String part) {
        List<String> clickable = new ArrayList<>();
        List<String> commands = new ArrayList<>();
        Text.walk(component, piece -> {
            String command = command(piece);
            if (command == null) return;
            String label = Text.of(piece);
            clickable.add(label);
            if (label.contains(part)) commands.add(command);
        });
        if (commands.isEmpty()) throw missing("click", part, component, clickable);
        return commands.get(0);
    }

    /**
     * The text shown when the mouse is on a part with a text.
     */
    static String hover(JsonElement component, String part) {
        List<String> labels = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        Text.walk(component, piece -> {
            String text = hover(piece);
            if (text == null) return;
            String label = Text.of(piece);
            labels.add(label);
            if (label.contains(part)) texts.add(text);
        });
        if (texts.isEmpty()) throw missing("see", part, component, labels);
        return texts.get(0);
    }

    private static SeanceError missing(String action, String part, JsonElement component, List<String> found) {
        return new SeanceError("Nothing to " + action + " with \"" + part + "\" in \"" + Text.of(component) + "\". Found: " + found);
    }

    private static String command(JsonObject piece) {
        JsonObject event = event(piece, "click_event", "clickEvent", "run_command");
        if (event == null) return null;
        return event.get(event.has("command") ? "command" : "value").getAsString();
    }

    private static String hover(JsonObject piece) {
        JsonObject event = event(piece, "hover_event", "hoverEvent", "show_text");
        if (event == null) return null;
        return Text.of(event.get(event.has("contents") ? "contents" : "value"));
    }

    /**
     * An event of a part of the text, whose fields have other names since 1.21.5.
     */
    private static JsonObject event(JsonObject piece, String name, String oldName, String action) {
        JsonElement event = piece.has(name) ? piece.get(name) : piece.get(oldName);
        if (event == null) return null;
        JsonObject fields = event.getAsJsonObject();
        return fields.get("action").getAsString().equals(action) ? fields : null;
    }
}
