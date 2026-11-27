package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.MobCraft;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class HelmetUpgradeLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final RenderStateDataKey<String> UPGRADE = RenderStateDataKey.create(() -> "mobcraft helmet upgrade");
    public static final RenderStateDataKey<Boolean> FOIL = RenderStateDataKey.create(() -> "mobcraft helmet foil");
    public static final RenderStateDataKey<String> CHEST_UPGRADE = RenderStateDataKey.create(() -> "mobcraft chestplate upgrade");
    public static final RenderStateDataKey<Boolean> CHEST_FOIL = RenderStateDataKey.create(() -> "mobcraft chestplate foil");
    static final Identifier BAT_TEXTURE = MobCraft.id("textures/entity/bat_ears_3d.png");
    private static final Identifier PEARL_TRIM_TEXTURE = MobCraft.id("textures/entity/pearl_trim.png");
    private static final Identifier CHEST_TEXTURE = MobCraft.id("textures/entity/chest_emblems.png");
    private static final Identifier WARDEN_TEXTURE = Identifier.withDefaultNamespace("textures/entity/warden/warden.png");
    static final ModelLayerLocation EAR_LEFT_LAYER = layer("bat_ear_left");
    static final ModelLayerLocation EAR_RIGHT_LAYER = layer("bat_ear_right");
    private static final ModelLayerLocation TENDRIL_LEFT_LAYER = layer("warden_tendril_left");
    private static final ModelLayerLocation TENDRIL_RIGHT_LAYER = layer("warden_tendril_right");
    private static final ModelLayerLocation STALKER_EYE_LAYER = layer("stalker_eye");
    private static final ModelLayerLocation PEARL_TRIM_LAYER = layer("pearl_trim");
    static final float EAR_TILT = 0.35F;
    private static final float TENDRIL_SCALE = 1.25F;
    private static final float EMBLEM_SCALE = 1.2F;
    private static final PartPose EMBLEM_POSE = new PartPose(0.0F, 6.0F, -3.1F, 0.0F, 0.0F, 0.0F, 1.2F, 1.2F, 1.2F);
    private final EntityModel<AvatarRenderState> earLeft;
    private final EntityModel<AvatarRenderState> earRight;
    private final EntityModel<AvatarRenderState> tendrilLeft;
    private final EntityModel<AvatarRenderState> tendrilRight;
    private final EntityModel<AvatarRenderState> stalkerEye;
    private final EntityModel<AvatarRenderState> pearlTrim;
    private final EntityModel<AvatarRenderState> rabbitEars;
    private static final Identifier RABBIT_TEXTURE = Identifier.withDefaultNamespace("textures/entity/rabbit/rabbit_brown.png");

    public HelmetUpgradeLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, Context context) {
        super(parent);
        this.earLeft = piece(context.bakeLayer(EAR_LEFT_LAYER));
        this.earRight = piece(context.bakeLayer(EAR_RIGHT_LAYER));
        this.tendrilLeft = piece(context.bakeLayer(TENDRIL_LEFT_LAYER));
        this.tendrilRight = piece(context.bakeLayer(TENDRIL_RIGHT_LAYER));
        this.stalkerEye = piece(context.bakeLayer(STALKER_EYE_LAYER));
        this.pearlTrim = piece(context.bakeLayer(PEARL_TRIM_LAYER));
        ModelPart rabbitHead = context.bakeLayer(ModelLayers.RABBIT).getChild("body").getChild("head");
        this.rabbitEars = MobLookLayer.rabbitEarModel(rabbitHead.getChild("left_ear"), rabbitHead.getChild("right_ear"));
    }

    public static void register() {
        ModelLayerRegistry.registerModelLayer(EAR_LEFT_LAYER, () -> earMesh(true, PartPose.offsetAndRotation(3.5F, -8.5F, 0.5F, 0.0F, 0.0F, 0.35F)));
        ModelLayerRegistry.registerModelLayer(EAR_RIGHT_LAYER, () -> earMesh(false, PartPose.offsetAndRotation(-3.5F, -8.5F, 0.5F, 0.0F, 0.0F, -0.35F)));
        ModelLayerRegistry.registerModelLayer(
            TENDRIL_LEFT_LAYER,
            () -> mesh(
                64,
                64,
                CubeListBuilder.create().texOffs(29, 0).addBox(0.0F, -6.5F, 0.0F, 8.0F, 8.0F, 0.0F),
                new PartPose(5.0F, -7.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.25F, 1.25F, 1.25F)
            )
        );
        ModelLayerRegistry.registerModelLayer(
            TENDRIL_RIGHT_LAYER,
            () -> mesh(
                64,
                64,
                CubeListBuilder.create().texOffs(26, 16).addBox(-8.0F, -6.5F, 0.0F, 8.0F, 8.0F, 0.0F),
                new PartPose(-5.0F, -7.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.25F, 1.25F, 1.25F)
            )
        );
        ModelLayerRegistry.registerModelLayer(
            STALKER_EYE_LAYER, () -> mesh("body", 32, 16, CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -2.5F, 0.0F, 5.0F, 5.0F, 0.0F), EMBLEM_POSE)
        );
        ModelLayerRegistry.registerModelLayer(PEARL_TRIM_LAYER, HelmetUpgradeLayer::pearlTrimMesh);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof AvatarRenderer) {
                helper.register(new HelmetUpgradeLayer((AvatarRenderer)entityRenderer, context));
            }
        });
    }

    private static LayerDefinition earMesh(boolean left, PartPose pose) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition head = mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        BatEarModel.addEar(head.addOrReplaceChild("mobcraft_armor_piece", CubeListBuilder.create(), pose), left);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static LayerDefinition pearlTrimMesh() {
        CubeDeformation size = new CubeDeformation(1.05F);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, size), PartPose.ZERO);
        root.addOrReplaceChild(
            "right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, size), PartPose.offset(-5.0F, 2.0F, 0.0F)
        );
        root.addOrReplaceChild(
            "left_arm",
            CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, size),
            PartPose.offset(5.0F, 2.0F, 0.0F)
        );
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(MobCraft.id("helmet_" + name), "main");
    }

    private static LayerDefinition mesh(int textureWidth, int textureHeight, CubeListBuilder cubes, PartPose pose) {
        return mesh("head", textureWidth, textureHeight, cubes, pose);
    }

    private static LayerDefinition mesh(String part, int textureWidth, int textureHeight, CubeListBuilder cubes, PartPose pose) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parent = mesh.getRoot().addOrReplaceChild(part, CubeListBuilder.create(), PartPose.ZERO);
        parent.addOrReplaceChild("mobcraft_armor_piece", cubes, pose);
        return LayerDefinition.create(mesh, textureWidth, textureHeight);
    }

    private static EntityModel<AvatarRenderState> piece(ModelPart root) {
        return new EntityModel<AvatarRenderState>(root) {};
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        String chest = (String)state.getData(CHEST_UPGRADE);
        if (chest != null) {
            boolean chestFoil = Boolean.TRUE.equals(state.getData(CHEST_FOIL));
            if (chest.equals("stalker_shard")) {
                this.draw(this.stalkerEye, CHEST_TEXTURE, chestFoil, poseStack, collector, light, state);
            } else if (chest.equals("ender_pearl_shard")) {
                this.draw(this.pearlTrim, PEARL_TRIM_TEXTURE, chestFoil, poseStack, collector, light, state);
            }
        }

        String upgrade = (String)state.getData(UPGRADE);
        if (upgrade != null) {
            boolean foil = Boolean.TRUE.equals(state.getData(FOIL));
            switch (upgrade) {
                case "bat_ear_left":
                    this.draw(this.earLeft, BAT_TEXTURE, foil, poseStack, collector, light, state);
                    break;
                case "bat_ear_right":
                    this.draw(this.earRight, BAT_TEXTURE, foil, poseStack, collector, light, state);
                    break;
                case "bat_ears":
                    this.draw(this.earLeft, BAT_TEXTURE, foil, poseStack, collector, light, state);
                    this.draw(this.earRight, BAT_TEXTURE, foil, poseStack, collector, light, state);
                    break;
                case "warden_tendril_left":
                    this.draw(this.tendrilLeft, WARDEN_TEXTURE, foil, poseStack, collector, light, state);
                    break;
                case "warden_tendril_right":
                    this.draw(this.tendrilRight, WARDEN_TEXTURE, foil, poseStack, collector, light, state);
                    break;
                case "warden_tendrils":
                    this.draw(this.tendrilLeft, WARDEN_TEXTURE, foil, poseStack, collector, light, state);
                    this.draw(this.tendrilRight, WARDEN_TEXTURE, foil, poseStack, collector, light, state);
                    break;
                case "lucky_paw":
                    if (!"rabbit".equals(state.getData(MobLookLayer.MOB))) {
                        ArmorRenderer.submitTransformCopyingModel(
                            this.getParentModel(),
                            state,
                            this.rabbitEars,
                            state,
                            true,
                            collector.order(1),
                            poseStack,
                            RenderTypes.entityCutout(RABBIT_TEXTURE),
                            light,
                            OverlayTexture.NO_OVERLAY,
                            state.outlineColor
                        );
                    }
            }
        }
    }

    private void draw(
        EntityModel<AvatarRenderState> piece,
        Identifier texture,
        boolean foil,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        int light,
        AvatarRenderState state
    ) {
        OrderedSubmitNodeCollector ordered = collector.order(1);
        ArmorRenderer.submitTransformCopyingModel(
            this.getParentModel(),
            state,
            piece,
            state,
            false,
            ordered,
            poseStack,
            RenderTypes.armorCutoutNoCull(texture),
            light,
            OverlayTexture.NO_OVERLAY,
            state.outlineColor
        );
        if (foil) {
            ArmorRenderer.submitTransformCopyingModel(
                this.getParentModel(),
                state,
                piece,
                state,
                false,
                ordered,
                poseStack,
                RenderTypes.armorCutoutNoCullGlint(texture),
                light,
                OverlayTexture.NO_OVERLAY,
                state.outlineColor
            );
        }
    }
}
