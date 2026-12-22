package com.reality.mobcraft.client;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobLook;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.SpiderClimb;
import com.reality.mobcraft.mob.kit.SpiderHarness;
import com.reality.mobcraft.mob.kit.WebCast;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
 *   - Swimming, they reach forward tucked in, then sweep back wide to push off the water. The front
 *     pair goes first and the back pair follows. Floating upright, they scull in slow circles, and
 *     where the bottom is in reach they simply walk on it.
 *   - With a Weaver's Harness, a front leg that holds something is an arm: it stays up, ready to use
 *     it, unless it's needed to hang on. Both front legs close round whoever they've grabbed.
 *
 * This runs once a tick. Feet keep their speed as well as their place, so SpiderLegs can draw a
 * smooth curve in between.
 */
final class SpiderStride {

    static final float CRAWL_TIP = 68;                 // degrees the body tips under a ceiling
    private static final double SHOULDERS = 1.3;       // height of the point the body tips around
    private static final double RAISE = 0.3;           // how far the body moves up against a ceiling
    private static final double SUNK = 1;              // the game lays a swimmer down this far back,
    private static final double LIFTED = 0.3;          // and this far up

    private static final double FLOAT_STROKE = 0.13;   // how fast the legs go round, radians a tick
    private static final double SWIM_STROKE = 0.2;
    private static final double STROKE_BY_SPEED = 0.9; // faster swimming, faster strokes
    private static final double FOLLOW = 0.7;          // the back pair comes this much later

    private static final double STILL = 0.02;          // blocks a tick
    private static final double SLACK_STILL = 0.25;    // how far a foot may be off before it steps
    private static final double SLACK_MAX = 0.8;
    private static final double LEAD_TICKS = 2.6;      // how far ahead a step aims
    private static final double LEAD_MAX = 0.7;
    private static final double SLOWEST_STEP = 6;      // ticks
    private static final double QUICKEST_STEP = 3;
    private static final int SHIFT_CHANCE = 70;        // one in this many ticks, standing still
    private static final double GRAB_STEP = 2.2;       // ticks to shoot out and take hold
    private static final int GRABBING = 6;             // ticks after grabbing on
    private static final double[] SPREAD = {1, 0.35};  // near the end of a surface the feet go closer together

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
        boolean arm;                       // up and holding something, so the claw is free to show it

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
        double stroke;                     // where the legs are in their swimming stroke
        final BowArms[] bows = {new BowArms(), new BowArms()};   // front pair, back pair
        int sinceGrab;                     // ticks since taking hold of a wall or ceiling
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

