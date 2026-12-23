package com.reality.mobcraft.mixin.ride;

import com.reality.mobcraft.ride.LavaWalk;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Striders and Magma Cubes don't catch fire, so being on lava doesn't fill the screen with flames. */
@Mixin(Entity.class)
public abstract class HeatproofMixin {

    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void mobcraft$heatproof(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && LavaWalk.heatproof(player)) cir.setReturnValue(true);
    }
}
