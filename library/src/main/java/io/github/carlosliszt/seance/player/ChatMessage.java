/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import com.google.gson.JsonElement;
import io.github.carlosliszt.seance.protocol.text.Text;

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
        player.run(TextEvents.command(component, part));
    }

    /**
     * What appears when the mouse is on the part of the message that has a text.
     *
     * @since 1.1.0
     */
    public String getHover(String part) {
        return TextEvents.hover(component, part);
    }

    @Override
    public String toString() {
        return text;
    }
}
