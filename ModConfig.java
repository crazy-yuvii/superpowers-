package com.draco.superpowers.config;

import com.draco.superpowers.SuperpowersMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
        .getConfigDir().resolve("superpowerssmp.json");

    public static ModConfig INSTANCE = new ModConfig();

    /** Drop 1 tier of a random power as a physical Power Orb when killed by another player. */
    public boolean pvpDropOrbOnDeath = true;

    /** Allow fireballs and Meteor Drop slams to break blocks (keep false for cleaner SMP bases). */
    public boolean allowBlockGriefing = false;

    /** Maximum number of distinct powers one player can stack (1-6). */
    public int maxStackedPowers = 6;

    /** Maximum upgrade tier per power (1-3). Tier 3 = Awakened. */
    public int maxPowerTier = 3;

    /** Multiplier applied to passive energy regeneration (1.0 = default). */
    public float energyRegenMultiplier = 1.0f;

    /** Multiplier applied to ability energy costs (lower = more overpowered). */
    public float energyCostMultiplier = 1.0f;

    /** Suppression duration in ticks when hit by a Nullifier Bomb (300 ticks = 15s). */
    public int nullifierDurationTicks = 300;

    /** Enable Overload aura & slight energy regen tradeoff when stacking 3+ powers. */
    public boolean enableOverloadBalance = true;

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                ModConfig loaded = GSON.fromJson(json, ModConfig.class);
                if (loaded != null) {
                    INSTANCE = loaded;
                    return;
                }
            } catch (Exception e) {
                SuperpowersMod.LOGGER.warn("Failed to read config, using defaults.", e);
            }
        }
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (IOException e) {
            SuperpowersMod.LOGGER.error("Failed to write config file.", e);
        }
    }
}
