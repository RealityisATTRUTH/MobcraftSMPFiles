package com.reality.mobcraft.client;

import com.reality.mobcraft.mob.MobLook;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.SpiderClimb;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * How a Spider's four legs walk. Nothing here is a recorded animation; every step comes from what
 * the body is doing:
 *
 *   - A foot that's down stays exactly where it is while the body moves on.
 *   - Once the body has left it behind, it steps to where the body is about to be.
 *   - Opposite corners step together, one just after the other, and only while the other two are down.
 *   - Faster movement means longer and quicker steps. Standing still, a foot shifts now and then.
 *   - With nothing to stand on, the feet are on springs, so they trail, overshoot and settle.
 *
 * This runs once a tick. Feet keep their speed as well as their place, so SpiderLegs can draw a
 * smooth curve in between.
 */
final class SpiderStride {

    static final float CRAWL_TIP = 68;                 // degrees the body tips under a ceiling
    private static final double SHOULDERS = 1.3;       // height of the point the body tips around
    private static final double RAISE = 0.3;           // how far the body moves up against a ceiling
    private static final double FLAT_HEIGHT = 0.3;     // where the shoulders are while swimming

    private static final double STILL = 0.02;          // blocks a tick
    private static final double SLACK_STILL = 0.25;    // how far a foot may be off before it steps
    private static final double SLACK_MAX = 0.8;
    private static final double LEAD_TICKS = 2.6;      // how far ahead a step aims
    private static final double LEAD_MAX = 0.7;
    private static final double SLOWEST_STEP = 6;      // ticks
    private static final double QUICKEST_STEP = 3;
    private static final int SHIFT_CHANCE = 70;        // one in this many ticks, standing still

    private SpiderStride() {}

    static final class Leg {
        final int side;        // -1 left, 1 right
        final boolean front;
        Vec3 foot;
        Vec3 speed = Vec3.ZERO;            // of the foot, in blocks a tick
        Vec3 footBefore;
        Vec3 speedBefore = Vec3.ZERO;
        Vec3 knee = new Vec3(0, 1, 0);     // which way the knees point, turned smoothly
        Vec3 kneeBefore = knee;
        Vec3 normal = new Vec3(0, 1, 0);   // out of the surface under the foot
        Vec3 scatter = Vec3.ZERO;          // so no two steps land the same
        boolean down;
        boolean stepping;
        Vec3 from;
        double progress;
        double pace;                       // progress a tick
        double lift;
        int sinceLift;
        int sinceDown;

        Leg(int side, boolean front) {
            this.side = side;
            this.front = front;
        }
    }

    static final class Rig {
        // 0 and 3 are opposite corners, and so are 1 and 2.
        final Leg[] legs = {new Leg(-1, true), new Leg(1, true), new Leg(-1, false), new Leg(1, false)};
        float tip;
        float tipBefore;
        Vec3 sway = Vec3.ZERO;             // the body gives a little as the feet push it along
        Vec3 swaySpeed = Vec3.ZERO;
        Vec3 swayBefore = Vec3.ZERO;
        Vec3 lastPos;
        Vec3 pace = Vec3.ZERO;             // the body's movement, evened out
        int seen;
    }

    /** Where the body is and which way its parts face, so the legs join the back wherever it's tipped. */
    record Body(Vec3 shoulders, Vec3 ahead, Vec3 right, Vec3 up, Vec3 flatAhead, double scale) {
        /** On the back, where a leg comes out. */
        Vec3 root(Leg leg) {
            return shoulders.add(up.scale((leg.front ? 0.02 : -0.28) * scale))
                    .add(ahead.scale(-0.15 * scale)).add(right.scale(0.1 * leg.side * scale));
        }

        /** Where that leg's first bone starts. */
        Vec3 hip(Leg leg) {
            return root(leg).add(right.scale(0.17 * leg.side * scale)).add(ahead.scale(-0.13 * scale))
                    .add(up.scale((leg.front ? 0.12 : -0.02) * scale));
        }

        Vec3 at(double sideways, double forward, double high) {
            return shoulders.add(right.scale(sideways * scale)).add(flatAhead.scale(forward * scale)).add(0, high * scale, 0);
        }
    }

