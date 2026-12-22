package com.draco.superpowers.power;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.network.ModNetworking;
import com.draco.superpowers.network.RitualAnimPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Drives the 2.5-second (50 tick) 3rd-person cinematic orb awakening ritual:
 * - Levitates player smoothly
 * - Spawns a spinning floating ItemDisplay orb in front of the player
 * - Spirals color-coded energy particles inward
 * - Triggers radial shockwave, sky pillar, and broadcast S2C animation payload
 */
public final class RitualManager {
    private static final int DURATION_TICKS = 50;

    private static final class ActiveRitual {
        final UUID playerUuid;
        final PowerType power;
        final UUID displayUuid;
        final Vec3 originPos;
        int ticksElapsed;

        ActiveRitual(UUID playerUuid, PowerType power, UUID displayUuid, Vec3 originPos) {
            this.playerUuid = playerUuid;
            this.power = power;
            this.displayUuid = displayUuid;
            this.originPos = originPos;
        }
    }

    private static final Map<UUID, ActiveRitual> ACTIVE = new HashMap<>();

    public static boolean isInRitual(ServerPlayer player) {
        return ACTIVE.containsKey(player.getUUID());
    }

    public static void startRitual(ServerPlayer player, PowerType power, ItemStack orbStack) {
        if (!(player.level() instanceof ServerLevel level)) return;

        UUID displayUuid = null;
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if (display != null) {
            display.setItemStack(orbStack.copy());
            Vec3 front = player.position().add(player.getLookAngle().scale(1.1)).add(0, 1.4, 0);
            display.setPos(front.x, front.y, front.z);
            display.setNoGravity(true);
            level.addFreshEntity(display);
            displayUuid = display.getUUID();
        }

        ACTIVE.put(player.getUUID(), new ActiveRitual(player.getUUID(), power, displayUuid, player.position()));
        ModNetworking.broadcastRitual(player, power.id(), RitualAnimPayload.PHASE_START);

        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2f, 0.7f);
    }

    public static void tickServer(MinecraftServer server) {
        Iterator<Map.Entry<UUID, ActiveRitual>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            ActiveRitual ritual = it.next().getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(ritual.playerUuid);
            if (player == null || !player.isAlive() || !(player.level() instanceof ServerLevel level)) {
                cleanupDisplay(server, ritual.displayUuid);
                it.remove();
                continue;
            }

            ritual.ticksElapsed++;
            float progress = Math.min(1.0f, ritual.ticksElapsed / (float) DURATION_TICKS);

            // Smooth levitation hover ~1.4 blocks above start position
            double targetY = ritual.originPos.y + Math.sin(progress * Math.PI * 0.65) * 1.45;
            double dy = (targetY - player.getY()) * 0.25;
            player.setDeltaMovement(0.0, dy, 0.0);
            player.hurtMarked = true;
            player.fallDistance = 0.0f;

            // Update spinning floating orb display in front of chest
            if (ritual.displayUuid != null) {
                Entity display = level.getEntity(ritual.displayUuid);
                if (display != null) {
                    double angle = ritual.ticksElapsed * 0.35;
                    double radius = Math.max(0.15, (1.0 - progress) * 1.1);
                    double ox = player.getX() + Math.cos(angle) * radius;
                    double oz = player.getZ() + Math.sin(angle) * radius;
                    double oy = player.getY() + 1.35 + Math.sin(progress * Math.PI) * 0.35;
                    display.setPos(ox, oy, oz);
                    display.setYRot((ritual.ticksElapsed * 22.0f) % 360.0f);
                }
            }

            // Inward color-coded particle spiral
            DustParticleOptions dust = new DustParticleOptions(ritual.power.argbColor() & 0xFFFFFF, 1.4f);
            double spiralRadius = (1.0 - progress) * 2.4 + 0.2;
            for (int arm = 0; arm < 3; arm++) {
                double a = ritual.ticksElapsed * 0.32 + arm * (Math.PI * 2.0 / 3.0);
                double px = player.getX() + Math.cos(a) * spiralRadius;
                double pz = player.getZ() + Math.sin(a) * spiralRadius;
                double py = player.getY() + 0.4 + progress * 1.5;
                level.sendParticles(dust, px, py, pz, 1, 0, 0, 0, 0);
            }

            if (ritual.ticksElapsed % 8 == 0) {
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_STEP,
                    SoundSource.PLAYERS, 0.9f, 0.7f + progress * 1.2f);
            }

            if (ritual.ticksElapsed >= DURATION_TICKS) {
                completeRitual(player, level, ritual);
                cleanupDisplay(server, ritual.displayUuid);
                it.remove();
            }
        }
    }

    private static void completeRitual(ServerPlayer player, ServerLevel level, ActiveRitual ritual) {
        PlayerPowerData oldData = ModAttachments.get(player);
        PlayerPowerData newData = oldData.withAddedTier(ritual.power, ModConfig.INSTANCE.maxPowerTier);
        ModAttachments.set(player, newData);
        int newTier = newData.getTier(ritual.power);

        ModNetworking.broadcastRitual(player, ritual.power.id(), RitualAnimPayload.PHASE_BURST);

        // Radial shockwave push (non-lethal, dramatic for SMP clips)
        AABB box = player.getBoundingBox().inflate(6.0);
        for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player)) {
            Vec3 push = nearby.position().subtract(player.position()).normalize().scale(1.15);
            nearby.push(push.x, 0.45, push.z);
            nearby.hurtMarked = true;
        }

        // Sky pillar & shockwave ring particles
        DustParticleOptions dust = new DustParticleOptions(ritual.power.argbColor() & 0xFFFFFF, 2.0f);
        for (int i = 0; i < 32; i++) {
            double a = (i / 32.0) * Math.PI * 2.0;
            level.sendParticles(dust, player.getX() + Math.cos(a) * 2.8, player.getY() + 1.0,
                player.getZ() + Math.sin(a) * 2.8, 2, 0.1, 0.1, 0.1, 0.05);
        }
        for (int y = 0; y < 24; y++) {
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + y * 0.7, player.getZ(), 2, 0.15, 0.1, 0.15, 0.01);
        }

        level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0f, 1.15f);
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.9f, 1.3f);

        String tierLabel = newTier >= 3 ? "AWAKENED (Tier 3)" : "Tier " + newTier;
        player.sendSystemMessage(
            Component.literal("✦ POWER AWAKENED: ")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal(ritual.power.displayName() + " — " + tierLabel).withStyle(ChatFormatting.AQUA))
        );
    }

    private static void cleanupDisplay(MinecraftServer server, UUID displayUuid) {
        if (displayUuid == null) return;
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(displayUuid);
            if (e != null) {
                e.discard();
                return;
            }
        }
    }
}
