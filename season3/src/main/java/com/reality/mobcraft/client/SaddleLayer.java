package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.ride.Seat;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The saddle on a player: a vanilla horse saddle, worn like a hat. When the body lies flat it slides
 * down onto the back, and on a Spider under a ceiling it slides round to the belly, so it's always
 * where the rider sits (see Seat).
 */
public final class SaddleLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    public static final RenderStateDataKey<Boolean> SADDLED = RenderStateDataKey.create(() -> "mobcraft saddled");
    /** Riding a Spider that's on a ceiling, so holding on from below. */
    public static final RenderStateDataKey<Boolean> HANGING = RenderStateDataKey.create(() -> "mobcraft hanging");
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/equipment/horse_saddle/saddle.png");
    private static final float SIZE = 0.92f;
    private static final float OVER_HELMET = 1.04f;
    private static final float QUARTER = Mth.HALF_PI;

    private static ModelPart saddle;
    private static ModelPart trim;

    private SaddleLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    public static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new SaddleLayer(avatar));
        });
    }

    public static void extract(Avatar entity, AvatarRenderState state) {
        state.setData(SADDLED, entity.hasAttached(MobAttachments.SADDLE));
        state.setData(HANGING, entity.getVehicle() instanceof Player mount && Seat.onCeiling(mount));
    }

    /** Hands up on the saddle, legs dangling, instead of sitting. */
    public static void hang(PlayerModel model, AvatarRenderState state) {
        if (!Boolean.TRUE.equals(state.getData(HANGING))) return;
        float sway = Mth.sin(state.ageInTicks * 0.12f) * 0.12f;
        model.rightArm.setRotation(-Mth.PI, 0, 0.12f);
        model.leftArm.setRotation(-Mth.PI, 0, -0.12f);
        model.rightLeg.setRotation(sway, 0, 0.04f);
        model.leftLeg.setRotation(-sway, 0, -0.04f);
    }

    /** The horse saddle's seat, centered on its own middle with the seat at the top. */
    private static ModelPart saddle() {
        if (saddle == null) {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("seat", CubeListBuilder.create().texOffs(26, 0)
                    .addBox(-5, 0, -4.5f, 10, 9, 9, new CubeDeformation(0.5f)), PartPose.ZERO);
            saddle = LayerDefinition.create(mesh, 64, 64).bakeRoot();
        }
        return saddle;
    }

    /**
     * The horse's seat is open at the front and back, because the horse fills it. These close it and
     * raise the two ends, so it reads as a saddle from every side. They reuse the seat's leather at half
     * size, which is what the doubled sheet size does.
     */
    private static ModelPart trim() {
        if (trim == null) {
            MeshDefinition mesh = new MeshDefinition();
            CubeDeformation wide = new CubeDeformation(0.5f, 0, 0);
            mesh.getRoot().addOrReplaceChild("edges", CubeListBuilder.create().texOffs(70, 1)
                    .addBox(-5, -0.5f, -5, 10, 2, 0, wide)
                    .addBox(-5, -0.5f, 5, 10, 2, 0, wide), PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild("front", CubeListBuilder.create().texOffs(72, 4)
                    .addBox(-2, -2.5f, -5, 4, 2, 2), PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild("back", CubeListBuilder.create().texOffs(71, 10)
                    .addBox(-4, -2.5f, 4, 8, 2, 1), PartPose.ZERO);
            trim = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        }
        return trim;
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (!Boolean.TRUE.equals(state.getData(SADDLED)) || state.isInvisible) return;
        PlayerModel body = this.getParentModel();
        // Seat up on the head; seat toward the back, front toward the head; and the same on the belly.
        boolean helmet = Boolean.TRUE.equals(state.getData(MobLookLayer.HELMET));
        Matrix4f at = spot(body.head, 0, (helmet ? -9.7f : -8.6f) / 16, 0, 0);
        float belly = SpiderLegs.tipped(state);
        float flat = Math.max(belly, state.isFallFlying ? state.fallFlyingScale() : state.swimAmount);
        if (flat > 0) {
            Matrix4f lying = belly > 0 ? spot(body.body, 0, 4.5f / 16, -2.6f / 16, QUARTER) : spot(body.body, 0, 4.5f / 16, 2.6f / 16, -QUARTER);
            at = between(at, lying, Mth.clamp(flat, 0, 1));
        }
        pose.pushPose();
        pose.mulPose(at);
        float size = helmet ? OVER_HELMET : SIZE;
        pose.scale(size, size, size);
        for (ModelPart part : new ModelPart[]{saddle(), trim()}) {
            collector.order(1).submitModelPart(part, pose, RenderTypes.armorCutoutNoCull(TEXTURE), light, OverlayTexture.NO_OVERLAY, null);
        }
        pose.popPose();
    }

    private static Matrix4f spot(ModelPart part, float x, float y, float z, float turn) {
        PoseStack pose = new PoseStack();
        part.translateAndRotate(pose);
        pose.translate(x, y, z);
        return new Matrix4f(pose.last().pose()).rotateX(turn);
    }

    private static Matrix4f between(Matrix4f from, Matrix4f to, float t) {
        Vector3f place = from.getTranslation(new Vector3f()).lerp(to.getTranslation(new Vector3f()), t);
        Quaternionf turn = from.getUnnormalizedRotation(new Quaternionf()).slerp(to.getUnnormalizedRotation(new Quaternionf()), t);
        return new Matrix4f().translation(place).rotate(turn);
    }
}
