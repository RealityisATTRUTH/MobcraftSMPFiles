package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.client.SpiderStride.Body;
import com.reality.mobcraft.client.SpiderStride.Leg;
import com.reality.mobcraft.client.SpiderStride.Rig;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.SpiderHarness;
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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The four long legs on a Spider player's back.
 *
 *   ON A WALL     all four spread out over the wall
 *   ON A CEILING  all four reach up and out, and the body tips onto its front below them
 *   ON THE GROUND all four walk alongside the player, or prop on a wall that's close by
 *   IN THE AIR    they trail behind and spread, reaching for something to grab
 *   IN WATER      they row, or walk along the bottom if it's close
 *
 * SpiderStride decides where the feet go, LegCurve bends each leg to reach, and this draws them. With
 * a Weaver's Harness they're metal, and SpiderLegItems draws what they hold.
 * It's all worked out on each player's own game from what's around the Spider. The server only says
 * whether they're holding on (MobLook). Drawn in the world rather than on the player model, since the
 * feet don't move with the body.
 */
public final class SpiderLegs {

    private static final double[] THICKNESS = {1.5, 1.25, 0.95, 0.6};
    private static final double[] JOINTS = {0.6, 0.58, 0.44, 0.3};

    private static final Map<Integer, Rig> RIGS = new HashMap<>();
    private static int clock;
    private static Skin chitin;
    private static Skin metal;

