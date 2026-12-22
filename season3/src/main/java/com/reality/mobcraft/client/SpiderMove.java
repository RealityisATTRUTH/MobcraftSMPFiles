package com.reality.mobcraft.client;

import com.reality.mobcraft.mob.kit.SpiderClimb;
import com.reality.mobcraft.net.SpiderHoldPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * How your own Spider moves on walls and ceilings.
 *
 *   Grab     walk into a wall, or look up and jump under a ceiling
 *   Catch    falling off an edge with a long drop below, the legs grab it by themselves
 *   Move     the way you look. Facing a wall, forward is up unless you look down.
 *   Corners  going off the edge of a surface wraps round it: over the top of a wall, round a
 *            pillar, from under a ledge up its side.
 *   Sneak    let go, and no catching until you've landed or grabbed something yourself
 *   Jump     leap off, the way you look. Hanging from an edge and facing it, up onto it instead.
 *
 * The legs do the holding, so the body floats a little way off the surface (SpiderClimb.Surfaces.offset).
 * travel returns true while it's doing the moving, so vanilla walking and gravity stay out of it.
 */
public final class SpiderMove {

    private static final double SPEED = 1.9;           // blocks a tick per point of movement speed, near walking pace
    private static final double SETTLE = 0.3;          // how quickly it gets to the right distance
    private static final double SETTLE_MAX = 0.16;     // blocks a tick
    private static final double WRAP = 0.2;            // pull toward a surface just lost, to go round its edge
    private static final int WRAP_TICKS = 9;
    private static final double STEP_DOWN = 0.5;
    private static final int LET_GO_TICKS = 8;         // after leaping off, before grabbing again
    private static final double TOUCHING = 0.08;

    private static final double LONG_DROP = 8;         // blocks. A Spider lands shorter falls unhurt
    private static final int CATCH_TICKS = 14;         // to swing into place
    private static final double HANG = 1.55;           // feet this far below the edge, for a full-size player
    private static final double VAULT_IN = 0.25;       // jumping up onto an edge
    private static final double VAULT_UP = 0.55;
    private static final double SKID = 2;              // most it slides down a wall while stopping

    private static boolean holding;
    private static boolean onCeiling;
    private static Vec3 lastToward = Vec3.ZERO;        // where the surface was, to wrap round its edge
    private static int wrap;
    private static int letGo;
    private static int held;
    private static boolean jumpWas;
    private static boolean dropping;                   // let go on purpose
    private static int catching;                       // ticks left of swinging into place
    private static double hangAt;                      // the height it's swinging to
    private static int told;                           // what the server last heard

    private SpiderMove() {}

    public static boolean holding() {
        return holding;
    }

    public static boolean onCeiling() {
        return holding && onCeiling;
    }

