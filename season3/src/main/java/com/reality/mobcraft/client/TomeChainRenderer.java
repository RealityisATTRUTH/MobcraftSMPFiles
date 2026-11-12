package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.item.TomeBinding;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

/**
 * Binding Word (item/TomeBinding): lavender chains round a bound entity's legs. Two loops wrap the legs, one at the
 * ankles and one at the knees, and four chains run from them down into the ground at an angle, pinning them. When
 * it lands, the chains are written link by link over half a second. Every hit that cracks them breaks one of the
 * four ground chains away, so you can see how close they are to breaking free. Uses the Evoker chain's links,
 * smaller, in lavender, with a soft glow drifting over them.
 */
public final class TomeChainRenderer {

    private static final Identifier TEXTURE = MobCraft.id("textures/entity/lavender_chain.png");
    private static final Identifier GLOW = MobCraft.id("textures/entity/lavender_glow.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float LINK = 0.28f;          // each link a little over a quarter block
    private static final Map<Integer, Float> SINCE = new HashMap<>();

    private TomeChainRenderer() {}

    public static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(TomeChainRenderer::submit);
    }

    private static void submit(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = client.level.getGameTime() + partial;
        Vec3 camera = client.gameRenderer.mainCamera().position();
        RenderType type = RenderTypes.entityTranslucent(TEXTURE);
        float drift = now * 0.03f;
        RenderType glow = RenderTypes.energySwirl(GLOW, drift % 1f, (drift * 0.7f) % 1f);
        for (Entity entity : client.level.entitiesForRendering()) {
            Integer packed = entity.getAttached(TomeBinding.BOUND);
            if (packed == null) {
                SINCE.remove(entity.getId());
                continue;
            }
            float born = SINCE.computeIfAbsent(entity.getId(), k -> now);
            float grow = Mth.clamp((now - born) / 10f, 0f, 1f);    // written in over half a second
            int total = packed >> 4, left = packed & 15;
            int anchors = Math.max(1, Math.round(4f * left / Math.max(1, total)));
            Vec3 feet = entity.getPosition(partial);
            float r = entity.getBbWidth() * 0.5f + 0.08f;
            float spin = now * 0.02f;
            // loops round the ankles and knees
            for (float h : new float[]{0.15f, entity.getBbHeight() * 0.32f}) {
                int n = 12;
                for (int i = 0; i < n * grow; i++) {
                    double a0 = spin + Math.PI * 2 * i / n, a1 = spin + Math.PI * 2 * (i + 1) / n;
                    Vec3 p0 = feet.add(Math.cos(a0) * r, h, Math.sin(a0) * r), p1 = feet.add(Math.cos(a1) * r, h, Math.sin(a1) * r);
                    segment(context, type, glow, p0.subtract(camera), p1.subtract(p0));
                }
                r += 0.04f;
            }
            // chains down into the ground, one breaking away per hit
            for (int k = 0; k < anchors; k++) {
                double a = Math.PI / 4 + Math.PI / 2 * k;
                Vec3 from = feet.add(Math.cos(a) * r, 0.15, Math.sin(a) * r);
                Vec3 to = feet.add(Math.cos(a) * (r + 0.9), -0.05, Math.sin(a) * (r + 0.9));
                Vec3 along = to.subtract(from).scale(grow);
                segment(context, type, glow, from.subtract(camera), along);
            }
        }
        if (SINCE.size() > 256) SINCE.clear();
    }

    /** A run of small links from start along a vector. */
    private static void segment(LevelRenderContext context, RenderType type, RenderType glow, Vec3 start, Vec3 along) {
        double length = along.length();
        if (length < 0.02) return;
        int pieces = Math.max(1, (int) Math.round(length / LINK));
        float stretch = (float) (length / pieces);
        Vec3 dir = along.scale(1 / length);
        Quaternionf turn = new Quaternionf().rotationTo(0f, 1f, 0f, (float) dir.x, (float) dir.y, (float) dir.z);
        ModelPart model = EvokerChainRenderer.linkModel();
        PoseStack pose = context.poseStack();
        for (int i = 0; i < pieces; i++) {
            pose.pushPose();
            Vec3 at = start.add(dir.scale(i * stretch));
            pose.translate(at.x, at.y, at.z);
            pose.rotate(turn);
            pose.scale(LINK, stretch, LINK);
            context.submitNodeCollector().submitModelPart(model, pose, type, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
            pose.scale(1.18f, 1f, 1.18f);
            context.submitNodeCollector().submitModelPart(model, pose, glow, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
            pose.popPose();
        }
    }
}
