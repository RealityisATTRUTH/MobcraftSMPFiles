package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.mob.MobLook;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.SpiderClimb;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The four long legs on a Spider player's back.
 *
 * Each foot looks for a real surface near where it wants to stand, plants itself there and stays
 * put while the body moves on. Once it's stretched or left behind, it lifts, swings over and
 * plants again, two legs at a time in opposite corners, so it walks like a spider:
 *
 *   ON A WALL     all four spread out over the wall
 *   ON A CEILING  all four reach up and out, and the body tips onto its front below them
 *   ON THE GROUND the back pair walks behind the player, and the front pair arches over the
 *                 shoulders, or props itself on a wall that's close by
 *   IN THE AIR    all four spread, reaching for something to grab
 *
 * It's all worked out on each player's own game from what's around the Spider. The server only says
 * whether they're holding on (MobLook). Drawn in the world rather than on the player model, since the
 * feet don't move with the body.
 */
public final class SpiderLegs {

    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/spider/spider.png");

    // Lengths in blocks for a full-size player. They scale with the player.
    private static final double HIP = 0.24;
    private static final double UPPER = 1.0;
    private static final double LOWER = 1.3;
    private static final double SHOULDERS = 1.3;       // height of the point the body tips around
    private static final double RAISE = 0.3;           // how far the body moves up against a ceiling
    private static final float CRAWL_TIP = 68;         // degrees
    private static final double STEP_AT = 0.55;        // a foot this far from where it wants to be takes a step
    private static final int STEP_TICKS = 4;

    private static final Map<Integer, Rig> RIGS = new HashMap<>();
    private static int clock;
    private static ModelPart shaft;
    private static ModelPart knee;

