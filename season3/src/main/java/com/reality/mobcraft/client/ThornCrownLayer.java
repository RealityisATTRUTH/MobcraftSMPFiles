package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.MobCraft;
import java.util.Objects;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class ThornCrownLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final RenderStateDataKey<Boolean> WEARING = RenderStateDataKey.create(() -> "mobcraft thorn crown");
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(MobCraft.id("thorn_crown"), "main");
    private static final Identifier TEXTURE = MobCraft.id("textures/entity/thorn_crown.png");
    private final EntityModel<AvatarRenderState> crown;

    public ThornCrownLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, Context context) {
        super(parent);
        this.crown = new EntityModel<AvatarRenderState>(context.bakeLayer(LAYER).getChild("root")) {
            {
                Objects.requireNonNull(ThornCrownLayer.this);
            }
        };
    }

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, () -> ColossusModelParts.create("thorn_crown"));
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer) {
                helper.register(new ThornCrownLayer((AvatarRenderer)renderer, context));
            }
        });
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (Boolean.TRUE.equals(state.getData(WEARING))) {
            ArmorRenderer.submitTransformCopyingModel(
                this.getParentModel(),
                state,
                this.crown,
                state,
                false,
                collector.order(1),
                poseStack,
                RenderTypes.entityCutout(TEXTURE),
                light,
                OverlayTexture.NO_OVERLAY,
                state.outlineColor
            );
        }
    }
}
