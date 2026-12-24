/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import com.google.gson.JsonElement;
import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.io.PacketWriter;
import io.github.carlosliszt.seance.protocol.text.Text;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Messages of players in each format of the signed chat.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class ChatReaderTest {

    private static final int SIGNATURE = 256;

    private final List<String> received = new ArrayList<>();

    @Test
    void readsMessagesBeforeTheSignedChat() {
        ChatReader reader = reader(ServerVersion.V1_8);
        reader.chat(new PacketReader(new PacketWriter().string("{\"text\":\"hi\"}").int8(0).toByteArray()));
        reader.chat(new PacketReader(new PacketWriter().string("{\"text\":\"hi\"}").int8(2).toByteArray()));
        assertEquals(List.of("onMessage hi", "onActionBar hi"), received);
    }

    @ParameterizedTest
    @ValueSource(ints = {759, 760, 761, 764, 765, 766, 767, 770, 779})
    void readsMessagesOfPlayers(int protocol) {
        PacketWriter out = new PacketWriter();
        if (protocol == ServerVersion.V1_19) {
            out.string("{\"text\":\"hi\"}").bool(false).varInt(0).uuid(UUID.randomUUID());
        } else {
            if (protocol >= ServerVersion.V1_21_5) out.varInt(9);
            if (protocol >= ServerVersion.V1_19_3) {
                out.uuid(UUID.randomUUID()).varInt(1).bool(true).bytes(new byte[SIGNATURE]);
                out.string("hi").int64(1).int64(2).varInt(2).varInt(0).bytes(new byte[SIGNATURE]).varInt(5);
            } else {
                out.bool(true).varInt(3).bytes(new byte[3]).uuid(UUID.randomUUID()).varInt(2).bytes(new byte[2]);
                out.string("hi").bool(false).int64(1).int64(2).varInt(1).uuid(UUID.randomUUID()).varInt(4).bytes(new byte[4]);
            }
            out.bool(false).varInt(2).varInt(1).int64(1).varInt(protocol >= ServerVersion.V1_21 ? 1 : 0);
        }
        reader(protocol).player(new PacketReader(out.bytes(text(protocol, "Bob")).bool(false).toByteArray()));
        assertEquals(List.of("onMessage <Bob> hi"), received);
    }

    private static byte[] text(int protocol, String text) {
        if (protocol < ServerVersion.V1_20_3) return new PacketWriter().string("\"" + text + "\"").toByteArray();
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return new PacketWriter().int8(8).int16(bytes.length).bytes(bytes).toByteArray();
    }

    private ChatReader reader(int protocol) {
        ServerVersion version = new ServerVersion("test", protocol);
        ClientListener listener = (ClientListener) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{ClientListener.class}, (proxy, method, values) -> {
                    Object value = values[0];
                    received.add(method.getName() + " " + (value instanceof JsonElement text ? Text.of(text) : value));
                    return null;
                });
        return new ChatReader(version, new ChatTypes(version), listener);
    }
}
