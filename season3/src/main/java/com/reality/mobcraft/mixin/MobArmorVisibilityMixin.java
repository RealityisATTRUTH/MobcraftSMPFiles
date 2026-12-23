package com.reality.mobcraft.mixin;

import com.reality.mobcraft.item.MobArmorPowers;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/** Phantom Cloak: monsters notice its wearer from half as far away at night. */
@Mixin(LivingEntity.class)
public abstract class MobArmorVisibilityMixin {

    @ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
    private double mobcraft$phantomCloak(double visible) {
        return visible * MobArmorPowers.visibility((LivingEntity) (Object) this);
    }
}
