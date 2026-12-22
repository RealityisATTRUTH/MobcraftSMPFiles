package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.client.SpiderStride.Body;
import com.reality.mobcraft.client.SpiderStride.Leg;
import com.reality.mobcraft.client.SpiderStride.Rig;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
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
 * SpiderStride decides where the feet go, LegCurve bends each leg to reach, and this draws them.
 * It's all worked out on each player's own game from what's around the Spider. The server only says
 * whether they're holding on (MobLook). Drawn in the world rather than on the player model, since the
 * feet don't move with the body.
 */
public final class SpiderLegs {

    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/spider/spider.png");
    private static final double[] THICKNESS = {1.5, 1.25, 0.95, 0.6};
    private static final double[] JOINTS = {0.6, 0.58, 0.44, 0.3};

    private static final Map<Integer, Rig> RIGS = new HashMap<>();
    private static int clock;
    private static ModelPart shaft;
    private static ModelPart knee;

    private SpiderLegs() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SpiderLegs::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(SpiderLegs::submit);
    }

    private static boolean hasLegs(Player player) {
        return PlayerMob.has(player, MobType.SPIDER) && player.isAlive() && !player.isSpectator() && !player.isSleeping();
    }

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
        RenderType type = RenderTypes.entityCutout(TEXTURE);
        for (Player player : client.level.players()) {
            Rig rig = RIGS.get(player.getId());
            if (rig == null || rig.legs[0].foot == null || !hasLegs(player) || player.isInvisible()) continue;
            float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
            Body body = SpiderStride.body(player, player.getPosition(partial), yaw, player.getXRot(partial), Mth.lerp(partial, rig.tipBefore, rig.tip),
                    player.getSwimAmount(partial), rig.swayBefore.lerp(rig.sway, partial));
            BlockPos at = BlockPos.containing(body.shoulders());
            int light = client.level.getBrightness(LightLayer.BLOCK, at) << 4 | client.level.getBrightness(LightLayer.SKY, at) << 20;
            for (Leg leg : rig.legs) {
                Vec3[] points = LegCurve.solve(body.hip(leg), between(leg, partial), leg.kneeBefore.lerp(leg.knee, partial), body.scale());
                draw(context, type, light, camera, body.root(leg), points, body.scale());
            }
        }
    }

    /** The foot's place part way through a tick, on a curve that keeps its speed at both ends. */
    private static Vec3 between(Leg leg, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        return leg.footBefore.scale(2 * t3 - 3 * t2 + 1).add(leg.speedBefore.scale(t3 - 2 * t2 + t))
                .add(leg.foot.scale(3 * t2 - 2 * t3)).add(leg.speed.scale(t3 - t2));
    }

    private static void draw(LevelRenderContext context, RenderType type, int light, Vec3 camera, Vec3 root, Vec3[] points, double s) {
        bone(context, type, light, camera, root, points[0], 1.7 * s);
        for (int i = 0; i < THICKNESS.length; i++) {
            ball(context, type, light, camera, points[i], JOINTS[i] * s);
            bone(context, type, light, camera, points[i], points[i + 1], THICKNESS[i] * s);
        }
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
