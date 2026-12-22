package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobLook;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.net.SpiderHoldPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Spider holding on to walls and ceilings, with its legs keeping the body a little way off them.
 *
 * Players move themselves, so the climbing itself is on the player's own game (SpiderMove), which says
 * when it's holding on. The server checks there really is something in reach, then stops fall damage,
 * keeps the flying checks happy, and tells everyone else's game how to draw them (MobLook.ON_WALL and
 * ON_CEILING).
 */
public final class SpiderClimb {

    // For a full-size player, in blocks. They shrink and grow with the player, like the legs do.
    private static final double OFF_WALL = 1.1;        // from the body to the wall
    private static final double OFF_CEILING = 0.9;
    private static final double SLACK = 0.55;          // how much further than that the legs still reach
    private static final double TUNNEL = 0.4;          // under a low roof, this much of the space goes above you

    private static final double LEEWAY = 0.6;          // the server sees them move a moment late

    private static final Map<UUID, Integer> CLAIMED = new HashMap<>();

    private SpiderClimb() {}

    /**
     * What's in reach.
     *
     * @param toward points at the wall, zero if there is none. In a corner it's the wall you face more.
     * @param gap    how far away that wall is
     * @param offset how to move to be the right distance off: x and z for walls, y for the ceiling
     */
    public record Surfaces(Vec3 toward, double gap, boolean ceiling, Vec3 offset) {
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

    /** How far the legs can hold on from. */
    public static double reach(Player player) {
        return (OFF_WALL + SLACK) * player.getScale();
    }

    public static Surfaces surfaces(Player player, double reach) {
        Vec3 look = player.getLookAngle();
        double off = OFF_WALL * player.getScale();
        Side x = Side.of(gap(player, new Vec3(reach, 0, 0)), gap(player, new Vec3(-reach, 0, 0)), look.x, reach, off);
        Side z = Side.of(gap(player, new Vec3(0, 0, reach)), gap(player, new Vec3(0, 0, -reach)), look.z, reach, off);
        // In a corner, hold one wall and only keep clear of the other.
        boolean holdX = x.dir != 0 && (z.dir == 0 || x.dir * look.x >= z.dir * look.z);
        boolean holdZ = z.dir != 0 && !holdX;
        Vec3 toward = holdX ? new Vec3(x.dir, 0, 0) : holdZ ? new Vec3(0, 0, z.dir) : Vec3.ZERO;

        double above = gap(player, new Vec3(0, reach, 0));
        boolean ceiling = above < reach;
        double lower = 0;
        if (ceiling) {
            double room = above + gap(player, new Vec3(0, -reach, 0));
            lower = above - Math.min(OFF_CEILING * player.getScale(), room * TUNNEL);
        }
        return new Surfaces(toward, holdX ? x.gap : holdZ ? z.gap : reach, ceiling,
                new Vec3(holdX ? x.offset : x.clear(), lower, holdZ ? z.offset : z.clear()));
    }

    /** The nearer wall along one axis. offset gets you to the right distance from it, or to the middle of a narrow gap. */
    private record Side(int dir, double gap, double offset) {
        static Side of(double plus, double minus, double look, double reach, double off) {
            if (plus >= reach && minus >= reach) return new Side(0, reach, 0);
            // Between two walls that are about as close, it's the one you're looking toward.
            int dir = Math.abs(plus - minus) < 0.3 ? look >= 0 ? 1 : -1 : plus < minus ? 1 : -1;
            double gap = dir > 0 ? plus : minus;
            return new Side(dir, gap, dir * (gap - Math.min(off, (plus + minus) / 2)));
        }

        /** Only the part that moves away from the wall. */
        double clear() {
            return offset * dir < 0 ? offset : 0;
        }
    }

    /** How far the player can go that way before touching something, up to the length of way. */
    private static double gap(Player player, Vec3 way) {
        return Entity.collideBoundingBox(player, way, player.getBoundingBox().deflate(1.0E-4), player.level(), List.of()).length();
    }

    /** Anything at all round them that the legs could be holding, corners and the edge they just came over included. */
    private static boolean near(Player player, double reach) {
        return !player.level().noCollision(player, player.getBoundingBox().inflate(reach, 0, reach).expandTowards(0, reach, 0).expandTowards(0, -LEEWAY, 0));
    }

    // --- Server ----------------------------------------------------------------------

    /** The player's own game says it grabbed something or let go. */
    public static void claim(ServerPlayer player, SpiderHoldPayload payload) {
        if (payload.how() == SpiderHoldPayload.NOTHING) CLAIMED.remove(player.getUUID());
        else CLAIMED.put(player.getUUID(), payload.how());
    }

    static void tick(ServerPlayer player) {
        int how = CLAIMED.getOrDefault(player.getUUID(), SpiderHoldPayload.NOTHING);
        boolean near = !player.onGround() && inReach(player);
        // They're not touching the wall, so the game would kick them for floating. This doesn't wait for the
        // claim: someone who left while hanging joins in the air, and a slow computer takes a while to say so.
        if (near) player.connection.resetFlyingTicks();
        boolean on = near && how != SpiderHoldPayload.NOTHING;
        if (on) player.resetFallDistance();
        MobLook.set(player, MobLook.ON_CEILING, on && how == SpiderHoldPayload.CEILING);
        MobLook.set(player, MobLook.ON_WALL, on && how == SpiderHoldPayload.WALL);
    }

    static void remove(ServerPlayer player) {
        MobLook.set(player, MobLook.ON_CEILING, false);
        MobLook.set(player, MobLook.ON_WALL, false);
    }

    static void forget(UUID uuid) {
        CLAIMED.remove(uuid);
    }

    /** Holding on to something, as the server last saw it. Works on both sides. */
    public static boolean holding(Player player) {
        return (MobLook.get(player) & (MobLook.ON_WALL | MobLook.ON_CEILING)) != 0;
    }

    /** Whether there's something to be holding on to, so the anti-cheat doesn't call it flying. */
    public static boolean inReach(ServerPlayer player) {
        return canClimb(player) && near(player, reach(player) + LEEWAY);
    }
}
