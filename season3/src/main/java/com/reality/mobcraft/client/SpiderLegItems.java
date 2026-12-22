package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.client.SpiderLegs.Brush;
import com.reality.mobcraft.client.SpiderStride.Body;
import com.reality.mobcraft.client.SpiderStride.Leg;
import com.reality.mobcraft.mob.kit.SpiderHarness;
import com.reality.mobcraft.mob.kit.SpiderHarness.Use;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the Spider's legs are holding, with a Weaver's Harness on. An arm holds it out in its claw. A leg
 * that's being walked on has it strapped along the shin instead, so it doesn't stab the floor.
 */
final class SpiderLegItems {

    private static final double SIZE = 0.85;
    private static final BlockDisplayContext DISPLAY = BlockDisplayContext.create();
    private static final int FLAME_TICKS = 4;
    private static BlockModelResolver models;

    private SpiderLegItems() {}

    static void draw(Brush brush, Player player, Leg leg, int index, ItemStack item, Vec3[] points, Body body, BowArms bow, float partial) {
        double s = body.scale();
        Vec3 claw = points[points.length - 1];
        if (bow.aiming) {
            Vec3 toward = bow.direction(body, partial);
            if (bow.holds(index)) aimed(brush, player, item, claw, toward, bow, s, partial);
            else if (bow.carriesArrow(partial)) flat(brush, player, new ItemStack(Items.ARROW), claw, toward, body.right(), -45, SIZE * s);
            return;
        }
        if (item.isEmpty()) return;
        Vec3 knee = points[2];
        Vec3 shin = points[3];
        Use use = SpiderHarness.use(item);
        if (use == Use.LIGHT && item.getItem() instanceof BlockItem block) {
            light(brush, block.getBlock(), leg.arm ? claw : knee, leg, player.tickCount + partial, s);
        } else if (leg.arm && use == Use.BLOCK) {
            flat(brush, player, item, claw.add(body.flatAhead().scale(0.12 * s)), new Vec3(0, 1, 0), body.flatAhead().scale(-1), 0, SIZE * s);
        } else if (item.getItem() instanceof BlockItem) {
            flat(brush, player, item, leg.arm ? claw : knee.lerp(shin, 0.5), new Vec3(0, 1, 0), body.right(), 0, SIZE * 0.7 * s);
        } else if (leg.arm) {
            // Blades point where you look, tilted up a bit.
            Vec3 up = player.getViewVector(partial).add(0, 0.45, 0).normalize();
            flat(brush, player, item, claw.add(up.scale(0.32 * s)), up, body.right().scale(leg.side), use == Use.SHOOT ? 45 : -45, SIZE * s);
        } else {
            flat(brush, player, item, knee.lerp(shin, 0.5).add(leg.knee.scale(0.1 * s)), knee.subtract(shin).normalize(), leg.knee, use == Use.SHOOT ? 45 : -45, SIZE * s);
        }
    }

