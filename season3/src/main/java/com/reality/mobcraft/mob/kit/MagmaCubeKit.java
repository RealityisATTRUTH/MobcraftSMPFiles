package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.GroundFx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Move;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Magma Cube. Its own mob, not a Slime in the Nether.
 *
 *   Lava Leap   a long jump, even out of lava, that burns whoever is near where it lands
 *   Chomp       it swells into a big cube round an enemy, holds them in its open mouth, then slams it shut
 *   Meteor      the ultimate, in a file of its own
 *
 * Fire and lava don't touch it (ride.LavaWalk) and it swims in lava as if it were water (LavaSwimMixin). While it's
 * a big cube, client.MagmaShape draws it in place of the player.
 */
public final class MagmaCubeKit {

    /** How the cube holds itself: its slabs together, apart with the core showing, or the top half lifted off like a jaw. */
    public static final int SHUT = 0, OPEN = 1, JAWS = 2;

    /** On a Magma Cube that's turned into a big cube. width is in tenths of a block. */
    public record Shape(int width, int pose) {
        public static final StreamCodec<ByteBuf, Shape> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Shape::width, ByteBufCodecs.VAR_INT, Shape::pose, Shape::new);
    }

    private static final double LEAP_FORWARD = 1.15, LEAP_UP = 0.85;
    private static final double LEAP_FORWARD_LAVA = 1.2, LEAP_UP_LAVA = 0.8;
    /** Out of lava it keeps pushing until it's clear, for at least this many ticks and at most this many. */
    private static final int PUSH_LEAST = 3, PUSH_MOST = 10;
    private static final double LAND_RADIUS = 3;
    private static final int LAND_BURN = 3;             // seconds
    private static final int LEAP_GIVE_UP = 100;        // ticks

    private static final double BITE_RANGE = 4;
    private static final float BITE = 2.5f;             // hearts
    private static final int BITE_BURN = 5;             // seconds
    private static final int MOUTH_WIDTH = 30;          // tenths of a block
    private static final int GRAB = 5, SNAP = 12, SPIT = 16, DONE = 19; // ticks after the key

    private static final float COLD_DAMAGE = 3;

    private static final class Bite {
        final LivingEntity target;
        final boolean fits;
        int age;
        boolean held;

        Bite(LivingEntity target, boolean fits) {
            this.target = target;
            this.fits = fits;
        }
    }

    private static final class Leap {
        boolean fromLava;
        int age;

        Leap(boolean fromLava) {
            this.fromLava = fromLava;
        }
    }

    private static final Map<UUID, Leap> LEAPS = new HashMap<>();
    private static final Map<UUID, Bite> BITES = new HashMap<>();

    private MagmaCubeKit() {}

    public static SimpleKit magmaCube() {
        return SimpleKit.of("magma_cube")
                .allies(EntityTypes.MAGMA_CUBE, EntityTypes.SLIME, EntityTypes.SULFUR_CUBE)
                .passive(MobEffects.FIRE_RESISTANCE, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.BASALT_DELTAS))
                .incoming((p, source, amount) -> source.is(DamageTypes.FREEZE) ? amount * COLD_DAMAGE : amount)
                .block((p, source, amount) -> source.is(DamageTypes.FALL))
                .onTick(MagmaCubeKit::tick)
                .onRemove(MagmaCubeKit::forget)
                .ability(new Move("lava_leap", "Lava Leap", 15, 6, MagmaCubeKit::leap)
                        .only(p -> !busy(p), "Not while you're this big."))
                .ability(new Move("chomp", "Chomp", 30, 15, MagmaCubeKit::chomp)
                        .needsTarget(BITE_RANGE)
                        .only(p -> !busy(p), "Not while you're this big.")
                        .lostToCurse())
                .ultimate("Meteor", Meteor::start);
    }

    /** 0 turns back into a person. */
    static void shape(ServerPlayer cube, int width, int pose) {
        if (width > 0) cube.setAttached(MobAttachments.MAGMA_SHAPE, new Shape(width, pose));
        else cube.removeAttached(MobAttachments.MAGMA_SHAPE);
    }

    private static boolean busy(ServerPlayer cube) {
        return BITES.containsKey(cube.getUUID()) || Meteor.flying(cube);
    }

    private static void tick(ServerPlayer cube) {
        Leap leap = LEAPS.get(cube.getUUID());
        if (leap != null) flyLeap(cube, leap);
        Bite bite = BITES.get(cube.getUUID());
        if (bite != null) tickBite(cube, bite);
        Meteor.tick(cube);
        ambient(cube);
    }

    /** It drips sparks as it goes, and hisses in the rain. */
    private static void ambient(ServerPlayer cube) {
        if (cube.isInvisible() || cube.isSpectator() || PlayerMob.isCursed(cube)) return;
        if (cube.tickCount % 9 == 0 && cube.getKnownMovement().horizontalDistanceSqr() > 0.005) {
            Fx.burst(cube.level(), ParticleTypes.SMALL_FLAME, cube.position().add(0, 0.1, 0), 2, 0.15, 0.01);
        }
        if (cube.tickCount % 16 == 0 && cube.isInWaterOrRain()) {
            Fx.burst(cube.level(), ParticleTypes.CLOUD, cube.getEyePosition().add(0, 0.4, 0), 3, 0.15, 0.02);
            if (cube.tickCount % 64 == 0) Fx.sound(cube, SoundEvents.LAVA_EXTINGUISH, 0.25f, 1.4f);
        }
    }

    // --- Lava Leap -------------------------------------------------------------------------------

    private static void leap(ServerPlayer cube) {
        boolean lava = cube.isInLava();
        Moves.dash(lava ? LEAP_FORWARD_LAVA : LEAP_FORWARD, lava ? LEAP_UP_LAVA : LEAP_UP).run(cube);
        LEAPS.put(cube.getUUID(), new Leap(lava));
        Vec3 feet = cube.position();
        Fx.burst(cube.level(), ParticleTypes.LAVA, feet.add(0, 0.3, 0), 14, 0.4, 0);
        Fx.burst(cube.level(), ParticleTypes.FLAME, feet.add(0, 0.2, 0), 30, 0.4, 0.08);
        Fx.sound(cube, SoundEvents.MAGMA_CUBE_JUMP, 1.6f, 0.8f);
        Fx.sound(cube, SoundEvents.FIRECHARGE_USE, 1, 0.7f);
    }

    private static void flyLeap(ServerPlayer cube, Leap leap) {
        int age = ++leap.age;
        if (age > LEAP_GIVE_UP || !cube.isAlive()) {
            LEAPS.remove(cube.getUUID());
            return;
        }
        ServerLevel level = cube.level();
        if (age <= PUSH_MOST && cube.isInLava()) leap.fromLava = true; // it may only just have touched it
        if (leap.fromLava && (age <= PUSH_LEAST || age <= PUSH_MOST && cube.isInLava())) Moves.dash(LEAP_FORWARD_LAVA, LEAP_UP_LAVA).run(cube);
        if (age < 6 || !cube.onGround() && !cube.isInLava()) {
            Fx.burst(level, ParticleTypes.FLAME, cube.position().add(0, 0.6, 0), 4, 0.25, 0.01);
            if (age % 2 == 0) Fx.burst(level, ParticleTypes.LARGE_SMOKE, cube.position().add(0, 0.4, 0), 1, 0.1, 0);
            return;
        }
        LEAPS.remove(cube.getUUID());
        Moves.pulse(LAND_RADIUS, (owner, target) -> target.igniteForSeconds(LAND_BURN)).run(cube);
        Fx.shockwave(cube, ParticleTypes.FLAME, LAND_RADIUS, 4);
        GroundFx.cracks(cube, cube.position(), 5, LAND_RADIUS, 40);
        Fx.burst(level, ParticleTypes.LAVA, cube.position().add(0, 0.2, 0), 12, 0.8, 0);
        Fx.sound(cube, SoundEvents.MAGMA_CUBE_SQUISH, 1.6f, 0.6f);
        Fx.sound(cube, SoundEvents.MACE_SMASH_GROUND, 0.8f, 0.7f);
    }

    // --- Chomp -------------------------------------------------------------------------------------

    private static void chomp(ServerPlayer cube) {
        LivingEntity target = Moves.aimedAt(cube, BITE_RANGE);
        if (target == null) return;
        BITES.put(cube.getUUID(), new Bite(target, Engulf.fits(target)));
        shape(cube, MOUTH_WIDTH, JAWS);
        // Right up to them, so the mouth closes round them.
        Vec3 to = target.position().subtract(cube.position());
        cube.setDeltaMovement(to.x * 0.3, 0.22, to.z * 0.3);
        KitUtil.syncMotion(cube);
        Fx.sound(cube, SoundEvents.MAGMA_CUBE_SQUISH, 2, 0.5f);
        Fx.sound(cube, SoundEvents.RAVAGER_ROAR, 1, 1.3f);
    }

    private static void tickBite(ServerPlayer cube, Bite bite) {
        LivingEntity target = bite.target;
        bite.age++;
        boolean gone = target.isRemoved() || !target.isAlive() || target.level() != cube.level() || target.isSpectator();
        if (!cube.isAlive() || PlayerMob.isCursed(cube) || gone && bite.age < SNAP) {
            endBite(cube, bite);
            return;
        }
        ServerLevel level = cube.level();
        Vec3 mouth = cube.position().add(0, 1.3, 0);
        if (bite.age < SNAP) Fx.burst(level, ParticleTypes.FLAME, mouth, 5, 0.8, 0.01);
        switch (bite.age) {
            case GRAB -> {
                if (target.distanceTo(cube) > BITE_RANGE || target.hasAttached(MobAttachments.ENGULFED)) {
                    endBite(cube, bite);
                    KitUtil.actionBar(cube, "They got away.");
                } else if (bite.fits) {
                    bite.held = true;
                    target.stopRiding();
                    target.setAttached(MobAttachments.ENGULFED, new Engulf.Inside(cube.getId(), level.getGameTime()));
                }
            }
            case SNAP -> {
                shape(cube, MOUTH_WIDTH, SHUT);
                release(bite);
                Hit.damage(BITE).then((owner, bitten) -> bitten.igniteForSeconds(BITE_BURN)).apply(cube, target);
                GroundFx.far(level, ParticleTypes.LAVA, mouth, 26, 1.1, 0);
                Fx.burst(level, ParticleTypes.FLAME, mouth, 60, 1.2, 0.1);
                Fx.shockwave(cube, ParticleTypes.FLAME, 3.5, 4);
                Fx.sound(cube, SoundEvents.EVOKER_FANGS_ATTACK, 2, 0.5f);
                Fx.sound(cube, SoundEvents.ANVIL_LAND, 0.7f, 0.5f);
                Fx.sound(cube, SoundEvents.MAGMA_CUBE_SQUISH, 2, 0.6f);
            }
            case SPIT -> {
                if (!gone) {
                    Vec3 way = Moves.flatLook(cube);
                    UltimateFx.throwFrom(target, target.position().subtract(way), 1.1, 0.5);
                }
            }
            case DONE -> endBite(cube, bite);
            default -> {
                if (bite.held && !(target instanceof ServerPlayer)) target.setPos(Engulf.inside(cube, target));
            }
        }
        if (bite.held) target.resetFallDistance();
    }

    private static void release(Bite bite) {
        if (bite.held) bite.target.removeAttached(MobAttachments.ENGULFED);
        bite.held = false;
    }

    private static void endBite(ServerPlayer cube, Bite bite) {
        release(bite);
        BITES.remove(cube.getUUID());
        if (!Meteor.flying(cube)) shape(cube, 0, SHUT);
    }

    /** Back to normal when they lose the mob or leave. */
    private static void forget(ServerPlayer player) {
        LEAPS.remove(player.getUUID());
        Bite bite = BITES.get(player.getUUID());
        if (bite != null) endBite(player, bite);
        Meteor.stop(player);
        shape(player, 0, SHUT);
    }
}
