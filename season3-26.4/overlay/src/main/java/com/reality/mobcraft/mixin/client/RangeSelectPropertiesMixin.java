package com.reality.mobcraft.mixin.client;

import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import com.mojang.serialization.MapCodec;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.client.HeldTicks;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds MobCraft's own item model number properties: mobcraft:held_ticks (HeldTicks). */
@Mixin(RangeSelectItemModelProperties.class)
public abstract class RangeSelectPropertiesMixin {

    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void mobcraft$properties(WritableRegistry<MapCodec<? extends RangeSelectItemModelProperty>> registry, CallbackInfo ci) {
        Registry.register(registry, MobCraft.id("held_ticks"), HeldTicks.MAP_CODEC);
    }
}
