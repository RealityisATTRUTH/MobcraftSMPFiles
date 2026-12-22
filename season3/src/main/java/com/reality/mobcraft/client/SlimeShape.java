package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.Engulf;
import com.reality.mobcraft.mob.kit.Engulf.Inside;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.slime.SlimeModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * A Slime player turned to jelly. They're drawn as a big clear slime with a face, made from the game's own
 * slime without its solid middle, so you can see whoever it swallowed floating inside. It grows, wobbles
 * and squashes on its own. Also keeps whoever is inside in the middle of it, smoothly on every screen.
 */
public final class SlimeShape {

    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/slime/slime.png");
    private static final float MODEL_WIDTH = 0.5f;     // of the plain model, in blocks
    private static final float GONE = 0.7f;            // shrunk to about this, they're a person again
    private static final int LAST = 10;
    private static final int PULL_IN = 5;              // ticks

    private static final class Jelly {
        float width = GONE, widthBefore = GONE;
        float squish, squishBefore, squishTo;
        boolean grounded = true;
    }

    private static final Map<Integer, Jelly> JELLIES = new HashMap<>();
    private static SlimeModel outside;
    private static SlimeModel face;

    private SlimeShape() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SlimeShape::tick);
        LevelExtractionEvents.END_EXTRACTION.register(SlimeShape::hide);
        LevelRenderEvents.COLLECT_SUBMITS.register(SlimeShape::submit);
    }

    private static void tick(Minecraft client) {
        if (client.level == null) {
            JELLIES.clear();
            return;
        }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living.hasAttached(MobAttachments.SLIME_SHAPE)) JELLIES.computeIfAbsent(living.getId(), id -> new Jelly());
        }
        JELLIES.entrySet().removeIf(entry -> !(client.level.getEntity(entry.getKey()) instanceof Player player) || !wobble(player, entry.getValue()));
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living) hold(living);
        }
    }

    /** False once it has shrunk away. */
    private static boolean wobble(Player player, Jelly jelly) {
        Integer wanted = player.getAttached(MobAttachments.SLIME_SHAPE);
        float width = wanted == null ? 0 : wanted / 10f;
        jelly.widthBefore = jelly.width;
        jelly.width += (width - jelly.width) * (wanted == null ? 0.45f : 0.35f);
        if (wanted == null && jelly.width < GONE) return false;
        // Like the game's own slimes: flat when it lands, tall when it leaves the ground.
        boolean grounded = player.onGround();
        if (grounded && !jelly.grounded) jelly.squishTo = -0.6f;
        else if (!grounded && jelly.grounded) jelly.squishTo = 0.9f;
        jelly.grounded = grounded;
        jelly.squishBefore = jelly.squish;
        jelly.squish += (jelly.squishTo + 0.12f * Mth.sin(player.tickCount * 0.45f) - jelly.squish) * 0.5f;
        jelly.squishTo *= 0.7f;
        return true;
    }

    private static void hold(LivingEntity victim) {
        Inside inside = victim.getAttached(MobAttachments.ENGULFED);
        if (inside == null || !(victim.level().getEntity(inside.slime()) instanceof LivingEntity slime)) return;
        long age = victim.level().getGameTime() - inside.since();
        Vec3 middle = Engulf.inside(slime, victim);
        victim.setPos(age < PULL_IN ? victim.position().lerp(middle, 0.5) : middle);
        victim.setDeltaMovement(Vec3.ZERO);
    }

    /** The person isn't drawn while they're jelly. */
    private static void hide(LevelExtractionContext context) {
        if (!JELLIES.isEmpty()) context.levelState().entityRenderStates.removeIf(state -> state instanceof AvatarRenderState avatar && JELLIES.containsKey(avatar.id));
    }

    private static void submit(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || JELLIES.isEmpty()) return;
        if (outside == null) bake(client);
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = client.gameRenderer.mainCamera().position();
        for (Map.Entry<Integer, Jelly> entry : JELLIES.entrySet()) {
            if (!(client.level.getEntity(entry.getKey()) instanceof Player player) || player.isInvisible()) continue;
            if (player == client.getCameraEntity() && client.options.getCameraType().isFirstPerson()) continue;
            draw(context, player, entry.getValue(), camera, partial);
        }
    }

    private static void draw(LevelRenderContext context, Player player, Jelly jelly, Vec3 camera, float partial) {
        Vec3 feet = player.getPosition(partial);
        float width = Mth.lerp(partial, jelly.widthBefore, jelly.width);
        BlockPos at = BlockPos.containing(feet.add(0, width / 2, 0));
        int light = player.level().getBrightness(LightLayer.BLOCK, at) << 4 | player.level().getBrightness(LightLayer.SKY, at) << 20;
        float squash = 1 / (Mth.lerp(partial, jelly.squishBefore, jelly.squish) * 0.4f + 1);
        float size = width / MODEL_WIDTH;
        int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(player.hurtTime > 0));
        PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(feet.x - camera.x, feet.y - camera.y, feet.z - camera.z);
        pose.rotateDegrees(Axis.YP, 180 - Mth.rotLerp(partial, player.yHeadRotO, player.yHeadRot));
        pose.scale(-squash * size, -size / squash, squash * size);
        pose.translate(0, -1.501, 0);                  // the models hang down from here
        EntityRenderState state = new EntityRenderState();
        context.submitNodeCollector().submitModel(face, state, pose, RenderTypes.entityCutout(TEXTURE), light, overlay, 0);
        // After everyone else. Players are drawn see-through too, and whoever is inside would vanish behind it.
        context.submitNodeCollector().order(LAST).submitModel(outside, state, pose, RenderTypes.entityTranslucent(TEXTURE), light, overlay, 0);
        pose.popPose();
    }

    private static void bake(Minecraft client) {
        outside = new SlimeModel(client.getEntityModels().bakeLayer(ModelLayers.SLIME_OUTER));
        ModelPart inner = client.getEntityModels().bakeLayer(ModelLayers.SLIME);
        inner.getChild("cube").visible = false;
        face = new SlimeModel(inner);
    }
}
