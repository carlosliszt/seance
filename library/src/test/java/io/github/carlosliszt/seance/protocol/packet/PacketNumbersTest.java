/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.packet;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Packet numbers of each version.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class PacketNumbersTest {

    @ParameterizedTest
    @CsvSource({"47, 1", "107, 2", "340, 2", "393, 2"})
    void changesTheNumberOfTheChat(int protocol, int number) {
        assertEquals(number, new PacketNumbers(protocol).number(Phase.PLAY, Serverbound.CHAT));
    }

    @Test
    void removesPacketsThatNoLongerExist() {
        assertTrue(new PacketNumbers(ServerVersion.V1_16).has(Phase.PLAY, Serverbound.CONTAINER_ACK));
        assertFalse(new PacketNumbers(ServerVersion.V1_17).has(Phase.PLAY, Serverbound.CONTAINER_ACK));
    }

    @Test
    void ignoresPacketsThatDoNotMatter() {
        assertNull(new PacketNumbers(ServerVersion.V1_8).clientbound(Phase.PLAY, 0x7F));
    }

    @ParameterizedTest
    @ValueSource(ints = {47, 110, 340, 404, 498, 578, 754, 758, 760, 763, 764, 767, 774, 779})
    void knowsWhatAPlayerNeedsInEveryVersion(int protocol) {
        PacketNumbers numbers = new PacketNumbers(protocol);
        for (Serverbound packet : new Serverbound[]{Serverbound.CHAT, Serverbound.CLIENT_COMMAND, Serverbound.CLIENT_INFORMATION,
                Serverbound.COMMAND_SUGGESTION, Serverbound.CONTAINER_CLICK, Serverbound.CONTAINER_CLOSE, Serverbound.KEEP_ALIVE,
                Serverbound.MOVE_PLAYER_STATUS_ONLY, Serverbound.SET_CARRIED_ITEM}) {
            assertTrue(numbers.has(Phase.PLAY, packet), packet + " in " + protocol);
        }
        assertEquals(protocol >= ServerVersion.V1_20_2, numbers.has(Phase.LOGIN, Serverbound.LOGIN_ACKNOWLEDGED));
        assertEquals(protocol >= ServerVersion.V1_19, numbers.has(Phase.PLAY, Serverbound.CHAT_COMMAND));
    }
}
