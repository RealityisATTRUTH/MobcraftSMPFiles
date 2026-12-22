package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Move;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/** The mobs with bigger systems behind them: Wither Skeleton, Phantom and Slime. Built from the shared moves like the others. */
public final class HardKits {

    private HardKits() {}

    // --- Wither Skeleton --------------------------------------------------------------------

    public static SimpleKit witherSkeleton() {
        return SimpleKit.of("wither_skeleton")
                .scale(1.2).undead()
                .allies(EntityTypes.WITHER_SKELETON, EntityTypes.WITHER)
                .keptPassive(MobEffects.FIRE_RESISTANCE, 1, p -> true)
                .block((p, source, amount) -> source.is(DamageTypes.WITHER))
                .homePassive(MobEffects.STRENGTH, 1)
                .home(p -> KitUtil.inStructure(p, BuiltinStructures.FORTRESS))
                .onMelee(Hit.effects(effect(MobEffects.WITHER, 4, 1)))
                .ability(new Move("wither_strike", "Wither Strike", 15, 8,
                        Moves.prime(5, Hit.effects(effect(MobEffects.WITHER, 6, 2)).then((o, t) -> {
                            Fx.burst(o.level(), ParticleTypes.LARGE_SMOKE, t.position().add(0, 1, 0), 30, 0.35, 0.04);
                            Fx.burst(o.level(), ParticleTypes.SOUL_FIRE_FLAME, t.position().add(0, 1, 0), 16, 0.3, 0.06);
                            Fx.sound(o, SoundEvents.WITHER_HURT, 0.8f, 1.4f);
                        }))
                                // Black smoke pours off the blade while it's ready.
                                .and(Moves.every(2, 2, p -> Fx.burst(p.level(), ParticleTypes.SMOKE, blade(p), 4, 0.12, 0.01)))
                                .and(p -> Fx.sound(p, SoundEvents.WITHER_SKELETON_AMBIENT, 1.4f, 0.6f))).lostToCurse())
                .ability(new Move("skull_toss", "Skull Toss", 25, 20, HardKits::tossSkull))
                .ultimate("Coalfire",
                        Moves.pack(EntityTypes.WITHER_SKELETON, 4, 15, "equipment:{mainhand:{id:\"minecraft:stone_sword\",count:1}},drop_chances:{mainhand:0f}", 3, 0.45f)
                                .and(Moves.pulse(12, Hit.effects(effect(MobEffects.DARKNESS, 10, 1), effect(MobEffects.WITHER, 4, 1))))
                                .and(p -> Fx.shockwave(p, ParticleTypes.SOUL_FIRE_FLAME, 12, 12))
                                .and(Moves.every(3, 10, p -> {
                                    Vec3 over = p.position().add(0, 3, 0);
                                    Fx.burst(p.level(), ParticleTypes.ASH, over, 160, 5, 0);
                                    Fx.burst(p.level(), ParticleTypes.LARGE_SMOKE, over, 7, 4.5, 0.01);
                                    Fx.burst(p.level(), Fx.dust(0x1B1B1B, 3), over, 8, 4.5, 0);
                                }))
                                .and(p -> Fx.sound(p, SoundEvents.WITHER_SPAWN, 0.7f, 0.6f)));
    }

    private static Vec3 blade(ServerPlayer player) {
        Vec3 look = Moves.flatLook(player);
        return player.position().add(look.scale(0.6)).add(-look.z * 0.45, player.getBbHeight() * 0.55, look.x * 0.45);
    }

