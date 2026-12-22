package com.reality.mobcraft.mixin.client;

import com.reality.mobcraft.client.SaddleLayer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever rides a Spider across a ceiling hangs from it by the hands. */
@Mixin(PlayerModel.class)
public abstract class RiderPoseMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void mobcraft$hang(AvatarRenderState state, CallbackInfo ci) {
        SaddleLayer.hang((PlayerModel) (Object) this, state);
    }
}