    /**
     * An item the way it looks in an item frame, turned so up points one way and its front another. Flat
     * ones are drawn corner to corner, and lean says how far to turn them to stand up straight.
     */
    private static void flat(Brush brush, Player player, ItemStack item, Vec3 at, Vec3 up, Vec3 face, float lean, double size) {
        ItemStackRenderState state = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForLiving(state, item, ItemDisplayContext.FIXED, player);
        if (state.isEmpty()) return;
        PoseStack pose = brush.at(at);
        pose.rotate(facing(face, up));
        if (!state.usesBlockLight()) pose.rotateDegrees(Axis.ZP, lean);
        pose.scale((float) size, (float) size, (float) size);
        state.submit(pose, brush.context().submitNodeCollector(), brush.light(), OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** A bow being used, with the string as far back as the other leg has it. Bows are upright, crossbows lie flat. */
    private static void aimed(Brush brush, Player player, ItemStack item, Vec3 claw, Vec3 toward, BowArms bow, double s, float partial) {
        Vec3 side = toward.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 middle = bow.crossbow ? claw : claw.subtract(toward.scale(BowArms.GRIP_OFFSET * s));
        flat(brush, player, pulled(item, bow, bow.picture(partial)), middle, toward, bow.crossbow ? side.cross(toward) : side, 45, BowArms.SIZE * s);
    }

    /** The same bow, showing one of the game's pulling pictures. Bows with a look of their own keep it. */
    private static ItemStack pulled(ItemStack item, BowArms bow, int picture) {
        Identifier normal = Identifier.withDefaultNamespace(bow.crossbow ? "crossbow" : "bow");
        if (picture == 0 || !normal.equals(item.get(DataComponents.ITEM_MODEL))) return item;
        ItemStack shown = item.copy();
        shown.set(DataComponents.ITEM_MODEL, MobCraft.id("leg_" + normal.getPath() + "_" + picture));
        return shown;
    }

    /** The real block, lit. Lanterns hang and swing a little, torches stand up, and the rest are held in the middle. */
    private static void light(Brush brush, Block block, Vec3 at, Leg leg, float time, double s) {
        BlockState state = block.defaultBlockState();
        boolean hangs = state.hasProperty(BlockStateProperties.HANGING);
        if (hangs) state = state.setValue(BlockStateProperties.HANGING, true);
        BlockModelRenderState model = new BlockModelRenderState();
        if (models == null) models = new BlockModelResolver(Minecraft.getInstance().getModelManager());
        models.update(model, state, DISPLAY);
        if (model.isEmpty()) return;
        PoseStack pose = brush.at(at);
        float size = (float) ((hangs ? 0.95 : block instanceof BaseTorchBlock ? 0.9 : 0.42) * s);
        if (hangs) {
            pose.rotateDegrees(Axis.XP, (float) Math.clamp(-leg.speed.z * 90, -35, 35) + Mth.sin(time * 0.11f) * 4);
            pose.rotateDegrees(Axis.ZP, (float) Math.clamp(leg.speed.x * 90, -35, 35) + Mth.cos(time * 0.09f) * 4);
        }
        pose.scale(size, size, size);
        pose.translate(-0.5, hangs ? -1 : block instanceof BaseTorchBlock ? -0.1 : -0.5, -0.5);
        model.submit(pose, brush.context().submitNodeCollector(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** Torches in a claw burn like ones on the ground, with short flames that move along with it. Called every tick. */
    static void burn(Player player, Leg leg, ItemStack item, Vec3 pace) {
        if (!leg.arm || player.tickCount % FLAME_TICKS != 0) return;
        if (!(item.getItem() instanceof BlockItem block) || !(block.getBlock() instanceof BaseTorchBlock)) return;
        ParticleOptions flame = item.is(Items.SOUL_TORCH) ? ParticleTypes.SOUL_FIRE_FLAME : item.is(Items.COPPER_TORCH) ? ParticleTypes.COPPER_FIRE_FLAME
                : item.is(Items.REDSTONE_TORCH) ? DustParticleOptions.REDSTONE : ParticleTypes.FLAME;
        double top = leg.foot.y + 0.62 * 0.9 * player.getScale();
        Particle burning = Minecraft.getInstance().particleEngine.createParticle(flame, leg.foot.x, top, leg.foot.z, pace.x, pace.y, pace.z);
        if (burning != null) burning.setLifetime(FLAME_TICKS * 2);
        if (player.getRandom().nextInt(3) == 0 && flame != DustParticleOptions.REDSTONE) player.level().addParticle(ParticleTypes.SMOKE, leg.foot.x, top, leg.foot.z, 0, 0, 0);
    }

    /** Turns +Y to up and +Z as near to face as it can. */
    private static Quaternionf facing(Vec3 face, Vec3 up) {
        Vector3f y = up.normalize().toVector3f();
        Vector3f x = new Vector3f(y).cross(face.toVector3f());
        if (x.lengthSquared() < 1.0E-5f) x = new Vector3f(y).cross(0.31f, 0.2f, 0.93f);
        x.normalize();
        Vector3f z = new Vector3f(x).cross(y);
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
    }
}
