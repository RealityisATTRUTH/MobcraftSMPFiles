package com.reality.mobcraft.mixin.client;

import com.reality.mobcraft.mob.MobAttachments;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({Camera.class})
public abstract class RabbitCameraMixin {
    private static final float RABBIT_ZOOM = 1.75F;
    @Shadow
    private Entity entity;

    @ModifyVariable(
        method = {"getMaxZoom"},
        at = @At("HEAD"),
        argsOnly = true
    )
    private float mobcraft$rabbitZoom(float distance) {
        return this.entity instanceof Player player && "rabbit".equals(player.getAttached(MobAttachments.MOB)) ? distance * 1.75F : distance;
    }
}
