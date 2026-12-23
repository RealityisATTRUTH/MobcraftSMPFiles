package com.reality.mobcraft.mixin;

import com.reality.mobcraft.item.MobArmorPowers;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Woolly Cuffs: every step counts as a sneaking one, so sculk and wardens don't feel it. */
@Mixin(Entity.class)
public abstract class MobArmorEntityMixin {

    @Inject(method = "isSteppingCarefully", at = @At("HEAD"), cancellable = true)
    private void mobcraft$woollyCuffs(CallbackInfoReturnable<Boolean> cir) {
        if (MobArmorPowers.silentSteps((Entity) (Object) this)) cir.setReturnValue(true);
    }
}
