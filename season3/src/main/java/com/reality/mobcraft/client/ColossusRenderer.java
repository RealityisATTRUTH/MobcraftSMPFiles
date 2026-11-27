package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.boss.Colossus;
import java.util.Objects;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class ColossusRenderer extends MobRenderer<Colossus, ColossusRenderState, ColossusModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(MobCraft.id("colossus"), "main");
    private static final Identifier TEXTURE = MobCraft.id("textures/entity/colossus.png");
    private static final RenderType GLOW = RenderTypes.eyes(MobCraft.id("textures/entity/colossus_glow.png"));

    public ColossusRenderer(Context context) {
        super(context, new ColossusModel(context.bakeLayer(LAYER)), 3.0F);
        this.addLayer(new EyesLayer<ColossusRenderState, ColossusModel>(this) {
            {
                Objects.requireNonNull(ColossusRenderer.this);
            }

            @Override
            public RenderType renderType() {
                return ColossusRenderer.GLOW;
            }
        });
    }

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, () -> ColossusModelParts.create("colossus"));
        EntityRendererRegistry.register(Colossus.TYPE, ColossusRenderer::new);
        Colossus.quake = (pos, strength) -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                double d = player.position().distanceTo(pos);
                if (!(d > 40.0)) {
                    int n = Math.round(strength * 10.0F * (float)(1.0 - d / 40.0));
                    SkybreakerClient.shake = Math.max(SkybreakerClient.shake, n);
                }
            }
        };
    }

    public Identifier getTextureLocation(ColossusRenderState state) {
        return TEXTURE;
    }

    public ColossusRenderState createRenderState() {
        return new ColossusRenderState();
    }

    public void extractRenderState(Colossus entity, ColossusRenderState state, float partial) {
        super.extractRenderState(entity, state, partial);
        int slam = entity.slamTick();
        state.slam = slam < 0 ? -1.0F : slam + partial;
        int spin = entity.spinTicks();
        state.spin = spin > 0 ? 1.0F - (spin - partial) / 20.0F : 0.0F;
        int sw = entity.swingTicks();
        state.swing = sw > 0 ? 1.0F - (sw - partial) / 12.0F : 0.0F;
        state.move = entity.move();
        state.moveTick = state.move == 0 ? 0.0F : entity.moveTick() + partial;
        state.chainArm = entity.chainArm();
        state.chainOut = entity.chainOut();
        Vec3 end = entity.chainEnd();
        state.chainX = end.x - Mth.lerp((double)partial, entity.xo, entity.getX());
        state.chainY = end.y - Mth.lerp((double)partial, entity.yo, entity.getY());
        state.chainZ = end.z - Mth.lerp((double)partial, entity.zo, entity.getZ());
    }

    protected void scale(ColossusRenderState state, PoseStack pose) {
        pose.scale(1.8F, 1.8F, 1.8F);
    }

    protected AABB getBoundingBoxForCulling(Colossus entity, float partial) {
        return super.getBoundingBoxForCulling(entity, partial).inflate(5.0);
    }
}
