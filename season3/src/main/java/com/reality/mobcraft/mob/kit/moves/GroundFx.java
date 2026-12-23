package com.reality.mobcraft.mob.kit.moves;

import com.mojang.math.Transformation;
import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.UltimateFx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The ground giving way under something big. All of it is Scenery: it looks like blocks, but nothing in the world
 * changes and it's gone again after a while.
 *
 *   cracks    glowing cracks that spread out from a spot
 *   geyser    a spike of magma that bursts out of the ground and sinks back
 *   debris    chunks of the ground thrown up and out
 *   ember     a burning lump that comes off something big in the air and shrinks away to nothing
 *   far       particles that show from far away, for things high up in the air
 */
public final class GroundFx {

    private static final double STEP = 1.15;           // blocks, one piece of a crack
    private static final double TOO_STEEP = 1.3;
    private static final int TOSS_STEP = 4;            // ticks between two points on a chunk's way
    private static final int TOSS_STEPS = 6;

    private GroundFx() {}

    public static void far(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(particle, true, true, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    /** Jagged cracks running outward, a piece every other tick. They get thinner toward the ends. */
    public static void cracks(ServerPlayer player, Vec3 center, int arms, double reach, int ticks) {
        RandomSource random = player.getRandom();
        int pieces = Math.max(1, (int) Math.round(reach / STEP));
        for (int arm = 0; arm < arms; arm++) {
            double way = Math.PI * 2 * arm / arms + (random.nextDouble() - 0.5) * 0.6;
            Vec3 from = center;
            for (int piece = 0; piece < pieces; piece++) {
                way += (random.nextDouble() - 0.5) * 0.9;
                Vec3 start = from;
                double angle = way;
                float width = 0.62f * (1 - 0.7f * piece / pieces);
                from = start.add(Math.sin(angle) * STEP, 0, Math.cos(angle) * STEP);
                UltimateFx.later(player, 1 + piece * 2, p -> {
                    crack(p.level(), start, angle, width, 0.05f, Blocks.MAGMA_BLOCK.defaultBlockState(), ticks);
                    crack(p.level(), start, angle, width * 0.3f, 0.07f, Blocks.SHROOMLIGHT.defaultBlockState(), ticks);
                });
            }
        }
    }

    private static void crack(ServerLevel level, Vec3 start, double way, float width, float height, BlockState block, int ticks) {
        double y = KitUtil.groundY(level, start.x, start.y, start.z);
        if (Double.isNaN(y) || Math.abs(y - start.y) > TOO_STEEP) return;
        // No two at quite the same height, or their tops would flicker.
        Display.BlockDisplay line = display(level, block, new Vec3(start.x, y + level.getRandom().nextDouble() * 0.015, start.z));
        if (line == null) return;
        Quaternionf turn = new Quaternionf().rotateY((float) way);
        line.setTransformation(strip(turn, width, height, 0.02f));
        Scenery.show(level, line, ticks);
        move(level, line, 2, 4, strip(turn, width, height, (float) STEP + width * 0.4f));
        move(level, line, ticks - 12, 10, strip(turn, 0.01f, height, (float) STEP));
    }

    /** Lying flat, starting at the display and running the way it's turned. */
    private static Transformation strip(Quaternionf turn, float width, float height, float length) {
        return new Transformation(turn.transform(new Vector3f(-width / 2, 0, 0)), turn, new Vector3f(width, height, length), null);
    }

    public static void geyser(ServerLevel level, Vec3 near, float height) {
        double y = KitUtil.groundY(level, near.x, near.y, near.z);
        if (Double.isNaN(y)) return;
        Vec3 at = new Vec3(near.x, y - 0.1, near.z);
        RandomSource random = level.getRandom();
        Quaternionf lean = new Quaternionf().rotateXYZ((random.nextFloat() - 0.5f) * 0.5f, random.nextFloat() * 3, (random.nextFloat() - 0.5f) * 0.5f);
        for (int part = 0; part < 2; part++) {
            boolean core = part == 1;
            float width = core ? 0.5f : 0.9f, tall = core ? height * 1.3f : height;
            Display.BlockDisplay spike = display(level, (core ? Blocks.SHROOMLIGHT : Blocks.MAGMA_BLOCK).defaultBlockState(), at);
            if (spike == null) return;
            spike.setTransformation(pillar(lean, width, 0.02f));
            Scenery.show(level, spike, 26);
            move(level, spike, 2, 3, pillar(lean, width, tall));
            move(level, spike, 13, 10, pillar(lean, width * 0.4f, 0.02f));
        }
        far(level, ParticleTypes.LAVA, at.add(0, 0.6, 0), 6, 0.2, 0);
        for (double up = 0.5; up < height * 1.6; up += 0.5) far(level, ParticleTypes.FLAME, at.add(0, up, 0), 3, 0.18, 0.03);
        Fx.soundAt(level, at, net.minecraft.sounds.SoundEvents.LAVA_POP, 2, 0.5f);
    }

    private static Transformation pillar(Quaternionf lean, float width, float height) {
        return new Transformation(lean.transform(new Vector3f(-width / 2, 0, -width / 2)), lean, new Vector3f(width, height, width), null);
    }

    public static void ember(ServerLevel level, Vec3 near, double spread) {
        RandomSource random = level.getRandom();
        Vec3 at = near.add((random.nextDouble() - 0.5) * 2 * spread, (random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * 2 * spread);
        Display.BlockDisplay lump = display(level, (random.nextInt(3) == 0 ? Blocks.MAGMA_BLOCK : Blocks.SHROOMLIGHT).defaultBlockState(), at);
        if (lump == null) return;
        float size = 0.9f + random.nextFloat() * 1.1f;
        float spinX = random.nextFloat() * 3, spinZ = random.nextFloat() * 3;
        int lasts = 12 + random.nextInt(8);
        lump.setTransformation(tossed(0, 0, 0, size, spinX, spinZ, 0));
        Scenery.show(level, lump, lasts + 2);
        move(level, lump, 1, lasts, tossed(0, 0, 0.8, 0.02f, spinX, spinZ, 1));
    }

    /** count pieces of whatever the ground is made of, some of them molten, flying up to reach blocks out. */
    public static void debris(ServerPlayer player, Vec3 center, int count, double reach) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        BlockState ground = level.getBlockState(BlockPos.containing(center.x, center.y - 0.5, center.z));
        if (!ground.isSolidRender()) ground = Blocks.NETHERRACK.defaultBlockState();
        for (int i = 0; i < count; i++) {
            Block molten = i % 3 == 0 ? Blocks.MAGMA_BLOCK : null;
            Display.BlockDisplay chunk = display(level, molten == null ? ground : molten.defaultBlockState(), center.add(0, 0.3, 0));
            if (chunk == null) return;
            if (molten == null) chunk.setBrightnessOverride(null);
            double way = Math.PI * 2 * i / count + random.nextDouble() * 0.4;
            double out = reach * (0.45 + random.nextDouble() * 0.55), high = 2.5 + random.nextDouble() * 3.5;
            float size = 0.45f + random.nextFloat() * 0.7f;
            float spinX = (random.nextFloat() - 0.5f) * 9, spinZ = (random.nextFloat() - 0.5f) * 9;
            chunk.setTransformation(tossed(way, 0, 0, size, spinX, spinZ, 0));
            Scenery.show(level, chunk, 3 + TOSS_STEP * TOSS_STEPS);
            for (int step = 1; step <= TOSS_STEPS; step++) {
                float along = (float) step / TOSS_STEPS;
                // Up and over: highest a little before halfway, and just under the ground at the end.
                double up = high * 4 * along * (1 - along) - 0.8 * along;
                move(level, chunk, 2 + (step - 1) * TOSS_STEP, TOSS_STEP, tossed(way, out * along, up, size, spinX, spinZ, along));
            }
        }
    }

    private static Transformation tossed(double way, double out, double up, float size, float spinX, float spinZ, float along) {
        Quaternionf spin = new Quaternionf().rotateXYZ(spinX * along, 0, spinZ * along);
        Vector3f middle = spin.transform(new Vector3f(-size / 2, -size / 2, -size / 2));
        return new Transformation(middle.add((float) (Math.sin(way) * out), (float) up, (float) (Math.cos(way) * out)), spin, new Vector3f(size, size, size), null);
    }

    // --- Displays ----------------------------------------------------------------------------------

    private static Display.BlockDisplay display(ServerLevel level, BlockState block, Vec3 at) {
        Display.BlockDisplay display = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
        if (display == null) return null;
        display.setBlockState(block);
        display.setBrightnessOverride(Brightness.FULL_BRIGHT);
        display.setPos(at);
        return display;
    }

    /** Glides to a new shape, starting in the given ticks and taking that many to get there. */
    private static void move(ServerLevel level, Display display, int in, int takes, Transformation to) {
        UltimateFx.soon(level, Mth.floor((float) in), () -> {
            if (display.isRemoved()) return;
            display.setTransformationInterpolationDelay(0);
            display.setTransformationInterpolationDuration(takes);
            display.setTransformation(to);
        });
    }
}
