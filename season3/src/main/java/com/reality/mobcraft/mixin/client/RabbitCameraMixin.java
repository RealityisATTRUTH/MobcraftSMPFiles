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
    private static final float RABBIT_ZOOM = 0.875F;
    @Shadow
    private Entity entity;

    @ModifyVariable(
        method = {"getMaxZoom"},
        at = @At("HEAD"),
        argsOnly = true
    )
    private float mobcraft$rabbitZoom(float distance) {
        if (this.entity instanceof Player player
            && (
                Boolean.TRUE.equals(player.getAttached(MobAttachments.RABBIT_DISGUISE))
                    || "rabbit".equals(player.getAttached(MobAttachments.MOB))
                    || "axolotl".equals(player.getAttached(MobAttachments.MOB))
            )) {
            float scale = player.getScale();
            if (scale > 0.0F && scale < 1.0F) {
                return Math.max(distance, distance / scale * 0.875F);
            }
        }

        return distance;
    }
}
