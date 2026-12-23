package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.MagmaCubeKit;
import com.reality.mobcraft.mob.kit.MagmaCubeKit.Shape;
import com.reality.mobcraft.mob.kit.Meteor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * A Magma Cube player turned into a big cube: the game's own magma cube, with its eight slabs moved by hand. They
 * come apart to show the core, or the top half lifts off like a jaw. It grows, wobbles, spins and stretches on its own.
 */
public final class MagmaShape {

    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/slime/magmacube.png");
    private static final int GLOWING = 15728880;
    private static final float MODEL_WIDTH = 0.5f;     // of the plain model, in blocks
    private static final float GONE = 0.7f;            // shrunk to about this, they're a person again
    private static final int SLABS = 8, LOWER_JAW = 5; // the slab the lower jaw starts at, counted from the top
    static final float GAP = 0.75f;                    // pixels between two slabs when it's wide open
    private static final float JAW_LIFT = 3.6f;
    private static final float CORE_MIDDLE = 20;       // where the core sits in the model

    private static final class Cube {
        float width = GONE, widthBefore = GONE;
        float open, openBefore, jaws, jawsBefore;
        float squish, squishBefore, squishTo;
        float spin, spinBefore;
        int phase;
    }

    /** What the model needs to know for one cube. */
    private static final class Slabs extends EntityRenderState {
        float open, jaws;
    }

    private static final Map<Integer, Cube> CUBES = new HashMap<>();
    private static EntityModel<Slabs> model;

    private MagmaShape() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(MagmaShape::tick);
        LevelExtractionEvents.END_EXTRACTION.register(MagmaShape::hide);
        LevelRenderEvents.COLLECT_SUBMITS.register(MagmaShape::submit);
    }

    private static void tick(Minecraft client) {
        if (client.level == null) {
            CUBES.clear();
            return;
        }
        if (client.isPaused()) return;
        for (Player player : client.level.players()) {
            if (player.hasAttached(MobAttachments.MAGMA_SHAPE)) CUBES.computeIfAbsent(player.getId(), id -> new Cube());
        }
        CUBES.entrySet().removeIf(entry -> !(client.level.getEntity(entry.getKey()) instanceof Player player) || !move(player, entry.getValue()));
    }

    /** False once it has shrunk away. */
    private static boolean move(Player player, Cube cube) {
        Shape shape = player.getAttached(MobAttachments.MAGMA_SHAPE);
        Meteor.Flight flight = player.getAttached(MobAttachments.METEOR);
        int phase = flight == null ? 0 : flight.phase();
        int pose = shape == null ? MagmaCubeKit.SHUT : shape.pose();
        cube.widthBefore = cube.width;
        cube.openBefore = cube.open;
        cube.jawsBefore = cube.jaws;
        cube.squishBefore = cube.squish;
        cube.spinBefore = cube.spin;

        cube.width += ((shape == null ? 0 : shape.width() / 10f) - cube.width) * (shape == null ? 0.4f : phase == Meteor.MELT ? 0.12f : 0.3f);
        if (shape == null && cube.width < GONE) return false;
        cube.open += ((pose == MagmaCubeKit.OPEN ? 1 : 0) - cube.open) * 0.3f;
        // A jaw opens slowly and slams.
        cube.jaws += ((pose == MagmaCubeKit.JAWS ? 1 : 0) - cube.jaws) * (pose == MagmaCubeKit.JAWS ? 0.3f : 0.85f);

        if (phase != cube.phase) {
            if (phase == Meteor.RISE) cube.squishTo = 1.2f;
            if (phase == Meteor.LANDED) cube.squishTo = -1.3f;
            cube.phase = phase;
        }
        float falling = phase == Meteor.FALL ? 0.7f : 0;
        float shiver = phase == Meteor.MELT ? 0.16f * Mth.sin(player.tickCount * 1.9f) : 0.06f * Mth.sin(player.tickCount * 0.4f);
        cube.squish += (cube.squishTo + falling + shiver - cube.squish) * 0.45f;
        cube.squishTo *= 0.75f;

        if (phase == Meteor.RISE) {
            cube.spin += 21;
        } else if (cube.spin != 0) {
            // Round to face front again.
            float left = Mth.positiveModulo(-cube.spin, 360);
            if (left < 0.5f) cube.spin = cube.spinBefore = 0;
            else cube.spin += left * 0.3f;
        }
        return true;
    }

    /** The person isn't drawn while they're a cube. */
    private static void hide(LevelExtractionContext context) {
        if (!CUBES.isEmpty()) context.levelState().entityRenderStates.removeIf(state -> state instanceof AvatarRenderState avatar && CUBES.containsKey(avatar.id));
    }

    private static void submit(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || CUBES.isEmpty()) return;
        if (model == null) model = bake(client);
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = client.gameRenderer.mainCamera().position();
        for (Map.Entry<Integer, Cube> entry : CUBES.entrySet()) {
            if (!(client.level.getEntity(entry.getKey()) instanceof Player player) || player.isInvisible()) continue;
            if (player == client.getCameraEntity() && client.options.getCameraType().isFirstPerson()) continue;
            draw(context, player, entry.getValue(), camera, partial);
        }
    }

    private static void draw(LevelRenderContext context, Player player, Cube cube, Vec3 camera, float partial) {
        Vec3 feet = player.getPosition(partial);
        float squash = 1 / (Mth.lerp(partial, cube.squishBefore, cube.squish) * 0.4f + 1);
        float size = Mth.lerp(partial, cube.widthBefore, cube.width) / MODEL_WIDTH;
        int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(player.hurtTime > 0));
        Slabs slabs = new Slabs();
        slabs.open = Mth.lerp(partial, cube.openBefore, cube.open);
        slabs.jaws = Mth.lerp(partial, cube.jawsBefore, cube.jaws);
        PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(feet.x - camera.x, feet.y - camera.y, feet.z - camera.z);
        pose.rotateDegrees(Axis.YP, 180 - Mth.rotLerp(partial, player.yHeadRotO, player.yHeadRot) + Mth.lerp(partial, cube.spinBefore, cube.spin));
        pose.scale(-squash * size, -size / squash, squash * size);
        pose.translate(0, -1.501, 0);                  // the models hang down from here
        context.submitNodeCollector().submitModel(model, slabs, pose, RenderTypes.entityCutout(TEXTURE), GLOWING, overlay, 0);
        pose.popPose();
    }

    private static EntityModel<Slabs> bake(Minecraft client) {
        ModelPart root = client.getEntityModels().bakeLayer(ModelLayers.MAGMA_CUBE);
        ModelPart core = root.getChild("inside_cube");
        ModelPart[] slabs = new ModelPart[SLABS];
        for (int i = 0; i < SLABS; i++) slabs[i] = root.getChild("cube" + i);
        return new EntityModel<>(root) {
            @Override
            public void setupAnim(Slabs state) {
                // Down is positive. The lowest slab stays on the ground and the rest lift off it.
                for (int i = 0; i < SLABS; i++) {
                    slabs[i].y = (i - (SLABS - 1)) * GAP * state.open - (i < LOWER_JAW ? JAW_LIFT * state.jaws : 0);
                }
                float grown = 1 + 0.7f * state.open, taller = 1 + 1.7f * state.open;
                core.visible = state.jaws < 0.1f; // the mouth has to have room for someone
                core.xScale = core.zScale = grown;
                core.yScale = taller;
                core.y = CORE_MIDDLE * (1 - taller) - (SLABS - 1) / 2f * GAP * state.open;
            }
        };
    }
}
