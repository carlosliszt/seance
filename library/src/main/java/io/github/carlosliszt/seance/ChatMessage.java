/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.carlosliszt.seance.internal.Text;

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

    ChatMessage(TestPlayer player, String json) {
        this.player = player;
        this.component = Text.parse(json);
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
            if (!piece.has("clickEvent")) return;
            JsonObject event = piece.getAsJsonObject("clickEvent");
            if (!event.get("action").getAsString().equals("run_command")) return;
            String label = Text.of(piece);
            clickable.add(label);
            if (commands.isEmpty() && label.contains(part)) commands.add(event.get("value").getAsString());
        });
        if (commands.isEmpty()) throw new SeanceError("Nothing to click with \"" + part + "\" in \"" + text + "\". Clickable: " + clickable);
        player.run(commands.get(0));
    }

    @Override
    public String toString() {
        return text;
    }
}
