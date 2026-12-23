package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * A thrown mob item in flight: its own model, spinning round and tumbling end over end. The Ghast Wisp spins
 * fast like a wind charge, pulses and is full bright, since it's on fire.
 */
public final class FlyingItemRenderer<T extends Entity & ItemSupplier> extends EntityRenderer<T, ThrownItemRenderState> {

    private final ItemModelResolver items;
    private final float size;
    private final float spin;       // degrees a tick round its middle
    private final float tumble;     // degrees a tick end over end
    private final boolean burning;

    public FlyingItemRenderer(EntityRendererProvider.Context context, float size, float spin, float tumble, boolean burning) {
        super(context);
        items = context.getItemModelResolver();
        this.size = size;
        this.spin = spin;
        this.tumble = tumble;
        this.burning = burning;
    }

    @Override
    protected int getBlockLightLevel(T entity, BlockPos pos) {
        return burning ? 15 : super.getBlockLightLevel(entity, pos);
    }

    @Override
    public ThrownItemRenderState createRenderState() {
        return new ThrownItemRenderState();
    }

    @Override
    public void extractRenderState(T entity, ThrownItemRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        items.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.GROUND, entity);
    }

    @Override
    public void submit(ThrownItemRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float age = state.ageInTicks;
        float pulse = burning ? size * (1f + 0.08f * Mth.sin(age * 0.9f)) : size;
        pose.pushPose();
        pose.translate(0f, 0.15f, 0f);
        pose.rotate(Axis.YP.rotationDegrees(age * spin));
        pose.rotate(Axis.XP.rotationDegrees(age * tumble));
        pose.rotate(Axis.ZP.rotationDegrees(Mth.sin(age * 0.35f) * 25f));
        pose.scale(pulse, pulse, pulse);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