    static Body body(Player player, Vec3 pos, float yaw, float tip, float flat, Vec3 sway) {
        double scale = player.getScale();
        double turn = Math.toRadians(yaw);
        double lean = Math.toRadians(Mth.lerp(flat, tip, 90));
        Vec3 ahead = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
        Vec3 right = new Vec3(-ahead.z, 0, ahead.x);
        double height = Mth.lerp(flat, SHOULDERS + raise(tip) - (player.isCrouching() ? 0.2 : 0), FLAT_HEIGHT);
        Vec3 shoulders = pos.add(ahead.scale(0.3 * flat * scale)).add(0, height * scale, 0).add(sway);
        return new Body(shoulders, ahead.scale(Math.cos(lean)).add(0, -Math.sin(lean), 0), right,
                new Vec3(0, Math.cos(lean), 0).add(ahead.scale(Math.sin(lean))), ahead, scale);
    }

    static double raise(float tip) {
        return RAISE * tip / CRAWL_TIP;
    }

    static double shoulders() {
        return SHOULDERS;
    }

    // --- One tick -------------------------------------------------------------------------

    static void tick(Player player, Rig rig, boolean self) {
        int look = MobLook.get(player);
        // Your own game knows first. Everyone else's goes by what the server says.
        boolean ceiling = self ? SpiderMove.onCeiling() : (look & MobLook.ON_CEILING) != 0;
        boolean wall = self ? SpiderMove.holding() && !ceiling : (look & MobLook.ON_WALL) != 0;
        rig.tipBefore = rig.tip;
        rig.tip += ((ceiling ? CRAWL_TIP : 0) - rig.tip) * 0.3f;

        Vec3 pos = player.position();
        Vec3 moved = rig.lastPos == null ? Vec3.ZERO : pos.subtract(rig.lastPos);
        rig.lastPos = pos;
        boolean jumped = moved.lengthSqr() > 16;       // teleported
        if (jumped) moved = Vec3.ZERO;
        rig.pace = rig.pace.lerp(moved, 0.5);

        Body body = body(player, pos, player.yBodyRot, rig.tip, player.getSwimAmount(1), rig.sway);
        boolean limp = PlayerMob.isCursed(player);
        boolean canStand = !limp && !player.isPassenger() && (wall || ceiling || !player.isInWater());
        Vec3 toward = wall ? SpiderClimb.surfaces(player, 0.6).toward() : Vec3.ZERO;
        for (int i = 0; i < 4; i++) {
            Leg leg = rig.legs[i];
            leg.footBefore = leg.foot;
            leg.speedBefore = leg.speed;
            leg.kneeBefore = leg.knee;
            leg.sinceLift++;
            leg.sinceDown++;
            boolean stab = leg.front && !limp && player.isSwinging() && (player.tickCount / 3 % 2 == 0) == (leg.side < 0);
            Vec3 rest = stab ? stab(player, leg, body) : resting(player, leg, body, limp, i);
            if (leg.foot == null || jumped) {
                leg.foot = leg.footBefore = rest;
                leg.speed = leg.speedBefore = Vec3.ZERO;
                leg.down = leg.stepping = false;
            }
            BlockHitResult spot = canStand && !stab ? footing(player, leg, body, lead(rig, body), wall, ceiling, toward) : null;
            if (spot == null) hang(leg, rest, moved, stab, i);
            else walk(player, rig, leg, body, spot, i);
            turnKnee(leg, body, rig.pace);
        }
        sway(rig, body, wall || ceiling);
    }

    private static Vec3 lead(Rig rig, Body body) {
        Vec3 lead = rig.pace.scale(LEAD_TICKS);
        double most = LEAD_MAX * body.scale;
        return lead.length() > most ? lead.normalize().scale(most) : lead;
    }

    // --- Feet with something to stand on ------------------------------------------------------