    /** Every tick, with null when there's no player. Tells the server when this changes. */
    static void report(LocalPlayer player) {
        if (player == null) {
            holding = dropping = false;
            told = SpiderHoldPayload.NOTHING;
            return;
        }
        if (holding && !SpiderClimb.canClimb(player)) holding = false;
        int now = !holding ? SpiderHoldPayload.NOTHING : onCeiling ? SpiderHoldPayload.CEILING : SpiderHoldPayload.WALL;
        if (now == told || !ClientPlayNetworking.canSend(SpiderHoldPayload.TYPE)) return;
        told = now;
        ClientPlayNetworking.send(new SpiderHoldPayload(now));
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
        if (player.onGround()) dropping = false;
        double yaw = Math.toRadians(player.getYRot());
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 left = new Vec3(ahead.z, 0, -ahead.x);
        double forward = Math.clamp(input.z / 0.98, -1, 1);
        double strafe = Math.clamp(input.x / 0.98, -1, 1);
        Vec3 wish = ahead.scale(forward).add(left.scale(strafe));
        if (wish.lengthSqr() > 1) wish = wish.normalize();
        Vec3 look = player.getLookAngle();

        if (!holding && !grabs(player, wish, look, jump) && !catches(player)) return false;
        if (player.isShiftKeyDown()) {
            dropping = true;
            release(0);
            return false;
        }
        if (jumped && held > 4) {
            leap(player, look);
            return false;
        }
        held++;

        SpiderClimb.Surfaces near = SpiderClimb.surfaces(player, SpiderClimb.reach(player));
        if (!near.any()) return wrapRound(player);
        wrap = WRAP_TICKS;
        if (catching > 0) {
            swingIn(player, near);
            return true;
        }
        Vec3 offset = near.offset();
        // A ceiling isn't taken until you're right up at it, but it's kept for as long as the legs reach.
        boolean ceiling = near.ceiling() && (onCeiling || offset.y < 0.15);
        double into = near.wall() ? wish.dot(near.toward()) : 0;
        Vec3 move;
        Vec3 settle;
        if (near.wall() && !(ceiling && into < 0.3 && look.y > -0.5)) {
            // Along the wall, plus up or down. Facing it, forward climbs; otherwise you go the way you look.
            boolean facing = ahead.dot(near.toward()) > 0.3;
            double rise = facing && look.y > -0.35 ? into : look.y * forward;
            move = wish.subtract(near.toward().scale(into)).add(0, rise, 0);
            // Standing at the bottom, walking away from the wall is just walking away.
            if (player.onGround() && rise <= 0.01) {
                release(0);
                return false;
            }
            onCeiling = false;
            settle = offset.multiply(1, 0, 1);
        } else {
            move = wish;                                // flat along the ceiling
            onCeiling = true;
            settle = new Vec3(away(offset.x, near.toward().x), offset.y, away(offset.z, near.toward().z));
        }
        if (move.lengthSqr() > 1) move = move.normalize();
        move = move.scale(player.getSpeed() * SPEED);
        // Climbing toward a ceiling stops short of it.
        if (!onCeiling && near.ceiling()) move = new Vec3(move.x, Math.min(move.y, Math.max(0, offset.y)), move.z);
        lastToward = near.toward().add(0, onCeiling ? 1 : 0, 0).normalize();

        push(player, player.getDeltaMovement().lerp(move, 0.5).add(gently(settle)));
        player.setDeltaMovement(move.scale(0.9));       // what you wanted, so bumping something doesn't stall you
        return true;
    }

    private static double away(double offset, double toward) {
        return offset * toward > 0 ? 0 : offset;
    }

    private static Vec3 gently(Vec3 offset) {
        Vec3 step = offset.scale(SETTLE);
        return step.length() > SETTLE_MAX ? step.normalize().scale(SETTLE_MAX) : step;
    }

    private static void push(LocalPlayer player, Vec3 motion) {
        player.setDeltaMovement(motion);
        player.move(MoverType.SELF, motion);
        player.resetFallDistance();
    }

    // --- Taking hold ------------------------------------------------------------------------