    /** @param flat 0 upright, 1 lying down to swim or crawl, which also follows the pitch in water */
    static Body body(Player player, Vec3 pos, float yaw, float pitch, float tip, float flat, Vec3 sway) {
        double scale = player.getScale();
        double turn = Math.toRadians(yaw);
        double lean = Math.toRadians(flat > 0 ? flat * (90 + (player.isInWater() ? pitch : 0)) : tip);
        Vec3 flatAhead = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
        Vec3 right = new Vec3(-flatAhead.z, 0, flatAhead.x);
        Vec3 up = new Vec3(0, Math.cos(lean), 0).add(flatAhead.scale(Math.sin(lean)));
        Vec3 ahead = flatAhead.scale(Math.cos(lean)).add(0, -Math.sin(lean), 0);
        double height = SHOULDERS + raise(tip) - (player.isCrouching() ? 0.2 : 0);
        // Lying down turns the body around its feet. Tipping under a ceiling turns it around the shoulders.
        Vec3 shoulders = flat > 0 ? up.scale(height - SUNK * flat).subtract(ahead.scale(LIFTED * flat)) : new Vec3(0, height, 0);
        return new Body(pos.add(shoulders.scale(scale)).add(sway), ahead, right, up, flatAhead, scale);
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

        Body body = body(player, pos, player.yBodyRot, player.getXRot(), rig.tip, player.getSwimAmount(1), rig.sway);
        boolean limp = PlayerMob.isCursed(player);
        boolean swimming = player.isInWater() && player.isVisuallySwimming();
        boolean canStand = !limp && !player.isPassenger() && !swimming;
        rig.stroke += swimming ? SWIM_STROKE + rig.pace.length() / body.scale * STROKE_BY_SPEED : FLOAT_STROKE;
        Entity grabbed = grabbed(player);
        boolean weaving = !limp && WebCast.weaving(player);
        for (int pair = 0; pair < 2; pair++) rig.bows[pair].tick(player, pair, body, wall || ceiling, ceiling, limp || pair == 0 && (grabbed != null || weaving));
        Wall held = wall ? Wall.of(player) : null;
        rig.sinceGrab = wall || ceiling ? rig.sinceGrab + 1 : 0;
        for (int i = 0; i < 4; i++) {
            Leg leg = rig.legs[i];
            leg.footBefore = leg.foot;
            leg.speedBefore = leg.speed;
            leg.kneeBefore = leg.knee;
            leg.sinceLift++;
            leg.sinceDown++;
            ItemStack item = SpiderHarness.held(player, i);
            boolean clutch = leg.front && grabbed != null && !limp;
            BowArms bow = rig.bows[i / 2];
            boolean weaves = weaving && leg.front;
            leg.arm = !weaves && (clutch || bow.aiming || leg.front && !item.isEmpty() && !limp && !wall && !ceiling && !swimming);
            boolean stab = leg.front && !weaves && !limp && !clutch && !bow.aiming && player.isSwinging() && (player.tickCount / 3 % 2 == 0) == (leg.side < 0)
                    && (item.isEmpty() || SpiderHarness.use(item) == SpiderHarness.Use.STRIKE);
            Vec3 rest = weaves ? WebArms.claw(player, leg.side > 0) : clutch ? clutch(leg, body, grabbed) : bow.aiming ? bow.claw(body, i) : leg.arm && !stab ? ready(player, leg, body, item, i) : stab ? stab(player, leg, body) : limp || !player.isInWater() ? resting(player, leg, body, limp, i)
                    : swimming ? stroke(leg, body, rig.stroke) : scull(leg, body, rig.stroke, i);
            if (leg.foot == null || jumped) {
                leg.foot = leg.footBefore = rest;
                leg.speed = leg.speedBefore = Vec3.ZERO;
                leg.down = leg.stepping = false;
            }
            if (weaves) {
                follow(leg, rest, moved);
                turnKnee(leg, body, rig.pace);
                continue;
            }
            if (wall && held == null && leg.down && leg.foot.distanceTo(body.hip(leg)) < LegCurve.LENGTH * 0.95 * body.scale) {
                leg.speed = Vec3.ZERO;                 // going round a corner, it holds on where it is
                turnKnee(leg, body, rig.pace);
                continue;
            }
            BlockHitResult spot = canStand && !stab && !leg.arm ? footing(player, leg, body, lead(rig, body), held, ceiling) : null;
            if (spot == null) {
                if (bow.aiming && leg.foot.add(moved).distanceTo(rest) < 0.3 * body.scale) steady(leg, rest);
                else hang(leg, rest, moved, stab || clutch || bow.aiming ? STAB : player.isInWater() ? WATER : AIR, i);
                if (swimming && !leg.arm) {
                    leg.normal = body.ahead.scale(-1);     // knees up off the back
                    bubbles(player, leg, rig.stroke, body);
                }
            }
            else walk(player, rig, leg, body, spot, i);
            turnKnee(leg, body, rig.pace);
            SpiderLegItems.burn(player, leg, item, rig.pace);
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
            if (rig.sinceGrab > 0 && rig.sinceGrab <= GRABBING) leg.pace = 1 / GRAB_STEP;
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

    /** The wall being held: which way it is, and how far from the middle of the body. */
    private record Wall(Vec3 toward, double distance) {
        /** Null while going round a corner, when there's nothing straight ahead to hold. */
        static Wall of(Player player) {
            SpiderClimb.Surfaces near = SpiderClimb.surfaces(player, SpiderClimb.reach(player));
            return near.wall() ? new Wall(near.toward(), near.gap() + player.getBbWidth() / 2) : null;
        }
    }

    /** Somewhere real for this foot to stand, or null if there's nothing in reach. */
    private static BlockHitResult footing(Player player, Leg leg, Body body, Vec3 lead, Wall wall, boolean ceiling) {
        double s = body.scale;
        Vec3 up = new Vec3(0, 1, 0);
        if (ceiling) {
            for (double wide : SPREAD) {
                BlockHitResult hold = reach(player, body.shoulders, body.at(1.2 * wide * leg.side, (leg.front ? 1.25 : -1.1) * wide, -0.3).add(lead), up.scale(2.2 * s));
                if (hold != null) return hold;
            }
            return null;
        }
        if (wall != null) {
            // Spread over the wall: left legs on your left as you see it, front legs high.
            Vec3 along = body.right.subtract(wall.toward.scale(body.right.dot(wall.toward)));
            along = along.length() < 0.3 ? body.flatAhead : along.normalize();
            for (double wide : SPREAD) {
                Vec3 over = body.shoulders.add(along.scale(1.2 * wide * leg.side * s)).add(0, (leg.front ? 0.95 : -0.85) * s, 0).add(lead);
                BlockHitResult hold = reach(player, body.shoulders, over, wall.toward.scale(wall.distance + 0.4 * s));
                if (hold == null) hold = hook(player, over.add(wall.toward.scale(wall.distance + 0.3 * s)), s);
                if (hold != null) return hold;
            }
            return null;
        }
        // On the ground all four walk, the front pair wide and ahead so they stay clear of the arms.
        Vec3 over = body.at((leg.front ? 1.2 : 1.1) * leg.side, leg.front ? 0.65 : -0.85, 0.1).add(lead.multiply(1, 0, 1));
        return reach(player, body.shoulders, over, up.scale(-2.0 * s));
    }

    /** Past the edge of a wall, a foot hooks round it: down onto the top, or up against the underside. */
    private static BlockHitResult hook(Player player, Vec3 beyond, double s) {
        BlockHitResult top = clip(player, beyond.add(0, 0.2 * s, 0), beyond.add(0, -1.7 * s, 0));
        return top != null ? top : clip(player, beyond.add(0, -0.2 * s, 0), beyond.add(0, 1.7 * s, 0));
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

    /** Right where it should be, so the claw stays on the string. */
    private static void steady(Leg leg, Vec3 rest) {
        leg.down = leg.stepping = false;
        leg.normal = new Vec3(0, 1, 0);
        leg.foot = rest;
        leg.speed = rest.subtract(leg.footBefore);
    }

    /** Weaving: quick and exact, but not so exact that it looks like a machine. */
    private static void follow(Leg leg, Vec3 rest, Vec3 moved) {
        leg.down = leg.stepping = false;
        leg.normal = new Vec3(0, 1, 0);
        leg.foot = leg.foot.add(moved).lerp(rest, 0.8);
        leg.speed = leg.foot.subtract(leg.footBefore);
    }

    /** How a loose foot behaves: how hard it's pulled into place, how much it keeps moving, how far it trails. */
    private record Spring(double pull, double keep, double trail) {}

    private static final Spring AIR = new Spring(0.16, 0.68, 0.9);
    private static final Spring WATER = new Spring(0.34, 0.58, 0.4);
    private static final Spring STAB = new Spring(0.6, 0.4, 0);

    /** On a spring that moves with the body. Each leg's is a bit different, so they don't move as one. */
    private static void hang(Leg leg, Vec3 rest, Vec3 moved, Spring spring, int i) {
        leg.down = leg.stepping = false;
        leg.normal = new Vec3(0, 1, 0);
        // Jumping, falling and swimming drag them behind.
        Vec3 drag = moved.scale(-spring.trail);
        if (drag.length() > 0.7) drag = drag.normalize().scale(0.7);
        Vec3 own = leg.speed.subtract(moved);
        own = own.length() > 1.5 ? own.normalize().scale(1.5) : own;
        own = own.add(rest.add(drag).subtract(leg.foot.add(moved)).scale(spring.pull + i * 0.015)).scale(spring.keep);
        leg.speed = own.add(moved);
        leg.foot = leg.foot.add(leg.speed);
    }

    // --- Water ---------------------------------------------------------------------------------

    private static double phase(Leg leg, double stroke) {
        return stroke - (leg.front ? 0 : FOLLOW);
    }

    /** Swimming flat out. Sweeping back is wide and quick, reaching forward again is tucked in and slower. */
    private static Vec3 stroke(Leg leg, Body body, double stroke) {
        double phase = phase(leg, stroke);
        double reach = Math.cos(phase - 0.45 * Math.sin(phase));   // 1 all the way forward, -1 swept back
        double open = Math.max(0, Math.sin(phase));                // only on the way back
        double forward = (leg.front ? 0.45 : -0.65) + reach * (leg.front ? 0.95 : 0.8);
        return body.shoulders.add(body.up.scale(forward * body.scale))
                .add(body.right.scale((0.6 + 0.85 * open) * leg.side * body.scale))
                .add(body.ahead.scale((-0.4 + 0.45 * open) * body.scale));
    }

    /** Floating upright: slow circles, opposite corners together. */
    private static Vec3 scull(Leg leg, Body body, double stroke, int i) {
        double round = stroke + (i == 0 || i == 3 ? 0 : Math.PI);
        return body.at((1.25 + 0.2 * Math.cos(round)) * leg.side, (leg.front ? 0.7 : -0.8) + 0.4 * Math.cos(round), -0.35 + 0.35 * Math.sin(round));
    }

    /** A few off each foot while it's pushing. */
    private static void bubbles(Player player, Leg leg, double stroke, Body body) {
        if (Math.sin(phase(leg, stroke)) < 0.6 || player.getRandom().nextInt(3) != 0) return;
        Vec3 push = body.up.scale(-0.1);
        player.level().addParticle(ParticleTypes.BUBBLE, leg.foot.x, leg.foot.y, leg.foot.z, push.x, push.y, push.z);
    }

    private static Entity grabbed(Player player) {
        Integer id = player.getAttached(MobAttachments.SPIDER_GRAB);
        return id == null ? null : player.level().getEntity(id);
    }

    /** Round whoever is being held, one claw on each side. */
    private static Vec3 clutch(Leg leg, Body body, Entity grabbed) {
        return grabbed.getBoundingBox().getCenter().add(body.right.scale((grabbed.getBbWidth() / 2 + 0.05) * leg.side))
                .add(0, grabbed.getBbHeight() * 0.12, 0);
    }

    /**
     * Holding something up, ready to use it. A shield goes in front, anything else beside the head. It turns
     * with the head and not the body, or it could end up right where you're looking.
     */
    private static Vec3 ready(Player player, Leg leg, Body body, ItemStack held, int i) {
        double breath = Math.sin(player.tickCount * 0.09 + i * 1.7) * 0.05;
        if (SpiderHarness.use(held) == SpiderHarness.Use.BLOCK) return body.at(0.5 * leg.side, 1.15, breath);
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYHeadRot());
        Vec3 right = new Vec3(-ahead.z, 0, ahead.x);
        return body.shoulders.add(right.scale(1.0 * leg.side * body.scale)).add(ahead.scale(0.85 * body.scale)).add(0, (0.5 + breath) * body.scale, 0);
    }

    /** Along with a punch, one front leg after the other. */
    private static Vec3 stab(Player player, Leg leg, Body body) {
        return player.getEyePosition().add(player.getLookAngle().scale(1.8 * body.scale)).add(body.right.scale(0.15 * leg.side * body.scale));
    }

    private static Vec3 resting(Player player, Leg leg, Body body, boolean limp, int i) {
        double breath = Math.sin(player.tickCount * 0.09 + i * 1.7) * 0.07;
        if (limp) return body.at((leg.front ? 0.45 : 0.6) * leg.side, leg.front ? -0.1 : -0.5, -1.15 + breath);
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
