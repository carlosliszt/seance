/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.packet.Clientbound;
import io.github.carlosliszt.seance.protocol.sound.SoundNames;
import io.github.carlosliszt.seance.world.Sound;

import java.util.List;

/**
 * Reads the sounds of the world and of the entities.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
final class SoundReader {

    private static final String NAMESPACE = "minecraft:";
    private static final float OLD_PITCH = 63;

    private final ServerVersion version;
    private final List<String> names;

    SoundReader(ServerVersion version) {
        this.version = version;
        names = SoundNames.of(version.protocol());
    }

    Sound read(Clientbound type, PacketReader in) {
        String name = type == Clientbound.CUSTOM_SOUND ? in.string() : name(in);
        if (version.isAtLeast(ServerVersion.V1_9)) in.varInt();
        if (type == Clientbound.SOUND_ENTITY) in.varInt();
        else in.bytes(3 * Integer.BYTES);
        float volume = in.float32();
        float pitch = version.isAtLeast(ServerVersion.V1_10) ? in.float32() : in.unsigned8() / OLD_PITCH;
        return new Sound(name.startsWith(NAMESPACE) ? name.substring(NAMESPACE.length()) : name, volume, pitch);
    }

    /**
     * Since 1.19.3, sounds that are not from the game come with 0 and their name.
     */
    private String name(PacketReader in) {
        int number = in.varInt();
        if (version.isAtLeast(ServerVersion.V1_19_3)) {
            if (number == 0) {
                String name = in.string();
                if (in.bool()) in.float32();
                return name;
            }
            number--;
        }
        return number < names.size() ? names.get(number) : "#" + number;
    }
}
