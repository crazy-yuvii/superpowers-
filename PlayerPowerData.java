package com.draco.superpowers.data;

import com.draco.superpowers.power.PowerType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable persistent & synced record storing a player's stackable superpowers,
 * active selection, energy pool, toggle states, and suppression timer.
 */
public record PlayerPowerData(
    Map<String, Integer> powerTiers,
    String activePowerId,
    float energy,
    boolean flightActive,
    boolean speedAuraActive,
    boolean strengthAuraActive,
    boolean invisibilityActive,
    int phasingTicksRemaining,
    int suppressedTicksRemaining
) {
    public static final float MAX_ENERGY = 100.0f;

    public static final PlayerPowerData EMPTY = new PlayerPowerData(
        Map.of(),
        "",
        MAX_ENERGY,
        false,
        false,
        false,
        false,
        0,
        0
    );

    public static final Codec<PlayerPowerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("power_tiers").forGetter(PlayerPowerData::powerTiers),
        Codec.STRING.optionalFieldOf("active_power", "").forGetter(PlayerPowerData::activePowerId),
        Codec.FLOAT.optionalFieldOf("energy", MAX_ENERGY).forGetter(PlayerPowerData::energy),
        Codec.BOOL.optionalFieldOf("flight_active", false).forGetter(PlayerPowerData::flightActive),
        Codec.BOOL.optionalFieldOf("speed_aura", false).forGetter(PlayerPowerData::speedAuraActive),
        Codec.BOOL.optionalFieldOf("strength_aura", false).forGetter(PlayerPowerData::strengthAuraActive),
        Codec.BOOL.optionalFieldOf("invis_active", false).forGetter(PlayerPowerData::invisibilityActive),
        Codec.INT.optionalFieldOf("phasing_ticks", 0).forGetter(PlayerPowerData::phasingTicksRemaining),
        Codec.INT.optionalFieldOf("suppressed_ticks", 0).forGetter(PlayerPowerData::suppressedTicksRemaining)
    ).apply(instance, PlayerPowerData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerPowerData> STREAM_CODEC = StreamCodec.of(
        (buf, data) -> {
            buf.writeVarInt(data.powerTiers.size());
            for (var entry : data.powerTiers.entrySet()) {
                buf.writeUtf(entry.getKey());
                buf.writeVarInt(entry.getValue());
            }
            buf.writeUtf(data.activePowerId);
            buf.writeFloat(data.energy);
            buf.writeBoolean(data.flightActive);
            buf.writeBoolean(data.speedAuraActive);
            buf.writeBoolean(data.strengthAuraActive);
            buf.writeBoolean(data.invisibilityActive);
            buf.writeVarInt(data.phasingTicksRemaining);
            buf.writeVarInt(data.suppressedTicksRemaining);
        },
        buf -> {
            int size = buf.readVarInt();
            Map<String, Integer> map = new HashMap<>(size);
            for (int i = 0; i < size; i++) {
                map.put(buf.readUtf(), buf.readVarInt());
            }
            return new PlayerPowerData(
                Collections.unmodifiableMap(map),
                buf.readUtf(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt()
            );
        }
    );

    public boolean hasPower(PowerType type) {
        return getTier(type) > 0;
    }

    public int getTier(PowerType type) {
        return powerTiers.getOrDefault(type.id(), 0);
    }

    public int totalPowerCount() {
        return powerTiers.size();
    }

    public int totalTierSum() {
        int sum = 0;
        for (int t : powerTiers.values()) sum += t;
        return sum;
    }

    public boolean isOverloaded() {
        if (powerTiers.size() >= 3) return true;
        for (int t : powerTiers.values()) {
            if (t >= 3) return true;
        }
        return false;
    }

    public boolean isSuppressed() {
        return suppressedTicksRemaining > 0;
    }

    public boolean isPhasing() {
        return phasingTicksRemaining > 0 && !isSuppressed();
    }

    public PowerType activePower() {
        PowerType active = PowerType.byId(activePowerId);
        if (active != null && hasPower(active)) return active;
        for (PowerType type : PowerType.values()) {
            if (hasPower(type)) return type;
        }
        return null;
    }

    public List<PowerType> unlockedOrdered() {
        List<PowerType> list = new ArrayList<>();
        for (PowerType type : PowerType.values()) {
            if (hasPower(type)) list.add(type);
        }
        return list;
    }

    public PlayerPowerData withAddedTier(PowerType type, int maxTier) {
        Map<String, Integer> copy = new HashMap<>(powerTiers);
        int nextTier = Math.min(maxTier, copy.getOrDefault(type.id(), 0) + 1);
        copy.put(type.id(), nextTier);
        String nextActive = activePowerId.isEmpty() ? type.id() : activePowerId;
        return new PlayerPowerData(
            Collections.unmodifiableMap(copy), nextActive, energy,
            flightActive, speedAuraActive, strengthAuraActive, invisibilityActive,
            phasingTicksRemaining, suppressedTicksRemaining
        );
    }

    public PlayerPowerData withRemovedTier(PowerType type) {
        Map<String, Integer> copy = new HashMap<>(powerTiers);
        int cur = copy.getOrDefault(type.id(), 0);
        if (cur <= 1) {
            copy.remove(type.id());
        } else {
            copy.put(type.id(), cur - 1);
        }
        String nextActive = activePowerId;
        if (!copy.containsKey(nextActive)) {
            nextActive = copy.keySet().stream().findFirst().orElse("");
        }
        boolean nextFlight = flightActive && copy.containsKey(PowerType.FLIGHT.id());
        boolean nextSpeed = speedAuraActive && copy.containsKey(PowerType.SPEED.id());
        boolean nextStrength = strengthAuraActive && copy.containsKey(PowerType.STRENGTH.id());
        boolean nextInvis = invisibilityActive && copy.containsKey(PowerType.PHASING.id());
        int nextPhase = copy.containsKey(PowerType.PHASING.id()) ? phasingTicksRemaining : 0;
        return new PlayerPowerData(
            Collections.unmodifiableMap(copy), nextActive, energy,
            nextFlight, nextSpeed, nextStrength, nextInvis,
            nextPhase, suppressedTicksRemaining
        );
    }

    public PlayerPowerData withActivePower(PowerType type) {
        if (!hasPower(type)) return this;
        return new PlayerPowerData(
            powerTiers, type.id(), energy,
            flightActive, speedAuraActive, strengthAuraActive, invisibilityActive,
            phasingTicksRemaining, suppressedTicksRemaining
        );
    }

    public PlayerPowerData withEnergy(float newEnergy) {
        float clamped = Math.max(0.0f, Math.min(MAX_ENERGY, newEnergy));
        return new PlayerPowerData(
            powerTiers, activePowerId, clamped,
            flightActive, speedAuraActive, strengthAuraActive, invisibilityActive,
            phasingTicksRemaining, suppressedTicksRemaining
        );
    }

    public PlayerPowerData withStates(
        boolean flight, boolean speed, boolean strength, boolean invis,
        int phasingTicks, int suppressedTicks, float newEnergy
    ) {
        return new PlayerPowerData(
            powerTiers, activePowerId, Math.max(0.0f, Math.min(MAX_ENERGY, newEnergy)),
            flight, speed, strength, invis,
            Math.max(0, phasingTicks), Math.max(0, suppressedTicks)
        );
    }
}
