package com.reality.mobcraft.client;

import com.reality.mobcraft.mob.kit.SpiderClimb;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * How your own Spider moves on walls and ceilings.
 *
 *   Grab     walk into a wall, or look up and jump into a ceiling. Falling past a wall works too.
 *   Move     the way you look. Facing a wall, forward is up unless you look down.
 *   Corners  going off the edge of a surface wraps round it: over the top of a wall, round a
 *            pillar, from under a ledge up its side.
 *   Sneak    let go
 *   Jump     leap off, the way you look
 *
 * Returns true while it's doing the moving, so vanilla walking and gravity stay out of it.
 */
public final class SpiderMove {

    private static final double SPEED = 1.9;           // blocks a tick per point of movement speed, near walking pace
    private static final double PRESS = 0.06;          // pushes into the surface so contact is never lost
    private static final double WRAP = 0.2;            // pull toward a surface just lost, to go round its edge
    private static final int WRAP_TICKS = 6;
    private static final int LET_GO_TICKS = 8;         // after letting go, before grabbing again

    private static boolean holding;
    private static boolean onCeiling;
    private static Vec3 lastToward = Vec3.ZERO;        // where the surface was, to wrap round its edge
    private static int wrap;
    private static int letGo;
    private static int held;
    private static boolean jumpWas;

    private SpiderMove() {}

    public static boolean holding() {
        return holding;
    }

    public static boolean onCeiling() {
        return holding && onCeiling;
    }

    public static boolean travel(LocalPlayer player, Vec3 input) {
        boolean jump = player.input.keyPresses.jump();
        boolean jumped = jump && !jumpWas;
        jumpWas = jump;
        if (letGo > 0) letGo--;
        if (!SpiderClimb.canClimb(player)) {
            holding = false;
            return false;
        }
        double yaw = Math.toRadians(player.getYRot());
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 left = new Vec3(ahead.z, 0, -ahead.x);
        double forward = Math.clamp(input.z / 0.98, -1, 1);
        double strafe = Math.clamp(input.x / 0.98, -1, 1);
        Vec3 wish = ahead.scale(forward).add(left.scale(strafe));
        if (wish.lengthSqr() > 1) wish = wish.normalize();
        Vec3 look = player.getLookAngle();

        if (!holding && !grabs(player, wish, look, jump)) return false;
        if (player.isShiftKeyDown()) {
            release(0);
            return false;
        }
        if (jumped && held > 4) {
            leap(player, look);
            return false;
        }
        held++;

        SpiderClimb.Surfaces near = SpiderClimb.surfaces(player, SpiderClimb.REACH);
        if (!near.any()) return wrapRound(player);
        wrap = WRAP_TICKS;
        Vec3 out = near.toward().scale(-1);
        double into = near.wall() ? wish.dot(near.toward()) : 0;
        Vec3 move;
        if (near.wall() && !(near.ceiling() && into < 0.3 && look.y > -0.5)) {
            // Along the wall, plus up or down. Facing it, forward climbs; otherwise you go the way you look.
            boolean facing = ahead.dot(near.toward()) > 0.3;
            double rise = facing && look.y > -0.35 ? into : look.y * forward;
            move = wish.add(out.scale(into)).add(0, rise, 0);
            // Standing at the bottom, walking away from the wall is just walking away.
            if (player.onGround() && rise <= 0.01) {
                release(0);
                return false;
            }
            onCeiling = false;
        } else {
            move = wish;                                // flat along the ceiling
            onCeiling = true;
        }
        if (move.lengthSqr() > 1) move = move.normalize();
        move = move.scale(player.getSpeed() * SPEED);
        Vec3 press = near.toward().scale(into < -0.1 && near.ceiling() ? 0 : PRESS).add(0, onCeiling ? PRESS : 0, 0);
        lastToward = near.toward().add(0, near.ceiling() ? 1 : 0, 0).normalize();

        Vec3 motion = player.getDeltaMovement().lerp(move, 0.5).add(press);
        player.setDeltaMovement(motion);
        player.move(MoverType.SELF, motion);
        player.setDeltaMovement(move.scale(0.9));       // what you wanted, so bumping something doesn't stall you
        player.resetFallDistance();
        return true;
    }

    private static boolean grabs(LocalPlayer player, Vec3 wish, Vec3 look, boolean jump) {
        if (letGo > 0 || player.isShiftKeyDown()) return false;
        SpiderClimb.Surfaces near = SpiderClimb.surfaces(player, 0.08);
        boolean wall = near.wall() && player.horizontalCollision && wish.dot(near.toward()) > 0.5;
        // Looking up, so jumping about in a low tunnel doesn't stick you to its roof.
        boolean ceiling = near.ceiling() && jump && look.y > 0.4 && !player.onGround();
        if (!wall && !ceiling) return false;
        holding = true;
        onCeiling = ceiling;
        held = 0;
        wrap = WRAP_TICKS;
        player.playSound(SoundEvents.SPIDER_STEP, 0.4f, 0.8f);
        // Catching a wall on the way down stops the fall.
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x * 0.3, Math.max(v.y * 0.2, -0.15), v.z * 0.3);
        return true;
    }

    /** Off the edge of the surface: pull back toward it for a moment, which takes you round the corner. */
    private static boolean wrapRound(LocalPlayer player) {
        if (player.onGround() || wrap-- <= 0) {
            release(0);
            return false;
        }
        Vec3 pull = lastToward.scale(WRAP);
        player.setDeltaMovement(pull);
        player.move(MoverType.SELF, pull);
        player.resetFallDistance();
        return true;
    }

    private static void leap(LocalPlayer player, Vec3 look) {
        boolean fromCeiling = onCeiling;
        Vec3 away = lastToward.multiply(1, 0, 1).scale(-0.35);
        // Looking into the wall, the leap still goes out from it.
        Vec3 flat = look.multiply(1, 0, 1);
        double into = flat.dot(lastToward);
        if (into > 0) flat = flat.subtract(lastToward.multiply(1, 0, 1).scale(into));
        player.setDeltaMovement(flat.scale(0.65).add(away).add(0, fromCeiling ? Math.min(-0.1, look.y * 0.6) : 0.42 + Math.max(0, look.y) * 0.25, 0));
        player.playSound(SoundEvents.SPIDER_AMBIENT, 0.3f, 1.7f);
        release(LET_GO_TICKS);
    }

    private static void release(int wait) {
        holding = false;
        letGo = Math.max(wait, 3);
    }
}
