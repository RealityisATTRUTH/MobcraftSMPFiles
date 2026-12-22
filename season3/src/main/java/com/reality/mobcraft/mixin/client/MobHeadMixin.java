package com.reality.mobcraft.mixin.client;

import com.reality.mobcraft.client.MobParts;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out a player's own head when their mob's head is drawn in its place, like the Slime's. */
@Mixin(PlayerModel.class)
public abstract class MobHeadMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void mobcraft$mobHead(AvatarRenderState state, CallbackInfo ci) {
        MobParts.hideHead((PlayerModel) (Object) this, state);
    }
}
