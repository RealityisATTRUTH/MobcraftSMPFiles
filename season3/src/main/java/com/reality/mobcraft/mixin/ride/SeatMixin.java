package com.reality.mobcraft.mixin.ride;

import com.reality.mobcraft.ride.Seat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where riders sit on a player. Runs on the client and the server. */
@Mixin(LivingEntity.class)
public abstract class SeatMixin {

    @Inject(method = "getPassengerRidingPosition", at = @At("HEAD"), cancellable = true)
    private void mobcraft$seat(Entity rider, CallbackInfoReturnable<Vec3> cir) {
        if ((Object) this instanceof Player mount) cir.setReturnValue(Seat.position(mount, rider));
    }
}