    private SpiderLegs() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SpiderLegs::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(SpiderLegs::submit);
    }

    // --- State --------------------------------------------------------------------------

    private static final class Leg {
        final int side;        // -1 left, 1 right
        final boolean front;
        Vec3 foot;
        Vec3 footBefore;
        Vec3 normal = new Vec3(0, 1, 0);   // out of the surface, so knees bend away from it
        boolean planted;
        Vec3 stepFrom;
        int step = STEP_TICKS;             // counts up to STEP_TICKS, then the foot is down

        Leg(int side, boolean front) {
            this.side = side;
            this.front = front;
        }

        boolean stepping() {
            return step < STEP_TICKS;
        }
    }

    private static final class Rig {
        // Opposite corners share a number: 0 and 3 step together, then 1 and 2.
        final Leg[] legs = {new Leg(-1, true), new Leg(1, true), new Leg(-1, false), new Leg(1, false)};
        float tip;
        float tipBefore;
        Vec3 lastPos;
        int seen;
    }

    /** Where the body is and which way its parts face, so the legs join the back wherever it's tipped. */
    private record Body(Vec3 shoulders, Vec3 ahead, Vec3 right, Vec3 up, Vec3 flatAhead, double scale) {
        Vec3 hip(Leg leg) {
            return shoulders.add(up.scale((leg.front ? 0.02 : -0.28) * scale))
                    .add(ahead.scale(-0.15 * scale)).add(right.scale(0.1 * leg.side * scale));
        }
    }

    private static Body body(Player player, Vec3 pos, float yaw, float tip) {
        double scale = player.getScale();
        double turn = Math.toRadians(yaw);
        double lean = Math.toRadians(tip);
        Vec3 flat = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
        Vec3 right = new Vec3(-flat.z, 0, flat.x);
        Vec3 up = new Vec3(0, Math.cos(lean), 0).add(flat.scale(Math.sin(lean)));
        Vec3 ahead = flat.scale(Math.cos(lean)).add(0, -Math.sin(lean), 0);
        double height = SHOULDERS + RAISE * tip / CRAWL_TIP - (player.isCrouching() ? 0.2 : 0);
        return new Body(pos.add(0, height * scale, 0), ahead, right, up, flat, scale);
    }

    private static boolean hasLegs(Player player) {
        return PlayerMob.has(player, MobType.SPIDER) && player.isAlive() && !player.isSpectator() && !player.isSleeping();
    }

    // --- Every tick: where the feet go -----------------------------------------------------

    private static void tick(Minecraft client) {
        if (client.level == null) {
            RIGS.clear();
            return;
        }
        if (client.isPaused()) return;
        int now = ++clock;
        for (Player player : client.level.players()) {
            if (!hasLegs(player)) continue;
            Rig rig = RIGS.computeIfAbsent(player.getId(), id -> new Rig());
            rig.seen = now;
            tick(player, rig, player == client.player);
        }
        for (Iterator<Rig> it = RIGS.values().iterator(); it.hasNext(); ) if (it.next().seen != now) it.remove();
    }

    private static void tick(Player player, Rig rig, boolean self) {
        int look = MobLook.get(player);
        // Your own game knows first. Everyone else's goes by what the server says.
        boolean ceiling = self ? SpiderMove.onCeiling() : (look & MobLook.ON_CEILING) != 0;
        boolean wall = self ? SpiderMove.holding() && !ceiling : (look & MobLook.ON_WALL) != 0;
        rig.tipBefore = rig.tip;
        rig.tip += ((ceiling ? CRAWL_TIP : 0) - rig.tip) * 0.3f;

        Vec3 pos = player.position();
        Vec3 moved = rig.lastPos == null ? Vec3.ZERO : pos.subtract(rig.lastPos);
        rig.lastPos = pos;
        boolean teleported = moved.lengthSqr() > 16;
        Body body = body(player, pos, player.yBodyRot, rig.tip);
        Vec3 lead = teleported ? Vec3.ZERO : moved.scale(3);
        if (lead.length() > 0.8) lead = lead.normalize().scale(0.8);

        Vec3 toward = wall ? SpiderClimb.surfaces(player, 0.6).toward() : Vec3.ZERO;
        for (int i = 0; i < 4; i++) {
            Leg leg = rig.legs[i];
            Vec3 rest = resting(player, leg, body, i);
            if (leg.foot == null || teleported) {
                leg.foot = rest;
                leg.planted = false;
                leg.step = STEP_TICKS;
            }
            leg.footBefore = leg.foot;
            BlockHitResult spot = PlayerMob.isCursed(player) ? null : footing(player, leg, body, lead, wall, ceiling, toward);
            boolean othersDown = !rig.legs[i ^ 1].stepping() && !rig.legs[i ^ 2].stepping();
            move(player, leg, body, spot, rest, moved, othersDown);
        }
    }

    /** Somewhere real for this foot to stand, or null to hold it in the air. */
    private static BlockHitResult footing(Player player, Leg leg, Body body, Vec3 lead, boolean wall, boolean ceiling, Vec3 toward) {
        double s = body.scale;
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 base = body.shoulders.add(lead);
        if (ceiling) {
            Vec3 over = base.add(body.right.scale(1.15 * leg.side * s)).add(body.flatAhead.scale((leg.front ? 1.25 : -1.1) * s)).add(0, -0.3 * s, 0);
            return reach(player, body.shoulders, over, up.scale(1.7 * s));
        }
        if (wall && toward.lengthSqr() > 0) {
            // Spread over the wall: left legs on your left as you see it, front legs high.
            Vec3 along = body.right.subtract(toward.scale(body.right.dot(toward)));
            along = along.length() < 0.3 ? body.flatAhead : along.normalize();
            Vec3 over = base.add(along.scale(1.2 * leg.side * s)).add(0, (leg.front ? 0.95 : -0.85) * s, 0);
            return reach(player, body.shoulders, over, toward.scale(1.8 * s));
        }
        if (!leg.front) {
            Vec3 over = base.add(body.right.scale(1.05 * leg.side * s)).add(body.flatAhead.scale(-0.5 * s));
            return reach(player, body.shoulders, over, up.scale(-1.75 * s));
        }
        // The front pair only props itself on something close beside or above.
        Vec3 beside = body.right.scale(1.25 * leg.side * s).add(0, 0.25 * s, 0).add(body.flatAhead.scale(0.35 * s));
        BlockHitResult hit = clip(player, body.shoulders, body.shoulders.add(beside).add(lead));
        return hit != null ? hit : clip(player, body.shoulders, body.shoulders.add(body.right.scale(0.6 * leg.side * s)).add(0, 1.3 * s, 0).add(lead));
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

    /** Where a foot hangs when there's nothing to stand on: arched over the shoulders, claws forward. */
    private static Vec3 resting(Player player, Leg leg, Body body, int i) {
        double s = body.scale;
        double sway = Math.sin(player.tickCount * 0.09 + i * 1.7) * 0.06;
        if (PlayerMob.isCursed(player)) {
            // Cursed, they hang limp.
            return body.shoulders.add(body.right.scale((leg.front ? 0.45 : 0.6) * leg.side * s))
                    .add(body.flatAhead.scale((leg.front ? -0.1 : -0.5) * s)).add(0, (-1.05 + sway) * s, 0);
        }
        if (leg.front && player.isSwinging() && (player.tickCount / 3 % 2 == 0) == (leg.side < 0)) {
            // They stab along with a punch, one after the other.
            return player.getEyePosition().add(player.getLookAngle().scale(1.7 * s)).add(body.right.scale(0.15 * leg.side * s));
        }
        if (!leg.front) {
            return body.shoulders.add(body.right.scale(1.15 * leg.side * s)).add(body.flatAhead.scale(-0.6 * s)).add(0, (-0.55 + sway) * s, 0);
        }
        return body.shoulders.add(body.right.scale(1.0 * leg.side * s)).add(body.flatAhead.scale(0.95 * s)).add(0, (0.6 + sway) * s, 0);
    }

    private static void move(Player player, Leg leg, Body body, BlockHitResult spot, Vec3 rest, Vec3 moved, boolean othersDown) {
        if (spot == null) {
            // In the air it goes with the body and settles into place.
            leg.planted = false;
            leg.step = STEP_TICKS;
            leg.normal = new Vec3(0, 1, 0);
            Vec3 carried = leg.foot.add(moved);
            leg.foot = carried.add(rest.subtract(carried).scale(player.isSwinging() && leg.front ? 0.6 : 0.3));
            return;
        }
        Vec3 target = spot.getLocation();
        Vec3 normal = spot.getDirection().getUnitVec3();
        double off = leg.foot.distanceTo(target);
        double stretch = leg.foot.distanceTo(body.hip(leg));
        if (!leg.stepping()) {
            boolean tooFar = stretch > (HIP + UPPER + LOWER) * 0.95 * body.scale;
            boolean otherSurface = leg.planted && leg.normal.dot(normal) < 0.5;
            boolean wants = !leg.planted || otherSurface || off > STEP_AT * body.scale;
            if (tooFar || (wants && (othersDown || !leg.planted))) {
                leg.step = 0;
                leg.stepFrom = leg.foot;
                leg.planted = true;
            }
        }
        if (!leg.stepping()) return;               // planted: it doesn't move at all
        leg.step++;
        leg.normal = normal;
        double t = (double) leg.step / STEP_TICKS;
        // Swings out from the surface on its way, and lands on where the body will be.
        leg.foot = leg.stepFrom.lerp(target, t).add(normal.scale(Math.sin(t * Math.PI) * 0.35 * body.scale));
        if (!leg.stepping()) {
            leg.foot = target;
            player.level().playLocalSound(target.x, target.y, target.z, SoundEvents.SPIDER_STEP, SoundSource.PLAYERS,
                    0.12f, 1.1f + player.getRandom().nextFloat() * 0.4f, false);
        }
    }

    // --- Every frame: drawing ------------------------------------------------------------

    /** How far a Spider's body is tipped under a ceiling, 0 to 1. */
    static float tipped(AvatarRenderState state) {
        Rig rig = RIGS.get(state.id);
        return rig == null ? 0 : Mth.clamp(rig.tip / CRAWL_TIP, 0, 1);
    }

    /** Called from the player renderer: tips the body forward under a ceiling, around the shoulders. */
    public static void tipBody(AvatarRenderState state, PoseStack pose) {
        Rig rig = RIGS.get(state.id);
        if (rig == null || rig.tip < 0.5f && rig.tipBefore < 0.5f) return;
        float tip = Mth.lerp(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), rig.tipBefore, rig.tip);
        pose.translate(0, SHOULDERS + RAISE * tip / CRAWL_TIP, 0);
        pose.rotateDegrees(Axis.XP, -tip);
        pose.translate(0, -SHOULDERS, 0);
        state.xRot = Math.max(-80, state.xRot - tip);   // the head keeps looking where the player looks
    }

    private static void submit(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || RIGS.isEmpty()) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = client.gameRenderer.mainCamera().position();
        RenderType type = RenderTypes.entityCutout(TEXTURE);
        for (Player player : client.level.players()) {
            Rig rig = RIGS.get(player.getId());
            if (rig == null || rig.legs[0].foot == null || !hasLegs(player) || player.isInvisible()) continue;
            float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
            Body body = body(player, player.getPosition(partial), yaw, Mth.lerp(partial, rig.tipBefore, rig.tip));
            BlockPos at = BlockPos.containing(body.shoulders);
            int light = client.level.getBrightness(LightLayer.BLOCK, at) << 4 | client.level.getBrightness(LightLayer.SKY, at) << 20;
            for (Leg leg : rig.legs) draw(context, type, light, camera, body, leg, leg.footBefore.lerp(leg.foot, partial));
        }
    }

    private static void draw(LevelRenderContext context, RenderType type, int light, Vec3 camera, Body body, Leg leg, Vec3 foot) {
        double s = body.scale;
        Vec3 hip = body.hip(leg);
        Vec3 joint = hip.add(body.right.scale(0.17 * leg.side * s)).add(body.ahead.scale(-0.13 * s)).add(body.up.scale((leg.front ? 0.12 : -0.02) * s));

        // Two bones from joint to foot. The knee goes out from the surface and away from the body.
        Vec3 to = foot.subtract(joint);
        double distance = Math.clamp(to.length(), (LOWER - UPPER) * s + 0.05, (UPPER + LOWER) * s * 0.999);
        Vec3 dir = to.lengthSqr() < 1.0E-6 ? body.right.scale(leg.side) : to.normalize();
        foot = joint.add(dir.scale(distance));
        double a = UPPER * s;
        double b = LOWER * s;
        double along = (a * a - b * b + distance * distance) / (2 * distance);
        double high = Math.sqrt(Math.max(0, a * a - along * along));
        Vec3 pole = leg.normal.add(body.right.scale(0.7 * leg.side)).add(body.flatAhead.scale(leg.front ? 0.1 : -0.4));
        Vec3 bend = pole.subtract(dir.scale(pole.dot(dir)));
        bend = bend.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : bend.normalize();
        Vec3 kneeAt = joint.add(dir.scale(along)).add(bend.scale(high));

        Vec3 ankle = kneeAt.lerp(foot, 0.72);
        bone(context, type, light, camera, hip, joint, 1.7 * s);
        bone(context, type, light, camera, joint, kneeAt, 1.35 * s);
        bone(context, type, light, camera, kneeAt, ankle, 0.95 * s);
        bone(context, type, light, camera, ankle, foot, 0.5 * s);
        ball(context, type, light, camera, joint, 0.62 * s);
        ball(context, type, light, camera, kneeAt, 0.56 * s);
    }

    /** A vanilla spider leg, stretched from one point to the other. */
    private static void bone(LevelRenderContext context, RenderType type, int light, Vec3 camera, Vec3 from, Vec3 to, double thick) {
        if (shaft == null) shaft = part(18, 0, 0, -1, -1, 16, 2, 2);
        Vec3 dir = to.subtract(from);
        double length = dir.length();
        if (length < 0.01) return;
        PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(from.x - camera.x, from.y - camera.y, from.z - camera.z);
        pose.rotate(new Quaternionf().rotationTo(1, 0, 0, (float) (dir.x / length), (float) (dir.y / length), (float) (dir.z / length)));
        pose.scale((float) length, (float) thick, (float) thick);   // the shaft is one block long
        context.submitNodeCollector().submitModelPart(shaft, pose, type, light, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }

    private static void ball(LevelRenderContext context, RenderType type, int light, Vec3 camera, Vec3 at, double size) {
        if (knee == null) knee = part(0, 0, -3, -3, -3, 6, 6, 6);
        PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
        pose.scale((float) size, (float) size, (float) size);
        context.submitNodeCollector().submitModelPart(knee, pose, type, light, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }

    private static ModelPart part(int u, int v, float x, float y, float z, float w, float h, float d) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("box", CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }
}
