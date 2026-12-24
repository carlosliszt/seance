/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.seance.protocol.item;

import io.github.carlosliszt.seance.protocol.ServerVersion;

import java.util.HashMap;
import java.util.Map;

import static io.github.carlosliszt.seance.protocol.item.Shape.BOOL;
import static io.github.carlosliszt.seance.protocol.item.Shape.DOUBLE;
import static io.github.carlosliszt.seance.protocol.item.Shape.FLOAT;
import static io.github.carlosliszt.seance.protocol.item.Shape.INT;
import static io.github.carlosliszt.seance.protocol.item.Shape.LONG;
import static io.github.carlosliszt.seance.protocol.item.Shape.NBT;
import static io.github.carlosliszt.seance.protocol.item.Shape.NOTHING;
import static io.github.carlosliszt.seance.protocol.item.Shape.STRING;
import static io.github.carlosliszt.seance.protocol.item.Shape.UUID;
import static io.github.carlosliszt.seance.protocol.item.Shape.VARINT;
import static io.github.carlosliszt.seance.protocol.item.Shape.all;
import static io.github.carlosliszt.seance.protocol.item.Shape.either;
import static io.github.carlosliszt.seance.protocol.item.Shape.holder;
import static io.github.carlosliszt.seance.protocol.item.Shape.holders;
import static io.github.carlosliszt.seance.protocol.item.Shape.list;
import static io.github.carlosliszt.seance.protocol.item.Shape.optional;

