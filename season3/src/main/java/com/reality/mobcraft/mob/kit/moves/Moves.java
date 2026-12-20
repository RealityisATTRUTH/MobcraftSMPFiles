package com.reality.mobcraft.mob.kit.moves;

import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.UltimateFx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The shared building blocks for mob abilities. A new mob's kit is mostly a
 * list of these with its own numbers and look, so the hard parts are written
 * and tested once:
 *
 *   buff        effects on yourself
 *   teamBuff    effects on you and teammates nearby
 *   cleanse     clears bad effects from you and teammates nearby
 *   pulse       hits every enemy around you
 *   ahead       hits every enemy in front of you, for charges and rams
 *   dash        throws you forward and up
 *   volley      throws snowballs or eggs that hit enemies where they land
 *   summon      mobs that fight for you for a while, with RTS orders
 *   heal        hearts back
 *   wall        a short-lived wall of blocks in front of you
 *   cage        a short-lived ring of blocks round you
 *   trail       short-lived blocks left under your feet as you move
 *   reveal      enemies nearby glow
 *   prime       your next melee hit does something extra
 *   guard       the next hit that would kill you is cancelled
 *
 * Each returns a Move.Action, so they chain with and(), and Fx adds the look.
 */
public final class Moves {

    private Moves() {}

    // --- On yourself and your team -----------------------------------------------------

    public static Move.Action buff(Hit.Effect... effects) {
        return player -> {
            for (Hit.Effect effect : effects) effect.give(player);
        };
    }

    public static Move.Action teamBuff(double radius, Hit.Effect... effects) {
        return player -> {
            for (ServerPlayer ally : UltimateFx.allies(player, radius)) {
                for (Hit.Effect effect : effects) effect.give(ally);
            }
        };
    }

    public static Move.Action cleanse(double radius) {
        return player -> {
            for (ServerPlayer ally : UltimateFx.allies(player, radius)) {
                List<MobEffectInstance> bad = new ArrayList<>();
                for (MobEffectInstance instance : ally.getActiveEffects()) {
                    if (instance.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) bad.add(instance);
                }
                for (MobEffectInstance instance : bad) ally.removeEffect(instance.getEffect());
            }
        };
    }

    public static Move.Action heal(float hearts) {
        return player -> player.heal(hearts * 2);
    }

    // --- On enemies --------------------------------------------------------------------

    public static Move.Action pulse(double radius, Hit hit) {
        return player -> {
            for (LivingEntity target : UltimateFx.enemies(player, radius)) hit.apply(player, target);
        };
    }

    /** Enemies up to range blocks in front, within a cone about 70 degrees wide. */
    public static Move.Action ahead(double range, Hit hit) {
        return player -> {
            Vec3 look = flatLook(player);
            for (LivingEntity target : UltimateFx.enemies(player, range)) {
                Vec3 to = target.position().subtract(player.position());
                Vec3 flat = new Vec3(to.x, 0, to.z);
                if (flat.lengthSqr() < 1.0E-4 || flat.normalize().dot(look) > 0.55) hit.apply(player, target);
            }
        };
    }

    public static Move.Action reveal(double radius, int seconds) {
        return pulse(radius, Hit.effects(Hit.effect(MobEffects.GLOWING, seconds, 1)));
    }

    // --- Moving ----------------------------------------------------------------------

    /** Forward along the ground and up, in blocks per tick. */
    public static Move.Action dash(double forward, double up) {
        return player -> {
            Vec3 look = flatLook(player);
            player.setDeltaMovement(look.x * forward, up, look.z * forward);
            KitUtil.syncMotion(player);
        };
    }

    // --- Throwing ----------------------------------------------------------------------

    public enum Throwable { SNOWBALL, EGG }

    /**
     * Throws count projectiles spread over spreadDegrees. Each one that lands
     * hits enemies close to where it landed. trail may be null.
     */
    public static Move.Action volley(Throwable kind, int count, float speed, float spreadDegrees, Hit hit, ParticleOptions trail) {
        return player -> {
            ServerLevel level = player.level();
            for (int i = 0; i < count; i++) {
                float offset = count == 1 ? 0 : -spreadDegrees / 2 + spreadDegrees * i / (count - 1);
                Projectile projectile = switch (kind) {
                    case SNOWBALL -> new Snowball(level, player, new ItemStack(Items.SNOWBALL));
                    case EGG -> new ThrownEgg(level, player, new ItemStack(Items.EGG));
                };
                projectile.shootFromRotation(player, player.getXRot(), player.getYRot() + offset, 0f, speed, 1.0f);
                level.addFreshEntity(projectile);
                ProjectileHits.watch(player, projectile, hit, trail);
            }
        };
    }

