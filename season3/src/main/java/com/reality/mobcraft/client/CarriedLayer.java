package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.Patina;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.WeatheringCopper;

/**
 * Blocks a mob wears as part of its body: the chest on a Llama's back, the rod on a Copper Golem's head, as green
 * as it is, and the carved pumpkin on a Snow Golem's.
 */
public final class CarriedLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    private static final RenderStateDataKey<ItemStackRenderState> CHEST = RenderStateDataKey.create(() -> "mobcraft llama chest");
    private static final RenderStateDataKey<ItemStackRenderState> ROD = RenderStateDataKey.create(() -> "mobcraft golem rod");

    private static final RenderStateDataKey<ItemStackRenderState> PUMPKIN = RenderStateDataKey.create(() -> "mobcraft snow golem pumpkin");

    private static final float CHEST_SIZE = 0.62f;
    private static final float ROD_SIZE = 0.75f;
    private static final float PUMPKIN_SIZE = 0.46f;

    private CarriedLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    public static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new CarriedLayer(avatar));
        });
    }

    static void extract(Avatar entity, AvatarRenderState state) {
        state.setData(CHEST, null);
        state.setData(ROD, null);
        state.setData(PUMPKIN, null);
        if (!(entity instanceof Player player)) return;
        if (PlayerMob.has(player, MobType.LLAMA)) state.setData(CHEST, model(player, new ItemStack(Items.CHEST)));
        if (PlayerMob.has(player, MobType.SNOW_GOLEM)) state.setData(PUMPKIN, model(player, new ItemStack(Items.CARVED_PUMPKIN)));
        if (PlayerMob.has(player, MobType.COPPER_GOLEM)) state.setData(ROD, model(player, new ItemStack(Items.LIGHTNING_ROD.weathering().pick(WeatheringCopper.WeatherState.values()[Patina.stage(player)]))));
    }

    private static ItemStackRenderState model(Player player, ItemStack item) {
        ItemStackRenderState model = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForLiving(model, item, ItemDisplayContext.NONE, player);
        return model;
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        ItemStackRenderState chest = state.getData(CHEST);
        ItemStackRenderState rod = state.getData(ROD);
        PlayerModel body = getParentModel();
        // The model is upside down here: +Y is toward the feet, +Z out of the back.
        if (chest != null && !chest.isEmpty()) {
            pose.pushPose();
            body.body.translateAndRotate(pose);
            pose.translate(0, 0.3, 0.16 + CHEST_SIZE * 0.42);
            pose.rotateDegrees(Axis.XP, 180);          // right way up, latch facing out
            pose.scale(CHEST_SIZE, CHEST_SIZE, CHEST_SIZE);
            chest.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
        onHead(rod, ROD_SIZE, 0, pose, collector, light, state);
        // Sits in the snow on top of the head, tipped a little to one side.
        onHead(state.getData(PUMPKIN), PUMPKIN_SIZE, 6 + 2 * Mth.sin(state.ageInTicks * 0.06f), pose, collector, light, state);
    }

    private void onHead(ItemStackRenderState block, float size, float tilt, PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
        if (block == null || block.isEmpty()) return;
        boolean helmet = Boolean.TRUE.equals(state.getData(MobLookLayer.HELMET));
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        pose.translate(0, -0.5 - (helmet ? 0.06 : 0) - (tilt == 0 ? 0 : 0.08) - size * 0.5, 0);
        pose.rotateDegrees(Axis.XP, 180);
        pose.rotateDegrees(Axis.YP, 180);
        if (tilt != 0) pose.rotateDegrees(Axis.ZP, tilt);
        pose.scale(size, size, size);
        block.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }
}
