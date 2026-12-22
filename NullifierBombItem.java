package com.draco.superpowers.item;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Releases an EMP-style suppression pulse (15 block radius) that shuts off rival superpowers
 * for 15 seconds—allowing underdogs to trap or ambush stacked players.
 */
public final class NullifierBombItem extends Item {
    public NullifierBombItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResult.CONSUME;
        if (!(player instanceof ServerPlayer user) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        double radius = 15.0;
        AABB box = user.getBoundingBox().inflate(radius);
        List<ServerPlayer> targets = serverLevel.getEntitiesOfClass(ServerPlayer.class, box,
            p -> p != user && !p.isSpectator()
        );

        int duration = ModConfig.INSTANCE.nullifierDurationTicks;
        for (ServerPlayer target : targets) {
            PlayerPowerData data = ModAttachments.get(target);
            ModAttachments.set(target, data.withStates(
                false, false, false, false, 0, Math.max(data.suppressedTicksRemaining(), duration), data.energy()
            ));
            if (!target.isCreative() && !target.isSpectator()) {
                target.getAbilities().mayfly = false;
                target.getAbilities().flying = false;
                target.onUpdateAbilities();
            }
            target.sendSystemMessage(
                Component.literal("Your superpowers have been NULLIFIED for " + (duration / 20) + "s!")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
            );
        }

        serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, user.getX(), user.getY() + 1.0, user.getZ(), 1, 0, 0, 0, 0);
        serverLevel.sendParticles(ParticleTypes.SCULK_SOUL, user.getX(), user.getY() + 1.0, user.getZ(), 60, 4.5, 1.5, 4.5, 0.08);
        serverLevel.playSound(null, user.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.2f, 1.4f);

        user.sendSystemMessage(
            Component.literal("Nullifier Pulse hit " + targets.size() + " player(s)!")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
        );
        user.getCooldowns().addCooldown(stack, 100);
        if (!user.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
