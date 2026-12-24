/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.text;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Writes chat components with color codes, always in the same way, so that texts of any version can be compared.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
public final class ColoredText {

    private static final char CODE = '§';
    private static final String COLORS = "0123456789abcdef";
    private static final String FORMATS = "klmno";
    private static final Pattern ANY_CODE = Pattern.compile("(?i)§[0-9a-fk-orx]");
    private static final Pattern HEX = Pattern.compile("(?i)#[0-9a-f]{6}");

    private static final List<String> COLOR_NAMES = List.of("black", "dark_blue", "dark_green", "dark_aqua", "dark_red",
            "dark_purple", "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white");
    private static final List<String> FORMAT_NAMES = List.of("obfuscated", "bold", "strikethrough", "underlined", "italic");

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

    /**
     * @param color   a code from 0 to f, six digits, or an empty text for the usual color of the place
     * @param formats codes from k to o, in order
     */
    private record Style(String color, String formats) {

        static final Style NONE = new Style("", "");

        Style withColor(String newColor) {
            return new Style(newColor, formats);
        }

        Style with(char format, boolean present) {
            StringBuilder changed = new StringBuilder();
            for (char known : FORMATS.toCharArray()) {
                if (known == format ? present : formats.indexOf(known) >= 0) changed.append(known);
            }
            return new Style(color, changed.toString());
        }
    }

    private final StringBuilder characters = new StringBuilder();
    private final List<Style> styles = new ArrayList<>();

    private ColoredText() {
    }

    /**
     * A component with color codes. Colors that are not in the old list come as {@code §x§r§r§g§g§b§b}.
     */
    public static String of(JsonElement component) {
        ColoredText text = new ColoredText();
        text.append(component, Style.NONE);
        return text.toString();
    }

    /**
     * A text that already has color codes, written like the others.
     */
    public static String of(String text) {
        ColoredText colored = new ColoredText();
        colored.append(text, Style.NONE);
        return colored.toString();
    }

    /**
     * Whether a text has another one. Colors only matter if the wanted text has them, and not before its first code.
     */
    public static boolean contains(String text, String wanted) {
        if (!ANY_CODE.matcher(wanted).find()) return Text.plain(text).contains(wanted);
        ColoredText found = new ColoredText();
        found.append(text, Style.NONE);
        ColoredText part = new ColoredText();
        part.append(wanted, null);
        for (int start = 0; start + part.styles.size() <= found.styles.size(); start++) {
            if (found.hasAt(start, part)) return true;
        }
        return false;
    }

    private boolean hasAt(int start, ColoredText part) {
        for (int i = 0; i < part.styles.size(); i++) {
            char character = characters.charAt(start + i);
            if (character != part.characters.charAt(i)) return false;
            Style style = part.styles.get(i);
            if (style != null && character != ' ' && !style.equals(styles.get(start + i))) return false;
        }
        return true;
    }

    private void append(JsonElement component, Style parent) {
        if (component.isJsonPrimitive()) {
            append(component.getAsString(), parent);
        } else if (component.isJsonArray()) {
            appendAll(component.getAsJsonArray(), parent);
        } else if (component.isJsonObject()) {
            JsonObject object = component.getAsJsonObject();
            Style style = style(object, parent);
            if (object.has("text")) append(object.get("text").getAsString(), style);
            // Lists of NBT with different types keep each text in an object without a key
            if (object.has("")) append(object.get(""), style);
            if (object.has("translate")) translate(object.get("translate").getAsString(), Text.array(object, "with"), style);
            for (JsonElement part : Text.array(object, "extra")) append(part, style);
        }
    }

    /**
     * In a list, the first part gives its style to the others.
     */
    private void appendAll(JsonArray parts, Style parent) {
        Style style = parent;
        for (int i = 0; i < parts.size(); i++) {
            append(parts.get(i), style);
            if (i == 0 && parts.get(0).isJsonObject()) style = style(parts.get(0).getAsJsonObject(), parent);
        }
    }

    private void translate(String key, JsonArray values, Style style) {
        String pattern = TRANSLATIONS.getOrDefault(key, key);
        int from = 0;
        for (JsonElement value : values) {
            int place = pattern.indexOf("%s", from);
            append(pattern.substring(from, place < 0 ? pattern.length() : place), style);
            if (place < 0) append(" ", style);
            from = place < 0 ? pattern.length() : place + 2;
            append(value, style);
        }
        append(pattern.substring(from), style);
    }

    private static Style style(JsonObject component, Style parent) {
        Style style = parent;
        if (component.has("color")) style = style.withColor(color(component.get("color").getAsString()));
        for (int i = 0; i < FORMATS.length(); i++) {
            JsonElement value = component.get(FORMAT_NAMES.get(i));
            if (value == null) continue;
            // Flags are numbers in NBT
            boolean present = value.getAsString().equals("true") || value.getAsString().equals("1");
            style = style.with(FORMATS.charAt(i), present);
        }
        return style;
    }

    private static String color(String name) {
        if (HEX.matcher(name).matches()) return name.substring(1).toLowerCase();
        int code = COLOR_NAMES.indexOf(name);
        return code < 0 ? "" : COLORS.substring(code, code + 1);
    }

    /**
     * @param style the style before the first code, or {@code null} if it doesn't matter
     */
    private void append(String text, Style style) {
        Style current = style;
        for (int i = 0; i < text.length(); i++) {
            char next = i + 1 < text.length() ? Character.toLowerCase(text.charAt(i + 1)) : ' ';
            if (text.charAt(i) != CODE || "0123456789abcdefklmnorx".indexOf(next) < 0) {
                characters.append(text.charAt(i));
                styles.add(current);
                continue;
            }
            i++;
            if (next == 'x') {
                current = new Style(hexadecimal(text, i + 1), "");
                if (!current.color().isEmpty()) i += 12;
            } else if (next == 'r') {
                current = Style.NONE;
            } else if (FORMATS.indexOf(next) >= 0) {
                current = (current == null ? Style.NONE : current).with(next, true);
            } else {
                current = new Style(String.valueOf(next), "");
            }
        }
    }

    /**
     * The six digits that come after {@code §x}, each one as a code.
     */
    private static String hexadecimal(String text, int start) {
        StringBuilder digits = new StringBuilder();
        for (int i = start; i + 1 < text.length() && digits.length() < 6 && text.charAt(i) == CODE; i += 2) {
            char digit = Character.toLowerCase(text.charAt(i + 1));
            if (COLORS.indexOf(digit) < 0) break;
            digits.append(digit);
        }
        return digits.length() == 6 ? digits.toString() : "";
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder();
        Style last = Style.NONE;
        for (int i = 0; i < styles.size(); i++) {
            Style style = styles.get(i);
            if (!style.equals(last)) write(text, last, style);
            text.append(characters.charAt(i));
            last = style;
        }
        return text.toString();
    }

    private static void write(StringBuilder text, Style last, Style style) {
        boolean restart = !style.color().equals(last.color())
                || !last.formats().chars().allMatch(format -> style.formats().indexOf(format) >= 0);
        if (restart && style.color().isEmpty()) text.append(CODE).append('r');
        else if (restart) writeColor(text, style.color());
        for (char format : style.formats().toCharArray()) {
            if (restart || last.formats().indexOf(format) < 0) text.append(CODE).append(format);
        }
    }

    private static void writeColor(StringBuilder text, String color) {
        if (color.length() > 1) text.append(CODE).append('x');
        for (char digit : color.toCharArray()) text.append(CODE).append(digit);
    }
}
