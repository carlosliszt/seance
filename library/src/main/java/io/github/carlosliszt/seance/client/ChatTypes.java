/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.Nbt;
import io.github.carlosliszt.seance.protocol.io.PacketReader;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How the server decorates each kind of message, which players are told since 1.19.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ChatTypes {

    private static final String REGISTRY = "minecraft:chat_type";

    /**
     * @param translation key of the text around the message, or {@code null} for the message alone
     * @param parameters  what goes in each place of the text: sender, target or content
     */
    record ChatType(String name, String translation, List<String> parameters) {

        /**
         * The text shown in the chat.
         */
        JsonElement decorate(JsonElement sender, JsonElement target, JsonElement content) {
            if (translation == null) return content;
            JsonArray values = new JsonArray();
            for (String parameter : parameters) {
                values.add(switch (parameter) {
                    case "sender" -> sender;
                    case "content" -> content;
                    default -> target == null ? new JsonPrimitive("") : target;
                });
            }
            JsonObject text = new JsonObject();
            text.addProperty("translate", translation);
            text.add("with", values);
            return text;
        }
    }

    private static final ChatType UNKNOWN = new ChatType("", "chat.type.text", List.of("sender", "content"));

    private final ServerVersion version;
    private Map<Integer, ChatType> types = Map.of();

    ChatTypes(ServerVersion version) {
        this.version = version;
    }

    /**
     * Reads the registries sent with the world, between 1.19 and 1.20.1.
     */
    void readLogin(PacketReader in) {
        in.int32();
        in.bool();
        in.int8();
        in.int8();
        for (int left = in.varInt(); left > 0; left--) in.string();
        readAll(Nbt.readNamed(in));
    }

    void readRegistry(PacketReader in) {
        if (!version.isAtLeast(ServerVersion.V1_20_5)) {
            readAll((Map<?, ?>) Nbt.read(in));
            return;
        }
        if (!in.string().equals(REGISTRY)) return;
        Map<Integer, ChatType> found = new HashMap<>();
        int size = in.varInt();
        for (int id = 0; id < size; id++) found.put(id, type(in.string(), in.bool() ? Nbt.read(in) : null));
        types = found;
    }

    private void readAll(Map<?, ?> registries) {
        if (!(registries.get(REGISTRY) instanceof Map<?, ?> registry)) return;
        Map<Integer, ChatType> found = new HashMap<>();
        for (Object entry : (List<?>) registry.get("value")) {
            Map<?, ?> values = (Map<?, ?>) entry;
            found.put((Integer) values.get("id"), type(String.valueOf(values.get("name")), values.get("element")));
        }
        types = found;
    }

    private static ChatType type(String name, Object element) {
        Object chat = element instanceof Map<?, ?> values ? values.get("chat") : null;
        Object decoration = chat instanceof Map<?, ?> values && values.containsKey("decoration") ? values.get("decoration") : chat;
        if (!(decoration instanceof Map<?, ?> values) || values.get("translation_key") == null) {
            return new ChatType(name, null, List.of());
        }
        List<String> parameters = values.get("parameters") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();
        return new ChatType(name, String.valueOf(values.get("translation_key")), parameters);
    }

    ChatType get(int number) {
        return types.getOrDefault(number, UNKNOWN);
    }
}
