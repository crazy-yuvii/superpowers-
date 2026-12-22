package com.draco.superpowers.power;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.item.ModItems;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class PowerEventHandlers {
    public static void register() {
        // PvP Orb Drop on Death (SMP Wars & Revenge Arcs)
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!ModConfig.INSTANCE.pvpDropOrbOnDeath) return;
            if (!(entity instanceof ServerPlayer victim)) return;
            if (!(damageSource.getEntity() instanceof ServerPlayer killer) || killer == victim) return;

            PlayerPowerData data = ModAttachments.get(victim);
            List<PowerType> unlocked = data.unlockedOrdered();
            if (unlocked.isEmpty()) return;

            PowerType dropped = unlocked.get(ThreadLocalRandom.current().nextInt(unlocked.size()));
            ModAttachments.set(victim, data.withRemovedTier(dropped));

            ItemStack orb = new ItemStack(ModItems.orbFor(dropped));
            victim.drop(orb, true, false);

            if (victim.level() instanceof ServerLevel sl) {
                sl.getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal("⚡ " + victim.getGameProfile().name() + " dropped a ")
                        .withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(dropped.displayName() + " Orb").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                        .append(Component.literal(" in battle against " + killer.getGameProfile().name() + "!").withStyle(ChatFormatting.GOLD)),
                    false
                );
            }
        });

        // Cross-Power Combo: Invisibility + Super Strength => Phantom Ambush (guaranteed heavy knockback crit!)
        AttackEntityCallback.EVENT.register((player, world, hand, target, hitResult) -> {
            if (world.isClientSide() || !(player instanceof ServerPlayer attacker) || !(target instanceof LivingEntity living)) {
                return InteractionResult.PASS;
            }
            PlayerPowerData data = ModAttachments.get(attacker);
            if (!data.isSuppressed() && data.invisibilityActive() && data.hasPower(PowerType.STRENGTH)) {
                // Break invisibility for a massive ambush strike
                ModAttachments.set(attacker, data.withStates(
                    data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(), false,
                    data.phasingTicksRemaining(), data.suppressedTicksRemaining(), data.energy()
                ));
                if (world instanceof ServerLevel sl) {
                    living.hurtServer(sl, sl.damageSources().playerAttack(attacker), 6.0f + data.getTier(PowerType.STRENGTH) * 2.0f);
                    Vec3 kb = attacker.getLookAngle().normalize().scale(1.4);
                    living.push(kb.x, 0.45, kb.z);
                    living.hurtMarked = true;
                    sl.playSound(null, living.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.3f, 0.7f);
                }
            }
            return InteractionResult.PASS;
        });
    }
}
