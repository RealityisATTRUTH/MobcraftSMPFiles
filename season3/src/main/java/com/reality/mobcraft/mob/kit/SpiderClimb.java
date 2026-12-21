package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The Spider's wall climbing and web walking. The mixins ask here, on both the client and the server. */
public final class SpiderClimb {

    private SpiderClimb() {}

    /** Walls work like ladders while you push against them. The curse takes it away. */
    public static boolean canClimb(Player player) {
        return PlayerMob.has(player, MobType.SPIDER) && !PlayerMob.isCursed(player)
                && !player.isSpectator() && !player.getAbilities().flying;
    }

    /** Whether a wall is close enough to be climbing on, so the anti-cheat doesn't call it flying. */
    public static boolean onWall(ServerPlayer player) {
        return canClimb(player) && !player.level().noCollision(player, player.getBoundingBox().inflate(0.4, 0, 0.4));
    }
}
