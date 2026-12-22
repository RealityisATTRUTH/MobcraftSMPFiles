package com.reality.mobcraft.ride;

import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Strider on lava. It stands on the surface, Sneak lets it sink, and once it's under it swims
 * like anyone else, so Jump brings it back up. The client and the server both ask here.
 */
public final class LavaWalk {

    private static final double SURFACE = 13;          // out of 16, just under the lava's own top
    public static final VoxelShape TOP = Block.column(16, 0, SURFACE);

    private LavaWalk() {}

    /** Lava and fire don't touch a Strider, unless it's cursed. */
    public static boolean heatproof(Player player) {
        return PlayerMob.has(player, MobType.STRIDER) && !PlayerMob.isCursed(player);
    }

    public static boolean canStand(Player player) {
        return heatproof(player) && !player.isShiftKeyDown() && !under(player);
    }

    private static boolean under(Player player) {
        double intoBlock = player.getY() - Math.floor(player.getY());
        return intoBlock < SURFACE / 16 - 0.01 && player.level().getFluidState(player.blockPosition()).is(FluidTags.LAVA);
    }
}
