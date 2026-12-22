package com.draco.superpowers.network;

import com.draco.superpowers.power.PowerManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class ModNetworking {
    public static void registerPayloads() {
        PayloadTypeRegistry.serverboundPlay().register(
            PowerActionPayload.TYPE, PowerActionPayload.STREAM_CODEC
        );
        PayloadTypeRegistry.clientboundPlay().register(
            RitualAnimPayload.TYPE, RitualAnimPayload.STREAM_CODEC
        );
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(PowerActionPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> PowerManager.handleAction(player, payload.action()));
        });
    }

    public static void broadcastRitual(ServerPlayer source, String powerId, int phase) {
        if (!(source.level() instanceof ServerLevel level)) return;
        RitualAnimPayload payload = new RitualAnimPayload(source.getUUID(), powerId, phase);
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(source) <= 96.0 * 96.0) {
                ServerPlayNetworking.send(viewer, payload);
            }
        }
    }
}
