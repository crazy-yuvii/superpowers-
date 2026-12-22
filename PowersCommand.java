package com.draco.superpowers.command;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.item.ModItems;
import com.draco.superpowers.power.PowerType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.concurrent.ThreadLocalRandom;

public final class PowersCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("powers")
            .requires(src -> src.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
            .then(Commands.literal("give")
                .then(Commands.argument("target", EntityArgument.player())
                    .then(Commands.argument("power", StringArgumentType.word())
                        .executes(ctx -> {
                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                            PowerType type = PowerType.byId(StringArgumentType.getString(ctx, "power"));
                            if (type == null) {
                                ctx.getSource().sendFailure(Component.literal("Unknown power. Valid: flight, speed, telekinesis, elemental, strength, phasing"));
                                return 0;
                            }
                            PlayerPowerData updated = ModAttachments.get(target).withAddedTier(type, ModConfig.INSTANCE.maxPowerTier);
                            ModAttachments.set(target, updated);
                            ctx.getSource().sendSuccess(() -> Component.literal("Granted " + type.displayName() + " Tier " + updated.getTier(type) + " to " + target.getGameProfile().name()), true);
                            return 1;
                        })
                    )
                )
            )
            .then(Commands.literal("clear")
                .then(Commands.argument("target", EntityArgument.player())
                    .executes(ctx -> {
                        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                        ModAttachments.set(target, PlayerPowerData.EMPTY);
                        ctx.getSource().sendSuccess(() -> Component.literal("Cleared all powers from " + target.getGameProfile().name()), true);
                        return 1;
                    })
                )
            )
            .then(Commands.literal("meteor")
                .executes(ctx -> spawnMeteorEvent(ctx.getSource()))
            )
            .then(Commands.literal("config")
                .then(Commands.literal("pvpDrop")
                    .then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(ctx -> {
                            ModConfig.INSTANCE.pvpDropOrbOnDeath = BoolArgumentType.getBool(ctx, "enabled");
                            ModConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("PvP Orb Drop set to " + ModConfig.INSTANCE.pvpDropOrbOnDeath), true);
                            return 1;
                        })
                    )
                )
                .then(Commands.literal("griefing")
                    .then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(ctx -> {
                            ModConfig.INSTANCE.allowBlockGriefing = BoolArgumentType.getBool(ctx, "enabled");
                            ModConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("Block Griefing set to " + ModConfig.INSTANCE.allowBlockGriefing), true);
                            return 1;
                        })
                    )
                )
                .then(Commands.literal("energyRegen")
                    .then(Commands.argument("multiplier", FloatArgumentType.floatArg(0.1f, 10.0f))
                        .executes(ctx -> {
                            ModConfig.INSTANCE.energyRegenMultiplier = FloatArgumentType.getFloat(ctx, "multiplier");
                            ModConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("Energy Regen Multiplier set to " + ModConfig.INSTANCE.energyRegenMultiplier), true);
                            return 1;
                        })
                    )
                )
            )
        );
    }

    private static int spawnMeteorEvent(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int x = origin.getX() + rng.nextInt(-250, 251);
        int z = origin.getZ() + rng.nextInt(-250, 251);
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) + 1;

        PowerType[] all = PowerType.values();
        PowerType prize = all[rng.nextInt(all.length)];
        ItemStack orb = new ItemStack(ModItems.orbFor(prize));
        ItemEntity drop = new ItemEntity(level, x + 0.5, y + 1.0, z + 0.5, orb);
        drop.setGlowingTag(true);
        drop.setUnlimitedLifetime();
        level.addFreshEntity(drop);

        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x + 0.5, y, z + 0.5, 4, 2.0, 1.0, 2.0, 0);
        level.playSound(null, new BlockPos(x, y, z), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, 3.0f, 0.7f);

        level.getServer().getPlayerList().broadcastSystemMessage(
            Component.literal("☄ METEOR CRASH! ")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                .append(Component.literal("A glowing " + prize.displayName() + " Orb landed at ")
                    .withStyle(ChatFormatting.GOLD))
                .append(Component.literal("X=" + x + ", Y=" + y + ", Z=" + z)
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
            false
        );
        return 1;
    }
}
