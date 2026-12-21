package com.reality.mobcraft.mixin.client;

import com.reality.mobcraft.client.SpiderMove;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the Spider holds on to a wall or ceiling, its own movement replaces walking and falling. */
@Mixin(Player.class)
public abstract class SpiderTravelMixin {

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void mobcraft$climb(Vec3 input, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && SpiderMove.travel(player, input)) ci.cancel();
    }
}
