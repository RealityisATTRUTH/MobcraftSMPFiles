package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.mob.kit.WebCast;
import com.reality.mobcraft.mob.kit.WebNet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A thrown web: it spins and opens out as it flies, with the rim trailing, and lies flat on a surface it sticks to. */
public final class WebNetRenderer extends EntityRenderer<WebNet, WebNetRenderer.State> {

    private static final float SPIN = 16;              // degrees a tick
    private static final double SMALL = 0.55;          // as it leaves the claws
    private static final float OPEN_TICKS = 5;

    public static final class State extends EntityRenderState {
        Vector3f facing = new Vector3f(0, 0, 1);
        boolean stuck;
        int id;
    }

    public WebNetRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WebNet net, State state, float partial) {
        super.extractRenderState(net, state, partial);
        Direction on = net.stuckOn();
        state.stuck = on != null;
        state.id = net.getId();
        Vec3 way = on != null ? on.getUnitVec3() : net.getDeltaMovement();
        if (way.lengthSqr() > 1.0E-4) state.facing = way.normalize().toVector3f();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float open = Mth.clamp(state.ageInTicks / OPEN_TICKS, 0, 1);
        double radius = Mth.lerp(open, SMALL, WebCast.RADIUS);
        pose.pushPose();
        pose.translate(0, state.boundingBoxHeight / 2, 0);
        if (state.stuck) pose.translate(state.facing.x * 0.04f, state.facing.y * 0.04f, state.facing.z * 0.04f);
        pose.rotate(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), state.facing));
        pose.rotateDegrees(Axis.ZP, state.stuck ? state.id * 37 % 360 : state.ageInTicks * SPIN);
        double cup = state.stuck ? 0 : 0.4 * open + 0.06 * Mth.sin(state.ageInTicks * 1.3f);
        WebShape.draw(WebShape.flat(radius, 4, WebShape.RINGS, cup), pose, collector, state.lightCoords);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
