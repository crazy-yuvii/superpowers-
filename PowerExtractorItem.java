package com.draco.superpowers.item;

import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.power.PowerType;
import com.draco.superpowers.power.RitualManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
 * Safely extracts 1 Tier of your currently selected power back into a physical Power Orb
 * for SMP trading, vaults, ransoms, or lending powers to teammates.
 */
public final class PowerExtractorItem extends Item {
    public PowerExtractorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResult.CONSUME;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        if (RitualManager.isInRitual(serverPlayer)) return InteractionResult.FAIL;

        PlayerPowerData data = ModAttachments.get(serverPlayer);
        PowerType active = data.activePower();
        if (active == null) {
            serverPlayer.sendSystemMessage(
                Component.literal("You have no powers to extract.").withStyle(ChatFormatting.GRAY)
            );
            return InteractionResult.FAIL;
        }

        ModAttachments.set(serverPlayer, data.withRemovedTier(active));
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }

        ItemStack orb = new ItemStack(ModItems.orbFor(active));
        if (!serverPlayer.getInventory().add(orb)) {
            serverPlayer.drop(orb, false);
        }

        level.playSound(null, serverPlayer.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.3f);
        serverPlayer.sendSystemMessage(
            Component.literal("Extracted 1 Tier of " + active.displayName() + " into a Power Orb!")
                .withStyle(ChatFormatting.AQUA)
        );
        return InteractionResult.SUCCESS;
    }
}
