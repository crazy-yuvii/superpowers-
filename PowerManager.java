package com.draco.superpowers.power;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.network.PowerActionPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PowerManager {
    private static final Identifier SPEED_MOD_ID = SuperpowersMod.id("super_speed_aura");
    private static final Identifier STRENGTH_MOD_ID = SuperpowersMod.id("super_strength_aura");

    private static final Map<UUID, Map<PowerType, Long>> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, UUID> TELEKINESIS_HELD = new HashMap<>();
    private static final Map<UUID, Integer> SLAM_PENDING_TICKS = new HashMap<>();
    private static final Map<UUID, Integer> FALL_IMMUNITY_TICKS = new HashMap<>();
    private static final Map<UUID, Integer> BLAZING_DASH_TICKS = new HashMap<>();

    public static void handleAction(ServerPlayer player, PowerActionPayload.Action action) {
        if (RitualManager.isInRitual(player)) return;

        PlayerPowerData data = ModAttachments.get(player);
        if (data.totalPowerCount() == 0) return;

        if (action == PowerActionPayload.Action.CYCLE_NEXT) {
            List<PowerType> unlocked = data.unlockedOrdered();
            if (unlocked.size() <= 1) return;
            PowerType current = data.activePower();
            int idx = unlocked.indexOf(current);
            PowerType next = unlocked.get((idx + 1) % unlocked.size());
            ModAttachments.set(player, data.withActivePower(next));
            player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4f, 1.5f);
            return;
        }

        if (data.isSuppressed()) {
            player.sendSystemMessage(
                Component.literal("Powers suppressed (" + (data.suppressedTicksRemaining() / 20 + 1) + "s remaining)")
                    .withStyle(ChatFormatting.RED)
            );
            return;
        }

        PowerType active = data.activePower();
        if (active == null) return;
        int tier = data.getTier(active);

        if (action == PowerActionPayload.Action.PRIMARY) {
            triggerPrimary(player, data, active, tier);
        } else if (action == PowerActionPayload.Action.SECONDARY) {
            triggerSecondary(player, data, active, tier);
        }
    }

    private static void triggerPrimary(ServerPlayer player, PlayerPowerData data, PowerType power, int tier) {
        switch (power) {
            case FLIGHT -> {
                boolean enable = !data.flightActive();
                ModAttachments.set(player, data.withStates(
                    enable, data.speedAuraActive(), data.strengthAuraActive(), data.invisibilityActive(),
                    data.phasingTicksRemaining(), data.suppressedTicksRemaining(), data.energy()
                ));
                if (!player.isCreative() && !player.isSpectator()) {
                    player.getAbilities().mayfly = enable;
                    if (!enable) {
                        player.getAbilities().flying = false;
                        FALL_IMMUNITY_TICKS.put(player.getUUID(), 80);
                    }
                    player.onUpdateAbilities();
                }
                player.level().playSound(null, player.blockPosition(),
                    enable ? SoundEvents.ELYTRA_FLYING : SoundEvents.BREEZE_LAND, SoundSource.PLAYERS, 0.7f, 1.3f);
            }
            case SPEED -> {
                if (!consumeAbility(player, data, power, tier)) return;
                double strength = 1.65 + (tier - 1) * 0.45;
                Vec3 look = player.getLookAngle().normalize();
                player.setDeltaMovement(look.x * strength, Math.max(0.25, look.y * strength * 0.7), look.z * strength);
                player.hurtMarked = true;
                FALL_IMMUNITY_TICKS.put(player.getUUID(), 40);
                // Combo: Speed + Elemental => Blazing Dash fire trail!
                if (data.hasPower(PowerType.ELEMENTAL)) {
                    BLAZING_DASH_TICKS.put(player.getUUID(), 20);
                }
                if (player.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 16, 0.3, 0.3, 0.3, 0.15);
                    sl.playSound(null, player.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0f, 1.4f);
                }
            }
            case TELEKINESIS -> {
                if (TELEKINESIS_HELD.containsKey(player.getUUID())) {
                    TELEKINESIS_HELD.remove(player.getUUID());
                    player.level().playSound(null, player.blockPosition(), SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 0.7f, 0.8f);
                    return;
                }
                if (!consumeAbility(player, data, power, tier)) return;
                double range = 14.0 + (tier - 1) * 5.0;
                Entity target = raycastEntity(player, range);
                if (target != null) {
                    TELEKINESIS_HELD.put(player.getUUID(), target.getUUID());
                    player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.3f);
                }
            }
            case ELEMENTAL -> {
                if (!consumeAbility(player, data, power, tier)) return;
                if (player.level() instanceof ServerLevel sl) {
                    Vec3 look = player.getLookAngle();
                    int powerVal = ModConfig.INSTANCE.allowBlockGriefing ? (1 + tier) : 0;
                    LargeFireball fb = new LargeFireball(sl, player, look.scale(1.6 + tier * 0.3), powerVal);
                    fb.setPos(player.getX() + look.x * 1.5, player.getEyeY() - 0.1, player.getZ() + look.z * 1.5);
                    sl.addFreshEntity(fb);
                    sl.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0f, 0.9f);
                }
            }
            case STRENGTH -> {
                if (!consumeAbility(player, data, power, tier)) return;
                double up = 0.95 + (tier - 1) * 0.25;
                Vec3 look = player.getLookAngle();
                player.setDeltaMovement(look.x * 0.75, up, look.z * 0.75);
                player.hurtMarked = true;
                SLAM_PENDING_TICKS.put(player.getUUID(), 80);
                FALL_IMMUNITY_TICKS.put(player.getUUID(), 100);
                player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.0f, 0.8f);
            }
            case PHASING -> {
                boolean enable = !data.invisibilityActive();
                ModAttachments.set(player, data.withStates(
                    data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(), enable,
                    data.phasingTicksRemaining(), data.suppressedTicksRemaining(), data.energy()
                ));
                player.level().playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6f, enable ? 1.5f : 0.7f);
            }
        }
    }

    private static void triggerSecondary(ServerPlayer player, PlayerPowerData data, PowerType power, int tier) {
        switch (power) {
            case FLIGHT -> {
                if (!data.flightActive()) return;
                if (!consumeAbility(player, data, power, tier)) return;
                Vec3 look = player.getLookAngle().normalize();
                double speed = 1.9 + (tier - 1) * 0.55;
                player.setDeltaMovement(look.scale(speed));
                player.hurtMarked = true;
                if (player.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SONIC_BOOM, player.getX(), player.getY() + 1.0, player.getZ(), 1, 0, 0, 0, 0);
                    sl.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0f, 1.3f);
                }
            }
            case SPEED -> {
                boolean enable = !data.speedAuraActive();
                ModAttachments.set(player, data.withStates(
                    data.flightActive(), enable, data.strengthAuraActive(), data.invisibilityActive(),
                    data.phasingTicksRemaining(), data.suppressedTicksRemaining(), data.energy()
                ));
                player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, enable ? 1.6f : 0.7f);
            }
            case TELEKINESIS -> {
                UUID heldId = TELEKINESIS_HELD.remove(player.getUUID());
                if (heldId == null || !(player.level() instanceof ServerLevel sl)) return;
                Entity held = sl.getEntity(heldId);
                if (held != null) {
                    double launch = 2.0 + (tier - 1) * 0.65;
                    Vec3 dir = player.getLookAngle().normalize().scale(launch);
                    held.setDeltaMovement(dir.x, dir.y + 0.35, dir.z);
                    held.hurtMarked = true;
                    // Combo: Telekinesis + Elemental => Storm Grip lightning strike on launch!
                    if (data.hasPower(PowerType.ELEMENTAL)) {
                        spawnLightning(sl, held.position(), player);
                    }
                    sl.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.8f, 1.6f);
                }
            }
            case ELEMENTAL -> {
                if (!consumeAbility(player, data, power, tier)) return;
                if (!(player.level() instanceof ServerLevel sl)) return;
                double range = 36.0 + (tier - 1) * 12.0;
                Vec3 strikePos = raycastPoint(player, range);
                spawnLightning(sl, strikePos, player);
            }
            case STRENGTH -> {
                boolean enable = !data.strengthAuraActive();
                ModAttachments.set(player, data.withStates(
                    data.flightActive(), data.speedAuraActive(), enable, data.invisibilityActive(),
                    data.phasingTicksRemaining(), data.suppressedTicksRemaining(), data.energy()
                ));
                player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, enable ? 1.4f : 0.6f);
            }
            case PHASING -> {
                if (!consumeAbility(player, data, power, tier)) return;
                int ticks = 60 + (tier - 1) * 25;
                PlayerPowerData refreshed = ModAttachments.get(player);
                ModAttachments.set(player, refreshed.withStates(
                    refreshed.flightActive(), refreshed.speedAuraActive(), refreshed.strengthAuraActive(), refreshed.invisibilityActive(),
                    ticks, refreshed.suppressedTicksRemaining(), refreshed.energy()
                ));
                player.level().playSound(null, player.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.9f, 1.4f);
            }
        }
    }

    public static void tickServer(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player, gameTime);
        }
    }

    private static void tickPlayer(ServerPlayer player, long gameTime) {
        PlayerPowerData data = ModAttachments.get(player);
        UUID uuid = player.getUUID();

        // Tick temporary protection/combo timers
        FALL_IMMUNITY_TICKS.computeIfPresent(uuid, (k, v) -> v > 1 ? v - 1 : null);
        if (FALL_IMMUNITY_TICKS.containsKey(uuid)) {
            player.fallDistance = 0.0f;
        }

        // Blazing Dash trail
        Integer blazeTicks = BLAZING_DASH_TICKS.get(uuid);
        if (blazeTicks != null) {
            if (player.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.2, player.getZ(), 5, 0.25, 0.1, 0.25, 0.02);
                for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(1.6), e -> e != player)) {
                    mob.igniteForSeconds(3.0f);
                }
            }
            if (blazeTicks <= 1) BLAZING_DASH_TICKS.remove(uuid);
            else BLAZING_DASH_TICKS.put(uuid, blazeTicks - 1);
        }

        // Ground Slam landing detection (with Flight + Strength = Meteor Drop combo!)
        Integer slamTicks = SLAM_PENDING_TICKS.get(uuid);
        if (slamTicks != null) {
            if (slamTicks < 75 && player.onGround()) {
                performGroundSlam(player, data);
                SLAM_PENDING_TICKS.remove(uuid);
            } else if (slamTicks <= 1) {
                SLAM_PENDING_TICKS.remove(uuid);
            } else {
                SLAM_PENDING_TICKS.put(uuid, slamTicks - 1);
            }
        }

        // Telekinesis hold physics
        UUID heldId = TELEKINESIS_HELD.get(uuid);
        if (heldId != null) {
            if (data.isSuppressed() || !data.hasPower(PowerType.TELEKINESIS) || !(player.level() instanceof ServerLevel sl)) {
                TELEKINESIS_HELD.remove(uuid);
            } else {
                Entity held = sl.getEntity(heldId);
                if (held == null || !held.isAlive() || held.distanceToSqr(player) > 32.0 * 32.0) {
                    TELEKINESIS_HELD.remove(uuid);
                } else {
                    Vec3 holdPos = player.getEyePosition().add(player.getLookAngle().scale(4.5));
                    Vec3 pull = holdPos.subtract(held.position()).scale(0.35);
                    held.setDeltaMovement(pull);
                    held.fallDistance = 0.0f;
                    held.hurtMarked = true;
                    if (gameTime % 3 == 0) {
                        sl.sendParticles(ParticleTypes.ENCHANT, held.getX(), held.getY() + held.getBbHeight() * 0.5, held.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
                    }
                }
            }
        }

        // Passive attribute modifiers (Speed & Strength)
        updateAttribute(player, Attributes.MOVEMENT_SPEED, SPEED_MOD_ID,
            !data.isSuppressed() && data.speedAuraActive() && data.hasPower(PowerType.SPEED),
            0.35 + (data.getTier(PowerType.SPEED) - 1) * 0.20,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        updateAttribute(player, Attributes.ATTACK_DAMAGE, STRENGTH_MOD_ID,
            !data.isSuppressed() && data.strengthAuraActive() && data.hasPower(PowerType.STRENGTH),
            4.0 + (data.getTier(PowerType.STRENGTH) - 1) * 3.0,
            AttributeModifier.Operation.ADD_VALUE);

        // Invisibility effect sync
        if (!data.isSuppressed() && data.invisibilityActive() && data.hasPower(PowerType.PHASING)) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 15, 0, false, false, false));
        }

        // Phasing physics + anti-suffocation auto-eject
        int nextPhase = data.phasingTicksRemaining();
        if (nextPhase > 0 && !data.isSuppressed()) {
            player.noPhysics = true;
            nextPhase--;
            if (nextPhase == 0) {
                player.noPhysics = false;
                ejectFromSolidBlocks(player);
            }
        } else if (!player.isSpectator()) {
            player.noPhysics = false;
        }

        // Flight enforcement
        if (!player.isCreative() && !player.isSpectator()) {
            boolean shouldFly = !data.isSuppressed() && data.flightActive() && data.hasPower(PowerType.FLIGHT);
            if (player.getAbilities().mayfly != shouldFly) {
                player.getAbilities().mayfly = shouldFly;
                if (!shouldFly) player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }

        // Energy regen & continuous drain
        float energy = data.energy();
        float drain = 0.0f;
        if (data.flightActive() && player.getAbilities().flying) drain += 0.14f;
        if (data.invisibilityActive()) drain += 0.12f;
        if (data.phasingTicksRemaining() > 0) drain += 0.35f;
        if (TELEKINESIS_HELD.containsKey(uuid)) drain += 0.22f;

        if (drain > 0.0f) {
            energy -= drain * ModConfig.INSTANCE.energyCostMultiplier;
        } else if (energy < PlayerPowerData.MAX_ENERGY) {
            float overloadPenalty = (ModConfig.INSTANCE.enableOverloadBalance && data.isOverloaded()) ? 0.80f : 1.0f;
            energy += 0.35f * ModConfig.INSTANCE.energyRegenMultiplier * overloadPenalty;
        }

        boolean flight = data.flightActive();
        boolean invis = data.invisibilityActive();
        if (energy <= 0.5f) {
            flight = false;
            invis = false;
            nextPhase = 0;
            TELEKINESIS_HELD.remove(uuid);
            FALL_IMMUNITY_TICKS.put(uuid, 80);
            ejectFromSolidBlocks(player);
        }

        int nextSuppressed = Math.max(0, data.suppressedTicksRemaining() - 1);

        // Save synced state periodically or whenever state flags change
        if (flight != data.flightActive()
            || invis != data.invisibilityActive()
            || nextPhase != data.phasingTicksRemaining()
            || nextSuppressed != data.suppressedTicksRemaining()
            || (gameTime % 4 == 0 && Math.abs(energy - data.energy()) > 0.25f)) {
            ModAttachments.set(player, data.withStates(
                flight, data.speedAuraActive(), data.strengthAuraActive(), invis,
                nextPhase, nextSuppressed, energy
            ));
        }

        // Subtle Tier-3 / Overload 3rd-person visual aura for SMP spectators & clips
        if (gameTime % 6 == 0 && data.isOverloaded() && !data.invisibilityActive() && player.level() instanceof ServerLevel sl) {
            PowerType active = data.activePower();
            if (active != null) {
                double a = (gameTime * 0.25) % (Math.PI * 2.0);
                DustParticleOptions aura = new DustParticleOptions(active.argbColor() & 0xFFFFFF, 0.9f);
                sl.sendParticles(aura, player.getX() + Math.cos(a) * 0.65, player.getY() + 1.0,
                    player.getZ() + Math.sin(a) * 0.65, 1, 0, 0, 0, 0);
            }
        }
    }

    private static void performGroundSlam(ServerPlayer player, PlayerPowerData data) {
        if (!(player.level() instanceof ServerLevel sl)) return;
        int tier = Math.max(1, data.getTier(PowerType.STRENGTH));
        boolean meteorCombo = data.hasPower(PowerType.FLIGHT);
        double radius = (meteorCombo ? 7.5 : 5.0) + (tier - 1) * 1.25;
        float damage = (meteorCombo ? 11.0f : 7.5f) + (tier - 1) * 3.0f;

        AABB box = player.getBoundingBox().inflate(radius, 3.0, radius);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != player)) {
            target.hurtServer(sl, sl.damageSources().playerAttack(player), damage);
            Vec3 push = target.position().subtract(player.position()).normalize().scale(meteorCombo ? 1.5 : 1.0);
            target.push(push.x, meteorCombo ? 0.85 : 0.55, push.z);
            target.hurtMarked = true;
        }

        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 0.2, player.getZ(), meteorCombo ? 2 : 1, 0.5, 0.1, 0.5, 0);
        sl.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 0.85f);

        if (meteorCombo && ModConfig.INSTANCE.allowBlockGriefing) {
            sl.explode(player, player.getX(), player.getY(), player.getZ(), 2.5f, Level.ExplosionInteraction.TNT);
        }
    }

    private static boolean consumeAbility(ServerPlayer player, PlayerPowerData data, PowerType power, int tier) {
        long now = player.level().getGameTime();
        Map<PowerType, Long> cdMap = COOLDOWNS.computeIfAbsent(player.getUUID(), k -> new EnumMap<>(PowerType.class));
        long readyAt = cdMap.getOrDefault(power, 0L);
        if (now < readyAt) {
            long remSec = (readyAt - now + 19) / 20;
            player.sendSystemMessage(Component.literal(power.displayName() + " cooling down (" + remSec + "s)").withStyle(ChatFormatting.GRAY));
            return false;
        }

        float cost = power.energyCost(tier) * ModConfig.INSTANCE.energyCostMultiplier;
        if (data.energy() < cost) {
            player.sendSystemMessage(Component.literal("Not enough Power Energy!").withStyle(ChatFormatting.YELLOW));
            return false;
        }

        ModAttachments.set(player, data.withEnergy(data.energy() - cost));
        cdMap.put(power, now + power.cooldownTicks(tier));
        return true;
    }

    private static void spawnLightning(ServerLevel sl, Vec3 pos, ServerPlayer cause) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.setPos(pos.x, pos.y, pos.z);
            bolt.setCause(cause);
            sl.addFreshEntity(bolt);
        }
    }

    private static Entity raycastEntity(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.5);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
            player, eye, end, searchBox,
            e -> !e.isSpectator() && e.isPickable() && e != player,
            range * range
        );
        return hit != null ? hit.getEntity() : null;
    }

    private static Vec3 raycastPoint(ServerPlayer player, double range) {
        Entity hitEntity = raycastEntity(player, range);
        if (hitEntity != null) return hitEntity.position();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() != HitResult.Type.MISS ? hit.getLocation() : end;
    }

    private static void updateAttribute(
        ServerPlayer player,
        net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
        Identifier modId,
        boolean active,
        double amount,
        AttributeModifier.Operation op
    ) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(modId);
        if (active) {
            if (existing == null || Math.abs(existing.amount() - amount) > 0.001) {
                inst.removeModifier(modId);
                inst.addTransientModifier(new AttributeModifier(modId, amount, op));
            }
        } else if (existing != null) {
            inst.removeModifier(modId);
        }
    }

    private static void ejectFromSolidBlocks(ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        if (!player.level().getBlockState(pos).isAir() || !player.level().getBlockState(pos.above()).isAir()) {
            for (int y = 1; y <= 8; y++) {
                BlockPos check = pos.above(y);
                if (player.level().getBlockState(check).isAir() && player.level().getBlockState(check.above()).isAir()) {
                    player.teleportTo(check.getX() + 0.5, check.getY(), check.getZ() + 0.5);
                    return;
                }
            }
        }
    }
}
