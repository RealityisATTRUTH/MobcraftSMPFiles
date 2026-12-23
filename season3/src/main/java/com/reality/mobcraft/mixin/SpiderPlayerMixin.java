package com.reality.mobcraft.mixin;

import com.reality.mobcraft.item.MobArmor;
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
 * A Spider player holding on to a wall or ceiling counts as climbing, and cobwebs don't slow it, like a
 * vanilla spider. They don't slow anyone with a Spinneret either. The movement itself is in SpiderMove, on the player's own game.
 */
@Mixin(Player.class)
public abstract class SpiderPlayerMixin {

    @Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
    private void mobcraft$climbWalls(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        // Not on the player's own game: SpiderMove does the moving there, and ladder rules would fight it.
        if (!cir.getReturnValueZ() && !self.level().isClientSide() && SpiderClimb.holding(self)) cir.setReturnValue(true);
    }

    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void mobcraft$walkOnWebs(BlockState state, Vec3 slow, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (state.is(Blocks.COBWEB) && (PlayerMob.has(self, MobType.SPIDER) || MobArmor.wears(self, MobArmor.SPINNERET))) ci.cancel();
    }
}
