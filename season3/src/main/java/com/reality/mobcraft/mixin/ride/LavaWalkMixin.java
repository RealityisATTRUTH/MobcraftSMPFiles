package com.reality.mobcraft.mixin.ride;

import com.reality.mobcraft.ride.LavaWalk;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The two things the game asks before letting anyone stand on a liquid: may they, and how high is it. */
@Mixin(LivingEntity.class)
public abstract class LavaWalkMixin {

    @Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
    private void mobcraft$walkOnLava(FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && fluid.is(FluidTags.LAVA) && LavaWalk.canStand(player)) cir.setReturnValue(true);
    }

    @Inject(method = "getLiquidCollisionShape", at = @At("HEAD"), cancellable = true)
    private void mobcraft$lavaSurface(CallbackInfoReturnable<VoxelShape> cir) {
        if ((Object) this instanceof Player player && LavaWalk.canStand(player)) cir.setReturnValue(LavaWalk.top(player));
    }
}
