/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.Nbt;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the packets of the chat, which changed in almost every version since 1.19.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ChatReader {

    private static final int ACTION_BAR = 2;
    private static final int PARTIALLY_FILTERED = 2;
    private static final int SIGNATURE = 256;

    private final ServerVersion version;
    private final ChatTypes types;
    private final ClientListener listener;

    ChatReader(ServerVersion version, ChatTypes types, ClientListener listener) {
        this.version = version;
        this.types = types;
        this.listener = listener;
    }

    /**
     * Any message, before 1.19.
     */
    void chat(PacketReader in) {
        JsonElement message = component(in);
        show(message, in.int8() == ACTION_BAR);
    }

    /**
     * A message that is not from a player.
     */
    void system(PacketReader in) {
        JsonElement message = component(in);
        boolean actionBar = version.isAtLeast(ServerVersion.V1_19_1) ? in.bool()
                : types.get(in.varInt()).name().equals("minecraft:game_info");
        show(message, actionBar);
    }

    private void show(JsonElement message, boolean actionBar) {
        if (actionBar) listener.onActionBar(ColoredText.of(message));
        else listener.onMessage(message);
    }

    /**
     * A message in the name of a player, but without signature.
     */
    void disguised(PacketReader in) {
        decorate(in, component(in));
    }

    void player(PacketReader in) {
        if (!version.isAtLeast(ServerVersion.V1_19_1)) {
            firstPlayerChat(in);
            return;
        }
        if (version.isAtLeast(ServerVersion.V1_19_3)) {
            if (version.isAtLeast(ServerVersion.V1_21_5)) in.varInt();
            in.uuid();
            in.varInt();
            if (in.bool()) in.bytes(SIGNATURE);
        } else {
            if (in.bool()) in.bytes(in.varInt());
            in.uuid();
            in.bytes(in.varInt());
        }

        JsonElement content = new JsonPrimitive(in.string());
        if (!version.isAtLeast(ServerVersion.V1_19_3) && in.bool()) content = component(in);
        in.int64();
        in.int64();
        for (int left = in.varInt(); left > 0; left--) skipSeenMessage(in);
        if (in.bool()) content = component(in);
        if (in.varInt() == PARTIALLY_FILTERED) in.bytes(in.varInt() * Long.BYTES);
        decorate(in, content);
    }

    private void skipSeenMessage(PacketReader in) {
        if (version.isAtLeast(ServerVersion.V1_19_3)) {
            if (in.varInt() == 0) in.bytes(SIGNATURE);
        } else {
            in.uuid();
            in.bytes(in.varInt());
        }
    }

    /**
     * The format of 1.19, which lasted only one version.
     */
    private void firstPlayerChat(PacketReader in) {
        JsonElement content = component(in);
        if (in.bool()) content = component(in);
        ChatTypes.ChatType type = types.get(in.varInt());
        in.uuid();
        JsonElement sender = component(in);
        listener.onMessage(type.decorate(sender, in.bool() ? component(in) : null, content));
    }

    private void decorate(PacketReader in, JsonElement content) {
        ChatTypes.ChatType type = type(in);
        JsonElement sender = component(in);
        listener.onMessage(type.decorate(sender, in.bool() ? component(in) : null, content));
    }

    /**
     * Since 1.21, the whole type can come in place of its number.
     */
    private ChatTypes.ChatType type(PacketReader in) {
        int number = in.varInt();
        if (!version.isAtLeast(ServerVersion.V1_21)) return types.get(number);
        if (number > 0) return types.get(number - 1);
        ChatTypes.ChatType type = decoration(in);
        decoration(in);
        return type;
    }

    private static ChatTypes.ChatType decoration(PacketReader in) {
        String translation = in.string();
        List<String> parameters = new ArrayList<>();
        String[] names = {"sender", "target", "content"};
        for (int left = in.varInt(); left > 0; left--) parameters.add(names[in.varInt()]);
        Nbt.read(in);
        return new ChatTypes.ChatType("", translation, parameters);
    }

    private JsonElement component(PacketReader in) {
        return Text.read(in, version);
    }
}
