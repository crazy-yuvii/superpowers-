package com.draco.superpowers.network;

import com.draco.superpowers.SuperpowersMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/**
 * Sent server -> nearby clients when a player starts or completes a Power Orb awakening ritual.
 * Drives 3rd-person Player Animation Library (if installed) + first-person camera zoom & shake.
 */
public record RitualAnimPayload(UUID playerUuid, String powerId, int phase) implements CustomPacketPayload {
    public static final int PHASE_START = 0;
    public static final int PHASE_BURST = 1;

    public static final Type<RitualAnimPayload> TYPE =
        new Type<>(SuperpowersMod.id("ritual_anim"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RitualAnimPayload> STREAM_CODEC =
        StreamCodec.of(
            (buf, p) -> {
                buf.writeUUID(p.playerUuid);
                buf.writeUtf(p.powerId);
                buf.writeVarInt(p.phase);
            },
            buf -> new RitualAnimPayload(buf.readUUID(), buf.readUtf(), buf.readVarInt())
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
