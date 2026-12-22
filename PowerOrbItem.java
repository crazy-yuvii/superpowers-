package com.draco.superpowers.item;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.power.PowerType;
import com.draco.superpowers.power.RitualManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class PowerOrbItem extends Item {
    private final PowerType powerType;

    public PowerOrbItem(PowerType powerType, Properties properties) {
        super(properties);
        this.powerType = powerType;
    }

    public PowerType powerType() {
        return powerType;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.CONSUME;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (RitualManager.isInRitual(serverPlayer)) {
            return InteractionResult.FAIL;
        }

        PlayerPowerData data = ModAttachments.get(serverPlayer);
        int currentTier = data.getTier(powerType);

        if (currentTier >= ModConfig.INSTANCE.maxPowerTier) {
            serverPlayer.sendSystemMessage(
                Component.literal(powerType.displayName() + " is already at Max Tier (Tier " + currentTier + ")!")
                    .withStyle(ChatFormatting.RED)
            );
            return InteractionResult.FAIL;
        }

        if (currentTier == 0 && data.totalPowerCount() >= ModConfig.INSTANCE.maxStackedPowers) {
            serverPlayer.sendSystemMessage(
                Component.literal("You reached the SMP stack limit (" + ModConfig.INSTANCE.maxStackedPowers + " powers). Use a Power Extractor first!")
                    .withStyle(ChatFormatting.RED)
            );
            return InteractionResult.FAIL;
        }

        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }

        RitualManager.startRitual(serverPlayer, powerType, new ItemStack(this));
        return InteractionResult.SUCCESS;
    }
}
