package com.reality.mobcraft.mixin;

import com.reality.mobcraft.item.SculkLapis;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ItemCombinerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The anvil caps enchant levels at their normal max, which would knock Unbreaking V down to III when you repair or
 * combine. Levels that were already past the max on either input are kept. It still never raises anything past the
 * max itself: two Unbreaking III books still make Unbreaking III.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilKeepLevelsMixin {
    @Inject(method = "createResult", at = @At("TAIL"))
    private void mobcraft$keepLevels(CallbackInfo ci) {
        ItemCombinerMenu menu = (ItemCombinerMenu) (Object) this;
        SculkLapis.keepLevels(menu.getSlot(0).getItem(), menu.getSlot(1).getItem(), menu.getSlot(2).getItem());
    }
}