    private static boolean grabs(LocalPlayer player, Vec3 wish, Vec3 look, boolean jump) {
        if (letGo > 0 || player.isShiftKeyDown()) return false;
        boolean wall = player.horizontalCollision && wish.dot(SpiderClimb.surfaces(player, TOUCHING).toward()) > 0.5;
        // Looking up, so jumping about in a low tunnel doesn't stick you to its roof.
        boolean ceiling = !wall && jump && look.y > 0.4 && !player.onGround() && SpiderClimb.surfaces(player, SpiderClimb.reach(player)).ceiling();
        if (!wall && !ceiling) return false;
        take(player, ceiling);
        player.playSound(SoundEvents.SPIDER_STEP, 0.4f, 0.8f);
        // Catching a wall on the way down stops the fall.
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x * 0.3, Math.max(v.y * 0.2, -0.15), v.z * 0.3);
        return true;
    }

    private static void take(LocalPlayer player, boolean ceiling) {
        holding = true;
        onCeiling = ceiling;
        dropping = false;
        catching = 0;
        held = 0;
        wrap = WRAP_TICKS;
    }

    /** Falling, with a long way to go and something in reach: the legs shoot out and hook on to it. */
    private static boolean catches(LocalPlayer player) {
        if (dropping || letGo > 0 || player.isShiftKeyDown() || player.onGround() || player.getDeltaMovement().y > -0.05) return false;
        double reach = SpiderClimb.reach(player);
        Vec3 toward = SpiderClimb.surfaces(player, reach).toward();
        if (toward.lengthSqr() == 0) toward = corner(player, reach);
        if (toward == null || drop(player, LONG_DROP) < LONG_DROP) return false;
        double fall = -player.getDeltaMovement().y;
        take(player, false);
        lastToward = toward;
        catching = CATCH_TICKS;
        hangAt = hangHeight(player, toward, reach, fall);
        player.setDeltaMovement(player.getDeltaMovement().scale(0.4));
        player.playSound(SoundEvents.SPIDER_STEP, 1.0f, 0.6f);
        player.playSound(SoundEvents.LEAD_TIED, 0.8f, 0.7f);
        return true;
    }

    /** Past the corner of a platform there's no wall straight to either side, only diagonally. */
    private static Vec3 corner(LocalPlayer player, double reach) {
        AABB box = player.getBoundingBox();
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                if (!player.level().noCollision(player, box.expandTowards(x * reach, 0, z * reach))) return new Vec3(x, 0, z).normalize();
            }
        }
        return null;
    }

    /** How far down the ground is, looking no further than this. */
    private static double drop(LocalPlayer player, double most) {
        Vec3 fall = Entity.collideBoundingBox(player, new Vec3(0, -most, 0), player.getBoundingBox().deflate(1.0E-4), player.level(), List.of());
        return fall.y <= -most ? most : -fall.y;
    }

    /** With an edge in reach, hang from it at eye level. On a wall, skid to a stop. */
    private static double hangHeight(LocalPlayer player, Vec3 toward, double reach, double fall) {
        double edge = edge(player, toward, reach);
        return Double.isNaN(edge) ? player.getY() - Math.min(fall * 2.5, SKID) : edge - HANG * player.getScale();
    }

    /** The height of the top of the wall, if it ends no higher than just over the player's head. Otherwise not a number. */
    private static double edge(LocalPlayer player, Vec3 toward, double reach) {
        double scale = player.getScale();
        double in = player.getBbWidth() / 2 + 0.15;
        for (double out = 0; out < reach + 0.3; out += 0.3) {
            Vec3 over = player.position().add(toward.scale(in + out)).add(0, player.getBbHeight() + 0.4 * scale, 0);
            BlockHitResult top = player.level().clip(new ClipContext(over, over.add(0, -player.getBbHeight() - 0.6 * scale, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (top.getType() == HitResult.Type.BLOCK && !top.isInside()) return top.getLocation().y;
        }
        return Double.NaN;
    }

    private static void swingIn(LocalPlayer player, SpiderClimb.Surfaces near) {
        catching--;
        lastToward = near.toward().lengthSqr() > 0 ? near.toward() : lastToward;
        double left = hangAt - player.getY();
        Vec3 settle = gently(near.offset().multiply(1, 0, 1)).add(0, left * 0.28, 0);
        push(player, player.getDeltaMovement().scale(0.45).add(settle));
        if (Math.abs(left) < 0.04) catching = 0;
    }

    /** Off the edge of the surface: pull back toward it for a moment, which takes you round the corner. */
    private static boolean wrapRound(LocalPlayer player) {
        if (player.onGround() || wrap-- <= 0) {
            release(0);
            return false;
        }
        if (drop(player, STEP_DOWN) < STEP_DOWN) {      // over the top, with something to stand on
            release(0);
            player.setDeltaMovement(lastToward.scale(WRAP));
            return false;
        }
        push(player, lastToward.scale(WRAP));
        return true;
    }

    // --- Letting go ---------------------------------------------------------------------------

    private static void leap(LocalPlayer player, Vec3 look) {
        boolean fromCeiling = onCeiling;
        player.playSound(SoundEvents.SPIDER_AMBIENT, 0.3f, 1.7f);
        release(LET_GO_TICKS);
        if (!fromCeiling && look.dot(lastToward) > 0.3 && !Double.isNaN(edge(player, lastToward, SpiderClimb.reach(player)))) {
            player.setDeltaMovement(lastToward.scale(VAULT_IN).add(0, VAULT_UP, 0));
            return;
        }
        Vec3 away = lastToward.multiply(1, 0, 1).scale(-0.35);
        // Looking into the wall, the leap still goes out from it.
        Vec3 flat = look.multiply(1, 0, 1);
        double into = flat.dot(lastToward);
        if (into > 0) flat = flat.subtract(lastToward.multiply(1, 0, 1).scale(into));
        player.setDeltaMovement(flat.scale(0.65).add(away).add(0, fromCeiling ? Math.min(-0.1, look.y * 0.6) : 0.42 + Math.max(0, look.y) * 0.25, 0));
    }

    private static void release(int wait) {
        holding = false;
        catching = 0;
        letGo = Math.max(wait, 3);
    }
}
