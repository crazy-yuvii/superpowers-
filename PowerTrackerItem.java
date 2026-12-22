package com.draco.superpowers.item;

import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import net.minecraft.ChatFormatting;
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

/**
 * Tracks the rival player holding the highest combined superpower tiers in the same dimension.
 */
public final class PowerTrackerItem extends Item {
    public PowerTrackerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResult.CONSUME;
        if (!(player instanceof ServerPlayer hunter) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        ServerPlayer strongest = null;
        int bestScore = 0;
        for (ServerPlayer candidate : serverLevel.players()) {
            if (candidate == hunter || candidate.isSpectator()) continue;
            PlayerPowerData data = ModAttachments.get(candidate);
            int score = data.totalTierSum();
            if (score > bestScore) {
                bestScore = score;
                strongest = candidate;
            }
        }

        hunter.getCooldowns().addCooldown(stack, 120);
        level.playSound(null, hunter.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);

        if (strongest == null) {
            hunter.sendSystemMessage(
                Component.literal("Tracker: No powered players detected in this dimension.")
                    .withStyle(ChatFormatting.GRAY)
            );
            return InteractionResult.SUCCESS;
        }

        double dx = strongest.getX() - hunter.getX();
        double dz = strongest.getZ() - hunter.getZ();
        int dist = (int) Math.round(Math.hypot(dx, dz));
        String cardinal = compassDirection(dx, dz);

        hunter.sendSystemMessage(
            Component.literal("Strongest Signal: ")
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal(strongest.getGameProfile().name()).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Component.literal(" (" + bestScore + " Power Tiers) — " + dist + "m " + cardinal).withStyle(ChatFormatting.WHITE))
        );
        return InteractionResult.SUCCESS;
    }

    private static String compassDirection(double dx, double dz) {
        double angle = Math.toDegrees(Math.atan2(dz, dx));
        if (angle < 0) angle += 360.0;
        if (angle >= 337.5 || angle < 22.5) return "East";
        if (angle < 67.5) return "South-East";
        if (angle < 112.5) return "South";
        if (angle < 157.5) return "South-West";
        if (angle < 202.5) return "West";
        if (angle < 247.5) return "North-West";
        if (angle < 292.5) return "North";
        return "North-East";
    }
}
