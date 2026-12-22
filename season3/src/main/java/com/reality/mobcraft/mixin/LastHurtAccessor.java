package com.reality.mobcraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How hard the last hit was. */
@Mixin(LivingEntity.class)
public interface LastHurtAccessor {

    @Accessor("lastHurt")
    float mobcraft$getLastHurt();

    @Accessor("lastHurt")
    void mobcraft$setLastHurt(float amount);
}
