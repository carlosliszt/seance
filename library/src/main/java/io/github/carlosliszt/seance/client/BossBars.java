/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.client;

import io.github.carlosliszt.seance.protocol.ServerVersion;
import io.github.carlosliszt.seance.protocol.io.PacketReader;
import io.github.carlosliszt.seance.protocol.text.ColoredText;
import io.github.carlosliszt.seance.protocol.text.Text;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Follows the bars on the top of the screen. In 1.8 they are dragons and withers with a name.
 *
 * @author Carlos Miguel
 * @since 1.2.0
 */
final class BossBars {

    private static final String DEFAULT_COLOR = "purple";
    private static final List<String> COLORS = List.of("pink", "blue", "red", "green", "yellow", DEFAULT_COLOR, "white");

    private final ServerVersion version;
    private final ClientListener listener;
    private final Map<UUID, BossBarState> bars = new HashMap<>();

    BossBars(ServerVersion version, ClientListener listener) {
        this.version = version;
        this.listener = listener;
    }

    void read(PacketReader in) {
        UUID id = in.uuid();
        int action = in.varInt();
        if (action == 0) {
            update(new BossBarState(id, title(in), in.float32(), color(in)));
            return;
        }
        BossBarState bar = bars.get(id);
        if (bar == null) return;
        switch (action) {
            case 1 -> remove(id);
            case 2 -> update(bar.at(in.float32()));
            case 3 -> update(bar.titled(title(in)));
            case 4 -> update(bar.colored(color(in)));
            default -> {
                // Fog, music and dark sky
            }
        }
    }

    /**
     * What is known about a dragon or a wither of 1.8.
     *
     * @param name     {@code null} if it didn't change
     * @param progress {@code null} if it didn't change
     */
    void showBoss(int entity, String name, Float progress) {
        BossBarState bar = bars.getOrDefault(bossId(entity), new BossBarState(bossId(entity), "", 1, DEFAULT_COLOR));
        if (name != null) bar = bar.titled(name);
        if (progress != null) bar = bar.at(progress);
        update(bar);
    }

    void removeBoss(int entity) {
        remove(bossId(entity));
    }

    private static UUID bossId(int entity) {
        return new UUID(0, entity);
    }

    void clear() {
        List.copyOf(bars.keySet()).forEach(this::remove);
    }

    private String title(PacketReader in) {
        return ColoredText.of(Text.read(in, version));
    }

    private static String color(PacketReader in) {
        return COLORS.get(in.varInt());
    }

    private void update(BossBarState bar) {
        bars.put(bar.id(), bar);
        listener.onBossBar(bar);
    }

    private void remove(UUID id) {
        if (bars.remove(id) != null) listener.onBossBarRemoved(id);
    }
}
