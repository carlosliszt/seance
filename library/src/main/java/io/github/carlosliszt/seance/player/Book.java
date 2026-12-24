/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.player;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.List;

/**
 * A book opened by the server.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
public final class Book {

    private final TestPlayer player;
    private final List<JsonElement> pages;

    Book(TestPlayer player, List<JsonElement> pages) {
        this.player = player;
        this.pages = pages;
    }

    /**
     * The pages without colors.
     */
    public List<String> getPages() {
        return pages.stream().map(Text::of).toList();
    }

    /**
     * Clicks the part of a page that has a text, which runs its command.
     */
    public void click(String part) {
        JsonArray everything = new JsonArray();
        pages.forEach(everything::add);
        player.run(TextEvents.command(everything, part));
    }

    @Override
    public String toString() {
        return getPages().toString();
    }
}
