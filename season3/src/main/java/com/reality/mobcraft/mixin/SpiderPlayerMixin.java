package com.reality.mobcraft.mixin;

import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.SpiderClimb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A Spider player climbs walls and isn't slowed by cobwebs, like a vanilla spider.
 * Players move themselves, so this has to run on their own game as well as the server.
 */
@Mixin(Player.class)
public abstract class SpiderPlayerMixin {

    @Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
    private void mobcraft$climbWalls(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (!cir.getReturnValueZ() && self.horizontalCollision && SpiderClimb.canClimb(self)) cir.setReturnValue(true);
    }

    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void mobcraft$walkOnWebs(BlockState state, Vec3 slow, CallbackInfo ci) {
        if (state.is(Blocks.COBWEB) && PlayerMob.has((Player) (Object) this, MobType.SPIDER)) ci.cancel();
    }
}