    // --- Mobs on your side -----------------------------------------------------------

    /** Mobs round you that fight for you, take RTS orders and go away after the given seconds. */
    public static Move.Action summon(String entityId, int count, int seconds, String nbt) {
        return player -> {
            for (int i = 0; i < count; i++) {
                Vec3 dir = UltimateFx.around(i, count, 0);
                double x = player.getX() + dir.x * 2;
                double z = player.getZ() + dir.z * 2;
                double y = KitUtil.groundY(player.level(), x, player.getY(), z);
                UltimateFx.summonFor(player, entityId, x, Double.isNaN(y) ? player.getY() : y, z, nbt, seconds * 20);
            }
        };
    }

    // --- Short-lived blocks ------------------------------------------------------------

    /** A wall width wide and height tall, distance blocks in front, facing you. */
    public static Move.Action wall(BlockState block, int width, int height, int distance, int seconds) {
        return player -> {
            Direction facing = player.getDirection();
            BlockPos center = player.blockPosition().relative(facing, distance);
            Direction side = facing.getClockWise();
            for (int w = -width / 2; w <= width / 2; w++) {
                for (int h = 0; h < height; h++) {
                    TempBlocks.place(player.level(), center.relative(side, w).above(h), block, seconds * 20);
                }
            }
        };
    }

    /** A ring of blocks radius out from you, height tall. */
    public static Move.Action cage(BlockState block, int radius, int height, int seconds) {
        return player -> {
            BlockPos center = player.blockPosition();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (Math.abs(d - radius) > 0.5) continue;
                    for (int h = 0; h < height; h++) {
                        TempBlocks.place(player.level(), center.offset(dx, h, dz), block, seconds * 20);
                    }
                }
            }
        };
    }

    /** For runSeconds, puts block under your feet every few ticks. Each lasts lastSeconds. */
    public static Move.Action trail(BlockState block, int runSeconds, int lastSeconds) {
        return player -> {
            for (int t = 0; t < runSeconds * 20; t += 2) {
                UltimateFx.later(player, Math.max(1, t), p -> {
                    if (p.onGround()) TempBlocks.place(p.level(), p.blockPosition(), block, lastSeconds * 20);
                });
            }
        };
    }

    // --- Your next hit, and the hit that would kill you ----------------------------------

    private record Primed(Hit hit, int until) {}

    private static final Map<UUID, Primed> PRIMED = new HashMap<>();
    private static final Map<UUID, Integer> GUARDED = new HashMap<>();

    /** Your next melee hit within seconds also does this. */
    public static Move.Action prime(int seconds, Hit hit) {
        return player -> PRIMED.put(player.getUUID(), new Primed(hit, KitUtil.now(player) + seconds * 20));
    }

    /** Used by SimpleKit after you land a hit. True if a primed hit went off. */
    static boolean usePrimed(ServerPlayer player, LivingEntity target) {
        Primed primed = PRIMED.remove(player.getUUID());
        if (primed == null || KitUtil.now(player) > primed.until()) return false;
        if (!UltimateFx.isEnemy(player, target)) {
            PRIMED.put(player.getUUID(), primed);   // hitting a teammate doesn't use it up
            return false;
        }
        primed.hit().apply(player, target);
        return true;
    }

    /** For seconds, the next hit that would kill you is cancelled instead. */
    public static Move.Action guard(int seconds) {
        return player -> GUARDED.put(player.getUUID(), KitUtil.now(player) + seconds * 20);
    }

    /** Used by SimpleKit before you take damage. True if a guard just saved you. */
    static boolean useGuard(ServerPlayer player, float amount) {
        Integer until = GUARDED.get(player.getUUID());
        if (until == null) return false;
        if (KitUtil.now(player) > until) {
            GUARDED.remove(player.getUUID());
            return false;
        }
        if (amount < player.getHealth() + player.getAbsorptionAmount()) return false;
        GUARDED.remove(player.getUUID());
        return true;
    }

    static void forget(ServerPlayer player) {
        PRIMED.remove(player.getUUID());
        GUARDED.remove(player.getUUID());
    }

    // --- Helpers ---------------------------------------------------------------------

    /** Which way the player faces, flat along the ground. */
    public static Vec3 flatLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        return flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
    }
}
