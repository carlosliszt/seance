/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.world.Effect;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Follows the effects of potions on the player.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
final class Effects {

    private static final int TICKS = 20;
    /**
     * In the order of their numbers, which started from 1 before 1.20.2.
     */
    private static final List<String> NAMES = List.of("speed", "slowness", "haste", "mining_fatigue", "strength",
            "instant_health", "instant_damage", "jump_boost", "nausea", "regeneration", "resistance", "fire_resistance",
            "water_breathing", "invisibility", "blindness", "night_vision", "hunger", "weakness", "poison", "wither",
            "health_boost", "absorption", "saturation", "glowing", "levitation", "luck", "unluck", "slow_falling",
            "conduit_power", "dolphins_grace", "bad_omen", "hero_of_the_village", "darkness", "trial_omen", "raid_omen",
            "wind_charged", "weaving", "oozing", "infested", "breath_of_the_nautilus");

    private final ServerVersion version;
    private final ClientListener listener;
    private final Map<Integer, Effect> effects = new TreeMap<>();
    private int self;

    Effects(ServerVersion version, ClientListener listener) {
        this.version = version;
        this.listener = listener;
    }

    void setSelf(int entity) {
        self = entity;
    }

    void update(PacketReader in) {
        if (in.varInt() != self) return;
        int number = number(in);
        int amplifier = version.isAtLeast(ServerVersion.V1_20_5) ? in.varInt() : in.unsigned8();
        int ticks = in.varInt();
        effects.put(number, new Effect(name(number), amplifier + 1, ticks < 0 ? -1 : ticks / TICKS));
        show();
    }

    void remove(PacketReader in) {
        if (in.varInt() == self && effects.remove(number(in)) != null) show();
    }

    void clear() {
        effects.clear();
        show();
    }

    private void show() {
        listener.onEffects(List.copyOf(effects.values()));
    }

    private int number(PacketReader in) {
        int number = version.isAtLeast(ServerVersion.V1_18_2) ? in.varInt() : in.unsigned8();
        return version.isAtLeast(ServerVersion.V1_20_2) ? number : number - 1;
    }

    private static String name(int number) {
        return number >= 0 && number < NAMES.size() ? NAMES.get(number) : "#" + number;
    }
}
