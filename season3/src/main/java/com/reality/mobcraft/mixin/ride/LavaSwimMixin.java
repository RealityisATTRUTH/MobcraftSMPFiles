package com.reality.mobcraft.mixin.ride;

import com.reality.mobcraft.ride.LavaWalk;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * A Magma Cube swims through lava as fast as anyone swims through water. Lava slows everyone down more each tick, so
 * this pushes harder: 0.05 a tick against lava's drag comes to the same speed as 0.02 against water's.
 */
@Mixin(LivingEntity.class)
public abstract class LavaSwimMixin {

    private static final float PUSH = 0.05f;

    @ModifyArg(method = "travelInLava", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"))
    private float mobcraft$swimInLava(float push) {
        return (Object) this instanceof Player player && LavaWalk.swimsInLava(player) ? PUSH : push;
    }
}
