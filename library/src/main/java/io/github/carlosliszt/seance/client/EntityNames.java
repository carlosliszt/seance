/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.Nbt;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.text.Text;

/**
 * Finds the name given by a plugin among the data of an entity.
 *
 * @author Carlos Miguel
 * @since 1.1.0
 */
final class EntityNames {

    private static final int NAME = 2;
    private static final int END = 0xFF;
    private static final int OLD_END = 0x7F;

    private final ServerVersion version;

    EntityNames(ServerVersion version) {
        this.version = version;
    }

    /**
     * @return the name, or {@code null} if it is not there or comes after something that can't be read
     */
    String read(PacketReader in) {
        return version.isAtLeast(ServerVersion.V1_9) ? find(in) : findOld(in);
    }

    private String findOld(PacketReader in) {
        for (int header; (header = in.unsigned8()) != OLD_END; ) {
            int type = header >> 5;
            if ((header & 0x1F) == NAME && type == 4) return Text.plain(in.string());
            switch (type) {
                case 0 -> in.int8();
                case 1 -> in.int16();
                case 2, 3 -> in.int32();
                case 4 -> in.string();
                case 6, 7 -> in.bytes(3 * Integer.BYTES);
                default -> {
                    return null;
                }
            }
        }
        return null;
    }

    private String find(PacketReader in) {
        boolean component = version.isAtLeast(ServerVersion.V1_13);
        for (int index; (index = in.unsigned8()) != END; ) {
            int type = in.varInt();
            if (index == NAME && !component) return Text.plain(in.string());
            if (index == NAME) return in.bool() ? Text.of(Text.read(in, version)) : "";
            if (!skip(in, type)) return null;
        }
        return null;
    }

    /**
     * Passes a value by its type. New types were always added in the middle, so the old numbers are used here.
     *
     * @return whether the type is known
     */
    private boolean skip(PacketReader in, int type) {
        int known = type;
        if (version.isAtLeast(ServerVersion.V1_19_3)) {
            if (type == 2) {
                in.varLong();
                return true;
            }
            if (type > 2) known--;
        }
        if (!version.isAtLeast(ServerVersion.V1_13) && known >= 5) known++;
        switch (known) {
            case 0, 7 -> in.int8();
            case 1, 11, 13 -> in.varInt();
            case 2 -> in.float32();
            case 3 -> in.string();
            case 4 -> Text.read(in, version);
            case 5 -> {
                if (in.bool()) Text.read(in, version);
            }
            case 8 -> in.bytes(3 * Float.BYTES);
            case 9 -> in.int64();
            case 10 -> {
                if (in.bool()) in.int64();
            }
            case 12 -> {
                if (in.bool()) in.uuid();
            }
            case 14 -> {
                // Another kind of block entered here in 1.19.4
                if (version.isAtLeast(ServerVersion.V1_19_4)) in.varInt();
                else Nbt.readNamed(in);
            }
            default -> {
                // Of the lists of particles, only the empty ones can be passed
                if (isPose(type)) in.varInt();
                else return isParticles(type) && in.varInt() == 0;
            }
        }
        return true;
    }

    private boolean isParticles(int type) {
        return version.isAtLeast(ServerVersion.V1_20_5) && type == (version.isAtLeast(ServerVersion.V1_21_9) ? 17 : 18);
    }

    private boolean isPose(int type) {
        int pose;
        if (!version.isAtLeast(ServerVersion.V1_19_3)) pose = 18;
        else if (!version.isAtLeast(ServerVersion.V1_19_4)) pose = 19;
        else if (!version.isAtLeast(ServerVersion.V1_20_5) || version.isAtLeast(ServerVersion.V1_21_9)) pose = 20;
        else pose = 21;
        return type == pose;
    }
}
