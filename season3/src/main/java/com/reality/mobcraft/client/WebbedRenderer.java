package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.client.WebShape.Sheet;
import com.reality.mobcraft.client.WebShape.Strand;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.Webbed;
import com.reality.mobcraft.mob.kit.Webbed.Web;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The web wrapped round whoever it caught. It's made to measure: strands down their sides, rings pulled
 * tight round them, and a few lines pinning them to the ground. Torn strands drop out as they struggle.
 */
public final class WebbedRenderer {

    private static final int DOWN = 9;                 // strands from top to bottom
    private static final int LEVELS = 6;
    private static final int PEGS = 5;                 // lines to the ground
    private static final float CLOSE_TICKS = 5;
    private static final double SHEETS = 0.45;         // the share of places with a patch
    private static final double SLANTS = 0.2;

    private WebbedRenderer() {}

    public static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(WebbedRenderer::submit);
        ClientTickEvents.END_CLIENT_TICK.register(client -> pin(client.player));
    }

    /** Your own movement is up to your own game, so this is what stops you flying or dashing out of it. */
    private static void pin(LocalPlayer player) {
        if (player == null || player.isSpectator() || !player.hasAttached(MobAttachments.WEBBED)) return;
        player.setDeltaMovement(Webbed.pinned(player));
    }

    private static void submit(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = client.gameRenderer.mainCamera().position();
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity target)) continue;
            Web web = target.getAttached(MobAttachments.WEBBED);
            if (web == null || target.isInvisible()) continue;
            Vec3 feet = target.getPosition(partial);
            BlockPos at = BlockPos.containing(feet.add(0, target.getBbHeight() / 2, 0));
            int light = client.level.getBrightness(LightLayer.BLOCK, at) << 4 | client.level.getBrightness(LightLayer.SKY, at) << 20;
            PoseStack pose = context.poseStack();
            pose.pushPose();
            pose.translate(feet.x - camera.x, feet.y - camera.y, feet.z - camera.z);
            Wrap wrap = wrapped(target, web, client.level.getGameTime() - web.since() + partial, target == client.player && client.options.getCameraType().isFirstPerson());
            WebShape.draw(wrap.strands, pose, context.submitNodeCollector(), light);
            WebShape.drawSheets(wrap.sheets, pose, context.submitNodeCollector(), light);
            pose.popPose();
        }
    }

    private record Wrap(List<Strand> strands, List<Sheet> sheets) {}

    private static Wrap wrapped(LivingEntity target, Web web, float age, boolean inside) {
        double high = target.getBbHeight();
        // Closes in from wide open, a little too tight, then settles.
        double closing = Mth.clamp(age / CLOSE_TICKS, 0, 1);
        double wide = 1 + 0.9 * (1 - closing) * (1 - closing) - 0.1 * Math.sin(Math.PI * closing);
        // Seen from inside, further out and finer, so you can still see what's going on.
        double around = (target.getBbWidth() / 2 + (inside ? 0.45 : 0.1)) * wide;
        double thick = (0.02 + 0.01 * high) * (inside ? 0.6 : 1);
        double torn = 1 - (double) web.strands() / Webbed.STRANDS;
        int seed = target.getId();

        Vec3[][] knots = new Vec3[DOWN][LEVELS];
        for (int i = 0; i < DOWN; i++) {
            for (int level = 0; level < LEVELS; level++) {
                double up = (double) level / (LEVELS - 1);
                double angle = Math.PI * 2 * (i + 0.35 * (chance(seed, i, level) - 0.5)) / DOWN + up * 0.5;
                double out = around * (level == LEVELS - 1 ? 0.45 : 1.12 - 0.22 * Math.sin(Math.PI * up) + 0.12 * (chance(seed, level, i) - 0.5));
                knots[i][level] = new Vec3(Math.cos(angle) * out, up * (high + 0.06), Math.sin(angle) * out);
            }
        }
        List<Strand> strands = new ArrayList<>();
        List<Sheet> sheets = new ArrayList<>();
        for (int i = 0; i < DOWN; i++) {
            Vec3[] next = knots[(i + 1) % DOWN];
            for (int level = 0; level < LEVELS; level++) {
                Vec3 knot = knots[i][level];
                if (chance(seed + 7, i, level) < torn) continue;
                if (level < LEVELS - 1) strands.add(new Strand(knot, knots[i][level + 1], thick * 1.2));
                Vec3 middle = knot.lerp(next[level], 0.5).add(0, -0.05 * high, 0);
                strands.add(new Strand(knot, middle, thick));
                strands.add(new Strand(middle, next[level], thick));
                if (level + 2 >= LEVELS) continue;
                // Some of it is patched over with fine silk, and a few strands cross at a slant.
                double pick = chance(seed + 11, i, level);
                Vec3[] far = knots[(i + 2) % DOWN];
                if (pick < SHEETS && !inside) sheets.add(new Sheet(knot, far[level], far[level + 2], knots[i][level + 2]));
                else if (pick > 1 - SLANTS) strands.add(new Strand(knot, far[level + 2], thick * 0.8));
                else if (pick > 1 - 2 * SLANTS) strands.add(new Strand(far[level], knots[i][level + 2], thick * 0.8));
            }
        }
        if (target.onGround()) {
            for (int i = 0; i < PEGS; i++) {
                if (chance(seed + 3, i, 0) < torn) continue;
                double angle = Math.PI * 2 * (i + 0.6 * chance(seed, i, 9)) / PEGS;
                Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                strands.add(new Strand(way.scale(around).add(0, high * 0.4, 0), way.scale(around + 0.35 + 0.25 * high).add(0, 0.02, 0), thick));
            }
        }
        return new Wrap(strands, sheets);
    }

    /** Between 0 and 1, and always the same for the same numbers. */
    private static double chance(int a, int b, int c) {
        int mixed = a * 73856093 ^ (b + 1) * 19349663 ^ (c + 1) * 83492791;
        mixed ^= mixed >>> 13;
        mixed *= 0x5bd1e995;
        return ((mixed ^ mixed >>> 15) & 0xFFFF) / 65536.0;
    }
}
