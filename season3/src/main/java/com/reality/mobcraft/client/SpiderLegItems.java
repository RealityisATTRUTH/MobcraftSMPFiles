package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.client.SpiderLegs.Brush;
import com.reality.mobcraft.client.SpiderStride.Body;
import com.reality.mobcraft.client.SpiderStride.Leg;
import com.reality.mobcraft.mob.kit.SpiderHarness;
import com.reality.mobcraft.mob.kit.SpiderHarness.Use;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the Spider's legs are holding, with a Weaver's Harness on. An arm holds it out in its claw. A leg
 * that's being walked on has it strapped along the shin instead, so it doesn't stab the floor.
 */
final class SpiderLegItems {

    private static final double SIZE = 0.85;

    private SpiderLegItems() {}

    static void draw(Brush brush, Player player, Leg leg, ItemStack item, Vec3[] points, Body body, float partial) {
        if (item.isEmpty()) return;
        ItemStackRenderState state = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForLiving(state, item, ItemDisplayContext.FIXED, player);
        if (state.isEmpty()) return;

        double s = body.scale();
        Vec3 claw = points[points.length - 1];
        Vec3 knee = points[2];
        Vec3 shin = points[3];
        Use use = SpiderHarness.use(item);
        Vec3 look = player.getViewVector(partial);
        Vec3 up;
        Vec3 face;
        Vec3 at;
        if (leg.arm && use == Use.BLOCK) {
            up = new Vec3(0, 1, 0);
            face = body.flatAhead().scale(-1);
            at = claw.add(body.flatAhead().scale(0.12 * s));
        } else if (leg.arm) {
            // Blades and bows point where you look, tilted up a bit.
            up = item.getItem() instanceof BlockItem ? new Vec3(0, 1, 0) : look.add(0, 0.45, 0).normalize();
            face = body.right().scale(leg.side);
            at = item.getItem() instanceof BlockItem ? claw : claw.add(up.scale(0.32 * s));
        } else {
            up = knee.subtract(shin).normalize();
            face = leg.knee;
            at = knee.lerp(shin, 0.5).add(leg.knee.scale(0.1 * s));
        }

        PoseStack pose = brush.at(at);
        pose.rotate(facing(face, up));
        // Flat items are drawn corner to corner. This stands them on their handle.
        boolean flatItem = !state.usesBlockLight() && !(item.getItem() instanceof BlockItem);
        if (flatItem) pose.rotateDegrees(Axis.ZP, use == Use.SHOOT ? 45 : -45);
        float size = (float) (SIZE * s * (item.getItem() instanceof BlockItem ? 0.7 : 1));
        pose.scale(size, size, size);
        state.submit(pose, brush.context().submitNodeCollector(), brush.light(), OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** Turns +Y to up and +Z as near to face as it can. */
    private static Quaternionf facing(Vec3 face, Vec3 up) {
        Vector3f y = up.normalize().toVector3f();
        Vector3f x = new Vector3f(y).cross(face.toVector3f());
        if (x.lengthSquared() < 1.0E-5f) x = new Vector3f(y).cross(0.31f, 0.2f, 0.93f);
        x.normalize();
        Vector3f z = new Vector3f(x).cross(y);
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
    }
}
