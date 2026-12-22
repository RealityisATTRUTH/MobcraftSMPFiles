package com.reality.mobcraft.mixin.ride;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets players be ridden. Vanilla refuses any mount it can't save with the rider, which is only players. */
@Mixin(Entity.class)
public abstract class RidePlayersMixin {

    @WrapOperation(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
    private boolean mobcraft$playersCarry(EntityType<?> type, Operation<Boolean> original, Entity mount, boolean force, boolean events) {
        return original.call(type) || mount instanceof Player;
    }

    /** Your head goes through doorways while you sit on someone's shoulders. It shouldn't suffocate you. */
    @Inject(method = "isInWall", at = @At("HEAD"), cancellable = true)
    private void mobcraft$ridersDuck(CallbackInfoReturnable<Boolean> cir) {
        if (((Entity) (Object) this).getVehicle() instanceof Player) cir.setReturnValue(false);
    }
}
