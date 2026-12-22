package com.reality.mobcraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.reality.mobcraft.mob.MobAttachments;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Whoever a Slime has swallowed is right inside it, and the two shouldn't shove each other about. */
@Mixin(LivingEntity.class)
public abstract class EngulfedMixin {

    @ModifyReturnValue(method = "isPushable", at = @At("RETURN"))
    private boolean mobcraft$notWhenSwallowed(boolean original) {
        return original && !((LivingEntity) (Object) this).hasAttached(MobAttachments.ENGULFED);
    }
}
