package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.item.MobArmor;
import com.reality.mobcraft.item.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Draws the mob items on the armor someone is wearing (MobArmor). Each part is an item model, worn/&lt;name&gt;, made
 * by tools/mob_armor_models.py in the space of the limb it hangs on, so it moves with that limb. The Little Allay
 * isn't worn: AllayFlight flies it.
 */
public final class MobArmorLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    private static final RenderStateDataKey<List<Worn>> WORN = RenderStateDataKey.create(() -> "mobcraft mob armor");
    private static final float MODEL_SIZE = 2;     // the models are made at half size, to fit the game's limits

    private enum Limb {
        HEAD(model -> model.head), BODY(model -> model.body), LEFT_LEG(model -> model.leftLeg), RIGHT_LEG(model -> model.rightLeg);

        private final Function<PlayerModel, ModelPart> part;

        Limb(Function<PlayerModel, ModelPart> part) {
            this.part = part;
        }
    }

    private record Worn(Limb limb, ItemStackRenderState model) {}

    /** The ones with parts on more than one limb. The rest hang on the head or the body. */
    private static final Map<String, List<Limb>> LIMBS = Map.of(
            MobArmor.WOLF_HOOD, List.of(Limb.HEAD, Limb.BODY),
            MobArmor.SCUTE_GREAVES, List.of(Limb.LEFT_LEG, Limb.RIGHT_LEG),
            MobArmor.STRIDER_BOOTS, List.of(Limb.LEFT_LEG, Limb.RIGHT_LEG),
            MobArmor.WOOLLY_CUFFS, List.of(Limb.LEFT_LEG, Limb.RIGHT_LEG),
            MobArmor.MAGMA_SOLES, List.of(Limb.LEFT_LEG, Limb.RIGHT_LEG),
            MobArmor.LITTLE_ALLAY, List.of());

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private MobArmorLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    public static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new MobArmorLayer(avatar));
        });
    }

    /** Called from AvatarHelmetMixin with everything else a player wears. */
    public static void extract(Avatar entity, AvatarRenderState state) {
        List<Worn> worn = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            MobArmor.Piece piece = MobArmor.get(entity.getItemBySlot(slot).get(ModItems.ARMOR_UPGRADE));
            if (piece == null || piece.slot() != slot) continue;
            for (Limb limb : LIMBS.getOrDefault(piece.id(), List.of(slot == EquipmentSlot.HEAD ? Limb.HEAD : Limb.BODY))) {
                worn.add(new Worn(limb, model(entity, piece.id() + "_" + limb.name().toLowerCase(java.util.Locale.ROOT))));
            }
        }
        state.setData(WORN, worn);
    }

    static ItemStackRenderState model(Entity entity, String name) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, MobCraft.id("worn/" + name));
        ItemStackRenderState model = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForNonLiving(model, stack, ItemDisplayContext.NONE, entity);
        return model;
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        List<Worn> worn = state.getData(WORN);
        if (worn == null) return;
        for (Worn part : worn) {
            pose.pushPose();
            part.limb.part.apply(getParentModel()).translateAndRotate(pose);
            pose.rotateDegrees(Axis.ZP, 180);      // the player's model is upside down, the item's isn't
            pose.scale(MODEL_SIZE, MODEL_SIZE, MODEL_SIZE);
            part.model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
    }
}
