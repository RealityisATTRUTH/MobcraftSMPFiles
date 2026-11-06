package com.reality.mobcraft.mixin;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.rts.RtsMobOrders;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shulker bullets on your side only hit the enemy they're homing on. A bullet fired by
 * a shulker you command in RTS, or by a Shulker player, flies past everything else in
 * its way: the other shulkers in your group, your other mobs, you. Without this, a
 * group of shulkers shooting at one target hit each other, and the shulker that got
 * hit turned on the one that shot it. Blocks still stop bullets. Wild shulkers' bullets
 * work as normal.
 */
@Mixin(ShulkerBullet.class)
public abstract class ShulkerBulletAimMixin {

    @Shadow
    private EntityReference<Entity> finalTarget;

    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void mobcraft$onlyItsTarget(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        Entity owner = ((ShulkerBullet) (Object) this).getOwner();
        boolean ourSide = owner instanceof Player
                || (owner instanceof Mob mob && (mob.hasAttached(MobAttachments.OWNER) || RtsMobOrders.isBusy(mob)));
        if (!ourSide) return;
        if (finalTarget == null || !finalTarget.getUUID().equals(entity.getUUID())) cir.setReturnValue(false);
    }
}
