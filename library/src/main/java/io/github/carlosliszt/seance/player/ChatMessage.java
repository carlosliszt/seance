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
 * A chat message received by a player.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class ChatMessage {

    private final TestPlayer player;
    private final JsonElement component;
    private final String text;

    ChatMessage(TestPlayer player, JsonElement component) {
        this.player = player;
        this.component = component;
        this.text = Text.of(component);
    }

    /**
     * The message without colors.
     */
    public String getText() {
        return text;
    }

    /**
     * Clicks the part of the message that has a text, which runs its command.
     */
    public void click(String part) {
        List<String> clickable = new ArrayList<>();
        List<String> commands = new ArrayList<>();
        Text.walk(component, piece -> {
            String command = command(piece);
            if (command == null) return;
            String label = Text.of(piece);
            clickable.add(label);
            if (commands.isEmpty() && label.contains(part)) commands.add(command);
        });
        if (commands.isEmpty()) throw new SeanceError("Nothing to click with \"" + part + "\" in \"" + text + "\". Clickable: " + clickable);
        player.run(commands.get(0));
    }

    /**
     * The command of a part of the message, whose fields have other names since 1.21.5.
     */
    private static String command(JsonObject piece) {
        boolean renamed = piece.has("click_event");
        if (!renamed && !piece.has("clickEvent")) return null;
        JsonObject event = piece.getAsJsonObject(renamed ? "click_event" : "clickEvent");
        if (!event.get("action").getAsString().equals("run_command")) return null;
        return event.get(renamed ? "command" : "value").getAsString();
    }

    @Override
    public String toString() {
        return text;
    }
}
