package com.reality.mobcraft.mixin.ride;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When a rider logs out, the game removes their mount from the world along with them. That's right for a
 * horse, but it would delete the player underneath, so riders always get off first.
 */
@Mixin(PlayerList.class)
public abstract class RiderLogoutMixin {

    @Inject(method = "remove", at = @At("HEAD"))
    private void mobcraft$getOffFirst(ServerPlayer player, CallbackInfo ci) {
        player.ejectPassengers();
        if (player.getRootVehicle() instanceof Player && player.isPassenger()) player.stopRiding();
    }
}
