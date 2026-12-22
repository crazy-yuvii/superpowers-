package com.draco.superpowers.power;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum PowerType implements StringRepresentable {
    FLIGHT("flight", "Super Flight", 0xFF38BDF8, 18.0f, 30, 0.22f, 0.74f, 0.97f),
    SPEED("speed", "Super Speed", 0xFFFACC15, 16.0f, 35, 0.98f, 0.80f, 0.08f),
    TELEKINESIS("telekinesis", "Telekinesis", 0xFFA855F7, 20.0f, 40, 0.66f, 0.33f, 0.97f),
    ELEMENTAL("elemental", "Fire & Lightning", 0xFFF97316, 22.0f, 45, 0.98f, 0.45f, 0.09f),
    STRENGTH("strength", "Super Strength", 0xFFEF4444, 24.0f, 55, 0.94f, 0.27f, 0.27f),
    PHASING("phasing", "Invisibility & Phasing", 0xFF2DD4BF, 20.0f, 50, 0.18f, 0.83f, 0.75f);

    public static final Codec<PowerType> CODEC = StringRepresentable.fromEnum(PowerType::values);

    private final String id;
    private final String displayName;
    private final int argbColor;
    private final float baseEnergyCost;
    private final int baseCooldownTicks;
    private final float r;
    private final float g;
    private final float b;

    PowerType(String id, String displayName, int argbColor, float baseEnergyCost, int baseCooldownTicks, float r, float g, float b) {
        this.id = id;
        this.displayName = displayName;
        this.argbColor = argbColor;
        this.baseEnergyCost = baseEnergyCost;
        this.baseCooldownTicks = baseCooldownTicks;
        this.r = r;
        this.g = g;
        this.b = b;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public int argbColor() {
        return argbColor;
    }

    public float energyCost(int tier) {
        float discount = 1.0f - Math.min(2, Math.max(0, tier - 1)) * 0.12f;
        return baseEnergyCost * discount;
    }

    public int cooldownTicks(int tier) {
        float scale = 1.0f - Math.min(2, Math.max(0, tier - 1)) * 0.18f;
        return Math.max(10, Math.round(baseCooldownTicks * scale));
    }

    public float red() { return r; }
    public float green() { return g; }
    public float blue() { return b; }

    @Override
    public String getSerializedName() {
        return id;
    }

    public static PowerType byId(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        for (PowerType type : values()) {
            if (type.id.equals(key)) return type;
        }
        return null;
    }
}
