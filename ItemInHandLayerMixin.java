package com.draco.superpowers.client.mixin;

import com.draco.superpowers.data.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void superpowerssmp$hideHeldItemWhenTrulyInvisible(
        com.mojang.blaze3d.vertex.PoseStack poseStack,
        net.minecraft.client.renderer.SubmitNodeCollector collector,
        int light,
        ArmedEntityRenderState renderState,
        float yRot,
        float xRot,
        CallbackInfo ci
    ) {
        if (renderState instanceof AvatarRenderState avatar && avatar.isInvisible) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                for (Player p : mc.level.players()) {
                    if (p.getId() == avatar.id && ModAttachments.get(p).invisibilityActive()) {
                        ci.cancel();
                        return;
                    }
                }
            }
        }
    }
}
