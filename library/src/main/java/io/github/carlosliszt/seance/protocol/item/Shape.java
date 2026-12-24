/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.item;

import io.github.carlosliszt.seance.protocol.io.Nbt;
import io.github.carlosliszt.seance.protocol.io.PacketReader;

/**
 * How a value is written. It is only used to find where the value ends, because the ones that are not names or lore
 * don't matter to a test.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@FunctionalInterface
interface Shape {

    Shape NOTHING = in -> {
    };
    Shape VARINT = PacketReader::varInt;
    Shape BOOL = PacketReader::bool;
    Shape INT = PacketReader::int32;
    Shape LONG = PacketReader::int64;
    Shape FLOAT = PacketReader::float32;
    Shape DOUBLE = PacketReader::float64;
    Shape STRING = PacketReader::string;
    Shape UUID = PacketReader::uuid;
    Shape NBT = Nbt::read;

    void skip(PacketReader in);

    static Shape all(Shape... parts) {
        return in -> {
            for (Shape part : parts) part.skip(in);
        };
    }

    static Shape optional(Shape value) {
        return either(value, NOTHING);
    }

    static Shape list(Shape... element) {
        return in -> {
            for (int left = in.varInt(); left > 0; left--) all(element).skip(in);
        };
    }

    /**
     * A flag that chooses between two values.
     */
    static Shape either(Shape first, Shape second) {
        return in -> (in.bool() ? first : second).skip(in);
    }

    /**
     * The number of something registered in the server, or 0 and its whole value.
     */
    static Shape holder(Shape... value) {
        return in -> {
            if (in.varInt() == 0) all(value).skip(in);
        };
    }

    /**
     * Numbers of things registered in the server, or the name of a tag.
     */
    static Shape holders() {
        return in -> {
            int size = in.varInt() - 1;
            if (size < 0) in.string();
            for (int left = size; left > 0; left--) in.varInt();
        };
    }
}
