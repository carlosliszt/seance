/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.packet;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Numbers of the packets in a protocol version, read from {@code packets.txt}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class PacketNumbers {

    private final Map<Phase, Map<Integer, Clientbound>> clientbound = new EnumMap<>(Phase.class);
    private final Map<Phase, Map<Serverbound, Integer>> serverbound = new EnumMap<>(Phase.class);

    public PacketNumbers(int protocol) {
        for (Phase phase : Phase.values()) {
            clientbound.put(phase, new HashMap<>());
            serverbound.put(phase, new EnumMap<>(Serverbound.class));
        }
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                PacketNumbers.class.getResourceAsStream("packets.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = lines.readLine()) != null; ) {
                if (!line.isEmpty() && !line.startsWith("#")) add(line.split(" "), protocol);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private void add(String[] line, int protocol) {
        String number = "-";
        for (int i = 3; i < line.length; i++) {
            int separator = line[i].indexOf('=');
            if (Integer.parseInt(line[i].substring(0, separator)) <= protocol) number = line[i].substring(separator + 1);
        }
        if (number.equals("-")) return;
        Phase phase = Phase.valueOf(line[1].toUpperCase());
        int id = Integer.parseInt(number, 16);
        if (line[0].equals("clientbound")) clientbound.get(phase).put(id, Clientbound.valueOf(line[2]));
        else serverbound.get(phase).put(Serverbound.valueOf(line[2]), id);
    }

    /**
     * The packet with a number, or {@code null} if it doesn't matter to a player.
     */
    public Clientbound clientbound(Phase phase, int number) {
        return clientbound.get(phase).get(number);
    }

    public boolean has(Phase phase, Serverbound packet) {
        return serverbound.get(phase).containsKey(packet);
    }

    public int number(Phase phase, Serverbound packet) {
        Integer number = serverbound.get(phase).get(packet);
        if (number == null) throw new IllegalStateException("This version has no " + packet + " in " + phase);
        return number;
    }
}
