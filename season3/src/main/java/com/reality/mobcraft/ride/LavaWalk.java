package com.reality.mobcraft.ride;

import com.reality.mobcraft.item.MobArmor;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Strider, and anyone in Strider Boots, on lava. They stand on the surface, Sneak lets them sink, and once they're under
 * they swim like anyone else, so Jump brings them back up. The boots don't stop lava burning whoever goes in, so they
 * hold their wearer just clear of it. The client and the server both ask here.
 */
public final class LavaWalk {

    private static final double SURFACE = 13;          // out of 16, just under the lava's own top
    private static final double CLEAR = 15;            // for the boots: above the lava's own top
    private static final VoxelShape STRIDER_TOP = Block.column(16, 0, SURFACE);
    private static final VoxelShape BOOTS_TOP = Block.column(16, 0, CLEAR);

    private LavaWalk() {}

    /** Lava and fire don't touch a Strider or a Magma Cube, unless it's cursed. */
    public static boolean heatproof(Player player) {
        return isStrider(player) || swimsInLava(player);
    }

    /** A Magma Cube goes into lava instead of over it, and swims in it like water. */
    public static boolean swimsInLava(Player player) {
        return PlayerMob.has(player, MobType.MAGMA_CUBE) && !PlayerMob.isCursed(player);
    }

    private static boolean isStrider(Player player) {
        return PlayerMob.has(player, MobType.STRIDER) && !PlayerMob.isCursed(player);
    }

    public static boolean canStand(Player player) {
        return (isStrider(player) || MobArmor.wears(player, MobArmor.STRIDER_BOOTS)) && !player.isShiftKeyDown() && !under(player);
    }

    /** What they stand on. */
    public static VoxelShape top(Player player) {
        return isStrider(player) ? STRIDER_TOP : BOOTS_TOP;
    }

    private static boolean under(Player player) {
        double intoBlock = player.getY() - Math.floor(player.getY());
        return intoBlock < (isStrider(player) ? SURFACE : CLEAR) / 16 - 0.01 && player.level().getFluidState(player.blockPosition()).is(FluidTags.LAVA);
    }
}
