package com.reality.mobcraft.mixin.client;

import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import com.mojang.serialization.MapCodec;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.client.GrubRenderer;
import com.reality.mobcraft.client.LensChain;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds MobCraft's own special item renderers: mobcraft:lens_chain (LensChain) and mobcraft:grub (GrubRenderer). */
@Mixin(SpecialModelRenderers.class)
public abstract class SpecialModelRenderersMixin {

    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void mobcraft$renderers(WritableRegistry<MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> registry, CallbackInfo ci) {
        Registry.register(registry, MobCraft.id("lens_chain"), LensChain.MAP_CODEC);
        Registry.register(registry, MobCraft.id("grub"), GrubRenderer.MAP_CODEC);
        Registry.register(registry, MobCraft.id("tome"), com.reality.mobcraft.client.TomeRenderer.MAP_CODEC);
    }
}
