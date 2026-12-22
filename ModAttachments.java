package com.draco.superpowers.data;

import com.draco.superpowers.SuperpowersMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

public final class ModAttachments {
    // Synced to all clients so 3rd-person invisibility/phasing & Tier 3 visuals work smoothly on SMPs
    public static final AttachmentType<PlayerPowerData> PLAYER_POWERS = AttachmentRegistry.create(
        SuperpowersMod.id("player_powers"),
        builder -> builder
            .initializer(() -> PlayerPowerData.EMPTY)
            .persistent(PlayerPowerData.CODEC)
            .copyOnDeath()
            .syncWith(PlayerPowerData.STREAM_CODEC, AttachmentSyncPredicate.all())
    );

    public static void init() {
        // Static initializer triggers attachment registration during onInitialize()
    }

    public static PlayerPowerData get(Player player) {
        return player.getAttachedOrCreate(PLAYER_POWERS);
    }

    public static void set(Player player, PlayerPowerData data) {
        player.setAttached(PLAYER_POWERS, data);
    }
}
