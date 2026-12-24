/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads NBT into maps, lists, strings and numbers.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Nbt {

    private static final int END = 0;
    private static final int COMPOUND = 10;

    private Nbt() {
    }

    /**
     * @return the root compound, empty if there is none
     */
    static Map<?, ?> read(PacketReader in) {
        int type = in.int8();
        if (type == END) return Map.of();
        in.text(in.unsigned16());
        return (Map<?, ?>) value(in, type);
    }

    private static Object value(PacketReader in, int type) {
        switch (type) {
            case 1:
                return in.int8();
            case 2:
                return in.int16();
            case 3:
                return in.int32();
            case 4:
                return in.int64();
            case 5:
                return in.float32();
            case 6:
                return in.float64();
            case 7:
                return in.bytes(in.int32());
            case 8:
                return in.text(in.unsigned16());
            case 9:
                int element = in.int8();
                int size = in.int32();
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < size; i++) list.add(value(in, element));
                return list;
            case COMPOUND:
                Map<String, Object> compound = new LinkedHashMap<>();
                for (int child; (child = in.int8()) != END; ) compound.put(in.text(in.unsigned16()), value(in, child));
                return compound;
            case 11:
                int[] numbers = new int[in.int32()];
                for (int i = 0; i < numbers.length; i++) numbers[i] = in.int32();
                return numbers;
            default:
                throw new IllegalStateException("Unknown NBT type " + type);
        }
    }
}
