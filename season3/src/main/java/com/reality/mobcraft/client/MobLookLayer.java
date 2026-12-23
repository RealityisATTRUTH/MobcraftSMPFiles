package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.boss.ThornCrown;
import com.reality.mobcraft.item.MobArmor;
import com.reality.mobcraft.item.ModItems;
import com.reality.mobcraft.item.StrongholdTome;
import com.reality.mobcraft.mob.MobAttachments;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

public final class MobLookLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final RenderStateDataKey<String> MOB = RenderStateDataKey.create(() -> "mobcraft mob");
    public static final RenderStateDataKey<Float> FUSE = RenderStateDataKey.create(() -> "mobcraft creeper fuse");
    public static final RenderStateDataKey<Boolean> CHARGED = RenderStateDataKey.create(() -> "mobcraft creeper charged");
    public static final RenderStateDataKey<Float> SPIKES = RenderStateDataKey.create(() -> "mobcraft elder spikes");
    public static final RenderStateDataKey<Float> SHAKE = RenderStateDataKey.create(() -> "mobcraft tendril shake");
    public static final RenderStateDataKey<Boolean> HELMET = RenderStateDataKey.create(() -> "mobcraft wears helmet");
    public static final RenderStateDataKey<Float> WINGS_OPEN = RenderStateDataKey.create(() -> "mobcraft wings open");
    public static final RenderStateDataKey<Boolean> FULL_WINGS = RenderStateDataKey.create(() -> "mobcraft dragon full wings");
    public static final RenderStateDataKey<Boolean> SHIELD = RenderStateDataKey.create(() -> "mobcraft blaze shield");
    public static final RenderStateDataKey<Float> FLAP_UP = RenderStateDataKey.create(() -> "mobcraft wing up");
    public static final RenderStateDataKey<Float> FLAP_TIP = RenderStateDataKey.create(() -> "mobcraft wing tip");
    public static final RenderStateDataKey<Float> FLAP_SWEEP = RenderStateDataKey.create(() -> "mobcraft wing sweep");
    public static final RenderStateDataKey<Float> FLAP_TWIST = RenderStateDataKey.create(() -> "mobcraft wing twist");
    public static final RenderStateDataKey<Float> SPEED = RenderStateDataKey.create(() -> "mobcraft speed");
    public static final RenderStateDataKey<Float> READING = RenderStateDataKey.create(() -> "mobcraft reading tome");
    public static final RenderStateDataKey<Float> READING_COVER = RenderStateDataKey.create(() -> "mobcraft tome covers");
    public static final RenderStateDataKey<Integer> READING_BURNS = RenderStateDataKey.create(() -> "mobcraft tome burns");
    public static final RenderStateDataKey<Float> READING_FLIP = RenderStateDataKey.create(() -> "mobcraft tome pages");
    public static final RenderStateDataKey<Float> EAR_JUMP = RenderStateDataKey.create(() -> "mobcraft ear jump");
    public static final RenderStateDataKey<Boolean> CURSED = RenderStateDataKey.create(() -> "mobcraft cursed");
    public static final RenderStateDataKey<Integer> FUR = RenderStateDataKey.create(() -> "mobcraft rabbit fur");
    public static final RenderStateDataKey<Boolean> PHASING = RenderStateDataKey.create(() -> "mobcraft vex phasing");
    public static final RenderStateDataKey<Boolean> CHARGING = RenderStateDataKey.create(() -> "mobcraft vex charging");
    public static final RenderStateDataKey<Float> WHIRL = RenderStateDataKey.create(() -> "mobcraft breeze whirl");
    public static final RenderStateDataKey<Float> GLOW = RenderStateDataKey.create(() -> "mobcraft ender glow");
    public static final RenderStateDataKey<Float> EXPLOSIVE = RenderStateDataKey.create(() -> "mobcraft explosive glow");
    public static final RenderStateDataKey<Float> EXPLOSIVE_HELD = RenderStateDataKey.create(() -> "mobcraft explosive held");
    public static final RenderStateDataKey<Float> SHELL = RenderStateDataKey.create(() -> "mobcraft shulker shell");
    public static final RenderStateDataKey<Boolean> CRACKED = RenderStateDataKey.create(() -> "mobcraft shell cracked");
    public static final RenderStateDataKey<Float> WET = RenderStateDataKey.create(() -> "mobcraft axolotl wet");
    public static final RenderStateDataKey<float[]> WITHER_LOOK = RenderStateDataKey.create(() -> "mobcraft wither heads");
    public static final RenderStateDataKey<Boolean> WITHER_ARMOR = RenderStateDataKey.create(() -> "mobcraft wither armor");
    public static final RenderStateDataKey<Float> CLOUD = RenderStateDataKey.create(() -> "mobcraft ghast cloud");
    public static final RenderStateDataKey<Boolean> ASH = RenderStateDataKey.create(() -> "mobcraft ghast ash cloud");
    public static final RenderStateDataKey<Float> QUIVER_SHUT = RenderStateDataKey.create(() -> "mobcraft quiver shut");
    public static final RenderStateDataKey<int[]> QUIVER_ARROW_COLORS = RenderStateDataKey.create(() -> "mobcraft quiver arrows");
    public static final RenderStateDataKey<Boolean> REALLY_INVISIBLE = RenderStateDataKey.create(() -> "mobcraft really invisible");
    private static final Identifier WARDEN_TEXTURE = Identifier.withDefaultNamespace("textures/entity/warden/warden.png");
    private static final Identifier SWIRL_TEXTURE = Identifier.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final Identifier ELDER_TEXTURE = Identifier.withDefaultNamespace("textures/entity/guardian/guardian_elder.png");
    private static final Identifier DRAGON_TEXTURE = Identifier.withDefaultNamespace("textures/entity/enderdragon/dragon.png");
    private static final Identifier BAT_TEXTURE = Identifier.withDefaultNamespace("textures/entity/bat/bat.png");
    private static final Identifier BLAZE_TEXTURE = Identifier.withDefaultNamespace("textures/entity/blaze/blaze.png");
    private static final Identifier[] RABBIT_TEXTURES = new Identifier[]{
        Identifier.withDefaultNamespace("textures/entity/rabbit/rabbit_brown.png"),
        Identifier.withDefaultNamespace("textures/entity/rabbit/rabbit_white.png"),
        Identifier.withDefaultNamespace("textures/entity/rabbit/rabbit_gold.png")
    };
    private static final Identifier VEX_TEXTURE = Identifier.withDefaultNamespace("textures/entity/illager/vex.png");
    private static final Identifier VEX_CHARGING_TEXTURE = Identifier.withDefaultNamespace("textures/entity/illager/vex_charging.png");
    private static final Identifier VEX_EYES_TEXTURE = MobCraft.id("textures/entity/vex_eyes.png");
    private static final Identifier BREEZE_WIND_TEXTURE = Identifier.withDefaultNamespace("textures/entity/breeze/breeze_wind.png");
    private static final Identifier ENDER_GLOW_TEXTURE = MobCraft.id("textures/entity/ender_glow.png");
    private static final Identifier EXPLOSIVE_GLOW_TEXTURE = MobCraft.id("textures/entity/explosive_glow.png");
    private static final Identifier AXOLOTL_TEXTURE = Identifier.withDefaultNamespace("textures/entity/axolotl/axolotl_lucy.png");
    private static final Identifier SHULKER_TEXTURE = Identifier.withDefaultNamespace("textures/entity/shulker/shulker.png");
    private static final Identifier SHELL_CRACKS_TEXTURE = MobCraft.id("textures/entity/shell_cracks.png");
    private static final Identifier PIGLIN_TEXTURE = Identifier.withDefaultNamespace("textures/entity/piglin/piglin.png");
    private static final Identifier ZOMBIFIED_PIGLIN_TEXTURE = Identifier.withDefaultNamespace("textures/entity/piglin/zombified_piglin.png");
    private static final Identifier WITHER_TEXTURE = Identifier.withDefaultNamespace("textures/entity/wither/wither.png");
    private static final Identifier WITHER_ARMOR_TEXTURE = Identifier.withDefaultNamespace("textures/entity/wither/wither_armor.png");
    private static final Identifier SILVERFISH_TEXTURE = Identifier.withDefaultNamespace("textures/entity/silverfish/silverfish.png");
    private static final Identifier GHAST_CLOUD_TEXTURE = MobCraft.id("textures/entity/ghast_cloud.png");
    private static final Identifier GHAST_ASH_CLOUD_TEXTURE = MobCraft.id("textures/entity/ghast_ash_cloud.png");
    private static final Identifier QUIVER_TEXTURE = MobCraft.id("textures/entity/quiver.png");
    private static final ModelLayerLocation QUIVER_LAYER = layer("quiver");
    private static final ModelLayerLocation QUIVER_ARROW_LAYER = layer("quiver_arrow");
    private static final ModelLayerLocation GHAST_CLOUD_LAYER = layer("ghast_cloud");
    private static final ModelLayerLocation VEX_EYES_LAYER = layer("vex_eyes");
    private static final ModelLayerLocation TENDRIL_LEFT_LAYER = layer("tendril_left");
    private static final ModelLayerLocation TENDRIL_RIGHT_LAYER = layer("tendril_right");
    private static final ModelLayerLocation SWIRL_LAYER = layer("creeper_swirl");
    private static final ModelLayerLocation SPIKES_LAYER = layer("elder_spikes");
    private static final String PIECE = "mobcraft_look_piece";
    private static final float[][] SPIKE_SPOTS = new float[][]{
        {-2.5F, 2.5F, 2.0F, -1.15F, -0.35F},
        {2.5F, 2.5F, 2.0F, -1.15F, 0.35F},
        {0.0F, 6.5F, 2.0F, -1.35F, 0.0F},
        {-2.5F, 10.0F, 2.0F, -1.55F, -0.3F},
        {2.5F, 10.0F, 2.0F, -1.55F, 0.3F},
        {-3.5F, 0.0F, 0.0F, 0.0F, -0.55F},
        {3.5F, 0.0F, 0.0F, 0.0F, 0.55F}
    };
    private static final float SPIKE_SIZE = 0.6F;
    private static final float TENDRIL_SCALE = 1.25F;
    private static final float SHELL_SIZE = 2.1F;
    private static final float TAIL_DROOP = -0.45F;
    private static final float CLOUD_SIZE = 1.25F;
    private final EntityModel<AvatarRenderState> tendrilLeft;
    private final EntityModel<AvatarRenderState> tendrilRight;
    private final EntityModel<AvatarRenderState> swirl;
    private final EntityModel<AvatarRenderState> spikes;
    private final EntityModel<AvatarRenderState> dragonWings;
    private final EntityModel<AvatarRenderState> batWings;
    private final EntityModel<AvatarRenderState> batEarLeft;
    private final EntityModel<AvatarRenderState> batEarRight;
    private final EntityModel<AvatarRenderState> blazeRods;
    private final EntityModel<AvatarRenderState> rabbitEars;
    private final EntityModel<AvatarRenderState> rabbitTail;
    private final EntityModel<AvatarRenderState> vexWings;
    private final EntityModel<AvatarRenderState> vexEyes;
    private final EntityModel<AvatarRenderState> breezeWind;
    private final EntityModel<AvatarRenderState> axolotlGills;
    private final EntityModel<AvatarRenderState> shulkerShell;
    private final EntityModel<AvatarRenderState> shellCracks;
    private final EntityModel<AvatarRenderState> piglinEars;
    private final EntityModel<AvatarRenderState> witherHeads;
    private final EntityModel<AvatarRenderState> silverfishTail;
    private final EntityModel<AvatarRenderState> ghastCloud;
    private final EntityModel<AvatarRenderState> quiver;
    private final EntityModel<AvatarRenderState>[] quiverShafts;
    private final EntityModel<AvatarRenderState>[] quiverFeathers;
    private static final int QUIVER_ARROWS = 3;
    private static final float[][] ARROW_SPOTS = new float[][]{{-1.1F, 0.4F, -0.14F}, {0.2F, -0.6F, 0.04F}, {1.2F, 0.6F, 0.16F}};
    private static final Map<Integer, Float> FUSE_START = new HashMap<>();
    private static final Map<Integer, float[]> SPIKE_STATE = new HashMap<>();
    private static final Map<Integer, float[]> SHAKE_STATE = new HashMap<>();
    private static final Map<Integer, float[]> WING_STATE = new HashMap<>();
    private static final Map<Integer, float[]> WHIRL_STATE = new HashMap<>();
    private static final Map<Integer, float[]> GLOW_STATE = new HashMap<>();
    private static final Map<Integer, float[]> EXPLOSIVE_STATE = new HashMap<>();
    private static final Map<Integer, Float> EXPLOSIVE_START = new HashMap<>();
    private static final Map<Integer, Float> SELF_FUSE_START = new HashMap<>();
    private static final Map<Integer, float[]> SHELL_STATE = new HashMap<>();
    private static final Map<Integer, float[]> WET_STATE = new HashMap<>();
    private static final Map<Integer, float[]> CLOUD_STATE = new HashMap<>();
    private static final Map<Integer, float[]> QUIVER_STATE = new HashMap<>();
    private static final Map<Integer, float[]> EAR_STATE = new HashMap<>();
    private static final Map<Integer, Long> WISP_TICK = new HashMap<>();
    private static final Map<Integer, float[]> WITHER_HEADS = new HashMap<>();
    private static final Map<Integer, MobLookLayer.Flap> FLAPS = new HashMap<>();

    public MobLookLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, Context context) {
        super(parent);
        MobParts.addSkin(parent.getModel());
        this.tendrilLeft = tendril(context.bakeLayer(TENDRIL_LEFT_LAYER), 1);
        this.tendrilRight = tendril(context.bakeLayer(TENDRIL_RIGHT_LAYER), -1);
        this.swirl = new EntityModel<AvatarRenderState>(context.bakeLayer(SWIRL_LAYER)) {
            {
                Objects.requireNonNull(MobLookLayer.this);
            }
        };
        this.spikes = spikeModel(context.bakeLayer(SPIKES_LAYER));
        ModelPart dragon = context.bakeLayer(ModelLayers.ENDER_DRAGON).getChild("body");
        this.dragonWings = dragonWingModel(dragon.getChild("left_wing"), dragon.getChild("right_wing"));
        ModelPart bat = context.bakeLayer(ModelLayers.BAT);
        ModelPart batBody = bat.getChild("body");
        ModelPart batHead = bat.getChild("head");
        this.batWings = batWingModel(batBody.getChild("left_wing"), batBody.getChild("right_wing"));
        this.batEarLeft = batEarModel(context.bakeLayer(HelmetUpgradeLayer.EAR_LEFT_LAYER), 1);
        this.batEarRight = batEarModel(context.bakeLayer(HelmetUpgradeLayer.EAR_RIGHT_LAYER), -1);
        ModelPart blaze = context.bakeLayer(ModelLayers.BLAZE);
        ModelPart[] rods = new ModelPart[12];

        for (int i = 0; i < rods.length; i++) {
            rods[i] = blaze.getChild("part" + i);
        }

        this.blazeRods = blazeRodModel(rods);
        ModelPart rabbitBody = context.bakeLayer(ModelLayers.RABBIT).getChild("body");
        ModelPart rabbitHead = rabbitBody.getChild("head");
        this.rabbitEars = rabbitEarModel(rabbitHead.getChild("left_ear"), rabbitHead.getChild("right_ear"));
        this.rabbitTail = rabbitTailModel(rabbitBody.getChild("tail"));
        ModelPart vexBody = context.bakeLayer(ModelLayers.VEX).getChild("root").getChild("body");
        this.vexWings = vexWingModel(vexBody.getChild("left_wing"), vexBody.getChild("right_wing"));
        this.vexEyes = new EntityModel<AvatarRenderState>(context.bakeLayer(VEX_EYES_LAYER)) {
            {
                Objects.requireNonNull(MobLookLayer.this);
            }
        };
        this.breezeWind = breezeWindModel(context.bakeLayer(ModelLayers.BREEZE_WIND).getChild("wind_body"));
        ModelPart axolotlHead = context.bakeLayer(ModelLayers.AXOLOTL).getChild("body").getChild("head");
        this.axolotlGills = axolotlGillModel(axolotlHead.getChild("top_gills"), axolotlHead.getChild("left_gills"), axolotlHead.getChild("right_gills"));
        ModelPart shulker = context.bakeLayer(ModelLayers.SHULKER);
        this.shulkerShell = shulkerShellModel(shulker.getChild("base"), shulker.getChild("lid"), 1.0F);
        ModelPart shulkerAgain = context.bakeLayer(ModelLayers.SHULKER);
        this.shellCracks = shulkerShellModel(shulkerAgain.getChild("base"), shulkerAgain.getChild("lid"), 1.015F);
        ModelPart piglinHead = context.bakeLayer(ModelLayers.PIGLIN).getChild("head");
        this.piglinEars = piglinEarModel(piglinHead.getChild("left_ear"), piglinHead.getChild("right_ear"));
        ModelPart wither = context.bakeLayer(ModelLayers.WITHER);
        this.witherHeads = witherHeadModel(wither.getChild("left_head"), wither.getChild("right_head"));
        ModelPart silverfish = context.bakeLayer(ModelLayers.SILVERFISH);
        ModelPart[] tail = new ModelPart[5];

        for (int i = 0; i < tail.length; i++) {
            tail[i] = silverfish.getChild("segment" + (i + 2));
        }

        this.silverfishTail = silverfishTailModel(tail, silverfish.getChild("layer1"));
        this.ghastCloud = ghastCloudModel(context.bakeLayer(GHAST_CLOUD_LAYER));
        this.quiver = quiverModel(context.bakeLayer(QUIVER_LAYER));
        this.quiverShafts = newModels(3);
        this.quiverFeathers = newModels(3);

        for (int i = 0; i < 3; i++) {
            this.quiverShafts[i] = quiverArrowModel(context.bakeLayer(QUIVER_ARROW_LAYER), i, false);
            this.quiverFeathers[i] = quiverArrowModel(context.bakeLayer(QUIVER_ARROW_LAYER), i, true);
        }
    }

    private static EntityModel<AvatarRenderState>[] newModels(int n) {
        return new EntityModel[n];
    }

    private static void sling(ModelPart sling) {
        place(sling, 0.0F, 6.5F, 4.5F, 0.0F, 0.0F, 0.45F);
    }

    private static EntityModel<AvatarRenderState> quiverModel(ModelPart root) {
        final ModelPart sling = root.getChild("body").getChild("quiver");
        final ModelPart lid = sling.getChild("lid");
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                MobLookLayer.sling(sling);
                float shut = MobLookLayer.data(state, MobLookLayer.QUIVER_SHUT);
                lid.visible = shut > 0.02F;
                lid.xRot = MobLookLayer.lerp(shut, -1.6F, 0.0F);
            }
        };
    }

    private static EntityModel<AvatarRenderState> quiverArrowModel(ModelPart root, final int slot, boolean feathers) {
        final ModelPart sling = root.getChild("body").getChild("quiver");
        final ModelPart arrow = sling.getChild("arrow");
        arrow.getChild("shaft").visible = !feathers;
        arrow.getChild("feather_a").visible = feathers;
        arrow.getChild("feather_b").visible = feathers;
        final float[] spot = ARROW_SPOTS[slot];
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                MobLookLayer.sling(sling);
                MobLookLayer.place(arrow, spot[0], -8.0F + MobLookLayer.data(state, MobLookLayer.QUIVER_SHUT) * 7.5F, spot[1], 0.0F, slot * 0.7F, spot[2]);
            }
        };
    }

    private static LayerDefinition quiverArrowMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition sling = body.addOrReplaceChild("quiver", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition arrow = sling.addOrReplaceChild("arrow", CubeListBuilder.create(), PartPose.ZERO);
        arrow.addOrReplaceChild("shaft", CubeListBuilder.create().texOffs(40, 0).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 7.0F, 1.0F), PartPose.ZERO);
        arrow.addOrReplaceChild("feather_a", CubeListBuilder.create().texOffs(40, 8).addBox(-1.5F, -6.5F, 0.0F, 3.0F, 4.0F, 0.0F), PartPose.ZERO);
        arrow.addOrReplaceChild("feather_b", CubeListBuilder.create().texOffs(48, 8).addBox(0.0F, -6.5F, -1.5F, 0.0F, 4.0F, 3.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static LayerDefinition quiverMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition sling = body.addOrReplaceChild(
            "quiver",
            CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -7.0F, -2.0F, 4.0F, 12.0F, 4.0F).texOffs(16, 0).addBox(-2.5F, -8.0F, -2.5F, 5.0F, 1.0F, 5.0F),
            PartPose.ZERO
        );
        sling.addOrReplaceChild(
            "lid", CubeListBuilder.create().texOffs(16, 8).addBox(-2.5F, -1.0F, -5.0F, 5.0F, 1.0F, 5.0F), PartPose.offset(0.0F, -8.0F, 2.5F)
        );
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static EntityModel<AvatarRenderState> ghastCloudModel(ModelPart root) {
        final ModelPart cloud = root.getChild("mobcraft_cloud");
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                float c = MobLookLayer.data(state, MobLookLayer.CLOUD);
                float t = state.ageInTicks;
                MobLookLayer.place(
                    cloud, 0.0F, 24.0F + Mth.sin(t * 0.08F) * 0.6F, 0.0F, Mth.sin(t * 0.05F) * 0.03F, Mth.sin(t * 0.03F) * 0.15F, Mth.cos(t * 0.06F) * 0.03F
                );
                float grow = (c < 1.0F ? c * (1.15F - 0.15F * c) : 1.0F) * 1.25F;
                cloud.xScale = cloud.zScale = grow;
                cloud.yScale = grow * (0.85F + 0.15F * c);
            }
        };
    }

    private static LayerDefinition ghastCloudMesh() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder cubes = CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-8.0F, -1.0F, -7.0F, 16.0F, 4.0F, 14.0F)
            .texOffs(0, 0)
            .addBox(-6.0F, 3.0F, -5.0F, 12.0F, 2.0F, 10.0F)
            .texOffs(0, 0)
            .addBox(-12.0F, 0.0F, -4.0F, 4.0F, 3.0F, 8.0F)
            .texOffs(0, 0)
            .addBox(8.0F, 0.0F, -5.0F, 4.0F, 3.0F, 9.0F)
            .texOffs(0, 0)
            .addBox(-5.0F, 0.0F, -10.0F, 9.0F, 3.0F, 3.0F)
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, 7.0F, 10.0F, 3.0F, 3.0F)
            .texOffs(0, 0)
            .addBox(-10.0F, -3.0F, 1.0F, 5.0F, 3.0F, 5.0F)
            .texOffs(0, 0)
            .addBox(5.0F, -3.0F, -7.0F, 5.0F, 3.0F, 4.0F)
            .texOffs(0, 0)
            .addBox(-3.0F, -2.0F, 4.0F, 6.0F, 2.0F, 4.0F);
        mesh.getRoot().addOrReplaceChild("mobcraft_cloud", cubes, PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static EntityModel<AvatarRenderState> piglinEarModel(final ModelPart left, final ModelPart right) {
        ModelPart root = under("head", Map.of("left", left, "right", right));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                boolean helmet = Boolean.TRUE.equals(state.getData(MobLookLayer.HELMET));
                float out = helmet ? 4.7F : 3.7F;
                float t = state.ageInTicks * 0.1F + state.walkAnimationPos * 0.5F;
                float amount = 0.08F + state.walkAnimationSpeed * 0.4F;
                float hit = state.hasRedOverlay ? 0.45F + Mth.sin(state.ageInTicks * 2.2F) * 0.25F : 0.0F;
                MobLookLayer.place(left, out, helmet ? -6.5F : -6.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 6) - Mth.cos(t * 1.2F) * amount - hit);
                MobLookLayer.place(right, -out, helmet ? -6.5F : -6.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 6) + Mth.cos(t) * amount + hit);
            }
        };
    }

    private static EntityModel<AvatarRenderState> witherHeadModel(final ModelPart left, final ModelPart right) {
        ModelPart root = under("body", Map.of("left", left, "right", right));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                float[] look = (float[])state.getData(MobLookLayer.WITHER_LOOK);
                if (look == null) {
                    look = new float[4];
                }

                MobLookLayer.place(left, 8.0F, -2.0F, 0.5F, look[1] * (float) (Math.PI / 180.0), look[0] * (float) (Math.PI / 180.0), 0.0F);
                MobLookLayer.place(right, -6.0F, -2.0F, 0.5F, look[3] * (float) (Math.PI / 180.0), look[2] * (float) (Math.PI / 180.0), 0.0F);
            }
        };
    }

    private static EntityModel<AvatarRenderState> silverfishTailModel(final ModelPart[] segments, final ModelPart fuzz) {
        Map<String, ModelPart> parts = new HashMap<>();

        for (int i = 0; i < segments.length; i++) {
            parts.put("segment" + i, segments[i]);
        }

        parts.put("fuzz", fuzz);
        final ModelPart tail = new ModelPart(List.of(), parts);
        ModelPart root = under("body", Map.of("tail", tail));
        final float[] along = new float[]{1.5F, 4.5F, 7.5F, 10.0F, 12.0F};
        final float[] height = new float[]{4.0F, 3.0F, 2.0F, 1.0F, 1.0F};
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                MobLookLayer.place(tail, 0.0F, 10.5F, 1.6F, -0.45F, 0.0F, 0.0F);
                float wiggle = 0.35F + 0.65F * Mth.clamp(MobLookLayer.data(state, MobLookLayer.SPEED) / 0.1F, 0.0F, 1.0F);

                for (int i = 0; i < segments.length; i++) {
                    int n = i + 2;
                    float a = state.ageInTicks * 0.9F + n * 0.15F * (float) Math.PI;
                    float side = Mth.sin(a) * (float) Math.PI * 0.2F * i * wiggle;
                    float turn = Mth.cos(a) * (float) Math.PI * 0.05F * (1 + i) * wiggle;
                    MobLookLayer.place(segments[i], side, -height[i] / 2.0F, along[i], 0.0F, turn, 0.0F);
                    if (i == 2) {
                        MobLookLayer.place(fuzz, side, -2.5F, along[i], 0.0F, turn, 0.0F);
                    }
                }
            }
        };
    }

    private static EntityModel<AvatarRenderState> axolotlGillModel(final ModelPart top, final ModelPart left, final ModelPart right) {
        ModelPart root = under("head", Map.of("top", top, "left", left, "right", right));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                boolean helmet = Boolean.TRUE.equals(state.getData(MobLookLayer.HELMET));
                float out = helmet ? 1.0F : 0.0F;
                float wet = MobLookLayer.data(state, MobLookLayer.WET);
                float t = state.ageInTicks;
                float flutter = MobLookLayer.lerp(wet, Mth.sin(t * 0.09F) * 0.05F, Mth.sin(t * 0.33F) * 0.2F);
                float lay = MobLookLayer.lerp(wet, 0.95F, 0.45F);
                MobLookLayer.place(top, 0.0F, -8.0F - out, 2.0F, -lay - flutter, 0.0F, 0.0F);
                MobLookLayer.place(left, -4.0F - out, -3.5F - out, 2.0F, 0.0F, lay + flutter, MobLookLayer.lerp(wet, -0.35F, 0.0F));
                MobLookLayer.place(right, 4.0F + out, -3.5F - out, 2.0F, 0.0F, -lay - flutter, MobLookLayer.lerp(wet, 0.35F, 0.0F));

                for (ModelPart p : new ModelPart[]{top, left, right}) {
                    MobLookLayer.scale(p, 1.2F);
                }
            }
        };
    }

    private void drawShell(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state) {
        if (!(data(state, SHELL) <= 0.01F)) {
            this.draw(this.shulkerShell, true, RenderTypes.entityCutout(SHULKER_TEXTURE), poseStack, collector, light, state);
            if (Boolean.TRUE.equals(state.getData(CRACKED))) {
                this.draw(this.shellCracks, true, RenderTypes.entityCutout(SHELL_CRACKS_TEXTURE), poseStack, collector, light, state);
            }
        }
    }

    private static EntityModel<AvatarRenderState> shulkerShellModel(final ModelPart base, final ModelPart lid, final float grow) {
        final ModelPart shell = new ModelPart(List.of(), Map.of("base", base, "lid", lid));
        ModelPart root = new ModelPart(List.of(), Map.of("mobcraft_shell", shell));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                float c = MobLookLayer.data(state, MobLookLayer.SHELL);
                float appear = Mth.clamp(c / 0.35F, 0.0F, 1.0F);
                float close = Mth.clamp((c - 0.35F) / 0.65F, 0.0F, 1.0F);
                close *= close;
                MobLookLayer.place(shell, 0.0F, 24.0F, 0.0F, 0.0F, -state.bodyRot * (float) (Math.PI / 180.0), 0.0F);
                MobLookLayer.scale(shell, 2.1F * grow);
                MobLookLayer.place(base, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
                base.xScale = base.zScale = 1.0F;
                base.yScale = appear;
                MobLookLayer.place(lid, 0.0F, MobLookLayer.lerp(close, -13.0F, 0.0F), 0.0F, 0.0F, (1.0F - close) * 0.6F, 0.0F);
                MobLookLayer.scale(lid, appear);
            }
        };
    }

    static EntityModel<AvatarRenderState> rabbitEarModel(final ModelPart left, final ModelPart right) {
        final ModelPart leftMount = mount(left);
        final ModelPart rightMount = mount(right);
        ModelPart root = under("head", Map.of("left", leftMount, "right", rightMount));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                boolean helmet = Boolean.TRUE.equals(state.getData(MobLookLayer.HELMET));
                float y = helmet ? -9.0F : -8.0F;
                MobLookLayer.place(leftMount, 2.0F, y, 0.0F, 0.0F, 0.0F, 0.0F);
                MobLookLayer.place(rightMount, -2.0F, y, 0.0F, 0.0F, 0.0F, 0.0F);
                MobLookLayer.scale(leftMount, 1.6F);
                MobLookLayer.scale(rightMount, 1.6F);
                float run = Mth.clamp(MobLookLayer.data(state, MobLookLayer.SPEED) / 0.25F, 0.0F, 1.0F);
                boolean cursed = Boolean.TRUE.equals(state.getData(MobLookLayer.CURSED));
                float t = state.ageInTicks;
                float twitchL = Math.max(0.0F, Mth.sin(t * 0.07F) - 0.93F) * 6.0F * Mth.sin(t * 1.7F);
                float twitchR = Math.max(0.0F, Mth.sin(t * 0.07F - 0.6F) - 0.93F) * 6.0F * Mth.sin(t * 1.9F);
                float stride = state.walkAnimationPos * 0.6662F;
                float walk = Mth.clamp(state.walkAnimationSpeed, 0.0F, 1.0F);
                float bob = Mth.cos(stride * 2.0F) * 0.14F * walk;
                float swingL = Mth.sin(stride) * 0.1F * walk;
                float swingR = Mth.sin(stride + 1.2F) * 0.1F * walk;
                float jump = MobLookLayer.data(state, MobLookLayer.EAR_JUMP);
                float flare = Math.max(0.0F, -jump) * 0.45F;
                float back = cursed ? 1.35F : 0.15F + run * 0.6F + bob + jump;
                float spread = (cursed ? 0.5F : 0.12F) + flare;
                MobLookLayer.place(left, 0.0F, 0.0F, 0.0F, back, 0.0F, spread + twitchL + swingL);
                MobLookLayer.place(right, 0.0F, 0.0F, 0.0F, back + bob * 0.5F, 0.0F, -spread - twitchR - swingR);
            }
        };
    }

    private static EntityModel<AvatarRenderState> rabbitTailModel(final ModelPart tail) {
        final ModelPart tailMount = mount(tail);
        ModelPart root = under("body", Map.of("tail", tailMount));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                float run = Mth.clamp(MobLookLayer.data(state, MobLookLayer.SPEED) / 0.25F, 0.0F, 1.0F);
                MobLookLayer.place(tailMount, 0.0F, 9.5F, 2.4F, 0.0F, Mth.sin(state.ageInTicks * 0.8F) * 0.3F * run, 0.0F);
                MobLookLayer.scale(tailMount, 1.05F);
                MobLookLayer.place(tail, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
            }
        };
    }

    private static EntityModel<AvatarRenderState> vexWingModel(final ModelPart left, final ModelPart right) {
        final ModelPart leftMount = mount(left);
        final ModelPart rightMount = mount(right);
        ModelPart root = under("body", Map.of("left", leftMount, "right", rightMount));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                MobLookLayer.place(leftMount, 0.8F, 1.5F, 2.4F, 0.0F, 0.0F, 0.0F);
                MobLookLayer.place(rightMount, -0.8F, 1.5F, 2.4F, 0.0F, 0.0F, 0.0F);
                MobLookLayer.scale(leftMount, 1.5F);
                MobLookLayer.scale(rightMount, 1.5F);
                float o = MobLookLayer.open(state);
                // At rest they hang down flat against the back. In flight they stand out and beat.
                float shiver = Mth.sin(state.ageInTicks * 0.1F) * 0.05F + Math.abs(Mth.sin(state.ageInTicks * 0.9F)) * 0.03F;
                float spread = MobLookLayer.lerp(o, -1.25F + shiver, 0.6F + MobLookLayer.data(state, MobLookLayer.FLAP_UP) * 0.55F);
                float droop = MobLookLayer.lerp(o, -1.4F, 0.3F);
                float roll = MobLookLayer.lerp(o, 0.12F + shiver, 0.35F);
                MobLookLayer.place(right, 0.0F, 0.0F, 0.0F, droop, -spread, roll);
                MobLookLayer.place(left, 0.0F, 0.0F, 0.0F, droop, spread, -roll);
            }
        };
    }

    private static EntityModel<AvatarRenderState> breezeWindModel(ModelPart windBody) {
        final ModelPart bottom = windBody.getChild("wind_bottom");
        final ModelPart mid = bottom.getChild("wind_mid");
        final ModelPart top = mid.getChild("wind_top");
        final ModelPart windMount = mount(windBody);
        ModelPart root = new ModelPart(List.of(), Map.of("mobcraft_wind", windMount));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                float w = MobLookLayer.data(state, MobLookLayer.WHIRL);
                MobLookLayer.place(windMount, 0.0F, 24.0F, 0.0F, 0.0F, 0.0F, 0.0F);
                MobLookLayer.scale(windMount, MobLookLayer.lerp(w, 0.72F, 1.05F));
                bottom.y = 0.0F;
                float spin = state.ageInTicks * (0.25F + w * 0.5F);
                bottom.yRot = spin * 0.6F;
                mid.yRot = spin * 0.4F;
                top.yRot = spin * 0.5F;
            }
        };
    }

    private static ModelPart under(String playerPart, Map<String, ModelPart> children) {
        return new ModelPart(List.of(), Map.of(playerPart, new ModelPart(List.of(), children)));
    }

    private static ModelPart mount(ModelPart child) {
        return new ModelPart(List.of(), Map.of("part", child));
    }

    private static void place(ModelPart p, float x, float y, float z, float xRot, float yRot, float zRot) {
        p.x = x;
        p.y = y;
        p.z = z;
        p.xRot = xRot;
        p.yRot = yRot;
        p.zRot = zRot;
    }

    private static void scale(ModelPart p, float s) {
        p.xScale = p.yScale = p.zScale = s;
    }

    private static float open(AvatarRenderState state) {
        Float f = (Float)state.getData(WINGS_OPEN);
        return f == null ? 0.0F : f;
    }

    private static EntityModel<AvatarRenderState> dragonWingModel(final ModelPart left, final ModelPart right) {
        final ModelPart leftTip = left.getChild("left_wing_tip");
        final ModelPart rightTip = right.getChild("right_wing_tip");
        final ModelPart leftMount = mount(left);
        final ModelPart rightMount = mount(right);
        final ModelPart lean = new ModelPart(List.of(), Map.of("left", leftMount, "right", rightMount));
        ModelPart root = under("body", Map.of("lean", lean));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                float o = MobLookLayer.open(state);
                float size = Boolean.TRUE.equals(state.getData(MobLookLayer.FULL_WINGS)) ? 0.18F : 0.1F;
                float idle = Mth.sin(state.ageInTicks * 0.08F) * 0.04F;
                MobLookLayer.place(lean, 0.0F, 0.0F, 3.1F + size * 2.0F, MobLookLayer.lerp(o, 0.35F, 0.0F), 0.0F, 0.0F);
                float tilt = -1.2207963F;
                float mx = MobLookLayer.lerp(o, (float) (Math.PI / 2), tilt);
                float mz = MobLookLayer.lerp(o, 1.3107964F + idle, 0.0F);
                MobLookLayer.place(leftMount, MobLookLayer.lerp(o, 0.8F, 1.0F), MobLookLayer.lerp(o, 0.5F, 2.5F), 0.0F, mx, 0.0F, mz);
                MobLookLayer.place(rightMount, MobLookLayer.lerp(o, -0.8F, -1.0F), MobLookLayer.lerp(o, 0.5F, 2.5F), 0.0F, mx, 0.0F, -mz);
                MobLookLayer.scale(leftMount, size);
                MobLookLayer.scale(rightMount, size);
                float up = MobLookLayer.data(state, MobLookLayer.FLAP_UP);
                float tip = MobLookLayer.data(state, MobLookLayer.FLAP_TIP);
                float sweep = MobLookLayer.data(state, MobLookLayer.FLAP_SWEEP);
                float twist = MobLookLayer.data(state, MobLookLayer.FLAP_TWIST);
                float yRot = MobLookLayer.lerp(o, 0.0F, 0.25F + up * 0.75F);
                float zRot = MobLookLayer.lerp(o, 0.0F, sweep);
                float xRot = MobLookLayer.lerp(o, 0.0F, twist);
                MobLookLayer.place(left, 0.0F, 0.0F, 0.0F, xRot, yRot, zRot);
                MobLookLayer.place(right, 0.0F, 0.0F, 0.0F, xRot, -yRot, -zRot);
                leftTip.yRot = MobLookLayer.lerp(o, 0.0F, tip);
                rightTip.yRot = -MobLookLayer.lerp(o, 0.0F, tip);
            }
        };
    }

    private static EntityModel<AvatarRenderState> batWingModel(final ModelPart left, final ModelPart right) {
        final ModelPart leftTip = left.getChild("left_wing_tip");
        final ModelPart rightTip = right.getChild("right_wing_tip");
        final ModelPart leftMount = mount(left);
        final ModelPart rightMount = mount(right);
        ModelPart root = under("body", Map.of("left", leftMount, "right", rightMount));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                MobLookLayer.place(leftMount, 1.5F, 3.0F, 2.7F, 0.0F, 0.0F, 0.0F);
                MobLookLayer.place(rightMount, -1.5F, 3.0F, 2.7F, 0.0F, 0.0F, 0.0F);
                MobLookLayer.scale(leftMount, 1.3F);
                MobLookLayer.scale(rightMount, 1.3F);
                float o = MobLookLayer.open(state);
                float idle = Mth.sin(state.ageInTicks * 0.1F) * 0.06F;
                float up = MobLookLayer.data(state, MobLookLayer.FLAP_UP);
                float tip = MobLookLayer.data(state, MobLookLayer.FLAP_TIP);
                float yRot = MobLookLayer.lerp(o, 1.25F + idle, 0.35F - up * 0.8F);
                float tipRot = MobLookLayer.lerp(o, 1.1F, -tip);
                MobLookLayer.place(right, 0.0F, 0.0F, 0.0F, 0.0F, yRot, MobLookLayer.lerp(o, 0.25F, 0.0F));
                MobLookLayer.place(left, 0.0F, 0.0F, 0.0F, 0.0F, -yRot, -MobLookLayer.lerp(o, 0.25F, 0.0F));
                rightTip.yRot = tipRot;
                leftTip.yRot = -tipRot;
            }
        };
    }

    private static float data(AvatarRenderState state, RenderStateDataKey<Float> key) {
        Float v = (Float)state.getData(key);
        return v == null ? 0.0F : v;
    }

    private static EntityModel<AvatarRenderState> batEarModel(ModelPart root, final int side) {
        final ModelPart earMount = root.getChild("head").getChild("mobcraft_armor_piece");
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                boolean helmet = Boolean.TRUE.equals(state.getData(MobLookLayer.HELMET));
                MobLookLayer.place(earMount, side * (helmet ? 3.5F : 2.9F), helmet ? -8.5F : -7.5F, 0.5F, 0.0F, 0.0F, side * 0.35F);
            }
        };
    }

    private static EntityModel<AvatarRenderState> blazeRodModel(final ModelPart[] rods) {
        Map<String, ModelPart> children = new HashMap<>();

        for (int i = 0; i < rods.length; i++) {
            children.put("rod" + i, rods[i]);
        }

        ModelPart body = new ModelPart(List.of(), children);
        ModelPart root = new ModelPart(List.of(), Map.of("body", body));
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                float t = state.ageInTicks * (Boolean.TRUE.equals(state.getData(MobLookLayer.SHIELD)) ? 2.5F : 1.0F);
                float f = t * (float) Math.PI * -0.1F;

                for (int i = 0; i < 4; i++) {
                    this.ring(rods[i], f, 9.0F, -1.0F + Mth.cos((i * 2 + state.ageInTicks) * 0.25F));
                    f++;
                }

                f = (float) (Math.PI / 4) + t * (float) Math.PI * 0.03F;

                for (int i = 4; i < 8; i++) {
                    this.ring(rods[i], f, 7.5F, 3.5F + Mth.cos((i * 2 + state.ageInTicks) * 0.25F));
                    f++;
                }

                f = 0.47123894F + t * (float) Math.PI * -0.05F;

                for (int i = 8; i < 12; i++) {
                    this.ring(rods[i], f, 6.0F, 8.0F + Mth.cos((i * 1.5F + state.ageInTicks) * 0.5F));
                    f++;
                }
            }

            private void ring(ModelPart rod, float angle, float radius, float y) {
                MobLookLayer.place(rod, Mth.cos(angle) * radius - 0.75F, y, Mth.sin(angle) * radius - 0.75F, 0.0F, 0.0F, 0.0F);
                MobLookLayer.scale(rod, 0.75F);
            }
        };
    }

    private static float lerp(float t, float a, float b) {
        return a + (b - a) * t;
    }

    public static void register() {
        ModelLayerRegistry.registerModelLayer(
            TENDRIL_LEFT_LAYER, () -> headPiece(64, 64, CubeListBuilder.create().texOffs(29, 0).addBox(0.0F, -6.5F, 0.0F, 8.0F, 8.0F, 0.0F))
        );
        ModelLayerRegistry.registerModelLayer(
            TENDRIL_RIGHT_LAYER, () -> headPiece(64, 64, CubeListBuilder.create().texOffs(26, 16).addBox(-8.0F, -6.5F, 0.0F, 8.0F, 8.0F, 0.0F))
        );
        ModelLayerRegistry.registerModelLayer(SWIRL_LAYER, MobLookLayer::swirlMesh);
        ModelLayerRegistry.registerModelLayer(SPIKES_LAYER, MobLookLayer::spikesMesh);
        ModelLayerRegistry.registerModelLayer(GHAST_CLOUD_LAYER, MobLookLayer::ghastCloudMesh);
        ModelLayerRegistry.registerModelLayer(QUIVER_LAYER, MobLookLayer::quiverMesh);
        ModelLayerRegistry.registerModelLayer(QUIVER_ARROW_LAYER, MobLookLayer::quiverArrowMesh);
        ModelLayerRegistry.registerModelLayer(
            VEX_EYES_LAYER, () -> headPiece(16, 8, CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.6F, 8.0F, 8.0F, 0.0F))
        );
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof AvatarRenderer) {
                helper.register(new MobLookLayer((AvatarRenderer)entityRenderer, context));
            }
        });
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(MobCraft.id("look_" + name), "main");
    }

    private static LayerDefinition headPiece(int w, int h, CubeListBuilder cubes) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition head = mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        head.addOrReplaceChild("mobcraft_look_piece", cubes, PartPose.ZERO);
        return LayerDefinition.create(mesh, w, h);
    }

    private static LayerDefinition swirlMesh() {
        CubeDeformation size = new CubeDeformation(0.75F);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, size), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, size), PartPose.ZERO);
        root.addOrReplaceChild(
            "right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, size), PartPose.offset(-5.0F, 2.0F, 0.0F)
        );
        root.addOrReplaceChild(
            "left_arm",
            CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, size),
            PartPose.offset(5.0F, 2.0F, 0.0F)
        );
        root.addOrReplaceChild(
            "right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, size), PartPose.offset(-1.9F, 12.0F, 0.0F)
        );
        root.addOrReplaceChild(
            "left_leg",
            CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, size),
            PartPose.offset(1.9F, 12.0F, 0.0F)
        );
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static LayerDefinition spikesMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);

        for (int i = 0; i < SPIKE_SPOTS.length; i++) {
            float[] s = SPIKE_SPOTS[i];
            body.addOrReplaceChild(
                "spike" + i,
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -9.0F, -1.0F, 2.0F, 9.0F, 2.0F),
                PartPose.offsetAndRotation(s[0], s[1], s[2], s[3], 0.0F, s[4])
            );
        }

        return LayerDefinition.create(mesh, 64, 64);
    }

    private static EntityModel<AvatarRenderState> tendril(ModelPart root, final int side) {
        final ModelPart piece = root.getChild("head").getChild("mobcraft_look_piece");
        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                boolean helmet = Boolean.TRUE.equals(state.getData(MobLookLayer.HELMET));
                piece.x = side * (helmet ? 5.0F : 4.0F);
                piece.y = helmet ? -7.0F : -6.0F;
                piece.xScale = piece.yScale = piece.zScale = helmet ? 1.25F : 1.0F;
                Float shake = (Float)state.getData(MobLookLayer.SHAKE);
                float f = (shake == null ? 0.0F : shake) * Mth.cos(state.ageInTicks * 2.25F) * (float) Math.PI * 0.1F;
                piece.xRot = side * f;
            }
        };
    }

    private static EntityModel<AvatarRenderState> spikeModel(ModelPart root) {
        ModelPart body = root.getChild("body");
        final ModelPart[] parts = new ModelPart[SPIKE_SPOTS.length];

        for (int i = 0; i < parts.length; i++) {
            parts[i] = body.getChild("spike" + i);
        }

        return new EntityModel<AvatarRenderState>(root) {
            public void setupAnim(AvatarRenderState state) {
                Float e = (Float)state.getData(MobLookLayer.SPIKES);
                float out = e == null ? 0.0F : e;

                for (int i = 0; i < parts.length; i++) {
                    float wobble = 1.0F + Mth.cos(state.ageInTicks * 1.5F + i) * 0.04F;
                    parts[i].xScale = parts[i].zScale = 0.6F;
                    parts[i].yScale = 0.6F * out * wobble;
                }
            }
        };
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        String mob = (String)state.getData(MOB);
        boolean phasing = Boolean.TRUE.equals(state.getData(PHASING));
        boolean hidden = Boolean.TRUE.equals(state.getData(REALLY_INVISIBLE)) || state.isInvisible && !phasing;
        if (!hidden && !"shulker".equals(mob)) {
            this.drawShell(poseStack, collector, light, state);
        }

        if (!hidden) {
            this.drawExplosive(poseStack, collector, light, state);
        }

        Float reading = (Float)state.getData(READING);
        if (!hidden && reading != null && reading > 0.0F) {
            Float pages = (Float)state.getData(READING_FLIP);
            Float covers = (Float)state.getData(READING_COVER);
            TomeRenderer.submitInArms(
                reading,
                covers == null ? 0.0F : covers,
                pages == null ? 0.0F : pages,
                state.getData(READING_BURNS) == null ? 0 : (Integer)state.getData(READING_BURNS),
                poseStack,
                collector,
                light
            );
        }

        if (!hidden) {
            MantleRenderer.submit(poseStack, collector, light, state, this.getParentModel());
        }

        if (!hidden && !"elder_guardian".equals(mob)) {
            Float e = (Float)state.getData(SPIKES);
            if (e != null && e > 0.02F) {
                this.draw(this.spikes, true, RenderTypes.armorCutoutNoCull(ELDER_TEXTURE), poseStack, collector, light, state);
            }
        }

        if (mob != null && !hidden) {
            MobParts.submit(mob, this.getParentModel(), poseStack, collector, light, state);
            switch (mob) {
                case "warden":
                    String helmet = (String)state.getData(HelmetUpgradeLayer.UPGRADE);
                    boolean left = "warden_tendril_left".equals(helmet) || "warden_tendrils".equals(helmet);
                    boolean right = "warden_tendril_right".equals(helmet) || "warden_tendrils".equals(helmet);
                    if (helmetHeadPiece(helmet) && !tendrils(helmet)) {
                        right = true;
                        left = true;
                    }

                    float glow = data(state, SHAKE) * (0.8F + 0.2F * Mth.sin(state.ageInTicks * 0.6F));
                    int lit = glowing(light, glow);
                    if (!left) {
                        this.draw(this.tendrilLeft, true, RenderTypes.armorCutoutNoCull(WARDEN_TEXTURE), poseStack, collector, lit, state);
                    }

                    if (!right) {
                        this.draw(this.tendrilRight, true, RenderTypes.armorCutoutNoCull(WARDEN_TEXTURE), poseStack, collector, lit, state);
                    }
                    break;
                case "creeper":
                    if (Boolean.TRUE.equals(state.getData(CHARGED))) {
                        float f = state.ageInTicks * 0.01F;
                        this.draw(this.swirl, false, RenderTypes.energySwirl(SWIRL_TEXTURE, f % 1.0F, f % 1.0F), poseStack, collector, light, state);
                    }
                    break;
                case "ender_dragon":
                    this.draw(this.dragonWings, true, RenderTypes.entityCutout(DRAGON_TEXTURE), poseStack, collector, light, state);
                    break;
                case "bat":
                    this.draw(this.batWings, true, RenderTypes.entityCutoutCull(BAT_TEXTURE), poseStack, collector, light, state);
                    String helmetx = (String)state.getData(HelmetUpgradeLayer.UPGRADE);
                    boolean leftx = "bat_ear_left".equals(helmetx) || "bat_ears".equals(helmetx);
                    boolean rightx = "bat_ear_right".equals(helmetx) || "bat_ears".equals(helmetx);
                    if (helmetHeadPiece(helmetx) && !batEars(helmetx)) {
                        rightx = true;
                        leftx = true;
                    }

                    if (!leftx) {
                        this.draw(this.batEarLeft, true, RenderTypes.armorCutoutNoCull(HelmetUpgradeLayer.BAT_TEXTURE), poseStack, collector, light, state);
                    }

                    if (!rightx) {
                        this.draw(this.batEarRight, true, RenderTypes.armorCutoutNoCull(HelmetUpgradeLayer.BAT_TEXTURE), poseStack, collector, light, state);
                    }
                    break;
                case "blaze":
                    this.draw(this.blazeRods, true, RenderTypes.entityCutout(BLAZE_TEXTURE), poseStack, collector, 15728880, state);
                    break;
                case "rabbit":
                    Integer fur = (Integer)state.getData(FUR);
                    Identifier tex = RABBIT_TEXTURES[fur == null ? 0 : fur];
                    if (!helmetHeadPiece((String)state.getData(HelmetUpgradeLayer.UPGRADE))) {
                        this.draw(this.rabbitEars, true, RenderTypes.entityCutout(tex), poseStack, collector, light, state);
                    }

                    this.draw(this.rabbitTail, true, RenderTypes.entityCutout(tex), poseStack, collector, light, state);
                    break;
                case "vex":
                    boolean charging = Boolean.TRUE.equals(state.getData(CHARGING));
                    this.draw(
                        this.vexWings, true, RenderTypes.entityTranslucent(charging ? VEX_CHARGING_TEXTURE : VEX_TEXTURE), poseStack, collector, light, state
                    );
                    if (charging) {
                        this.draw(this.vexEyes, false, RenderTypes.eyes(VEX_EYES_TEXTURE), poseStack, collector, light, state);
                    }
                    break;
                case "breeze":
                    this.draw(
                        this.breezeWind,
                        true,
                        RenderTypes.breezeWind(BREEZE_WIND_TEXTURE, state.ageInTicks * 0.02F % 1.0F, 0.0F),
                        poseStack,
                        collector,
                        light,
                        state
                    );
                    break;
                case "enderman":
                    float g = data(state, GLOW);
                    if (g > 0.02F) {
                        float f = state.ageInTicks * 0.03F;
                        int v = Math.round(Mth.clamp(g, 0.0F, 1.0F) * 255.0F);
                        this.drawTinted(
                            this.swirl,
                            false,
                            RenderTypes.energySwirl(ENDER_GLOW_TEXTURE, f % 1.0F, f * 0.7F % 1.0F),
                            poseStack,
                            collector,
                            light,
                            state,
                            0xFF000000 | v << 16 | v << 8 | v
                        );
                    }
                    break;
                case "axolotl":
                    if (!helmetHeadPiece((String)state.getData(HelmetUpgradeLayer.UPGRADE))) {
                        this.draw(this.axolotlGills, true, RenderTypes.entityCutout(AXOLOTL_TEXTURE), poseStack, collector, light, state);
                    }
                    break;
                case "shulker":
                    this.drawShell(poseStack, collector, light, state);
                    break;
                case "piglin":
                    if (!helmetHeadPiece((String)state.getData(HelmetUpgradeLayer.UPGRADE))) {
                        this.draw(
                            this.piglinEars,
                            true,
                            RenderTypes.entityCutout(Boolean.TRUE.equals(state.getData(CURSED)) ? ZOMBIFIED_PIGLIN_TEXTURE : PIGLIN_TEXTURE),
                            poseStack,
                            collector,
                            light,
                            state
                        );
                    }
                    break;
                case "wither":
                    this.draw(this.witherHeads, true, RenderTypes.entityCutout(WITHER_TEXTURE), poseStack, collector, light, state);
                    if (Boolean.TRUE.equals(state.getData(WITHER_ARMOR))) {
                        float t = state.ageInTicks;
                        this.drawTinted(
                            this.swirl,
                            false,
                            RenderTypes.energySwirl(WITHER_ARMOR_TEXTURE, Mth.cos(t * 0.02F) * 3.0F % 1.0F, t * 0.01F % 1.0F),
                            poseStack,
                            collector,
                            light,
                            state,
                            -8355712
                        );
                    }
                    break;
                case "ghast":
                    boolean ash = Boolean.TRUE.equals(state.getData(ASH));
                    if (data(state, CLOUD) > 0.01F) {
                        this.draw(
                            this.ghastCloud,
                            true,
                            RenderTypes.entityTranslucent(ash ? GHAST_ASH_CLOUD_TEXTURE : GHAST_CLOUD_TEXTURE),
                            poseStack,
                            collector,
                            glowing(light, ash ? 0.5F : 0.75F),
                            state
                        );
                    }
                    break;
                case "skeleton":
                    this.draw(this.quiver, true, RenderTypes.entityCutout(QUIVER_TEXTURE), poseStack, collector, light, state);
                    int[] arrows = (int[])state.getData(QUIVER_ARROW_COLORS);
                    if (arrows != null && arrows.length > 0) {
                        for (int i = 0; i < 3; i++) {
                            int color = 0xFF000000 | arrows[i % arrows.length];
                            this.drawTinted(this.quiverShafts[i], true, RenderTypes.entityCutout(QUIVER_TEXTURE), poseStack, collector, light, state, -1);
                            this.drawTinted(
                                this.quiverFeathers[i], true, RenderTypes.entityCutoutCull(QUIVER_TEXTURE), poseStack, collector, light, state, color
                            );
                        }
                    }
                    break;
                case "silverfish":
                    this.draw(this.silverfishTail, true, RenderTypes.entityCutout(SILVERFISH_TEXTURE), poseStack, collector, light, state);
                    break;
                case "elder_guardian":
                    Float e = (Float)state.getData(SPIKES);
                    if (e != null && e > 0.02F) {
                        this.draw(this.spikes, true, RenderTypes.armorCutoutNoCull(ELDER_TEXTURE), poseStack, collector, light, state);
                    }
            }
        }
    }

    private void draw(
        EntityModel<AvatarRenderState> piece,
        boolean animated,
        RenderType type,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        int light,
        AvatarRenderState state
    ) {
        ArmorRenderer.submitTransformCopyingModel(
            this.getParentModel(), state, piece, state, animated, collector.order(1), poseStack, type, light, OverlayTexture.NO_OVERLAY, state.outlineColor
        );
    }

    private static int glowing(int light, float glow) {
        int block = light >> 4 & 15;
        int sky = light >> 20 & 15;
        block = Math.max(block, Math.round(Mth.clamp(glow, 0.0F, 1.0F) * 15.0F));
        sky = Math.max(sky, Math.round(Mth.clamp(glow, 0.0F, 1.0F) * 15.0F));
        return sky << 20 | block << 4;
    }

    private void drawExplosive(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state) {
        float g = data(state, EXPLOSIVE);
        if (!(g <= 0.02F)) {
            float f = state.ageInTicks * 0.04F;
            Float since = (Float)state.getData(EXPLOSIVE_HELD);
            float t = since == null ? 0.0F : since;
            float flicker = 0.75F + 0.25F * Mth.sin(t * (0.25F + t * 0.004F));
            int v = Math.round(Mth.clamp(g, 0.0F, 1.0F) * flicker * 255.0F);
            this.drawTinted(
                this.swirl,
                false,
                RenderTypes.energySwirl(EXPLOSIVE_GLOW_TEXTURE, f % 1.0F, f * 0.7F % 1.0F),
                poseStack,
                collector,
                light,
                state,
                0xFF000000 | v << 16 | v << 8 | v
            );
        }
    }

    private void drawTinted(
        EntityModel<AvatarRenderState> piece,
        boolean animated,
        RenderType type,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        int light,
        AvatarRenderState state,
        int color
    ) {
        ModelPart from = this.getParentModel().root();
        ModelPart to = piece.root();

        for (String name : new String[]{"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"}) {
            if (to.hasChild(name)) {
                to.getChild(name).loadPose(from.getChild(name).storePose());
            }
        }

        if (animated) {
            piece.setupAnim(state);
        }

        collector.order(1).submitModel(piece, state, poseStack, type, light, OverlayTexture.NO_OVERLAY, color, null, state.outlineColor);
    }

    private static float earSpring(Avatar entity, float now) {
        float vy = (float)(entity.getY() - entity.yo);
        float[] s = EAR_STATE.computeIfAbsent(entity.getId(), k -> new float[]{0.0F, 0.0F, now});
        float steps = Mth.clamp(now - s[2], 0.0F, 4.0F);
        s[2] = now;
        float target = Mth.clamp(vy * 3.2F, -0.7F, 0.9F);
        int i = 0;

        for (int n = Math.round(steps * 4.0F); i < n; i++) {
            s[1] += (target - s[0]) * 0.09F;
            s[1] *= 0.86F;
            s[0] += s[1];
        }

        if (EAR_STATE.size() > 256) {
            EAR_STATE.clear();
        }

        return s[0];
    }

    public static void extract(Avatar entity, AvatarRenderState state, float partialTicks) {
        String mob = (String)entity.getAttached(MobAttachments.MOB);
        state.setData(MOB, mob);
        SkybreakerClient.extract(entity, state, partialTicks);
        MantleRenderer.extract(entity, state, partialTicks);
        SaddleLayer.extract(entity, state);
        CarriedLayer.extract(entity, state);
        state.setData(HELMET, !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty());
        state.setData(MobParts.CHESTPLATE, !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty());
        state.setData(ThornCrownLayer.WEARING, entity.getItemBySlot(EquipmentSlot.HEAD).is(ThornCrown.ITEM));
        state.setData(REALLY_INVISIBLE, entity.isInvisible());
        Integer shellBits = (Integer)entity.getAttached(MobAttachments.LOOK);
        int shellLook = shellBits == null ? 0 : shellBits;
        state.setData(SHELL, ease(SHELL_STATE, entity.getId(), (shellLook & 1024) != 0, (float)entity.level().getGameTime() + partialTicks, 12.0F, 10.0F));
        state.setData(CRACKED, (shellLook & 2048) != 0);
        float tick = (float)entity.level().getGameTime() + partialTicks;
        boolean charged = (shellLook & 4096) != 0;
        state.setData(EXPLOSIVE, ease(EXPLOSIVE_STATE, entity.getId(), charged, tick, 6.0F, 12.0F));
        if (charged) {
            state.setData(EXPLOSIVE_HELD, tick - EXPLOSIVE_START.computeIfAbsent(entity.getId(), k -> tick));
        } else {
            EXPLOSIVE_START.remove(entity.getId());
        }

        if (EXPLOSIVE_STATE.size() > 256) {
            EXPLOSIVE_STATE.clear();
        }

        float selfFuse = 0.0F;
        if ((shellLook & 8192) != 0) {
            float start = SELF_FUSE_START.computeIfAbsent(entity.getId(), k -> tick);
            selfFuse = Mth.clamp((tick - start) / 30.0F, 0.0F, 1.0F);
        } else {
            SELF_FUSE_START.remove(entity.getId());
        }

        state.setData(FUSE, selfFuse);
        double sx = entity.getX() - entity.xo;
        double sz = entity.getZ() - entity.zo;
        state.setData(SPEED, (float)Math.sqrt(sx * sx + sz * sz));
        state.setData(EAR_JUMP, earSpring(entity, tick));
        float reading = 0.0F;
        float covers = 0.0F;
        float pages = 0.0F;
        if (entity instanceof LivingEntity
            && (TomeRenderer.reading(entity) || entity.getMainHandItem().is(ModItems.STRONGHOLD_TOME) || entity.getOffhandItem().is(ModItems.STRONGHOLD_TOME))) {
            float[] tome = TomeRenderer.step(entity, TomeRenderer.reading(entity));
            reading = TomeRenderer.lift(tome[0]);
            covers = TomeRenderer.cover(tome[0]);
            pages = tome[1];
            ItemStack held = entity.getMainHandItem().is(ModItems.STRONGHOLD_TOME) ? entity.getMainHandItem() : entity.getOffhandItem();
            state.setData(READING_BURNS, StrongholdTome.burns(held));
        }

        state.setData(READING, reading);
        state.setData(READING_COVER, covers);
        state.setData(READING_FLIP, pages);
        state.setData(SPIKES, ease(SPIKE_STATE, entity.getId(), (shellLook & 4) != 0, tick, 3.0F, 5.0F));
        if (mob != null) {
            Integer bits = (Integer)entity.getAttached(MobAttachments.LOOK);
            int look = bits == null ? 0 : bits;
            float now = (float)entity.level().getGameTime() + partialTicks;
            int id = entity.getId();
            float fuse = 0.0F;
            if ((look & 1) != 0) {
                float start = FUSE_START.computeIfAbsent(id, k -> now);
                fuse = Mth.clamp((now - start) / 30.0F, 0.0F, 1.0F);
            } else {
                FUSE_START.remove(id);
            }

            state.setData(FUSE, Math.max(mob.equals("creeper") ? fuse : 0.0F, selfFuse));
            state.setData(CHARGED, mob.equals("creeper") && (look & 2) != 0);
            state.setData(SHAKE, ease(SHAKE_STATE, id, (look & 8) != 0, now, 4.0F, 20.0F));
            state.setData(WINGS_OPEN, ease(WING_STATE, id, (look & 16) != 0 || mob.equals("chicken") && !entity.onGround() && !entity.isInWater(), now, 6.0F, 8.0F));
            state.setData(FULL_WINGS, Boolean.TRUE.equals(entity.getAttached(MobAttachments.DRAGON_WINGS)));
            state.setData(SHIELD, (look & 32) != 0);
            if (WING_STATE.size() > 256) {
                WING_STATE.clear();
            }

            if (mob.equals("ender_dragon") || mob.equals("bat") || mob.equals("vex") || MobParts.winged(mob)) {
                flap(entity, state, id, now, !mob.equals("ender_dragon"));
            }

            Integer curse = (Integer)entity.getAttached(MobAttachments.CURSE_TICKS);
            state.setData(CURSED, curse != null && curse > 0);
            if (mob.equals("rabbit")) {
                Holder<Biome> biome = entity.level().getBiome(entity.blockPosition());
                int fur = !biome.is(Biomes.SNOWY_PLAINS) && !biome.is(Biomes.SNOWY_TAIGA) ? (biome.is(Biomes.DESERT) ? 2 : 0) : 1;
                state.setData(FUR, fur);
            }

            boolean phasing = mob.equals("vex") && (look & 64) != 0;
            state.setData(PHASING, phasing);
            state.setData(CHARGING, mob.equals("vex") && (look & 128) != 0);
            if (phasing && !entity.isInvisible()) {
                state.isInvisible = true;
                state.isInvisibleToPlayer = false;
            }

            state.setData(WHIRL, ease(WHIRL_STATE, id, (look & 256) != 0, now, 4.0F, 12.0F));
            if (WHIRL_STATE.size() > 256) {
                WHIRL_STATE.clear();
            }

            state.setData(GLOW, ease(GLOW_STATE, id, (look & 512) != 0, now, 8.0F, 6.0F));
            if (mob.equals("axolotl")) {
                boolean cursed = curse != null && curse > 0;
                state.setData(WET, ease(WET_STATE, id, !cursed && entity.isInWaterOrRain(), now, 6.0F, 30.0F));
            }

            if (GLOW_STATE.size() > 256) {
                GLOW_STATE.clear();
            }

            if (mob.equals("ghast")) {
                boolean flying = (look & 16) != 0;
                state.setData(CLOUD, ease(CLOUD_STATE, id, flying, now, 8.0F, 8.0F));
                state.setData(ASH, entity.level().dimension() == Level.NETHER);
                ghastWisps(entity, id, flying);
            }

            if (CLOUD_STATE.size() > 256) {
                CLOUD_STATE.clear();
            }

            if (mob.equals("skeleton")) {
                List<Integer> arrows = (List<Integer>)entity.getAttached(MobAttachments.QUIVER);
                state.setData(QUIVER_ARROW_COLORS, arrows == null ? new int[0] : arrows.stream().mapToInt(Integer::intValue).toArray());
                state.setData(QUIVER_SHUT, ease(QUIVER_STATE, id, entity instanceof LivingEntity && entity.isFallFlying(), now, 6.0F, 6.0F));
            }

            if (QUIVER_STATE.size() > 256) {
                QUIVER_STATE.clear();
            }

            if (mob.equals("wither")) {
                witherLook(entity, state, id, now);
                state.setData(WITHER_ARMOR, entity.getHealth() <= entity.getMaxHealth() / 2.0F);
            }

            if (SHELL_STATE.size() > 256) {
                SHELL_STATE.clear();
            }

            if (WET_STATE.size() > 256) {
                WET_STATE.clear();
            }

            if (FUSE_START.size() > 256) {
                FUSE_START.clear();
            }

            if (SPIKE_STATE.size() > 256) {
                SPIKE_STATE.clear();
            }

            if (SHAKE_STATE.size() > 256) {
                SHAKE_STATE.clear();
            }
        }
    }

    private static void ghastWisps(Avatar e, int id, boolean flying) {
        long tick = e.level().getGameTime();
        Long last = WISP_TICK.put(id, tick);
        if (last == null || last != tick) {
            if (WISP_TICK.size() > 256) {
                WISP_TICK.clear();
            }

            Level level = e.level();
            RandomSource r = e.getRandom();
            double vx = e.getX() - e.xo;
            double vy = e.getY() - e.yo;
            double vz = e.getZ() - e.zo;
            boolean moving = vx * vx + vy * vy + vz * vz > 0.002;
            int n = flying ? (moving ? 2 : (r.nextFloat() < 0.5F ? 1 : 0)) : (moving ? 2 : 1);
            float s = e.getScale();
            boolean nether = level.dimension() == Level.NETHER;
            SimpleParticleType wisp = nether ? ParticleTypes.LARGE_SMOKE : ParticleTypes.POOF;
            if (nether && flying) {
                for (int i = 0; i < 4; i++) {
                    double angle = r.nextDouble() * Math.PI * 2.0;
                    double radius = Math.sqrt(r.nextDouble()) * 0.85 * s;
                    level.addParticle(
                        r.nextFloat() < 0.35F ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH,
                        e.getX() + Math.cos(angle) * radius,
                        e.getY() - 0.3 * s,
                        e.getZ() + Math.sin(angle) * radius,
                        0.0,
                        -0.05,
                        0.0
                    );
                }
            }

            for (int i = 0; i < n; i++) {
                double angle = r.nextDouble() * Math.PI * 2.0;
                double ox = Math.cos(angle);
                double oz = Math.sin(angle);
                double x;
                double y;
                double z;
                if (flying) {
                    double radius = (0.6 + r.nextDouble() * 0.35) * s;
                    x = e.getX() + ox * radius;
                    y = e.getY() - (0.15 + r.nextDouble() * 0.15) * s;
                    z = e.getZ() + oz * radius;
                } else {
                    double radius = e.getBbWidth() * 0.65;
                    x = e.getX() + ox * radius;
                    y = e.getY() + (0.1 + r.nextDouble() * 0.85) * e.getBbHeight();
                    z = e.getZ() + oz * radius;
                }

                level.addParticle(wisp, x, y, z, ox * 0.02 - vx * 0.4, (flying ? -0.02 : 0.01) - vy * 0.3, oz * 0.02 - vz * 0.4);
            }
        }
    }

    private static void witherLook(Avatar entity, AvatarRenderState state, int id, float now) {
        List<LivingEntity> near = entity.level()
            .getEntitiesOfClass(
                LivingEntity.class,
                entity.getBoundingBox().inflate(20.0),
                e -> e != entity && e.isAlive() && !e.isSpectator() && !e.isInvisible() && (e instanceof Player || e instanceof Enemy)
            );
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(entity)));
        float[] s = WITHER_HEADS.computeIfAbsent(id, kx -> new float[]{0.0F, 0.0F, 0.0F, 0.0F, now});
        float dt = Mth.clamp(now - s[4], 0.0F, 5.0F);
        s[4] = now;
        float k = 1.0F - (float)Math.exp(-dt * 0.25F);
        double eyeY = entity.getY() + entity.getBbHeight() * 0.8;

        for (int side = 0; side < 2; side++) {
            LivingEntity target = near.isEmpty() ? null : near.get(Math.min(side, near.size() - 1));
            float yaw;
            float pitch;
            if (target != null) {
                double dx = target.getX() - entity.getX();
                double dz = target.getZ() - entity.getZ();
                double dy = target.getEyeY() - eyeY;
                float worldYaw = (float)(Mth.atan2(dz, dx) * 180.0F / (float)Math.PI) - 90.0F;
                yaw = Mth.clamp(Mth.wrapDegrees(worldYaw - state.bodyRot), -110.0F, 110.0F);
                pitch = Mth.clamp((float)(-(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0F / (float)Math.PI)), -60.0F, 60.0F);
            } else {
                yaw = (side == 0 ? 30.0F : -30.0F) + Mth.sin(now * 0.04F + side * 2.0F) * 25.0F;
                pitch = Mth.sin(now * 0.03F + side) * 10.0F;
            }

            s[side * 2] = s[side * 2] + (yaw - s[side * 2]) * k;
            s[side * 2 + 1] = s[side * 2 + 1] + (pitch - s[side * 2 + 1]) * k;
        }

        state.setData(WITHER_LOOK, new float[]{s[0], s[1], s[2], s[3]});
        if (WITHER_HEADS.size() > 256) {
            WITHER_HEADS.clear();
        }
    }

    private static void flap(Avatar entity, AvatarRenderState state, int id, float now, boolean bat) {
        MobLookLayer.Flap f = FLAPS.computeIfAbsent(id, kx -> new MobLookLayer.Flap());
        float dt = Float.isNaN(f.last) ? 0.0F : Mth.clamp(now - f.last, 0.0F, 5.0F);
        f.last = now;
        double vx = entity.getX() - entity.xo;
        double vy = entity.getY() - entity.yo;
        double vz = entity.getZ() - entity.zo;
        // 0 hovering, 1 at a sprint, a bit more when faster still.
        float fast = Mth.clamp((float)Math.sqrt(vx * vx + vy * vy + vz * vz) / 0.6F, 0.0F, 1.4F);
        float climb = Mth.clamp((float)vy / 0.25F, -1.0F, 1.0F);
        // The faster you go, the faster the wings beat, in shorter strokes. Going down they mostly glide.
        float wantAmp = lerp(fast, 1.0F, 0.75F) + Math.max(0.0F, climb) * 0.3F;
        float wantRate = lerp(fast, 0.03F, 0.085F) + Math.max(0.0F, climb) * 0.02F;
        if (climb < -0.15F) {
            wantAmp = 0.15F + fast * 0.15F;
            wantRate *= 0.5F;
        }

        if (bat) {
            wantRate *= 3.0F;
        }

        float k = 1.0F - (float)Math.exp(-dt * 0.12F);
        f.amp = f.amp + (wantAmp - f.amp) * k;
        f.rate = f.rate + (wantRate - f.rate) * k;
        f.phase = (f.phase + dt * f.rate) % 1.0F;
        float v = stroke(f.phase);
        state.setData(FLAP_UP, v * f.amp);
        state.setData(FLAP_TIP, (stroke(f.phase - 0.12F) - v) * 0.7F * f.amp);
        state.setData(FLAP_SWEEP, Mth.sin(f.phase * (float) (Math.PI * 2)) * 0.25F * f.amp);
        state.setData(FLAP_TWIST, v * 0.15F * f.amp);
        if (FLAPS.size() > 256) {
            FLAPS.clear();
        }
    }

    private static float stroke(float p) {
        p -= Mth.floor(p);
        return p < 0.4F ? Mth.cos((float) Math.PI * p / 0.4F) : -Mth.cos((float) Math.PI * (p - 0.4F) / 0.6F);
    }

    private static float ease(Map<Integer, float[]> map, int id, boolean on, float now, float up, float down) {
        float[] s = map.get(id);
        if (s == null) {
            if (!on) {
                return 0.0F;
            }

            s = new float[]{1.0F, now, 0.0F};
            map.put(id, s);
        }

        boolean was = s[0] > 0.5F;
        float current = was ? Math.min(1.0F, s[2] + (now - s[1]) / up) : Math.max(0.0F, s[2] - (now - s[1]) / down);
        if (on != was) {
            s[0] = on ? 1.0F : 0.0F;
            s[1] = now;
            s[2] = current;
        }

        if (!on && current <= 0.0F) {
            map.remove(id);
        }

        return current;
    }

    public static void swell(AvatarRenderState state, PoseStack poseStack) {
        Float fuse = (Float)state.getData(FUSE);
        if (fuse != null && !(fuse <= 0.0F)) {
            float f = fuse;
            float g = 1.0F + Mth.sin(f * 100.0F) * f * 0.01F;
            f *= f;
            f *= f;
            float xz = (1.0F + f * 0.4F) * g;
            float y = (1.0F + f * 0.1F) / g;
            poseStack.scale(xz, y, xz);
        }
    }

    public static float whiteFlash(AvatarRenderState state) {
        Float fuse = (Float)state.getData(FUSE);
        if (fuse != null && !(fuse <= 0.0F)) {
            return (int)(fuse * 10.0F) % 2 == 0 ? 0.0F : Mth.clamp(fuse, 0.5F, 1.0F);
        } else {
            return -1.0F;
        }
    }

    static boolean helmetHeadPiece(String helmet) {
        return tendrils(helmet) || batEars(helmet) || "lucky_paw".equals(helmet) || MobArmor.get(helmet) != null;
    }

    private static boolean tendrils(String helmet) {
        return "warden_tendril_left".equals(helmet) || "warden_tendril_right".equals(helmet) || "warden_tendrils".equals(helmet);
    }

    private static boolean batEars(String helmet) {
        return "bat_ear_left".equals(helmet) || "bat_ear_right".equals(helmet) || "bat_ears".equals(helmet);
    }

    private static final class Flap {
        float phase;
        float last = Float.NaN;
        float amp = 1.0F;
        float rate = 0.045F;
    }
}
