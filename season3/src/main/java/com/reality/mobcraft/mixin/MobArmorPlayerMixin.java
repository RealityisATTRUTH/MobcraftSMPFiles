package com.reality.mobcraft.mixin;

import com.reality.mobcraft.item.MobArmorPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mob items on armor that change how a player moves and gets hungry: Camel Hump, Woolly Cuffs and Spinneret. */
@Mixin(Player.class)
public abstract class MobArmorPlayerMixin {

    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float mobcraft$camelHump(float amount) {
        return amount * MobArmorPowers.hunger((Player) (Object) this);
    }

    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void mobcraft$silentSteps(BlockPos pos, BlockState state, CallbackInfo ci) {
        if (MobArmorPowers.silentSteps((Player) (Object) this)) ci.cancel();
    }

    @Inject(method = "travel", at = @At("TAIL"))
    private void mobcraft$slideDownWalls(Vec3 input, CallbackInfo ci) {
        MobArmorPowers.slideDownWalls((Player) (Object) this);
    }
}
