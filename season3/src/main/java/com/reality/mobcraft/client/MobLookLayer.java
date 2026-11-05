package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.item.ArmorUpgrades;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobLook;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartNames;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;

/**
 * Mob parts on players, drawn with the real mobs' own textures, so resource
 * packs change them too. Every player sees them, since everyone has the mod.
 *
 *   Warden          the warden's tendrils on the sides of the head. They shake
 *                   while it senses something, the way a real warden's do.
 *   Creeper         swells and flashes white during the fuse (see the scale and
 *                   white-flash mixins), and the charged-creeper energy swirls
 *                   around it while charged.
 *   Elder Guardian  spikes shoot out of the back and shoulders when it's hit up
 *                   close, then go back in.
 *   Ender Dragon    the dragon's wings on the back, flapping in flight and
 *                   folded on the ground. Full size once she feeds them an elytra.
 *   Bat             the bat's wings on the back and its ears on the head. The
 *                   wings flap in flight and fold up otherwise.
 *   Blaze           the blaze's twelve rods spinning around the body in three
 *                   rings, always lit. They spin faster during Fire Shield and
 *                   the combat phase.
 *
 * The dragon, bat and blaze parts are the vanilla models' own parts, baked from
 * the game's model layers, so they match the real mobs exactly.
 *
 * What each player's mob is doing comes from MobLook, synced from the server.
 * AvatarHelmetMixin copies it into the render state each frame through extract().
 */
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
    // The wingbeat, worked out each frame by flap().
    public static final RenderStateDataKey<Float> FLAP_UP = RenderStateDataKey.create(() -> "mobcraft wing up");
    public static final RenderStateDataKey<Float> FLAP_TIP = RenderStateDataKey.create(() -> "mobcraft wing tip");
    public static final RenderStateDataKey<Float> FLAP_SWEEP = RenderStateDataKey.create(() -> "mobcraft wing sweep");
    public static final RenderStateDataKey<Float> FLAP_TWIST = RenderStateDataKey.create(() -> "mobcraft wing twist");

    private static final Identifier WARDEN_TEXTURE = Identifier.withDefaultNamespace("textures/entity/warden/warden.png");
    private static final Identifier SWIRL_TEXTURE = Identifier.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final Identifier ELDER_TEXTURE = Identifier.withDefaultNamespace("textures/entity/guardian/guardian_elder.png");
    private static final Identifier DRAGON_TEXTURE = Identifier.withDefaultNamespace("textures/entity/enderdragon/dragon.png");
    private static final Identifier BAT_TEXTURE = Identifier.withDefaultNamespace("textures/entity/bat/bat.png");
    private static final Identifier BLAZE_TEXTURE = Identifier.withDefaultNamespace("textures/entity/blaze/blaze.png");

    private static final ModelLayerLocation TENDRIL_LEFT_LAYER = layer("tendril_left");
    private static final ModelLayerLocation TENDRIL_RIGHT_LAYER = layer("tendril_right");
    private static final ModelLayerLocation SWIRL_LAYER = layer("creeper_swirl");
    private static final ModelLayerLocation SPIKES_LAYER = layer("elder_spikes");
    private static final String PIECE = "mobcraft_look_piece";

    /**
     * Elder Guardian spikes on the body, in body pixels: x across, y down from the
     * shoulders, z front (-2) to back (2). Each points out along its tilt.
     * {x, y, z, x tilt, z tilt}
     */
    private static final float[][] SPIKE_SPOTS = {
            {-2.5f, 2.5f, 2f, -1.15f, -0.35f}, {2.5f, 2.5f, 2f, -1.15f, 0.35f},
            {0f, 6.5f, 2f, -1.35f, 0f},
            {-2.5f, 10f, 2f, -1.55f, -0.3f}, {2.5f, 10f, 2f, -1.55f, 0.3f},
            {-3.5f, 0f, 0f, 0f, -0.55f}, {3.5f, 0f, 0f, 0f, 0.55f},
    };
    private static final float SPIKE_SIZE = 0.6f;
    private static final float TENDRIL_SCALE = 1.25f;

    private final EntityModel<AvatarRenderState> tendrilLeft;
    private final EntityModel<AvatarRenderState> tendrilRight;
    private final EntityModel<AvatarRenderState> swirl;
    private final EntityModel<AvatarRenderState> spikes;
    private final EntityModel<AvatarRenderState> dragonWings;
    private final EntityModel<AvatarRenderState> batWings;
    private final EntityModel<AvatarRenderState> batEarLeft;
    private final EntityModel<AvatarRenderState> batEarRight;
    private final EntityModel<AvatarRenderState> blazeRods;

    public MobLookLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
        super(parent);
        tendrilLeft = tendril(context.bakeLayer(TENDRIL_LEFT_LAYER), 1);
        tendrilRight = tendril(context.bakeLayer(TENDRIL_RIGHT_LAYER), -1);
        swirl = new EntityModel<AvatarRenderState>(context.bakeLayer(SWIRL_LAYER)) {};
        spikes = spikeModel(context.bakeLayer(SPIKES_LAYER));
        ModelPart dragon = context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.ENDER_DRAGON).getChild("body");
        dragonWings = dragonWingModel(dragon.getChild("left_wing"), dragon.getChild("right_wing"));
        ModelPart bat = context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.BAT);
        ModelPart batBody = bat.getChild("body"), batHead = bat.getChild("head");
        batWings = batWingModel(batBody.getChild("left_wing"), batBody.getChild("right_wing"));
        batEarLeft = batEarModel(batHead.getChild("left_ear"), 1);
        batEarRight = batEarModel(batHead.getChild("right_ear"), -1);
        ModelPart blaze = context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.BLAZE);
        ModelPart[] rods = new ModelPart[12];
        for (int i = 0; i < rods.length; i++) rods[i] = blaze.getChild("part" + i);
        blazeRods = blazeRodModel(rods);
    }

    // --- Vanilla parts on the player --------------------------------------------------------------

    /** A part to hang vanilla parts from, named like one of the player's parts so it follows that part. */
    private static ModelPart under(String playerPart, Map<String, ModelPart> children) {
        return new ModelPart(java.util.List.of(), Map.of(playerPart, new ModelPart(java.util.List.of(), children)));
    }

    private static ModelPart mount(ModelPart child) {
        return new ModelPart(java.util.List.of(), Map.of("part", child));
    }

    private static void place(ModelPart p, float x, float y, float z, float xRot, float yRot, float zRot) {
        p.x = x; p.y = y; p.z = z;
        p.xRot = xRot; p.yRot = yRot; p.zRot = zRot;
    }

    private static void scale(ModelPart p, float s) {
        p.xScale = p.yScale = p.zScale = s;
    }

    private static float open(AvatarRenderState state) {
        Float f = state.getData(WINGS_OPEN);
        return f == null ? 0f : f;
    }

    /**
     * The dragon's wings, small at first. Feeding them an elytra merges it into them: they
     * grow to an elytra's size, and the elytra itself never shows (WingsLayerMixin).
     *
     * Resting, they hang down the back like a folded elytra: the bone runs down from the
     * shoulder and the skin spreads out to the side, flat against the back, tips splayed a
     * little. In flight they're tipped up and spread, and flap the way the dragon's do.
     */
    private static EntityModel<AvatarRenderState> dragonWingModel(ModelPart left, ModelPart right) {
        ModelPart leftTip = left.getChild("left_wing_tip"), rightTip = right.getChild("right_wing_tip");
        ModelPart leftMount = mount(left), rightMount = mount(right);
        // The lean tips the wings away from the back as they go down, so they clear the body and the arms.
        ModelPart lean = new ModelPart(java.util.List.of(), Map.of("left", leftMount, "right", rightMount));
        ModelPart root = under(PartNames.BODY, Map.of("lean", lean));
        return new EntityModel<AvatarRenderState>(root) {
            @Override
            public void setupAnim(AvatarRenderState state) {
                // With the elytra in them, they're an elytra's size: about 20 pixels long and 10 wide.
                float o = open(state);
                float size = Boolean.TRUE.equals(state.getData(FULL_WINGS)) ? 0.18f : 0.1f;
                float idle = Mth.sin(state.ageInTicks * 0.08f) * 0.04f;
                // The wing bone is thick, so the wings sit a little behind the back, clear of the jacket layer.
                place(lean, 0f, 0f, 3.1f + size * 2f, lerp(o, 0.35f, 0f), 0f, 0f);
                // Resting: turned so the bone points down and the skin out to the side (zRot a quarter
                // turn, less a splay like an elytra's). Flying: tipped up so the skin trails behind.
                float tilt = -Mth.HALF_PI + 0.35f;
                float mx = lerp(o, Mth.HALF_PI, tilt);
                float mz = lerp(o, Mth.HALF_PI - 0.26f + idle, 0f);
                place(leftMount, lerp(o, 0.8f, 1f), lerp(o, 0.5f, 2.5f), 0f, mx, 0f, mz);
                place(rightMount, lerp(o, -0.8f, -1f), lerp(o, 0.5f, 2.5f), 0f, mx, 0f, -mz);
                scale(leftMount, size);
                scale(rightMount, size);
                // In flight, the wingbeat from flap(): up and down, a forward sweep on the downstroke,
                // a twist, and the outer half trailing behind. Raised a little at rest, like a glider.
                float up = data(state, FLAP_UP), tip = data(state, FLAP_TIP), sweep = data(state, FLAP_SWEEP), twist = data(state, FLAP_TWIST);
                float yRot = lerp(o, 0f, 0.25f + up * 0.75f);
                float zRot = lerp(o, 0f, sweep);
                float xRot = lerp(o, 0f, twist);
                place(left, 0f, 0f, 0f, xRot, yRot, zRot);
                place(right, 0f, 0f, 0f, xRot, -yRot, -zRot);
                leftTip.yRot = lerp(o, 0f, tip);
                rightTip.yRot = -lerp(o, 0f, tip);
            }
        };
    }

    /** The bat's wings on the back: they beat in flight and fold back along the body otherwise. */
    private static EntityModel<AvatarRenderState> batWingModel(ModelPart left, ModelPart right) {
        ModelPart leftTip = left.getChild("left_wing_tip"), rightTip = right.getChild("right_wing_tip");
        ModelPart leftMount = mount(left), rightMount = mount(right);
        ModelPart root = under(PartNames.BODY, Map.of("left", leftMount, "right", rightMount));
        return new EntityModel<AvatarRenderState>(root) {
            @Override
            public void setupAnim(AvatarRenderState state) {
                // Just behind the back, clear of the jacket layer.
                place(leftMount, 1.5f, 3f, 2.7f, 0f, 0f, 0f);
                place(rightMount, -1.5f, 3f, 2.7f, 0f, 0f, 0f);
                scale(leftMount, 1.3f);
                scale(rightMount, 1.3f);
                float o = open(state);
                float idle = Mth.sin(state.ageInTicks * 0.1f) * 0.06f;
                float up = data(state, FLAP_UP), tip = data(state, FLAP_TIP);
                // Right wing: positive turns it back. Folded wings tuck back and down, and twitch a little.
                // In flight the wings sweep forward hard on the downstroke and back on the upstroke.
                float yRot = lerp(o, 1.25f + idle, 0.35f - up * 0.8f);
                float tipRot = lerp(o, 1.1f, -tip);
                place(right, 0f, 0f, 0f, 0f, yRot, lerp(o, 0.25f, 0f));
                place(left, 0f, 0f, 0f, 0f, -yRot, -lerp(o, 0.25f, 0f));
                rightTip.yRot = tipRot;
                leftTip.yRot = -tipRot;
            }
        };
    }

    private static float data(AvatarRenderState state, RenderStateDataKey<Float> key) {
        Float v = state.getData(key);
        return v == null ? 0f : v;
    }

    /** One of the bat's ears, on top of the head. side is 1 for the left one. */
    private static EntityModel<AvatarRenderState> batEarModel(ModelPart ear, int side) {
        ModelPart earMount = mount(ear);
        ModelPart root = under(PartNames.HEAD, Map.of("ear", earMount));
        return new EntityModel<AvatarRenderState>(root) {
            @Override
            public void setupAnim(AvatarRenderState state) {
                boolean helmet = Boolean.TRUE.equals(state.getData(HELMET));
                place(earMount, side * 2.2f, helmet ? -9f : -8f, 0f, 0f, 0f, side * 0.2f);
                scale(earMount, 1.6f);
                place(ear, 0f, 0f, 0f, 0f, 0f, 0f);
            }
        };
    }

    /** The blaze's rods, spinning around the body in three rings like BlazeModel, but closer in to fit a player. */
    private static EntityModel<AvatarRenderState> blazeRodModel(ModelPart[] rods) {
        Map<String, ModelPart> children = new HashMap<>();
        for (int i = 0; i < rods.length; i++) children.put("rod" + i, rods[i]);
        ModelPart body = new ModelPart(java.util.List.of(), children);
        ModelPart root = new ModelPart(java.util.List.of(), Map.of(PartNames.BODY, body));
        return new EntityModel<AvatarRenderState>(root) {
            @Override
            public void setupAnim(AvatarRenderState state) {
                float t = state.ageInTicks * (Boolean.TRUE.equals(state.getData(SHIELD)) ? 2.5f : 1f);
                float f = t * Mth.PI * -0.1f;
                for (int i = 0; i < 4; i++) {
                    ring(rods[i], f, 9f, -1f + Mth.cos((i * 2 + state.ageInTicks) * 0.25f));
                    f += Mth.HALF_PI;
                }
                f = Mth.PI / 4f + t * Mth.PI * 0.03f;
                for (int i = 4; i < 8; i++) {
                    ring(rods[i], f, 7.5f, 3.5f + Mth.cos((i * 2 + state.ageInTicks) * 0.25f));
                    f += Mth.HALF_PI;
                }
                f = 0.47123894f + t * Mth.PI * -0.05f;
                for (int i = 8; i < 12; i++) {
                    ring(rods[i], f, 6f, 8f + Mth.cos((i * 1.5f + state.ageInTicks) * 0.5f));
                    f += Mth.HALF_PI;
                }
            }

            private void ring(ModelPart rod, float angle, float radius, float y) {
                // The rod's box starts at its corner, so this centres it on the ring.
                place(rod, Mth.cos(angle) * radius - 0.75f, y, Mth.sin(angle) * radius - 0.75f, 0f, 0f, 0f);
                scale(rod, 0.75f);
            }
        };
    }

    private static float lerp(float t, float a, float b) {
        return a + (b - a) * t;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void register() {
        // warden.png is 128x128, declared as 64x64 like the helmet tendrils. Left at 58,0, right at 52,32.
        ModelLayerRegistry.registerModelLayer(TENDRIL_LEFT_LAYER, () -> headPiece(64, 64,
                CubeListBuilder.create().texOffs(29, 0).addBox(0f, -6.5f, 0f, 8f, 8f, 0f)));
        ModelLayerRegistry.registerModelLayer(TENDRIL_RIGHT_LAYER, () -> headPiece(64, 64,
                CubeListBuilder.create().texOffs(26, 16).addBox(-8f, -6.5f, 0f, 8f, 8f, 0f)));
        ModelLayerRegistry.registerModelLayer(SWIRL_LAYER, MobLookLayer::swirlMesh);
        ModelLayerRegistry.registerModelLayer(SPIKES_LAYER, MobLookLayer::spikesMesh);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof AvatarRenderer) helper.register(new MobLookLayer((AvatarRenderer) entityRenderer, context));
        });
    }

    // --- Meshes -----------------------------------------------------------------------------------

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(MobCraft.id("look_" + name), "main");
    }

    private static LayerDefinition headPiece(int w, int h, CubeListBuilder cubes) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition head = mesh.getRoot().addOrReplaceChild(PartNames.HEAD, CubeListBuilder.create(), PartPose.ZERO);
        head.addOrReplaceChild(PIECE, cubes, PartPose.ZERO);
        return LayerDefinition.create(mesh, w, h);
    }

    /** The whole player, a little bigger, for the energy swirl to cover. Part names match the player's so it follows. */
    private static LayerDefinition swirlMesh() {
        CubeDeformation size = new CubeDeformation(0.75f);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild(PartNames.HEAD, CubeListBuilder.create().texOffs(0, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, size), PartPose.ZERO);
        root.addOrReplaceChild(PartNames.BODY, CubeListBuilder.create().texOffs(16, 16).addBox(-4f, 0f, -2f, 8f, 12f, 4f, size), PartPose.ZERO);
        root.addOrReplaceChild(PartNames.RIGHT_ARM, CubeListBuilder.create().texOffs(40, 16).addBox(-3f, -2f, -2f, 4f, 12f, 4f, size),
                PartPose.offset(-5f, 2f, 0f));
        root.addOrReplaceChild(PartNames.LEFT_ARM, CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1f, -2f, -2f, 4f, 12f, 4f, size),
                PartPose.offset(5f, 2f, 0f));
        root.addOrReplaceChild(PartNames.RIGHT_LEG, CubeListBuilder.create().texOffs(0, 16).addBox(-2f, 0f, -2f, 4f, 12f, 4f, size),
                PartPose.offset(-1.9f, 12f, 0f));
        root.addOrReplaceChild(PartNames.LEFT_LEG, CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2f, 0f, -2f, 4f, 12f, 4f, size),
                PartPose.offset(1.9f, 12f, 0f));
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** The guardian's own spike, from texture 0,0, growing out from its base. */
    private static LayerDefinition spikesMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild(PartNames.BODY, CubeListBuilder.create(), PartPose.ZERO);
        for (int i = 0; i < SPIKE_SPOTS.length; i++) {
            float[] s = SPIKE_SPOTS[i];
            body.addOrReplaceChild("spike" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-1f, -9f, -1f, 2f, 9f, 2f),
                    PartPose.offsetAndRotation(s[0], s[1], s[2], s[3], 0f, s[4]));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** A tendril that wiggles like a real warden's: side is 1 for the left one, -1 for the right. */
    private static EntityModel<AvatarRenderState> tendril(ModelPart root, int side) {
        ModelPart piece = root.getChild(PartNames.HEAD).getChild(PIECE);
        return new EntityModel<AvatarRenderState>(root) {
            @Override
            // Runs after the head's pose is copied from the player, so it must not reset the pose.
            public void setupAnim(AvatarRenderState state) {
                boolean helmet = Boolean.TRUE.equals(state.getData(HELMET));
                // Positions are in head pixels: up is -y and +x is the player's left.
                piece.x = side * (helmet ? 5f : 4f);
                piece.y = helmet ? -7f : -6f;
                piece.xScale = piece.yScale = piece.zScale = helmet ? TENDRIL_SCALE : 1f;
                Float shake = state.getData(SHAKE);
                float f = (shake == null ? 0f : shake) * Mth.cos(state.ageInTicks * 2.25f) * Mth.PI * 0.1f;
                piece.xRot = side * f;
            }
        };
    }

    private static EntityModel<AvatarRenderState> spikeModel(ModelPart root) {
        ModelPart body = root.getChild(PartNames.BODY);
        ModelPart[] parts = new ModelPart[SPIKE_SPOTS.length];
        for (int i = 0; i < parts.length; i++) parts[i] = body.getChild("spike" + i);
        return new EntityModel<AvatarRenderState>(root) {
            @Override
            public void setupAnim(AvatarRenderState state) {
                Float e = state.getData(SPIKES);
                float out = e == null ? 0f : e;
                for (int i = 0; i < parts.length; i++) {
                    // Each spike quivers a little, like the guardian's.
                    float wobble = 1f + Mth.cos(state.ageInTicks * 1.5f + i) * 0.04f;
                    parts[i].xScale = parts[i].zScale = SPIKE_SIZE;
                    parts[i].yScale = SPIKE_SIZE * out * wobble;
                }
            }
        };
    }

    // --- Drawing ------------------------------------------------------------------------------------

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        String mob = state.getData(MOB);
        if (mob == null || state.isInvisible) return;
        switch (mob) {
            case "warden" -> {
                String helmet = state.getData(HelmetUpgradeLayer.UPGRADE);
                boolean left = ArmorUpgrades.TENDRIL_LEFT.equals(helmet) || ArmorUpgrades.TENDRIL_BOTH.equals(helmet);
                boolean right = ArmorUpgrades.TENDRIL_RIGHT.equals(helmet) || ArmorUpgrades.TENDRIL_BOTH.equals(helmet);
                if (!left) draw(tendrilLeft, true, RenderTypes.armorCutoutNoCull(WARDEN_TEXTURE), poseStack, collector, light, state);
                if (!right) draw(tendrilRight, true, RenderTypes.armorCutoutNoCull(WARDEN_TEXTURE), poseStack, collector, light, state);
            }
            case "creeper" -> {
                if (Boolean.TRUE.equals(state.getData(CHARGED))) {
                    float f = state.ageInTicks * 0.01f;
                    draw(swirl, false, RenderTypes.energySwirl(SWIRL_TEXTURE, f % 1f, f % 1f), poseStack, collector, light, state);
                }
            }
            // The dragon's wing skin is one flat face, so both sides of it are drawn.
            case "ender_dragon" -> draw(dragonWings, true, RenderTypes.entityCutout(DRAGON_TEXTURE), poseStack, collector, light, state);
            case "bat" -> {
                // The bat's wings and ears are flat sheets with a different picture on each face, in the same
                // spot. Drawing both at once makes them fight and flicker, so only the face toward you is drawn.
                draw(batWings, true, RenderTypes.entityCutoutCull(BAT_TEXTURE), poseStack, collector, light, state);
                String helmet = state.getData(HelmetUpgradeLayer.UPGRADE);
                boolean left = ArmorUpgrades.EAR_LEFT.equals(helmet) || ArmorUpgrades.EAR_BOTH.equals(helmet);
                boolean right = ArmorUpgrades.EAR_RIGHT.equals(helmet) || ArmorUpgrades.EAR_BOTH.equals(helmet);
                if (!left) draw(batEarLeft, true, RenderTypes.entityCutoutCull(BAT_TEXTURE), poseStack, collector, light, state);
                if (!right) draw(batEarRight, true, RenderTypes.entityCutoutCull(BAT_TEXTURE), poseStack, collector, light, state);
            }
            // Blaze rods are always lit, like the blaze itself.
            case "blaze" -> draw(blazeRods, true, RenderTypes.entityCutout(BLAZE_TEXTURE), poseStack, collector,
                    net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, state);
            case "elder_guardian" -> {
                Float e = state.getData(SPIKES);
                if (e != null && e > 0.02f) draw(spikes, true, RenderTypes.armorCutoutNoCull(ELDER_TEXTURE), poseStack, collector, light, state);
            }
            default -> { }
        }
    }

    /** `animated` runs the piece's own setupAnim after copying the player's pose, for parts that move by themselves. */
    private void draw(EntityModel<AvatarRenderState> piece, boolean animated, net.minecraft.client.renderer.rendertype.RenderType type,
                      PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state) {
        ArmorRenderer.submitTransformCopyingModel(getParentModel(), state, piece, state, animated, collector.order(1),
                poseStack, type, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }

    // --- From the player to the render state ------------------------------------------------------

    /** When each player's creeper fuse started, and when their spikes or tendrils last changed, by entity id. */
    private static final Map<Integer, Float> FUSE_START = new HashMap<>();
    private static final Map<Integer, float[]> SPIKE_STATE = new HashMap<>();   // {on 0 or 1, changed at, extension then}
    private static final Map<Integer, float[]> SHAKE_STATE = new HashMap<>();
    private static final Map<Integer, float[]> WING_STATE = new HashMap<>();

    /** Called by AvatarHelmetMixin for every player drawn. */
    public static void extract(Avatar entity, AvatarRenderState state, float partialTicks) {
        String mob = entity.getAttached(MobAttachments.MOB);
        state.setData(MOB, mob);
        state.setData(HELMET, !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty());
        if (mob == null) return;
        Integer bits = entity.getAttached(MobAttachments.LOOK);
        int look = bits == null ? 0 : bits;
        float now = entity.level().getGameTime() + partialTicks;
        int id = entity.getId();

        float fuse = 0f;
        if ((look & MobLook.FUSING) != 0) {
            float start = FUSE_START.computeIfAbsent(id, k -> now);
            fuse = Mth.clamp((now - start) / 30f, 0f, 1f);
        } else {
            FUSE_START.remove(id);
        }
        state.setData(FUSE, mob.equals("creeper") ? fuse : 0f);
        state.setData(CHARGED, mob.equals("creeper") && (look & MobLook.CHARGED) != 0);
        // Spikes shoot out fast and go back in a little slower. Tendrils settle down slowly, like a warden's.
        state.setData(SPIKES, ease(SPIKE_STATE, id, (look & MobLook.SPIKES) != 0, now, 3f, 5f));
        state.setData(SHAKE, ease(SHAKE_STATE, id, (look & MobLook.SENSING) != 0, now, 4f, 20f));
        state.setData(WINGS_OPEN, ease(WING_STATE, id, (look & MobLook.FLYING) != 0, now, 6f, 8f));
        state.setData(FULL_WINGS, Boolean.TRUE.equals(entity.getAttached(MobAttachments.DRAGON_WINGS)));
        state.setData(SHIELD, (look & MobLook.SHIELD) != 0);
        if (WING_STATE.size() > 256) WING_STATE.clear();
        if (mob.equals("ender_dragon") || mob.equals("bat")) flap(entity, state, id, now, mob.equals("bat"));
        if (FUSE_START.size() > 256) FUSE_START.clear();
        if (SPIKE_STATE.size() > 256) SPIKE_STATE.clear();
        if (SHAKE_STATE.size() > 256) SHAKE_STATE.clear();
    }

    /** Each flying player's wingbeat: where in the beat they are, and how hard and fast they're beating. */
    private static final class Flap {
        float phase, last = Float.NaN, amp = 1f, rate = 0.045f;
    }

    private static final Map<Integer, Flap> FLAPS = new HashMap<>();

    /**
     * A wingbeat that follows how the player is flying, like a real flier's:
     *   hovering    big, slow, full strokes
     *   climbing    harder and faster
     *   fast flight shallower strokes
     *   diving      wings held out, gliding, barely beating
     * The downstroke is quicker than the upstroke, the wing sweeps forward as it comes down,
     * and the outer half trails behind the inner half. Changes ease in over about a second.
     */
    private static void flap(Avatar entity, AvatarRenderState state, int id, float now, boolean bat) {
        Flap f = FLAPS.computeIfAbsent(id, k -> new Flap());
        float dt = Float.isNaN(f.last) ? 0f : Mth.clamp(now - f.last, 0f, 5f);
        f.last = now;
        double vx = entity.getX() - entity.xo, vy = entity.getY() - entity.yo, vz = entity.getZ() - entity.zo;
        float fast = Mth.clamp((float) Math.sqrt(vx * vx + vz * vz) / 0.5f, 0f, 1f);
        float climb = Mth.clamp((float) vy / 0.25f, -1f, 1f);
        float wantAmp, wantRate;
        if (climb < -0.15f) {
            wantAmp = 0.15f;                       // gliding down
            wantRate = 0.02f;
        } else {
            wantAmp = lerp(fast, 1f, 0.6f) + Math.max(0f, climb) * 0.4f;
            wantRate = lerp(fast, 0.045f, 0.035f) + Math.max(0f, climb) * 0.03f;
        }
        if (bat) wantRate *= 3.2f;                 // bats beat much faster
        float k = 1f - (float) Math.exp(-dt * 0.12f);
        f.amp += (wantAmp - f.amp) * k;
        f.rate += (wantRate - f.rate) * k;
        f.phase = (f.phase + dt * f.rate) % 1f;
        float v = stroke(f.phase);
        state.setData(FLAP_UP, v * f.amp);
        state.setData(FLAP_TIP, (stroke(f.phase - 0.12f) - v) * 0.7f * f.amp);
        state.setData(FLAP_SWEEP, Mth.sin(f.phase * Mth.TWO_PI) * 0.25f * f.amp);
        state.setData(FLAP_TWIST, v * 0.15f * f.amp);
        if (FLAPS.size() > 256) FLAPS.clear();
    }

    /** One wingbeat: 1 at the top, -1 at the bottom. Down in the first 40% of the beat, back up in the rest. */
    private static float stroke(float p) {
        p -= Mth.floor(p);
        return p < 0.4f ? Mth.cos(Mth.PI * p / 0.4f) : -Mth.cos(Mth.PI * (p - 0.4f) / 0.6f);
    }

    /** Goes from 0 to 1 over `up` ticks after switching on, and back to 0 over `down` ticks after switching off. */
    private static float ease(Map<Integer, float[]> map, int id, boolean on, float now, float up, float down) {
        float[] s = map.get(id);
        if (s == null) {
            if (!on) return 0f;
            s = new float[]{1f, now, 0f};
            map.put(id, s);
        }
        boolean was = s[0] > 0.5f;
        float current = was ? Math.min(1f, s[2] + (now - s[1]) / up) : Math.max(0f, s[2] - (now - s[1]) / down);
        if (on != was) {
            s[0] = on ? 1f : 0f;
            s[1] = now;
            s[2] = current;
        }
        if (!on && current <= 0f) map.remove(id);
        return current;
    }

    /** A real creeper's swell: wider and a bit taller as the fuse burns, with a shiver. */
    public static void swell(AvatarRenderState state, PoseStack poseStack) {
        Float fuse = state.getData(FUSE);
        if (fuse == null || fuse <= 0f) return;
        float f = fuse;
        float g = 1f + Mth.sin(f * 100f) * f * 0.01f;
        f = f * f;
        f = f * f;
        float xz = (1f + f * 0.4f) * g, y = (1f + f * 0.1f) / g;
        poseStack.scale(xz, y, xz);
    }

    /** A real creeper's white flashing, faster as the fuse burns. */
    public static float whiteFlash(AvatarRenderState state) {
        Float fuse = state.getData(FUSE);
        if (fuse == null || fuse <= 0f) return -1f;
        return (int) (fuse * 10f) % 2 == 0 ? 0f : Mth.clamp(fuse, 0.5f, 1f);
    }
}
