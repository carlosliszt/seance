/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.io;

import java.nio.charset.StandardCharsets;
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
public final class Nbt {

    private static final int END = 0;
    private static final int STRING = 8;
    private static final int LIST = 9;
    private static final int COMPOUND = 10;

    private Nbt() {
    }

    /**
     * Reads a value whose root has a name, as it was until 1.20.1.
     *
     * @return the root compound, empty if there is none
     */
    public static Map<?, ?> readNamed(PacketReader in) {
        int type = in.int8();
        if (type == END) return Map.of();
        in.text(in.unsigned16());
        return (Map<?, ?>) value(in, type);
    }

    /**
     * Reads a value whose root has no name.
     *
     * @return the value, or an empty map if there is none
     */
    public static Object read(PacketReader in) {
        int type = in.int8();
        return type == END ? Map.of() : value(in, type);
    }

    /**
     * Writes what was read by {@link #readNamed}.
     */
    public static void writeNamed(PacketWriter out, Map<?, ?> root) {
        out.int8(COMPOUND);
        write(out, "");
        write(out, root);
    }

    private static int type(Object value) {
        if (value instanceof Byte) return 1;
        if (value instanceof Short) return 2;
        if (value instanceof Integer) return 3;
        if (value instanceof Long) return 4;
        if (value instanceof Float) return 5;
        if (value instanceof Double) return 6;
        if (value instanceof byte[]) return 7;
        if (value instanceof String) return STRING;
        if (value instanceof List) return LIST;
        if (value instanceof Map) return COMPOUND;
        if (value instanceof int[]) return 11;
        if (value instanceof long[]) return 12;
        throw new IllegalArgumentException("Not a value of NBT: " + value);
    }

    private static void write(PacketWriter out, Object value) {
        switch (type(value)) {
            case 1 -> out.int8((Byte) value);
            case 2 -> out.int16((Short) value);
            case 3 -> out.int32((Integer) value);
            case 4 -> out.int64((Long) value);
            case 5 -> out.float32((Float) value);
            case 6 -> out.float64((Double) value);
            case 7 -> out.int32(((byte[]) value).length).bytes((byte[]) value);
            case STRING -> {
                byte[] text = ((String) value).getBytes(StandardCharsets.UTF_8);
                out.int16(text.length).bytes(text);
            }
            case LIST -> {
                List<?> list = (List<?>) value;
                out.int8(list.isEmpty() ? END : type(list.get(0))).int32(list.size());
                for (Object element : list) write(out, element);
            }
            case COMPOUND -> {
                ((Map<?, ?>) value).forEach((name, child) -> {
                    out.int8(type(child));
                    write(out, name);
                    write(out, child);
                });
                out.int8(END);
            }
            case 11 -> {
                out.int32(((int[]) value).length);
                for (int number : (int[]) value) out.int32(number);
            }
            default -> {
                out.int32(((long[]) value).length);
                for (long number : (long[]) value) out.int64(number);
            }
        }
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
            case STRING:
                return in.text(in.unsigned16());
            case LIST:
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
            case 12:
                long[] longs = new long[in.int32()];
                for (int i = 0; i < longs.length; i++) longs[i] = in.int64();
                return longs;
            default:
                throw new IllegalStateException("Unknown NBT type " + type);
        }
    }
}
