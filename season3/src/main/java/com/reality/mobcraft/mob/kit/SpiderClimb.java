package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobLook;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Spider sticking to walls and ceilings.
 *
 * Players move themselves, so the climbing itself is on the player's own game (SpiderMove). The
 * server only watches: when a Spider in the air is next to a surface and not falling, it's holding
 * on. That stops fall damage, keeps the anti-cheat happy, and tells everyone else's game how to
 * draw them (MobLook.ON_WALL and ON_CEILING).
 */
public final class SpiderClimb {

    /** How far away a surface still counts as in reach, in blocks. */
    public static final double REACH = 0.32;
    private static final double FALLING = -0.34;

    private record Seen(double y, int holding) {}

    private static final Map<UUID, Seen> LAST = new HashMap<>();

    private SpiderClimb() {}

    /** What's in reach. toward points at the wall or walls, zero if there are none. */
    public record Surfaces(Vec3 toward, boolean ceiling) {
        public boolean wall() {
            return toward.lengthSqr() > 0;
        }

        public boolean any() {
            return ceiling || wall();
        }
    }

    public static boolean canClimb(Player player) {
        return PlayerMob.has(player, MobType.SPIDER) && !PlayerMob.isCursed(player) && player.isAlive()
                && !player.isSpectator() && !player.getAbilities().flying && !player.isPassenger()
                && !player.isInWater() && !player.isInLava() && !player.isFallFlying() && !player.isSleeping();
    }

    public static Surfaces surfaces(Player player, double reach) {
        AABB box = player.getBoundingBox().deflate(0.001);
        double x = side(blocked(player, box.move(reach, 0, 0)), blocked(player, box.move(-reach, 0, 0)), player.getLookAngle().x);
        double z = side(blocked(player, box.move(0, 0, reach)), blocked(player, box.move(0, 0, -reach)), player.getLookAngle().z);
        Vec3 toward = x == 0 && z == 0 ? Vec3.ZERO : new Vec3(x, 0, z).normalize();
        return new Surfaces(toward, blocked(player, box.move(0, Math.min(reach, 0.2), 0)));
    }

    /** Between two walls, like in a narrow shaft, it's the one you're looking toward. */
    private static double side(boolean plus, boolean minus, double look) {
        if (plus && minus) return look >= 0 ? 1 : -1;
        return plus ? 1 : minus ? -1 : 0;
    }

    private static boolean blocked(Player player, AABB box) {
        return !player.level().noCollision(player, box);
    }

    // --- Server ----------------------------------------------------------------------

    static void tick(ServerPlayer player) {
        Seen last = LAST.get(player.getUUID());
        double fall = last == null ? 0 : player.getY() - last.y();
        Surfaces near = canClimb(player) && !player.onGround() && fall > FALLING ? surfaces(player, REACH + 0.05) : null;
        // Two ticks in a row, so jumping past a wall doesn't flicker.
        int holding = near != null && near.any() ? (last == null ? 1 : last.holding() + 1) : 0;
        LAST.put(player.getUUID(), new Seen(player.getY(), holding));
        boolean on = holding >= 2;
        if (on) player.resetFallDistance();
        MobLook.set(player, MobLook.ON_CEILING, on && near.ceiling());
        MobLook.set(player, MobLook.ON_WALL, on && !near.ceiling());
    }

    static void remove(ServerPlayer player) {
        LAST.remove(player.getUUID());
        MobLook.set(player, MobLook.ON_CEILING, false);
        MobLook.set(player, MobLook.ON_WALL, false);
    }

    static void forget(UUID uuid) {
        LAST.remove(uuid);
    }

    /** Holding on to something, as the server last saw it. Works on both sides. */
    public static boolean holding(Player player) {
        return (MobLook.get(player) & (MobLook.ON_WALL | MobLook.ON_CEILING)) != 0;
    }

    /** Whether a surface is close enough to be climbing on, so the anti-cheat doesn't call it flying. */
    public static boolean inReach(ServerPlayer player) {
        return canClimb(player) && surfaces(player, 0.5).any();
    }
}