/**
 * How each item component is written in a version, from 1.20.5 on.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ComponentShapes {

    private static final Shape SOUND = holder(STRING, optional(FLOAT));
    private static final Shape HOLDERS = holders();
    private static final Shape INT_OR_NAME = either(INT, STRING);
    private static final Shape FLOAT_OR_NAME = either(FLOAT, STRING);
    private static final Shape PROPERTIES = list(STRING, STRING, optional(STRING));

    private final Map<String, Shape> shapes = new HashMap<>();
    private final ServerVersion version;

    /**
     * @param component a component with its number
     * @param item      an item that can be empty
     * @param template  an item inside another one
     */
    ComponentShapes(ServerVersion version, Shape component, Shape item, Shape template) {
        this.version = version;
        boolean hidesInTooltip = !since(ServerVersion.V1_21_5);
        Shape inTooltip = hidesInTooltip ? BOOL : NOTHING;

        for (String name : new String[]{"creative_slot_lock", "hide_additional_tooltip", "hide_tooltip", "fire_resistant",
                "glider", "waxed"}) shapes.put(name, NOTHING);
        for (String name : new String[]{"custom_data", "custom_name", "item_name", "intangible_projectile", "map_decorations",
                "debug_stick_state", "bucket_entity_data", "recipes", "lock", "container_loot", "dispense_behavior"}) {
            shapes.put(name, NBT);
        }
        for (String name : new String[]{"item_model", "tooltip_style", "note_block_sound"}) shapes.put(name, STRING);

        addBasics(inTooltip);
        addUses();
        addEquipment(inTooltip);
        addContents(component, item, template, inTooltip);
        addDecorations(inTooltip);
    }

    /**
     * The shape of a component. The ones that are not here are numbers.
     */
    Shape get(String name) {
        return shapes.getOrDefault(name, VARINT);
    }

    private boolean since(int protocol) {
        return version.isAtLeast(protocol);
    }

    private void addBasics(Shape inTooltip) {
        shapes.put("unbreakable", inTooltip);
        shapes.put("lore", list(NBT));
        shapes.put("enchantment_glint_override", BOOL);
        shapes.put("enchantments", all(list(VARINT, VARINT), inTooltip));
        shapes.put("stored_enchantments", all(list(VARINT, VARINT), inTooltip));
        shapes.put("dyed_color", all(INT, inTooltip));
        shapes.put("map_color", INT);
        shapes.put("potion_duration_scale", FLOAT);
        shapes.put("minimum_attack_charge", FLOAT);
        shapes.put("use_effects", all(BOOL, BOOL, FLOAT));
        if (since(ServerVersion.V1_21_4)) {
            shapes.put("custom_model_data", all(list(FLOAT), list(BOOL), list(STRING), list(INT)));
        }
        shapes.put("tooltip_display", all(since(ServerVersion.V26_4) ? BOOL : NOTHING, BOOL, list(VARINT)));

        Shape id = since(ServerVersion.V1_21) ? STRING : all(UUID, STRING);
        Shape display = since(ServerVersion.V1_21_6) ? in -> {
            if (in.varInt() == 2) NBT.skip(in);
        } : NOTHING;
        shapes.put("attribute_modifiers", all(list(VARINT, id, DOUBLE, VARINT, VARINT, display), inTooltip));
        if (!since(ServerVersion.V26_1)) {
            for (String name : new String[]{"damage_type", "chicken/variant", "zombie_nautilus/variant"}) {
                shapes.put(name, either(VARINT, STRING));
            }
        }
    }

    private void addUses() {
        Shape effect = all(VARINT, effectDetails());
        shapes.put("potion_contents", all(optional(VARINT), optional(INT), list(effect),
                since(ServerVersion.V1_21_2) ? optional(STRING) : NOTHING));
        shapes.put("suspicious_stew_effects", list(VARINT, VARINT));

        Shape teleport = since(ServerVersion.V26_3) ? all(FLOAT, BOOL) : FLOAT;
        Shape[] kinds = {all(list(effect), FLOAT), HOLDERS, NOTHING, teleport, SOUND};
        Shape consumeEffects = list(in -> kinds[in.varInt()].skip(in));
        Shape consumeSound = since(ServerVersion.V26_4) ? optional(SOUND) : SOUND;
        shapes.put("consumable", all(FLOAT, VARINT, consumeSound, BOOL, consumeEffects));
        shapes.put("death_protection", consumeEffects);
        shapes.put("use_cooldown", all(FLOAT, optional(STRING)));
        shapes.put("mob_visibility", all(HOLDERS, FLOAT));
        shapes.put("compostable", INT_OR_NAME);
        shapes.put("cooking_fuel", all(INT_OR_NAME, FLOAT_OR_NAME));
        shapes.put("brewing_fuel", all(INT_OR_NAME, FLOAT_OR_NAME));
    }

    /**
     * An effect can hide another one, with less strength.
     */
    private static Shape effectDetails() {
        return in -> {
            do all(VARINT, VARINT, BOOL, BOOL, BOOL).skip(in);
            while (in.bool());
        };
    }

    private void addEquipment(Shape inTooltip) {
        shapes.put("tool", all(list(HOLDERS, optional(FLOAT), optional(BOOL)), FLOAT, VARINT,
                since(ServerVersion.V1_21_5) ? BOOL : NOTHING));
        shapes.put("weapon", all(VARINT, FLOAT));
        shapes.put("attack_range", all(FLOAT, FLOAT, FLOAT, FLOAT, FLOAT, FLOAT));
        shapes.put("repairable", HOLDERS);
        shapes.put("damage_resistant", since(ServerVersion.V26_1) ? HOLDERS : STRING);
        shapes.put("break_sound", SOUND);

        Shape sound = since(ServerVersion.V26_4) ? optional(SOUND) : SOUND;
        shapes.put("equippable", all(VARINT, sound, optional(STRING), optional(STRING), optional(HOLDERS), BOOL, BOOL, BOOL,
                since(ServerVersion.V1_21_5) ? BOOL : NOTHING, since(ServerVersion.V1_21_6) ? all(BOOL, sound) : NOTHING));

        shapes.put("blocks_attacks", all(FLOAT, FLOAT, list(FLOAT, optional(HOLDERS), FLOAT, FLOAT), FLOAT, FLOAT, FLOAT,
                optional(since(ServerVersion.V26_1) ? HOLDERS : STRING), optional(SOUND), optional(SOUND)));
        shapes.put("piercing_weapon", all(BOOL, BOOL, optional(SOUND), optional(SOUND)));
        Shape condition = optional(all(VARINT, FLOAT, FLOAT));
        shapes.put("kinetic_weapon", all(VARINT, VARINT, condition, condition, condition, FLOAT, FLOAT, optional(SOUND),
                optional(SOUND)));
        for (String name : new String[]{"swing_animation", "attack_animation", "interact_animation"}) {
            shapes.put(name, all(VARINT, VARINT));
        }

        Shape pattern = holder(STRING, since(ServerVersion.V1_21_5) ? NOTHING : VARINT, NBT, BOOL);
        shapes.put("trim", all(trimMaterial(), pattern, inTooltip));
        shapes.put("provides_trim_material", since(ServerVersion.V26_1) ? trimMaterial() : either(trimMaterial(), STRING));
    }

    private Shape trimMaterial() {
        if (since(ServerVersion.V26_3)) return holder(STRING, NBT);
        return holder(STRING, since(ServerVersion.V1_21_5) ? NOTHING : VARINT, since(ServerVersion.V1_21_4) ? NOTHING : FLOAT,
                list(since(ServerVersion.V1_21_2) ? STRING : VARINT, STRING), NBT);
    }

    private void addContents(Shape component, Shape item, Shape template, Shape inTooltip) {
        boolean templates = since(ServerVersion.V26_1);
        Shape inside = templates ? template : item;
        shapes.put("container", list(templates ? optional(template) : item));
        shapes.put("charged_projectiles", list(inside));
        shapes.put("bundle_contents", list(inside));
        shapes.put("use_remainder", inside);
        shapes.put("sulfur_cube_content", inside);
        if (since(ServerVersion.V26_3)) {
            Shape side = optional(template);
            shapes.put("pot_decorations", all(side, side, side, side));
        } else {
            shapes.put("pot_decorations", list(VARINT));
        }

        Shape foodEffects = list(VARINT, effectDetails(), FLOAT);
        Shape food = all(VARINT, FLOAT, BOOL);
        if (since(ServerVersion.V1_21_2)) shapes.put("food", food);
        else shapes.put("food", all(food, FLOAT, since(ServerVersion.V1_21) ? optional(item) : NOTHING, foodEffects));

        Shape states = list(STRING, either(STRING, all(optional(STRING), optional(STRING))));
        Shape predicates = since(ServerVersion.V1_21_11) ? list(BOOL, VARINT, NBT) : list(VARINT, NBT);
        Shape block = all(optional(HOLDERS), optional(states), optional(NBT),
                since(ServerVersion.V1_21_5) ? all(list(component), predicates) : NOTHING);
        shapes.put("can_place_on", all(list(block), inTooltip));
        shapes.put("can_break", all(list(block), inTooltip));

        Shape typed = since(ServerVersion.V1_21_9) ? all(VARINT, NBT) : NBT;
        shapes.put("entity_data", typed);
        shapes.put("block_entity_data", typed);
        shapes.put("bees", list(typed, VARINT, VARINT));
        shapes.put("block_state", list(STRING, STRING));
    }

    private void addDecorations(Shape inTooltip) {
        shapes.put("writable_book_content", list(STRING, optional(STRING)));
        shapes.put("written_book_content", all(STRING, optional(STRING), STRING, VARINT, list(NBT, optional(NBT)), BOOL));
        shapes.put("lodestone_tracker", all(optional(all(STRING, LONG)), BOOL));
        Shape explosion = all(VARINT, list(INT), list(INT), BOOL, BOOL);
        shapes.put("firework_explosion", explosion);
        shapes.put("fireworks", all(VARINT, list(explosion)));
        shapes.put("banner_patterns", list(holder(STRING, STRING), VARINT));
        shapes.put("painting/variant", holder(VARINT, VARINT, STRING, optional(NBT), optional(NBT)));
        shapes.put("provides_banner_patterns", since(ServerVersion.V26_1) ? HOLDERS : STRING);

        Shape partialProfile = all(optional(STRING), optional(UUID), PROPERTIES);
        shapes.put("profile", !since(ServerVersion.V1_21_9) ? partialProfile
                : all(either(all(UUID, STRING, PROPERTIES), partialProfile), optional(STRING), optional(STRING),
                optional(STRING), optional(BOOL)));

        Shape instrument = !since(ServerVersion.V1_21_2) ? holder(SOUND, VARINT, FLOAT)
                : holder(SOUND, FLOAT, FLOAT, since(ServerVersion.V26_3) ? VARINT : NOTHING, NBT);
        boolean byName = since(ServerVersion.V1_21_5) && !since(ServerVersion.V26_1);
        shapes.put("instrument", byName ? either(instrument, STRING) : instrument);
        Shape song = holder(SOUND, NBT, FLOAT, VARINT);
        shapes.put("jukebox_playable", since(ServerVersion.V26_1) ? song : all(either(song, STRING), inTooltip));

        Shape lines = all(NBT, NBT, NBT, NBT);
        Shape sign = all(lines, optional(lines), VARINT, BOOL);
        shapes.put("sign_text_front", sign);
        shapes.put("sign_text_back", sign);
    }
}
