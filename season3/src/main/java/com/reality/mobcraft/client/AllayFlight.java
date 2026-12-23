package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.item.MobArmor;
import com.reality.mobcraft.mob.MobAttachments;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Little Allay in the air. It circles whoever wears it at head height, and when it's after an item
 * (MobAttachments.ALLAY_FETCHING) it flies there and back with it. Each player's own game works this out.
 */
public final class AllayFlight {

    private static final double CIRCLE = 1.15;
    private static final double TURN = 0.055;            // of a circle's angle a tick
    private static final double BOB = 0.18;
    private static final double OUT_OF_SIGHT = 0.6;
    private static final double EASE = 0.22;             // how much of the way there it flies each tick
    private static final double FASTEST = 0.75;
    private static final double LOST = 16;               // further than this, it just appears next to you
    private static final float WING_SPREAD = 0.75f;
    private static final float WING_BEAT = 0.5f;
    private static final float WING_ROOT_X = 0.31f / 32, WING_ROOT_Z = 0.37f / 32;   // half size, like the models
    private static final int FULL_BRIGHT = 0xF000F0;

    private static final class Allay {
        private Vec3 at;
        private Vec3 was;
        private float yaw, wasYaw;
        private boolean seen = true;
    }

    private static final Map<UUID, Allay> FLYING = new HashMap<>();

    private AllayFlight() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(AllayFlight::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(AllayFlight::submit);
    }

    private static void tick(Minecraft client) {
        if (client.level == null) {
            FLYING.clear();
            return;
        }
        if (client.isPaused()) return;
        FLYING.values().forEach(allay -> allay.seen = false);
        for (Player player : client.level.players()) {
            if (player.isSpectator() || player.isInvisible() || !MobArmor.wears(player, MobArmor.LITTLE_ALLAY)) continue;
            Allay allay = FLYING.computeIfAbsent(player.getUUID(), id -> new Allay());
            allay.seen = true;
            fly(client, player, allay);
        }
        FLYING.values().removeIf(allay -> !allay.seen);
    }

    private static void fly(Minecraft client, Player player, Allay allay) {
        Integer fetching = player.getAttached(MobAttachments.ALLAY_FETCHING);
        Entity item = fetching == null ? null : client.level.getEntity(fetching);
        double angle = player.tickCount * TURN;
        // From your own eyes it keeps to the top of the screen, off the crosshair.
        boolean yours = player == client.player && client.options.getCameraType().isFirstPerson();
        Vec3 goal = item != null ? item.position().add(0, 0.45, 0)
                : player.position().add(Math.cos(angle) * CIRCLE, player.getBbHeight() * 0.95 + (yours ? OUT_OF_SIGHT : 0) + Math.sin(angle * 2.6) * BOB, Math.sin(angle) * CIRCLE);
        if (allay.at == null || allay.at.distanceTo(player.position()) > LOST) allay.at = goal;
        allay.was = allay.at;
        allay.wasYaw = allay.yaw;
        Vec3 way = goal.subtract(allay.at);
        double step = Math.min(way.length(), Math.min(FASTEST, way.length() * EASE + 0.06));
        if (way.lengthSqr() > 1.0E-6) allay.at = allay.at.add(way.normalize().scale(step));
        Vec3 moved = allay.at.subtract(allay.was);
        if (moved.horizontalDistanceSqr() > 1.0E-4) {
            allay.yaw = Mth.approachDegrees(allay.yaw, (float) (Mth.atan2(-moved.x, moved.z) * Mth.RAD_TO_DEG), 25);
        }
        if (item != null && player.tickCount % 4 == 0) client.level.addParticle(ParticleTypes.END_ROD, allay.at.x, allay.at.y, allay.at.z, 0, -0.01, 0);
    }

    private static void submit(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || FLYING.isEmpty()) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = client.gameRenderer.mainCamera().position();
        for (Player player : client.level.players()) {
            Allay allay = FLYING.get(player.getUUID());
            if (allay == null || allay.was == null) continue;
            Vec3 at = allay.was.lerp(allay.at, partial);
            float age = player.tickCount + partial;
            PoseStack pose = context.poseStack();
            pose.pushPose();
            pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
            pose.rotateDegrees(Axis.YP, 180 - Mth.rotLerp(partial, allay.wasYaw, allay.yaw));
            pose.scale(2, 2, 2);
            draw(player, "allay", pose, context);
            for (int side = -1; side <= 1; side += 2) {
                pose.pushPose();
                pose.translate(side * WING_ROOT_X, 0, WING_ROOT_Z);
                pose.rotate(Axis.YP.rotation(side * (WING_SPREAD + Mth.sin(age * 1.6f) * WING_BEAT)));
                draw(player, "allay_wing", pose, context);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    private static void draw(Player player, String model, PoseStack pose, LevelRenderContext context) {
        MobArmorLayer.model(player, model).submit(pose, context.submitNodeCollector(), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }
}
