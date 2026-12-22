package com.draco.superpowers.network;

import com.draco.superpowers.SuperpowersMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PowerActionPayload(Action action) implements CustomPacketPayload {
    public static final Type<PowerActionPayload> TYPE =
        new Type<>(SuperpowersMod.id("power_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PowerActionPayload> STREAM_CODEC =
        StreamCodec.of(
            (buf, payload) -> buf.writeEnum(payload.action),
            buf -> new PowerActionPayload(buf.readEnum(Action.class))
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Action {
        PRIMARY,
        SECONDARY,
        CYCLE_NEXT
    }
}
