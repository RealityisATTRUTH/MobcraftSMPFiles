package com.reality.mobcraft.mob.kit.moves;

import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.UltimateFx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
 *   behind      the same behind you, for kicks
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
 *   aim         hits the one enemy you're looking at
 *   blink       a short teleport the way you look, never through walls
 *   every       runs another move again and again for a while
 *   hunt        your summoned mobs go after the nearest enemies on their own
 *   pack        summon and hunt together
 *   potions     throws potions that hit enemies where they land
 *   arrows      a fan of arrows, for crossbow volleys
 *   onHits      every melee hit for a while does something extra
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

    /**
     * The enemy closest to the crosshair, up to range blocks away and in
     * sight, or null. A little off still counts, so small mobs are fair game.
     */
    public static LivingEntity aimedAt(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        LivingEntity best = null;
        double bestScore = 0.96;
        for (LivingEntity target : UltimateFx.enemies(player, range + 2)) {
            Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > range) continue;
            boolean onIt = target.getBoundingBox().inflate(0.3).clip(eye, end).isPresent();
            // Something right under the crosshair always beats something beside it, nearest first.
            double score = onIt ? 2 - to.length() / 1000 : to.normalize().dot(look);
            if (score > bestScore && player.hasLineOfSight(target)) {
                best = target;
                bestScore = score;
            }
        }
        return best;
    }

    /** The one enemy you're looking at. Pair it with Move.needsTarget so a miss costs nothing. */
    public static Move.Action aim(double range, Hit hit) {
        return player -> {
            LivingEntity target = aimedAt(player, range);
            if (target != null) hit.apply(player, target);
        };
    }

    /** The same behind you, for kicks. */
    public static Move.Action behind(double range, Hit hit) {
        return player -> {
            Vec3 look = flatLook(player);
            for (LivingEntity target : UltimateFx.enemies(player, range)) {
                Vec3 flat = target.position().subtract(player.position()).multiply(1, 0, 1);
                if (flat.lengthSqr() < 1.0E-4 || flat.normalize().dot(look) < -0.45) hit.apply(player, target);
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

    /** Where a blink would land, or null if there's no room. Stops at the first thing in the way. */
    public static Vec3 blinkSpot(ServerPlayer player, double distance) {
        Vec3 look = player.getLookAngle();
        // Looking at the floor while standing on it still blinks forward.
        Vec3 dir = player.onGround() && look.y < 0 ? flatLook(player) : look;
        Vec3 from = player.position();
        Vec3 spot = null;
        for (double d = 0.5; d <= distance; d += 0.5) {
            Vec3 step = dir.scale(d);
            if (!player.level().noCollision(player, player.getBoundingBox().move(step))) break;
            if (d >= 1.5) spot = from.add(step);
        }
        return spot;
    }

    public static Move.Action blink(double distance) {
        return player -> {
            Vec3 spot = blinkSpot(player, distance);
            if (spot == null) return;
            AntiCheat.exempt(player, 40);
            player.teleportTo(spot.x, spot.y, spot.z);
            player.resetFallDistance();
        };
    }

    // --- Over time -------------------------------------------------------------------

    /** Runs the action now and again every few ticks until seconds are up. Stops if you die. */
    public static Move.Action every(int ticks, double seconds, Move.Action action) {
        return player -> {
            action.run(player);
            for (int t = ticks; t < seconds * 20; t += ticks) UltimateFx.later(player, t, action::run);
        };
    }

    // --- Throwing ----------------------------------------------------------------------

    public enum Throwable { SNOWBALL, EGG, SPIT }

    /**
     * A blob of llama spit, ready to shoot. A real llama's flies on through whoever it hits. This one stops at the
     * first enemy and does nothing by itself, like the other throwables.
     */
    public static LlamaSpit spit(ServerPlayer spitter, Vec3 from) {
        LlamaSpit spit = new LlamaSpit(EntityTypes.LLAMA_SPIT, spitter.level()) {
            @Override
            protected boolean canHitEntity(Entity entity) {
                return super.canHitEntity(entity) && UltimateFx.isEnemy(spitter, entity);
            }

            @Override
            protected void onHitEntity(EntityHitResult hit) {
                discard();
            }
        };
        spit.setOwner(spitter);
        spit.setPos(from.x, from.y, from.z);
        return spit;
    }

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
                    case SPIT -> spit(player, player.getEyePosition().add(0, -0.1, 0));
                };
                projectile.shootFromRotation(player, player.getXRot(), player.getYRot() + offset, 0f, speed, 1.0f);
                level.addFreshEntity(projectile);
                ProjectileHits.watch(player, projectile, hit, trail, ProjectileHits.reach(speed));
            }
        };
    }

    /** Splash bottles in the given color. They do nothing on their own: hit decides, and only for enemies. */
    public static Move.Action potions(int count, float spreadDegrees, int rgb, Hit hit) {
        return player -> {
            ServerLevel level = player.level();
            ItemStack bottle = new ItemStack(Items.SPLASH_POTION);
            bottle.set(DataComponents.POTION_CONTENTS,
                    new PotionContents(Optional.empty(), Optional.of(rgb), List.of(), Optional.empty()));
            for (int i = 0; i < count; i++) {
                float offset = count == 1 ? 0 : -spreadDegrees / 2 + spreadDegrees * i / (count - 1);
                ThrownSplashPotion potion = new ThrownSplashPotion(level, player, bottle.copy());
                potion.shootFromRotation(player, player.getXRot(), player.getYRot() + offset, -10f, 0.9f, 1.0f);
                level.addFreshEntity(potion);
                ProjectileHits.watch(player, potion, hit, Fx.dust(rgb, 1.0f), 3);
            }
        };
    }

    /** Real arrows with normal arrow damage. Nobody can pick them up, and they're gone after 10 seconds. */
    public static Move.Action arrows(int count, float speed, float spreadDegrees, ParticleOptions trail) {
        return player -> {
            ServerLevel level = player.level();
            for (int i = 0; i < count; i++) {
                float offset = count == 1 ? 0 : -spreadDegrees / 2 + spreadDegrees * i / (count - 1);
                Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                arrow.shootFromRotation(player, player.getXRot(), player.getYRot() + offset, 0f, speed, 1.0f);
                level.addFreshEntity(arrow);
                ProjectileHits.watch(player, arrow, (owner, target) -> {}, trail);
            }
        };
    }

    // --- Mobs on your side -----------------------------------------------------------

    /** Mobs from abilities drop nothing, so nobody can farm them. */
    public static final String NO_LOOT = "DeathLootTable:\"minecraft:empty\",drop_chances:{mainhand:0f,offhand:0f,head:0f}";

    /** Mobs round you that fight for you, take RTS orders and go away after the given seconds. */
    public static Move.Action summon(String entityId, int count, int seconds, String nbt) {
        return summon(entityId, count, seconds, nbt, 2);
    }

    /** The same, standing radius blocks out from you. */
    public static Move.Action summon(String entityId, int count, int seconds, String nbt, double radius) {
        return summon(entityId, count, seconds, nbt, radius, 1);
    }

    private static Move.Action summon(String entityId, int count, int seconds, String nbt, double radius, float strength) {
        String all = nbt == null || nbt.isEmpty() ? NO_LOOT : NO_LOOT + "," + nbt;
        return player -> {
            for (int i = 0; i < count; i++) {
                Vec3 dir = UltimateFx.around(i, count, 0);
                double x = player.getX() + dir.x * radius;
                double z = player.getZ() + dir.z * radius;
                double y = KitUtil.groundY(player.level(), x, player.getY(), z);
                if (Double.isNaN(y)) {      // no floor out there: over a ledge or inside a hill
                    x = player.getX();
                    y = player.getY();
                    z = player.getZ();
                }
                Mob mob = UltimateFx.summonFor(player, entityId, x, y, z, all, seconds * 20);
                if (mob != null && strength < 1) mob.setAttached(MobAttachments.PACK_STRENGTH, strength);
            }
        };
    }

    /** Your mobs of these kinds that aren't fighting go after the enemy nearest to them, checked every second. */
    public static Move.Action hunt(double radius, int seconds, EntityType<?>... kinds) {
        Set<EntityType<?>> which = Set.of(kinds);
        return every(20, seconds, player -> {
            List<LivingEntity> enemies = UltimateFx.enemies(player, radius);
            if (enemies.isEmpty()) return;
            for (Mob mob : KitUtil.ownedMobs(player, radius + 16, m -> which.contains(m.getType()))) {
                if (mob.getTarget() != null && mob.getTarget().isAlive()) continue;
                LivingEntity nearest = enemies.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElseThrow();
                KitUtil.provoke(mob, nearest);
                // Bees only sting while they're angry, and it gives wolves their red eyes.
                if (mob instanceof NeutralMob neutral) {
                    neutral.setPersistentAngerTarget(EntityReference.of(nearest));
                    neutral.startPersistentAngerTimer();
                }
            }
        });
    }

    /** Summons count mobs radius blocks out that hunt on their own until they leave. */
    public static Move.Action pack(EntityType<?> kind, int count, int seconds, String nbt, double radius) {
        return pack(kind, count, seconds, nbt, radius, 1);
    }

    /**
     * The same, doing only part of their normal damage. A pack all goes for one enemy, so mobs that hit hard
     * add up fast. Aim for about 25 hearts over the whole time on someone in no armor who never fights back.
     */
    public static Move.Action pack(EntityType<?> kind, int count, int seconds, String nbt, double radius, float strength) {
        String id = EntityType.getKey(kind).toString();
        return summon(id, count, seconds, nbt, radius, strength).and(hunt(24, seconds, kind));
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

    private static final Map<UUID, Primed> FRENZY = new HashMap<>();
    private static boolean inFrenzy;

    /** Every melee hit you land within seconds also does this. */
    public static Move.Action onHits(int seconds, Hit hit) {
        return player -> FRENZY.put(player.getUUID(), new Primed(hit, KitUtil.now(player) + seconds * 20));
    }

    /** Used by SimpleKit after you land a hit. */
    static void useFrenzy(ServerPlayer player, LivingEntity target) {
        Primed frenzy = FRENZY.get(player.getUUID());
        if (frenzy == null || inFrenzy) return;   // a hit that does damage would count as another hit
        if (KitUtil.now(player) > frenzy.until()) {
            FRENZY.remove(player.getUUID());
            return;
        }
        if (!UltimateFx.isEnemy(player, target)) return;
        inFrenzy = true;
        try {
            frenzy.hit().apply(player, target);
        } finally {
            inFrenzy = false;
        }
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
        FRENZY.remove(player.getUUID());
    }

    // --- Helpers ---------------------------------------------------------------------

    /** Which way the player faces, flat along the ground. */
    public static Vec3 flatLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        return flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
    }
}
