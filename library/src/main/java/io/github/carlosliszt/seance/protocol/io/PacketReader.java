/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.io;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Reads the types of the protocol.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class PacketReader {

    private final ByteBuffer buffer;

    public PacketReader(byte[] bytes) {
        buffer = ByteBuffer.wrap(bytes);
    }

    public int varInt() {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            byte next = buffer.get();
            value |= (next & 0x7F) << shift;
            if (next >= 0) return value;
        }
        throw new IllegalStateException("VarInt with more than 5 bytes");
    }

    public long varLong() {
        long value = 0;
        for (int shift = 0; shift < 70; shift += 7) {
            byte next = buffer.get();
            value |= (long) (next & 0x7F) << shift;
            if (next >= 0) return value;
        }
        throw new IllegalStateException("VarLong with more than 10 bytes");
    }

    public boolean bool() {
        return buffer.get() != 0;
    }

    public byte int8() {
        return buffer.get();
    }

    public int unsigned8() {
        return buffer.get() & 0xFF;
    }

    public short int16() {
        return buffer.getShort();
    }

    public int unsigned16() {
        return buffer.getShort() & 0xFFFF;
    }

    public int int32() {
        return buffer.getInt();
    }

    public long int64() {
        return buffer.getLong();
    }

    public float float32() {
        return buffer.getFloat();
    }

    public double float64() {
        return buffer.getDouble();
    }

    public String string() {
        return text(varInt());
    }

    String text(int length) {
        return new String(bytes(length), StandardCharsets.UTF_8);
    }

    public byte[] bytes(int length) {
        byte[] bytes = new byte[length];
        buffer.get(bytes);
        return bytes;
    }

    public UUID uuid() {
        return new UUID(int64(), int64());
    }

    public int position() {
        return buffer.position();
    }

    /**
     * The bytes read since a position.
     */
    public byte[] since(int start) {
        byte[] bytes = new byte[buffer.position() - start];
        buffer.get(start, bytes);
        return bytes;
    }

    /**
     * The bytes that were not read yet.
     */
    public byte[] rest() {
        return bytes(buffer.remaining());
    }
}