    private SpiderLegs() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SpiderLegs::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(SpiderLegs::submit);
    }

    private static boolean hasLegs(Player player) {
        return PlayerMob.has(player, MobType.SPIDER) && player.isAlive() && !player.isSpectator() && !player.isSleeping();
    }

    private static void tick(Minecraft client) {
        SpiderMove.report(client.player);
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
            SpiderStride.tick(player, rig, player == client.player);
        }
        for (Iterator<Rig> it = RIGS.values().iterator(); it.hasNext(); ) if (it.next().seen != now) it.remove();
    }

    // --- Every frame: drawing ------------------------------------------------------------

    /** How far a Spider's body is tipped under a ceiling, 0 to 1. */
    static float tipped(AvatarRenderState state) {
        Rig rig = RIGS.get(state.id);
        return rig == null ? 0 : Mth.clamp(rig.tip / SpiderStride.CRAWL_TIP, 0, 1);
    }

    /** Called from the player renderer: tips the body forward under a ceiling, around the shoulders. */
    public static void tipBody(AvatarRenderState state, PoseStack pose) {
        Rig rig = RIGS.get(state.id);
        if (rig == null) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 sway = rig.swayBefore.lerp(rig.sway, partial);
        if (rig.tip < 0.5f && rig.tipBefore < 0.5f && sway.lengthSqr() < 1.0E-6) return;
        // The pose is already turned to face the way the body does, and scaled.
        double turn = Math.toRadians(180 - state.bodyRot);
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        pose.translate((sway.x * cos - sway.z * sin) / state.scale, sway.y / state.scale, (sway.x * sin + sway.z * cos) / state.scale);
        float tip = Mth.lerp(partial, rig.tipBefore, rig.tip);
        pose.translate(0, SpiderStride.shoulders() + SpiderStride.raise(tip), 0);
        pose.rotateDegrees(Axis.XP, -tip);
        pose.translate(0, -SpiderStride.shoulders(), 0);
        state.xRot = Math.max(-80, state.xRot - tip);   // the head keeps looking where the player looks
    }

    private static void submit(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || RIGS.isEmpty()) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = client.gameRenderer.mainCamera().position();
        for (Player player : client.level.players()) {
            Rig rig = RIGS.get(player.getId());
            if (rig == null || rig.legs[0].foot == null || !hasLegs(player) || player.isInvisible()) continue;
            float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
            Body body = SpiderStride.body(player, player.getPosition(partial), yaw, player.getXRot(partial), Mth.lerp(partial, rig.tipBefore, rig.tip),
                    player.getSwimAmount(partial), rig.swayBefore.lerp(rig.sway, partial));
            BlockPos at = BlockPos.containing(body.shoulders());
            int light = client.level.getBrightness(LightLayer.BLOCK, at) << 4 | client.level.getBrightness(LightLayer.SKY, at) << 20;
            Brush brush = new Brush(context, camera, light);
            Skin skin = SpiderHarness.worn(player) ? metal() : chitin();
            for (int i = 0; i < rig.legs.length; i++) {
                Leg leg = rig.legs[i];
                Vec3[] points = LegCurve.solve(body.hip(leg), between(leg, partial), leg.kneeBefore.lerp(leg.knee, partial), body.scale());
                draw(brush, skin, body.root(leg), points, body.scale());
                SpiderLegItems.draw(brush, player, leg, i, SpiderHarness.held(player, i), points, body, rig.bows[i / 2], partial);
            }
            WebArms.draw(brush, player, partial);
        }
    }

    /** The foot's place part way through a tick, on a curve that keeps its speed at both ends. */
    private static Vec3 between(Leg leg, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        return leg.footBefore.scale(2 * t3 - 3 * t2 + 1).add(leg.speedBefore.scale(t3 - 2 * t2 + t))
                .add(leg.foot.scale(3 * t2 - 2 * t3)).add(leg.speed.scale(t3 - t2));
    }

    private static void draw(Brush brush, Skin skin, Vec3 root, Vec3[] points, double s) {
        bone(brush, skin, root, points[0], 1.7 * s);
        for (int i = 0; i < THICKNESS.length; i++) {
            ball(brush, skin, points[i], JOINTS[i] * s);
            bone(brush, skin, points[i], points[i + 1], THICKNESS[i] * s);
        }
    }

    /** A leg bone, stretched from one point to the other. */
    private static void bone(Brush brush, Skin skin, Vec3 from, Vec3 to, double thick) {
        Vec3 dir = to.subtract(from);
        double length = dir.length();
        if (length < 0.01) return;
        PoseStack pose = brush.at(from);
        pose.rotate(new Quaternionf().rotationTo(1, 0, 0, (float) (dir.x / length), (float) (dir.y / length), (float) (dir.z / length)));
        pose.scale((float) length, (float) thick, (float) thick);   // the shaft is one block long
        brush.context.submitNodeCollector().submitModelPart(skin.shaft, pose, skin.shaftType, brush.light, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }

    private static void ball(Brush brush, Skin skin, Vec3 at, double size) {
        PoseStack pose = brush.at(at);
        pose.scale((float) size, (float) size, (float) size);
        brush.context.submitNodeCollector().submitModelPart(skin.joint, pose, skin.jointType, skin.jointsGlow ? LightCoordsUtil.FULL_BRIGHT : brush.light,
                OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }

    /** What the legs are made of. */
    private record Skin(ModelPart shaft, RenderType shaftType, ModelPart joint, RenderType jointType, boolean jointsGlow) {}

    /** A real spider's legs, from the vanilla spider. */
    private static Skin chitin() {
        if (chitin == null) {
            RenderType type = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/entity/spider/spider.png"));
            chitin = new Skin(part(18, 0, 0, -1, -1, 16, 2, 2, 64, 32), type, part(0, 0, -3, -3, -3, 6, 6, 6, 64, 32), type, false);
        }
        return chitin;
    }

    /** The Weaver's Harness: steel with redstone in the joints. The sheet sizes spread each block's texture over the whole piece. */
    private static Skin metal() {
        if (metal == null) {
            metal = new Skin(part(0, 0, 0, -1, -1, 16, 2, 2, 36, 4), RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/block/anvil.png")),
                    part(0, 0, -3, -3, -3, 6, 6, 6, 24, 12), RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/block/redstone_block.png")), true);
        }
        return metal;
    }

    private static ModelPart part(int u, int v, float x, float y, float z, float w, float h, float d, int sheetWide, int sheetHigh) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("box", CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d), PartPose.ZERO);
        return LayerDefinition.create(mesh, sheetWide, sheetHigh).bakeRoot();
    }

    /** Draws in the world, from the camera's point of view. */
    record Brush(LevelRenderContext context, Vec3 camera, int light) {
        /** A new pose at this spot. Pop it afterwards. */
        PoseStack at(Vec3 spot) {
            PoseStack pose = context.poseStack();
            pose.pushPose();
            pose.translate(spot.x - camera.x, spot.y - camera.y, spot.z - camera.z);
            return pose;
        }
    }
}
