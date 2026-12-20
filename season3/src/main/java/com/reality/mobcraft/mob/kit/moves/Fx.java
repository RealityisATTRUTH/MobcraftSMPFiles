package com.reality.mobcraft.mob.kit.moves;

import com.reality.mobcraft.mob.kit.UltimateFx;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * The look of an ability: the particles and sounds that make it read on video.
 * Every shared move draws with these, so all mobs share one style.
 *
 *   burst      a puff of particles at one spot
 *   ring       a flat circle of particles round a spot
 *   shockwave  a ring that grows outward over a few ticks, for slams and roars
 *   line       particles along a straight line, for beams and tongues
 *   column     a tall stack of particles, for summons and pillars
 *   sound      a sound everyone nearby hears
 */
public final class Fx {

    private Fx() {}

    public static ParticleOptions block(Block block) {
        return new BlockParticleOption(ParticleTypes.BLOCK, block.defaultBlockState());
    }

    public static ParticleOptions item(Item item) {
        return new ItemParticleOption(ParticleTypes.ITEM, item);
    }

    /** A colored dust particle. rgb is like 0xFF8020. */
    public static ParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(rgb, size);
    }

    public static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void soundAt(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void burst(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    public static void ring(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            level.sendParticles(particle, center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius,
                    1, 0, 0, 0, 0);
        }
    }

    /** A ring that grows from 1 block out to maxRadius, one step a tick, at the player's feet. */
    public static void shockwave(ServerPlayer player, ParticleOptions particle, double maxRadius, int steps) {
        Vec3 center = player.position().add(0, 0.15, 0);
        for (int step = 0; step < steps; step++) {
            double radius = 1 + (maxRadius - 1) * step / Math.max(1, steps - 1);
            int points = (int) Math.max(12, radius * 10);
            if (step == 0) {
                ring(player.level(), particle, center, radius, points);
            } else {
                UltimateFx.later(player, step, p -> ring(p.level(), particle, center, radius, points));
            }
        }
    }

    public static void line(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, double gap) {
        Vec3 path = to.subtract(from);
        double length = path.length();
        if (length < 1.0E-3) return;
        Vec3 step = path.normalize().scale(gap);
        Vec3 at = from;
        for (double done = 0; done <= length; done += gap) {
            level.sendParticles(particle, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            at = at.add(step);
        }
    }

    public static void column(ServerLevel level, ParticleOptions particle, Vec3 base, double height, int count) {
        for (int i = 0; i < count; i++) {
            double y = base.y + height * i / Math.max(1, count - 1);
            level.sendParticles(particle, base.x, y, base.z, 1, 0.15, 0.05, 0.15, 0);
        }
    }

    /** Chest height on a player, scaled for small and large mobs. */
    public static Vec3 chest(ServerPlayer player) {
        return player.position().add(0, player.getBbHeight() * 0.6, 0);
    }
}
