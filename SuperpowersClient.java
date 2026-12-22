package com.draco.superpowers.client;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.network.PowerActionPayload;
import com.draco.superpowers.network.RitualAnimPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;

public final class SuperpowersClient implements ClientModInitializer {
    private static final KeyMapping.Category KEY_CATEGORY =
        KeyMapping.Category.register(SuperpowersMod.id("main"));

    public static KeyMapping PRIMARY_KEY;
    public static KeyMapping SECONDARY_KEY;
    public static KeyMapping CYCLE_KEY;
    public static KeyMapping TOGGLE_HUD_KEY;

    @Override
    public void onInitializeClient() {
        PRIMARY_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.superpowerssmp.primary", InputConstants.KEY_R, KEY_CATEGORY
        ));
        SECONDARY_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.superpowerssmp.secondary", InputConstants.KEY_V, KEY_CATEGORY
        ));
        CYCLE_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.superpowerssmp.cycle", InputConstants.KEY_G, KEY_CATEGORY
        ));
        TOGGLE_HUD_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.superpowerssmp.toggle_hud", InputConstants.KEY_H, KEY_CATEGORY
        ));

        PalAnimationBridge.init();

        ClientPlayNetworking.registerGlobalReceiver(RitualAnimPayload.TYPE, (payload, context) ->
            context.client().execute(() ->
                PalAnimationBridge.onRitualEvent(context.client(), payload)
            )
        );

        HudElementRegistry.attachElementAfter(
            VanillaHudElements.HOTBAR,
            SuperpowersMod.id("power_hud"),
            PowerHudOverlay::extract
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            while (PRIMARY_KEY.consumeClick()) {
                ClientPlayNetworking.send(new PowerActionPayload(PowerActionPayload.Action.PRIMARY));
            }
            while (SECONDARY_KEY.consumeClick()) {
                ClientPlayNetworking.send(new PowerActionPayload(PowerActionPayload.Action.SECONDARY));
            }
            while (CYCLE_KEY.consumeClick()) {
                ClientPlayNetworking.send(new PowerActionPayload(PowerActionPayload.Action.CYCLE_NEXT));
            }
            while (TOGGLE_HUD_KEY.consumeClick()) {
                PowerHudOverlay.toggleHud();
            }
            PalAnimationBridge.tickClient(client);
        });
    }
}
