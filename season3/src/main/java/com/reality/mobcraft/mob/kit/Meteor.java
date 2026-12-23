package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.GroundFx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Magma Cube's ultimate, in five parts:
 *
 *   MELT     the ground cracks open under you while you swell up, and a ring of fire marks where you'll land
 *   RISE     you burst out of it, 8 blocks wide, and climb over the spot you were looking at
 *   HANG     a moment at the top with your shell wide open. This is everyone's last chance to run
 *   FALL     you shut and drop like a stone, trailing fire
 *   LANDED   the hit, spikes of magma running outward, and you cool down back into a person
 *
 * Your own game moves you (client.MeteorClient), so it's smooth, and the parts are timed here. Under a low roof, like
 * in the Nether, it climbs only as high as there's room for.
 */
public final class Meteor {

    public static final int MELT = 1, RISE = 2, HANG = 3, FALL = 4, LANDED = 5;

    /** On whoever is doing it, for every game to see. */
    public record Flight(int phase, Vec3 top, Vec3 target) {
        public static final StreamCodec<ByteBuf, Flight> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Flight::phase, Vec3.STREAM_CODEC, Flight::top, Vec3.STREAM_CODEC, Flight::target, Flight::new);

        Flight to(int phase) {
            return new Flight(phase, top, target);
        }
    }

    private static final double AIM_RANGE = 40;
    private static final double[] HEIGHTS = {22, 16, 11, 7};
    private static final double INNER = 3.5, OUTER = 8;
    private static final float INNER_DAMAGE = 5, OUTER_DAMAGE = 3; // hearts
    private static final int BURN = 5;                  // seconds
    private static final int MELT_TICKS = 26, RISE_MAX = 34, HANG_TICKS = 16, FALL_MAX = 60, LANDED_TICKS = 22;
    private static final int GIANT = 80, SETTLED = 55;  // tenths of a block
    private static final double PULL_BACK = 16;         // extra blocks between the camera and a giant

    private static final class State {
        final ServerLevel level;
        Flight flight;
        int age;

        State(ServerLevel level, Flight flight) {
            this.level = level;
            this.flight = flight;
        }
    }

    private static final Map<UUID, State> FLYING = new HashMap<>();

    private Meteor() {}

    static boolean flying(ServerPlayer cube) {
        return FLYING.containsKey(cube.getUUID());
    }

    static void start(ServerPlayer cube) {
        Flight flight = plan(cube);
        FLYING.put(cube.getUUID(), new State(cube.level(), flight));
        cube.setAttached(MobAttachments.METEOR, flight);
        cube.stopRiding();
        cube.ejectPassengers();
        camera(cube, true);
        MagmaCubeKit.shape(cube, 14, MagmaCubeKit.OPEN);
        GroundFx.cracks(cube, cube.position(), 8, 6, 90);
        GroundFx.cracks(cube, flight.target(), 7, OUTER, 130);
        Fx.sound(cube, SoundEvents.WARDEN_EMERGE, 2, 0.6f);
        Fx.sound(cube, SoundEvents.LAVA_AMBIENT, 3, 0.5f);
    }

    /** Where it lands and how high it goes: the spot being looked at if there's a clear way there, or else straight up and down. */
    private static Flight plan(ServerPlayer cube) {
        Vec3 from = cube.position();
        Vec3 eye = cube.getEyePosition();
        Vec3 seen = clip(cube, eye, eye.add(cube.getLookAngle().scale(AIM_RANGE))).getLocation();
        BlockHitResult floor = clip(cube, seen.add(0, 0.5, 0).subtract(cube.getLookAngle().scale(0.3)), seen.add(0, -AIM_RANGE, 0));
        if (floor.getType() != HitResult.Type.MISS) {
            Vec3 target = floor.getLocation();
            for (double height : HEIGHTS) {
                Vec3 top = new Vec3(target.x, Math.max(target.y, from.y) + height, target.z);
                if (clear(cube, from.add(0, 1, 0), top) && clear(cube, target.add(0, 0.3, 0), top)) return new Flight(MELT, top, target);
            }
        }
        Vec3 roof = clip(cube, eye, from.add(0, HEIGHTS[0], 0)).getLocation();
        return new Flight(MELT, new Vec3(from.x, Math.max(from.y + 1, roof.y - 2.5), from.z), from);
    }

    private static BlockHitResult clip(ServerPlayer cube, Vec3 from, Vec3 to) {
        return cube.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, cube));
    }

    private static boolean clear(ServerPlayer cube, Vec3 from, Vec3 to) {
        return cube.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, cube)).getType() == HitResult.Type.MISS;
    }

    static void tick(ServerPlayer cube) {
        State state = FLYING.get(cube.getUUID());
        if (state == null) return;
        if (!cube.isAlive() || cube.level() != state.level || PlayerMob.isCursed(cube) || cube.isSpectator()) {
            stop(cube);
            return;
        }
        state.age++;
        cube.resetFallDistance();
        AntiCheat.exempt(cube, 40);
        cube.connection.resetFlyingTicks();
        Vec3 target = state.flight.target();
        if (state.flight.phase() < LANDED) mark(state.level, target, state.age);
        switch (state.flight.phase()) {
            case MELT -> melt(cube, state);
            case RISE -> {
                trail(state.level, cube.position().add(0, 1.5, 0), 1);
                if (state.age >= RISE_MAX || cube.position().distanceTo(state.flight.top()) < 1.5) {
                    next(cube, state, HANG);
                    MagmaCubeKit.shape(cube, GIANT, MagmaCubeKit.OPEN);
                    Fx.sound(cube, SoundEvents.RAVAGER_ROAR, 4, 0.5f);
                    Fx.sound(cube, SoundEvents.BLAZE_AMBIENT, 4, 0.5f);
                }
            }
            case HANG -> {
                GroundFx.far(state.level, ParticleTypes.LAVA, cube.position().add(0, 4, 0), 5, 2.4, 0);
                GroundFx.far(state.level, ParticleTypes.FLAME, cube.position().add(0, 4, 0), 14, 3, 0.02);
                if (state.age >= HANG_TICKS) {
                    next(cube, state, FALL);
                    MagmaCubeKit.shape(cube, GIANT, MagmaCubeKit.SHUT);
                    Fx.soundAt(state.level, target, SoundEvents.ELYTRA_FLYING, 1.5f, 1.6f);
                    Fx.soundAt(state.level, target, SoundEvents.GHAST_SHOOT, 4, 0.5f);
                }
            }
            case FALL -> {
                trail(state.level, cube.position().add(0, 7, 0), 2);
                boolean down = cube.onGround() || cube.isInLava() || cube.isInWater() || cube.getY() <= target.y + 1.3;
                if (state.age > 2 && down || state.age >= FALL_MAX) land(cube, state);
            }
            default -> {
                GroundFx.far(state.level, ParticleTypes.LARGE_SMOKE, cube.position().add(0, 2, 0), 4, 1.8, 0.02);
                if (state.age >= LANDED_TICKS) {
                    Fx.burst(state.level, ParticleTypes.CLOUD, cube.position().add(0, 1.2, 0), 50, 1.2, 0.06);
                    Fx.sound(cube, SoundEvents.LAVA_EXTINGUISH, 1.6f, 0.7f);
                    stop(cube);
                }
            }
        }
    }

    private static void next(ServerPlayer cube, State state, int phase) {
        state.age = 0;
        state.flight = state.flight.to(phase);
        cube.setAttached(MobAttachments.METEOR, state.flight);
    }

    /** Swelling out of the cracks, with embers drawn in from all round. */
    private static void melt(ServerPlayer cube, State state) {
        Vec3 middle = cube.position().add(0, 1.2, 0);
        for (int i = 0; i < 5; i++) {
            Vec3 way = UltimateFx.around(cube.getRandom().nextInt(64), 64, 0.15);
            Vec3 at = middle.add(way.scale(4.5));
            // With a count of 0 the spread is the way it flies instead.
            state.level.sendParticles(ParticleTypes.FLAME, true, true, at.x, at.y, at.z, 0, -way.x, -way.y, -way.z, 0.28);
        }
        if (state.age % 3 == 0) Fx.burst(state.level, ParticleTypes.LAVA, cube.position().add(0, 0.2, 0), 3, 1.6, 0);
        if (state.age == 8) MagmaCubeKit.shape(cube, 26, MagmaCubeKit.OPEN);
        if (state.age == 17) MagmaCubeKit.shape(cube, 42, MagmaCubeKit.OPEN);
        if (state.age % 6 == 0) Fx.sound(cube, SoundEvents.MAGMA_CUBE_SQUISH, 2.5f, 0.4f + state.age * 0.012f);
        if (state.age < MELT_TICKS) return;
        next(cube, state, RISE);
        MagmaCubeKit.shape(cube, GIANT, MagmaCubeKit.SHUT);
        Vec3 feet = cube.position();
        GroundFx.debris(cube, feet, 12, 6);
        for (int i = 0; i < 5; i++) GroundFx.geyser(state.level, feet.add(UltimateFx.around(i, 5, 0).scale(2.6)), 2.6f);
        GroundFx.far(state.level, ParticleTypes.EXPLOSION_EMITTER, feet.add(0, 0.5, 0), 1, 0, 0);
        GroundFx.far(state.level, ParticleTypes.LAVA, feet.add(0, 0.5, 0), 50, 1.5, 0);
        Fx.sound(cube, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6f);
        Fx.sound(cube, SoundEvents.MAGMA_CUBE_JUMP, 4, 0.4f);
    }

    /** The ring of fire on the ground where it's going to land. */
    private static void mark(ServerLevel level, Vec3 target, int age) {
        if (age % 3 != 0) return;
        Vec3 at = target.add(0, 0.15, 0);
        double turn = age * 0.05;
        for (int i = 0; i < 44; i++) {
            double way = Math.PI * 2 * i / 44 + turn;
            GroundFx.far(level, ParticleTypes.FLAME, at.add(Math.cos(way) * OUTER, 0, Math.sin(way) * OUTER), 1, 0, 0);
            if (i % 2 == 0) GroundFx.far(level, ParticleTypes.SMALL_FLAME, at.add(Math.cos(way) * INNER, 0, Math.sin(way) * INNER), 1, 0, 0);
        }
    }

    private static void trail(ServerLevel level, Vec3 at, int much) {
        GroundFx.far(level, ParticleTypes.FLAME, at, 18 * much, 2.2, 0.03);
        GroundFx.far(level, ParticleTypes.LARGE_SMOKE, at, 7 * much, 2.2, 0.01);
        GroundFx.far(level, ParticleTypes.LAVA, at, 2 * much, 2, 0);
        GroundFx.far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, much, 1.6, 0.01);
        for (int i = 0; i < 2 * much; i++) GroundFx.ember(level, at, 2.6);
    }

    private static void land(ServerPlayer cube, State state) {
        next(cube, state, LANDED);
        MagmaCubeKit.shape(cube, SETTLED, MagmaCubeKit.OPEN);
        ServerLevel level = state.level;
        Vec3 at = cube.position();
        for (LivingEntity enemy : UltimateFx.enemiesAround(cube, at, OUTER)) {
            boolean under = enemy.position().distanceTo(at) <= INNER;
            Hit.damage(under ? INNER_DAMAGE : OUTER_DAMAGE).apply(cube, enemy);
            enemy.igniteForSeconds(BURN);
            UltimateFx.throwFrom(enemy, at, under ? 1.3 : 0.9, under ? 0.95 : 0.7);
        }
        GroundFx.debris(cube, at, 20, OUTER + 3);
        for (int ring = 0; ring < 3; ring++) {
            int spikes = 6 + ring * 4, wave = ring;
            double out = 4.2 + ring * 2.2;
            float height = 3.4f - ring * 0.8f;
            UltimateFx.soon(level, 2 + ring * 4, () -> {
                for (int i = 0; i < spikes; i++) GroundFx.geyser(level, at.add(UltimateFx.around(i, spikes, 0).scale(out + (i % 2) * 0.5)), height);
                Fx.soundAt(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 0.9f + wave * 0.15f);
            });
        }
        Fx.shockwave(cube, ParticleTypes.FLAME, OUTER, 7);
        Fx.shockwave(cube, ParticleTypes.CAMPFIRE_COSY_SMOKE, OUTER, 7);
        GroundFx.far(level, ParticleTypes.EXPLOSION_EMITTER, at.add(0, 1, 0), 3, 1.5, 0);
        GroundFx.far(level, ParticleTypes.LAVA, at.add(0, 0.6, 0), 90, 3, 0);
        GroundFx.far(level, ParticleTypes.FLAME, at.add(0, 0.6, 0), 160, 2, 0.28);
        Fx.soundAt(level, at, SoundEvents.GENERIC_EXPLODE.value(), 5, 0.5f);
        Fx.soundAt(level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 4, 0.5f);
        Fx.soundAt(level, at, SoundEvents.DRAGON_FIREBALL_EXPLODE, 3, 0.6f);
    }

    static void stop(ServerPlayer cube) {
        if (FLYING.remove(cube.getUUID()) == null && !cube.hasAttached(MobAttachments.METEOR)) return;
        cube.removeAttached(MobAttachments.METEOR);
        MagmaCubeKit.shape(cube, 0, MagmaCubeKit.SHUT);
        camera(cube, false);
        cube.resetFallDistance();
    }

    private static void camera(ServerPlayer cube, boolean back) {
        KitUtil.modifier(cube, Attributes.CAMERA_DISTANCE, "meteor", PULL_BACK, AttributeModifier.Operation.ADD_VALUE, back);
    }
}