    /** A blue skull like the Wither's, with soul fire behind it. */
    private static void tossSkull(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        WitherSkull skull = new WitherSkull(level, player, look);
        skull.setPos(player.getEyePosition().add(look.scale(1.2)).add(0, -0.2, 0));
        skull.setDangerous(true);
        level.addFreshEntity(skull);
        for (int t = 1; t < 60; t++) {
            UltimateFx.later(player, t, p -> {
                if (!skull.isRemoved()) Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, skull.position().add(0, 0.15, 0), 3, 0.12, 0.01);
            });
        }
        Fx.sound(player, SoundEvents.WITHER_SHOOT, 1, 0.8f);
    }

    // --- Phantom ------------------------------------------------------------------------------

    private static final float GLIDE = 0.035f, HUNTING = 0.075f;
    private static final KitUtil.Timers HUNT = new KitUtil.Timers();

    public static SimpleKit phantom() {
        return SimpleKit.of("phantom")
                .undead().safeFall(Float.MAX_VALUE)
                .allies(EntityTypes.PHANTOM)
                .home(p -> p.level().dimension() == Level.OVERWORLD && p.level().getSkyDarken() >= 4 && p.level().canSeeSky(p.blockPosition().above()))
                .onTick(HardKits::phantomTick)
                .onRemove(p -> {
                    KitUtil.flight(p, false, KitUtil.DEFAULT_FLY_SPEED);
                    HUNT.stop(p);
                })
                .ability(new Move("swoop", "Swoop", 15, 8, HardKits::swoop))
                .ability(new Move("night_hunt", "Night Hunt", 25, 30,
                        Moves.buff(effect(MobEffects.NIGHT_VISION, 14, 1), effect(MobEffects.SPEED, 10, 1))
                                .and(p -> HUNT.start(p, 200))
                                .and(Moves.every(40, 10, Moves.reveal(24, 3)))
                                .and(Moves.every(2, 10, p -> Fx.burst(p.level(), Fx.dust(0x86F04A, 0.8f), p.getEyePosition().add(p.getLookAngle().scale(0.4)), 2, 0.12, 0)))
                                .and(p -> Fx.shockwave(p, Fx.dust(0x86F04A, 1.4f), 8, 8))
                                .and(p -> Fx.sound(p, SoundEvents.PHANTOM_AMBIENT, 2, 0.6f))))
                .ultimate("Insomnia",
                        ((Move.Action) Insomnia::begin)
                                .and(Moves.pulse(20, Hit.effects(effect(MobEffects.DARKNESS, 6, 1))))
                                .and(p -> Fx.sound(p, SoundEvents.PHANTOM_AMBIENT, 4, 0.5f))
                                .and(p -> Fx.sound(p, SoundEvents.PHANTOM_FLAP, 4, 0.6f)));
    }

    private static void phantomTick(ServerPlayer player) {
        boolean cursed = PlayerMob.isCursed(player);
        KitUtil.flight(player, !cursed, HUNT.active(player) ? HUNTING : GLIDE);
        if (player.tickCount % 20 != 0 || player.isCreative() || player.isSpectator()) return;
        // The curse burns through a helmet, and the Nether's heat is as bad as the sun.
        boolean burns = cursed ? SkeletonKit.inSunlight(player) || player.level().dimension() == Level.NETHER
                : SkeletonKit.inSunlight(player) && player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        if (burns) player.igniteForSeconds(8);
    }

    /** Straight along your look, hitting everything you pass once. Harder on anyone who hasn't slept. */
    private static void swoop(ServerPlayer player) {
        Vec3 way = player.getLookAngle();
        Set<UUID> hit = new HashSet<>();
        for (int t = 1; t <= 10; t++) {
            boolean last = t == 10;
            UltimateFx.later(player, t, p -> {
                // Flying slows you down a lot, up and down most of all, so it's kept up all the way.
                p.setDeltaMovement(way.scale(last ? 0.4 : 1.5));
                KitUtil.syncMotion(p);
                Fx.burst(p.level(), Fx.dust(0x5A78B0, 1.8f), p.getBoundingBox().getCenter(), 8, 0.35, 0);
                Fx.burst(p.level(), ParticleTypes.CLOUD, p.getBoundingBox().getCenter(), 1, 0.2, 0);
                for (LivingEntity enemy : UltimateFx.enemiesAround(p, p.position(), 2.6)) {
                    if (!hit.add(enemy.getUUID())) continue;
                    boolean tired = Insomnia.sleepless(enemy);
                    Hit.damage(tired ? 4 : 2.5f).then(Hit.knock(0.8, 0.4)).apply(p, enemy);
                    Fx.burst(p.level(), ParticleTypes.CRIT, enemy.getBoundingBox().getCenter(), 20, 0.3, 0.4);
                    Fx.sound(p, SoundEvents.PHANTOM_BITE, 1.5f, tired ? 0.7f : 1);
                }
            });
        }
        Fx.sound(player, SoundEvents.PHANTOM_SWOOP, 2, 1);
        Fx.sound(player, SoundEvents.PHANTOM_AMBIENT, 1.5f, 1.4f);
    }

    // --- Slime --------------------------------------------------------------------------------

    public static SimpleKit slime() {
        return SimpleKit.of("slime")
                .allies(EntityTypes.SLIME, EntityTypes.MAGMA_CUBE, EntityTypes.SULFUR_CUBE)
                .home(p -> KitUtil.inBiome(p, Biomes.SWAMP, Biomes.MANGROVE_SWAMP))
                .block((p, source, amount) -> {
                    // Jelly swells into walls without being hurt by them.
                    if (source.is(DamageTypes.IN_WALL)) return SlimeForm.isJelly(p);
                    if (!source.is(DamageTypes.FALL)) return false;
                    SlimeForm.bounce(p);
                    return true;
                })
                .onTick(SlimeForm::tick)
                .onRemove(SlimeForm::forget)
                .onKey((p, slot, sneaking) -> {
                    if (slot != 1 || !Engulf.busy(p)) return false;
                    Engulf.spit(p);
                    return true;
                })
                .ability(new Move("slime_bounce", "Bounce", 10, 4,
                        Moves.dash(0.7, 1.05)
                                .and(p -> Fx.burst(p.level(), ParticleTypes.ITEM_SLIME, p.position(), 40, 0.5, 0.15))
                                .and(p -> Fx.sound(p, SoundEvents.SLIME_JUMP, 1.6f, 0.8f)))
                        .only(p -> !SlimeForm.flooding(p), "You're already bouncing."))
                .ability(new Move("engulf", "Engulf", 40, 30, Engulf::start)
                        .needsTarget(Engulf.RANGE)
                        .only(p -> !SlimeForm.flooding(p), "Not while you're this big.")
                        .only(p -> Engulf.fits(Moves.aimedAt(p, Engulf.RANGE)), "That's too big to swallow.")
                        .lostToCurse())
                .ultimate("Gelatinous Flood", SlimeForm::flood);
    }
}