    private static void walk(Player player, Rig rig, Leg leg, Body body, BlockHitResult spot, int i) {
        Vec3 target = spot.getLocation();
        Vec3 normal = spot.getDirection().getUnitVec3();
        // Leave a little of it to chance, but only along the surface.
        target = target.add(leg.scatter.subtract(normal.scale(leg.scatter.dot(normal))));
        double speed = rig.pace.length() / body.scale;
        if (!leg.stepping && wantsToStep(player, rig, leg, body, target, normal, speed, i)) {
            leg.stepping = true;
            leg.down = false;
            leg.from = leg.foot;
            leg.progress = 0;
            leg.sinceLift = 0;
            RandomSource random = player.getRandom();
            leg.scatter = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).scale(0.28 * body.scale);
            leg.pace = 1 / (Mth.clamp(SLOWEST_STEP - speed * 11, QUICKEST_STEP, SLOWEST_STEP) + random.nextDouble() * 0.6);
            leg.lift = (0.2 + 0.2 * Math.min(1.5, leg.from.distanceTo(target) / body.scale)) * body.scale;
        }
        if (!leg.stepping) {
            leg.speed = Vec3.ZERO;                     // down: it doesn't move at all
            return;
        }
        leg.normal = normal;
        leg.progress = Math.min(1, leg.progress + leg.pace);
        if (leg.progress < 1) {
            leg.foot = swing(leg, target, leg.progress);
            Vec3 next = swing(leg, target, leg.progress + 0.02);
            leg.speed = next.subtract(leg.foot).scale(leg.pace / 0.02);
            return;
        }
        leg.foot = target;
        leg.speed = normal.scale(-0.1 * body.scale);   // comes down onto it
        leg.stepping = false;
        leg.down = true;
        leg.sinceDown = 0;
        player.level().playLocalSound(target.x, target.y, target.z, SoundEvents.SPIDER_STEP, SoundSource.PLAYERS,
                0.06f, 1.1f + player.getRandom().nextFloat() * 0.5f, false);
    }

    private static boolean wantsToStep(Player player, Rig rig, Leg leg, Body body, Vec3 target, Vec3 normal, double speed, int i) {
        if (!leg.down) return true;                    // it was hanging, so grab on
        if (leg.foot.distanceTo(body.hip(leg)) > LegCurve.LENGTH * 0.88 * body.scale) return true;
        Leg opposite = rig.legs[3 - i];
        if (rig.legs[i ^ 1].stepping || rig.legs[i ^ 2].stepping) return false;
        if (rig.legs[i ^ 1].sinceDown < 1 || rig.legs[i ^ 2].sinceDown < 1) return false;
        if (opposite.stepping && opposite.sinceLift < 1) return false;
        if (leg.normal.dot(normal) < 0.5) return true; // the surface changed
        double off = leg.foot.distanceTo(target) / body.scale;
        if (off > Math.min(SLACK_MAX, SLACK_STILL + speed * 2.2)) return true;
        // Its opposite corner just left, so it comes along rather than waiting to be late.
        if (opposite.stepping && opposite.sinceLift < 3 && speed > STILL && off > 0.3) return true;
        return speed < STILL && !opposite.stepping && player.getRandom().nextInt(SHIFT_CHANCE * 4) == 0;
    }

    /** Up first, over in the middle, then down. */
    private static Vec3 swing(Leg leg, Vec3 target, double t) {
        double over = t * t * (3 - 2 * t);
        double high = Math.sin(Math.PI * Math.pow(t, 0.8));
        return leg.from.lerp(target, over).add(leg.normal.scale(high * leg.lift));
    }

    /** Somewhere real for this foot to stand, or null if there's nothing in reach. */
    private static BlockHitResult footing(Player player, Leg leg, Body body, Vec3 lead, boolean wall, boolean ceiling, Vec3 toward) {
        double s = body.scale;
        Vec3 up = new Vec3(0, 1, 0);
        if (ceiling) {
            return reach(player, body.shoulders, body.at(1.2 * leg.side, leg.front ? 1.25 : -1.1, -0.3).add(lead), up.scale(1.7 * s));
        }
        if (wall && toward.lengthSqr() > 0) {
            // Spread over the wall: left legs on your left as you see it, front legs high.
            Vec3 along = body.right.subtract(toward.scale(body.right.dot(toward)));
            along = along.length() < 0.3 ? body.flatAhead : along.normalize();
            Vec3 over = body.shoulders.add(along.scale(1.2 * leg.side * s)).add(0, (leg.front ? 0.95 : -0.85) * s, 0).add(lead);
            return reach(player, body.shoulders, over, toward.scale(1.8 * s));
        }
        // On the ground all four walk, the front pair wide and ahead so they stay clear of the arms.
        Vec3 over = body.at((leg.front ? 1.2 : 1.1) * leg.side, leg.front ? 0.65 : -0.85, 0.1).add(lead.multiply(1, 0, 1));
        return reach(player, body.shoulders, over, up.scale(-2.0 * s));
    }

    /** Out sideways first, then toward the surface. Something in the way going out is as good a foothold. */
    private static BlockHitResult reach(Player player, Vec3 from, Vec3 over, Vec3 then) {
        BlockHitResult blocked = clip(player, from, over);
        return blocked != null ? blocked : clip(player, over, over.add(then));
    }

    private static BlockHitResult clip(Player player, Vec3 from, Vec3 to) {
        BlockHitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && !hit.isInside() ? hit : null;
    }

    // --- Feet with nothing to stand on ----------------------------------------------------------

    /** On a spring that moves with the body. Each leg's is a bit different, so they don't move as one. */
    private static void hang(Leg leg, Vec3 rest, Vec3 moved, boolean stab, int i) {
        leg.down = leg.stepping = false;
        leg.normal = new Vec3(0, 1, 0);
        // Jumping and falling drag them behind.
        Vec3 drag = moved.scale(stab ? 0 : -0.9);
        if (drag.length() > 0.7) drag = drag.normalize().scale(0.7);
        double pull = stab ? 0.6 : 0.16 + i * 0.015;
        double keep = stab ? 0.4 : 0.68;
        Vec3 own = leg.speed.subtract(moved);
        own = own.length() > 1.5 ? own.normalize().scale(1.5) : own;
        own = own.add(rest.add(drag).subtract(leg.foot.add(moved)).scale(pull)).scale(keep);
        leg.speed = own.add(moved);
        leg.foot = leg.foot.add(leg.speed);
    }

    /** Along with a punch, one front leg after the other. */
    private static Vec3 stab(Player player, Leg leg, Body body) {
        return player.getEyePosition().add(player.getLookAngle().scale(1.8 * body.scale)).add(body.right.scale(0.15 * leg.side * body.scale));
    }

    private static Vec3 resting(Player player, Leg leg, Body body, boolean limp, int i) {
        double breath = Math.sin(player.tickCount * 0.09 + i * 1.7) * 0.07;
        if (limp) return body.at((leg.front ? 0.45 : 0.6) * leg.side, leg.front ? -0.1 : -0.5, -1.15 + breath);
        if (player.isInWater()) {
            // Paddling: out wide, then swept back.
            double stroke = Math.sin(player.tickCount * 0.35 + (i == 0 || i == 3 ? 0 : Math.PI));
            return body.at((1.35 - 0.2 * stroke) * leg.side, (leg.front ? 0.7 : -0.7) + 0.55 * stroke, -0.1 + 0.2 * Math.cos(player.tickCount * 0.35 + i));
        }
        return leg.front ? body.at(1.15 * leg.side, 0.9, 0.35 + breath) : body.at(1.25 * leg.side, -0.8, -0.5 + breath);
    }

    // --- The rest of the body ----------------------------------------------------------------------

    /** Knees point out from the surface and away from the body, and lag a little behind the movement. */
    private static void turnKnee(Leg leg, Body body, Vec3 pace) {
        Vec3 out = leg.normal.add(body.right.scale(0.6 * leg.side)).add(body.flatAhead.scale(leg.front ? 0.2 : -0.3));
        Vec3 turned = leg.knee.lerp(out.normalize().subtract(pace.scale(0.8)), 0.3);
        leg.knee = turned.lengthSqr() < 1.0E-4 ? out.normalize() : turned.normalize();
    }

    /**
     * On walls and ceilings the body hangs from its feet, so it's pulled toward the middle of the ones
     * that are down and dips when some let go. On the ground your own legs hold you up.
     */
    private static void sway(Rig rig, Body body, boolean holding) {
        Vec3 wanted = Vec3.ZERO;
        if (holding) {
            int down = 0;
            Vec3 middle = Vec3.ZERO;
            for (Leg leg : rig.legs) {
                if (!leg.down) continue;
                down++;
                middle = middle.add(leg.foot.subtract(body.shoulders));
            }
            if (down > 0) {
                Vec3 pull = middle.scale(1.0 / down);
                wanted = pull.scale(0.09).add(0, -0.02 * (4 - down) * body.scale, 0);
                double most = 0.12 * body.scale;
                if (wanted.length() > most) wanted = wanted.normalize().scale(most);
            }
        }
        rig.swayBefore = rig.sway;
        rig.swaySpeed = rig.swaySpeed.add(wanted.subtract(rig.sway).scale(0.2)).scale(0.65);
        rig.sway = rig.sway.add(rig.swaySpeed);
    }
}
