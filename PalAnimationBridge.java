package com.draco.superpowers.client;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.network.RitualAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/**
 * Integrates with Player Animation Library (PAL) when present in mods/ to play the
 * custom Blockbench 3rd-person awakening pose (assets/superpowerssmp/player_animations/orb_consume.json),
 * while gracefully falling back to vanilla cinematic visuals if PAL is not installed.
 */
public final class PalAnimationBridge {
    private static final Identifier ORB_CONSUME_ANIM = SuperpowersMod.id("orb_consume");
    private static final Identifier LAYER_ID = SuperpowersMod.id("ritual_layer");

    private static boolean palAvailable = false;
    private static int localShakeTicks = 0;

    public static void init() {
        try {
            Class<?> accessClass = Class.forName("com.zigythebird.playeranim.api.PlayerAnimationAccess");
            palAvailable = accessClass != null;
            SuperpowersMod.LOGGER.info("Player Animation Library detected — 3rd-person Blockbench awakening poses enabled!");
        } catch (ClassNotFoundException ignored) {
            palAvailable = false;
            SuperpowersMod.LOGGER.info("Player Animation Library not installed — using built-in vanilla ritual visuals.");
        }
    }

    public static void onRitualEvent(Minecraft mc, RitualAnimPayload payload) {
        if (mc.level == null) return;
        Player target = mc.level.getPlayerByUUID(payload.playerUuid());

        if (payload.phase() == RitualAnimPayload.PHASE_START) {
            if (target == mc.player) {
                localShakeTicks = 50;
            }
            if (palAvailable && target instanceof AbstractClientPlayer clientPlayer) {
                tryTriggerPalAnimation(clientPlayer);
            }
        } else if (payload.phase() == RitualAnimPayload.PHASE_BURST && target == mc.player) {
            localShakeTicks = 12;
        }
    }

    public static void tickClient(Minecraft mc) {
        if (localShakeTicks > 0 && mc.player != null) {
            localShakeTicks--;
            float intensity = (localShakeTicks < 12) ? 0.8f : 0.25f;
            float jitter = (float) Math.sin(localShakeTicks * 1.9) * intensity;
            mc.player.setXRot(mc.player.getXRot() + jitter * 0.15f);
        }
    }

    private static void tryTriggerPalAnimation(AbstractClientPlayer player) {
        try {
            Class<?> access = Class.forName("com.zigythebird.playeranim.api.PlayerAnimationAccess");
            Method getAnimLayer = access.getMethod("getPlayerAnimationLayer", AbstractClientPlayer.class, Identifier.class);
            Object controller = getAnimLayer.invoke(null, player, LAYER_ID);
            if (controller != null) {
                Method trigger = controller.getClass().getMethod("triggerAnimation", Identifier.class);
                trigger.invoke(controller, ORB_CONSUME_ANIM);
            }
        } catch (Throwable t) {
            // Safe no-op if PAL API version differs; server-side levitation + orb + particles always play
        }
    }
}
