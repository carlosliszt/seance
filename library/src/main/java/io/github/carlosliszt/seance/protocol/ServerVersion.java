/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol;

/**
 * Version of a server, as it answers to the server list.
 *
 * @param name     what the server calls itself, such as {@code Paper 1.21.4}
 * @param protocol number of the protocol, which tells how the packets are written
 * @author Carlos Miguel
 * @since 1.0.0
 */
public record ServerVersion(String name, int protocol) {

    public static final int V1_8 = 47;
    public static final int V1_9 = 107;
    public static final int V1_10 = 210;
    public static final int V1_11 = 315;
    public static final int V1_13 = 393;
    public static final int V1_13_1 = 401;
    public static final int V1_13_2 = 404;
    public static final int V1_14 = 477;
    public static final int V1_15 = 573;
    public static final int V1_16 = 735;
    public static final int V1_16_2 = 751;
    public static final int V1_17 = 755;
    public static final int V1_17_1 = 756;
    public static final int V1_18 = 757;
    public static final int V1_18_2 = 758;
    public static final int V1_19 = 759;
    public static final int V1_19_1 = 760;
    public static final int V1_19_3 = 761;
    public static final int V1_19_4 = 762;
    public static final int V1_20 = 763;
    public static final int V1_20_2 = 764;
    public static final int V1_20_3 = 765;
    public static final int V1_20_5 = 766;
    public static final int V1_21 = 767;
    public static final int V1_21_2 = 768;
    public static final int V1_21_4 = 769;
    public static final int V1_21_5 = 770;
    public static final int V1_21_6 = 771;
    public static final int V1_21_9 = 773;
    public static final int V1_21_11 = 774;
    public static final int V26_1 = 775;
    public static final int V26_2 = 776;
    public static final int V26_3 = 777;
    public static final int V26_4 = 778;
    public static final int V26_4_1 = 779;

    public boolean isAtLeast(int protocol) {
        return this.protocol >= protocol;
    }

    public boolean isSupported() {
        return protocol >= V1_8 && protocol <= V26_4_1;
    }

    @Override
    public String toString() {
        return name + " (protocol " + protocol + ")";
    }
}
