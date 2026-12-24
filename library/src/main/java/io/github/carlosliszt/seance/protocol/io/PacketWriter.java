/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.io;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Writes the types of the protocol.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class PacketWriter {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    public PacketWriter varInt(int value) {
        while ((value & ~0x7F) != 0) {
            out.write(value & 0x7F | 0x80);
            value >>>= 7;
        }
        out.write(value);
        return this;
    }

    public PacketWriter bool(boolean value) {
        return int8(value ? 1 : 0);
    }

    public PacketWriter int8(int value) {
        out.write(value);
        return this;
    }

    public PacketWriter int16(int value) {
        return bytes(ByteBuffer.allocate(2).putShort((short) value).array());
    }

    public PacketWriter int32(int value) {
        return bytes(ByteBuffer.allocate(4).putInt(value).array());
    }

    public PacketWriter int64(long value) {
        return bytes(ByteBuffer.allocate(8).putLong(value).array());
    }

    public PacketWriter float32(float value) {
        return int32(Float.floatToIntBits(value));
    }

    public PacketWriter float64(double value) {
        return int64(Double.doubleToLongBits(value));
    }

    public PacketWriter string(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        return varInt(bytes.length).bytes(bytes);
    }

    public PacketWriter uuid(UUID value) {
        return int64(value.getMostSignificantBits()).int64(value.getLeastSignificantBits());
    }

    public PacketWriter bytes(byte[] bytes) {
        out.writeBytes(bytes);
        return this;
    }

    public byte[] toByteArray() {
        return out.toByteArray();
    }
}
