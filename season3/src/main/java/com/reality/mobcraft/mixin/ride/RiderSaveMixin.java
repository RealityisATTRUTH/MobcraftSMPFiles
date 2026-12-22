package com.reality.mobcraft.mixin.ride;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A rider's save file normally includes their mount. When the mount is a player, it's left out. */
@Mixin(ServerPlayer.class)
public abstract class RiderSaveMixin {

    @Inject(method = "saveParentVehicle", at = @At("HEAD"), cancellable = true)
    private void mobcraft$notPlayers(ValueOutput output, CallbackInfo ci) {
        if (((ServerPlayer) (Object) this).getRootVehicle() instanceof Player) ci.cancel();
    }
}
