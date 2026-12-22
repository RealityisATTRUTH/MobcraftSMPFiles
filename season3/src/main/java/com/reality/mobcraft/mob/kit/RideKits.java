package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Move;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import com.reality.mobcraft.mob.kit.moves.TempBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/**
 * The mounts: Horse, Camel, Strider, Nautilus and Llama. Built from the shared moves like EasyKits and
 * MediumKits. Teammates can ride them without a saddle, and anyone can with one. The riding itself is
 * in ride.Saddles; here they only do things for whoever is on them.
 */
public final class RideKits {

    private RideKits() {}

    /** Gives everyone riding this player an effect. */
    private static Move.Action riders(Hit.Effect... effects) {
        return mount -> {
            for (Entity rider : mount.getIndirectPassengers()) {
                if (!(rider instanceof ServerPlayer player)) continue;
                for (Hit.Effect effect : effects) effect.give(player);
            }
        };
    }

    /** Keeps an effect on the riders while they're on, from a kit's tick. */
    private static void keepOnRiders(ServerPlayer mount, Holder<MobEffect> effect) {
        if (mount.tickCount % 20 == 0 && !PlayerMob.isCursed(mount)) riders(effect(effect, 3, 1)).run(mount);
    }

    // --- Horse, Donkey and Mule --------------------------------------------------------------

    public static SimpleKit horse() {
        return SimpleKit.of("horse")
                .scale(1.1).safeFall(7)
                .allies(EntityTypes.HORSE, EntityTypes.DONKEY, EntityTypes.MULE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE)
                .passive(MobEffects.JUMP_BOOST, 2)
                .attribute(Attributes.STEP_HEIGHT, 0.5, AttributeModifier.Operation.ADD_VALUE)
                .homePassive(MobEffects.SPEED, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU))
                .ability(new Move("gallop", "Gallop", 20, 20,
                        Moves.buff(effect(MobEffects.SPEED, 6, 3))
                                .and(riders(effect(MobEffects.STRENGTH, 6, 1)))
                                .and(Moves.every(3, 6, p -> {
                                    if (!p.onGround()) return;
                                    Fx.burst(p.level(), Fx.block(Blocks.COARSE_DIRT), p.position().subtract(Moves.flatLook(p).scale(0.5)), 8, 0.25, 0.08);
                                    Fx.burst(p.level(), ParticleTypes.POOF, p.position(), 2, 0.2, 0.02);
                                }))
                                .and(Moves.every(8, 6, p -> Fx.sound(p, SoundEvents.HORSE_GALLOP, 0.8f, 1)))
                                .and(p -> Fx.sound(p, SoundEvents.HORSE_ANGRY, 1.2f, 1))))
                .ability(new Move("kick", "Kick", 10, 5,
                        Moves.behind(3.5, Hit.damage(2).then(Hit.knock(1.7, 0.5)).then((o, t) ->
                                        Fx.ring(o.level(), ParticleTypes.CRIT, t.position().add(0, 1, 0), 0.7, 16)))
                                .and(p -> Fx.burst(p.level(), Fx.block(Blocks.DIRT), p.position().subtract(Moves.flatLook(p)), 25, 0.4, 0.1))
                                .and(p -> Fx.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f))))
                .ultimate("Cavalry Charge", RideKits::cavalry);
    }

    /** Six pale horses gallop beside you in two lines for 6 seconds and trample what's in the way. */
    private static void cavalry(ServerPlayer player) {
        List<Mob> horses = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Mob horse = UltimateFx.summonFor(player, "minecraft:skeleton_horse", player.getX(), player.getY(), player.getZ(),
                    Moves.NO_LOOT + ",NoAI:1b,Invulnerable:1b,Silent:1b,Tame:1b", 125);
            if (horse != null) horses.add(horse);
        }
        Moves.buff(effect(MobEffects.SPEED, 6, 3), effect(MobEffects.RESISTANCE, 6, 1)).run(player);
        riders(effect(MobEffects.STRENGTH, 6, 2)).run(player);
        Moves.every(1, 6, p -> {
            Vec3 ahead = Moves.flatLook(p);
            Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
            for (int i = 0; i < horses.size(); i++) {
                Mob horse = horses.get(i);
                if (horse.isRemoved() || horse.level() != p.level()) continue;
                Vec3 at = p.position().add(side.scale((i % 2 == 0 ? 1 : -1) * (1.8 + i / 2 * 1.6))).subtract(ahead.scale(i / 2 * 1.3));
                double ground = KitUtil.groundY(p.level(), at.x, p.getY(), at.z);
                horse.snapTo(at.x, Double.isNaN(ground) ? p.getY() : ground, at.z, p.getYRot(), 0);
                horse.setYHeadRot(p.getYRot());
                horse.setYBodyRot(p.getYRot());
                if (p.tickCount % 2 == 0) Fx.burst(p.level(), ParticleTypes.SOUL, horse.position().add(0, 0.3, 0), 1, 0.3, 0.02);
            }
        }).run(player);
        Moves.every(5, 6, Moves.ahead(6, Hit.damage(1.5f).then(Hit.knock(1.4, 0.45)))
                .and(p -> Fx.burst(p.level(), Fx.block(Blocks.COARSE_DIRT), p.position(), 40, 2, 0.1))
                .and(p -> Fx.sound(p, SoundEvents.HORSE_GALLOP, 1.5f, 0.8f))).run(player);
        Fx.sound(player, SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), 3, 0.9f);
    }

    // --- Camel ------------------------------------------------------------------------------

    public static SimpleKit camel() {
        var haze = Fx.dust(0xD9BC82, 4);
        var grit = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
        return SimpleKit.of("camel")
                .scale(1.35).safeFall(8)
                .allies(EntityTypes.CAMEL, EntityTypes.CAMEL_HUSK)
                .attribute(Attributes.STEP_HEIGHT, 0.9, AttributeModifier.Operation.ADD_VALUE)
                .homePassive(MobEffects.SPEED, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.DESERT))
                .ability(new Move("camel_dash", "Dash", 20, 15,
                        Moves.dash(2.2, 0.5)
                                .and(Moves.every(1, 0.8, p -> Fx.burst(p.level(), Fx.block(Blocks.SAND), p.position(), 8, 0.3, 0.05)))
                                .and(p -> Fx.sound(p, SoundEvents.CAMEL_DASH, 1.5f, 1))))
                .ability(new Move("sand_spit", "Sand Spit", 10, 6,
                        Moves.volley(Moves.Throwable.SNOWBALL, 1, 1.6f, 0, Hit.effects(effect(MobEffects.BLINDNESS, 3, 1)).then((o, t) ->
                                        Fx.burst(o.level(), Fx.block(Blocks.SAND), t.getEyePosition(), 40, 0.4, 0.05)), Fx.block(Blocks.SAND))
                                .and(p -> Fx.sound(p, SoundEvents.LLAMA_SPIT, 1.2f, 0.7f))))
                .ultimate("Sandstorm",
                        Moves.every(10, 8, Moves.pulse(15, Hit.effects(effect(MobEffects.BLINDNESS, 2, 1), effect(MobEffects.SLOWNESS, 2, 2)))
                                        .and(p -> Fx.burst(p.level(), grit, p.position().add(0, 3, 0), 150, 7, 0.02)))
                                .and(Moves.every(4, 8, p -> Fx.burst(p.level(), haze, p.position().add(0, 2.5, 0), 160, 5.5, 0)))
                                .and(Moves.every(4, 8, p -> {
                                    // Rings of sand whip round in a circle.
                                    double turn = p.tickCount * 0.35;
                                    for (int i = 0; i < 10; i++) {
                                        double angle = turn + Math.PI * 2 * i / 10;
                                        double out = 3 + i % 5 * 2.4;
                                        Fx.burst(p.level(), Fx.block(Blocks.SAND), p.position().add(Math.cos(angle) * out, 0.6 + i % 3, Math.sin(angle) * out), 5, 0.4, 0.1);
                                    }
                                }))
                                .and(p -> Fx.sound(p, SoundEvents.CAMEL_DASH, 3, 0.5f))
                                .and(p -> Fx.sound(p, SoundEvents.BREEZE_WHIRL, 3, 0.5f)));
    }

    // --- Strider ------------------------------------------------------------------------------

    private static boolean onLava(ServerPlayer player) {
        return player.level().getFluidState(BlockPos.containing(player.getX(), player.getY() - 0.2, player.getZ())).is(FluidTags.LAVA);
    }

    public static SimpleKit strider() {
        return SimpleKit.of("strider")
                .scale(1.2)
                .allies(EntityTypes.STRIDER)
                .keptPassive(MobEffects.FIRE_RESISTANCE, 1, p -> true)
                .passive(MobEffects.SPEED, 1, RideKits::onLava)
                // Striders shiver away from the heat.
                .keptPassive(MobEffects.SLOWNESS, 1, p -> p.level().dimension() != Level.NETHER && !onLava(p))
                .home(RideKits::onLava)
                .onTick(p -> {
                    keepOnRiders(p, MobEffects.FIRE_RESISTANCE);
                    if (p.tickCount % 6 != 0 || !onLava(p)) return;
                    Fx.burst(p.level(), ParticleTypes.LAVA, p.position(), 1, 0.2, 0);
                    if (p.tickCount % 12 == 0) Fx.sound(p, SoundEvents.STRIDER_STEP_LAVA, 0.5f, 1);
                })
                .ability(new Move("warm_up", "Warm Up", 20, 30,
                        Moves.teamBuff(6, effect(MobEffects.FIRE_RESISTANCE, 30, 1), effect(MobEffects.SPEED, 8, 1))
                                .and(p -> Fx.shockwave(p, ParticleTypes.FLAME, 6, 8))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.LAVA, Fx.chest(p), 12, 0.4, 0))
                                .and(p -> Fx.sound(p, SoundEvents.STRIDER_HAPPY, 1.5f, 1))))
                .ability(new Move("magma_stomp", "Magma Stomp", 20, 12,
                        Moves.pulse(5, Hit.damage(1.5f).then(Hit.knock(0.8, 0.45)).then((o, t) -> t.igniteForSeconds(4)))
                                .and(p -> Fx.shockwave(p, ParticleTypes.FLAME, 5, 6))
                                .and(p -> Fx.shockwave(p, Fx.block(Blocks.MAGMA_BLOCK), 5, 6))
                                .and(p -> Fx.sound(p, SoundEvents.LAVA_POP, 2, 0.5f))
                                .and(p -> Fx.sound(p, SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f))))
                .ultimate("Lava Bridge", RideKits::lavaBridge);
    }

    /** Lava ahead hardens into a basalt road 3 wide and up to 32 long. It turns back to lava after 20 seconds. */
    private static void lavaBridge(ServerPlayer player) {
        Vec3 ahead = Moves.flatLook(player);
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        Vec3 from = player.position();
        Moves.teamBuff(10, effect(MobEffects.FIRE_RESISTANCE, 20, 1)).run(player);
        for (int step = 0; step <= 32; step++) {
            Vec3 middle = from.add(ahead.scale(step));
            UltimateFx.later(player, 1 + step, p -> {
                boolean hardened = false;
                for (double across = -1; across <= 1; across += 0.5) {
                    Vec3 at = middle.add(side.scale(across));
                    for (int down = 0; down <= 3; down++) {
                        BlockPos pos = BlockPos.containing(at.x, from.y + 0.2 - down, at.z);
                        if (TempBlocks.hardenLava(p.level(), pos, Blocks.BASALT.defaultBlockState(), 400)) hardened = true;
                        if (!p.level().getBlockState(pos).isAir()) break;
                    }
                }
                if (!hardened) return;
                Fx.burst(p.level(), ParticleTypes.LARGE_SMOKE, middle.add(0, 0.3, 0), 10, 0.8, 0.02);
                Fx.burst(p.level(), ParticleTypes.LAVA, middle.add(0, 0.3, 0), 3, 0.8, 0);
                Fx.soundAt(p.level(), middle, SoundEvents.LAVA_EXTINGUISH, 0.5f, 1.2f);
            });
        }
        Fx.sound(player, SoundEvents.STRIDER_HAPPY, 3, 0.6f);
    }

    // --- Nautilus and Zombie Nautilus ------------------------------------------------------------

    public static SimpleKit nautilus() {
        return SimpleKit.of("nautilus")
                .allies(EntityTypes.NAUTILUS, EntityTypes.ZOMBIE_NAUTILUS)
                .keptPassive(MobEffects.WATER_BREATHING, 1, p -> true)
                .passive(MobEffects.DOLPHINS_GRACE, 1, ServerPlayer::isInWater)
                .home(ServerPlayer::isInWater)
                .onTick(p -> keepOnRiders(p, MobEffects.WATER_BREATHING))
                .ability(new Move("dive", "Dive", 10, 5, p -> {
                    p.setDeltaMovement(p.getLookAngle().scale(1.1));
                    KitUtil.syncMotion(p);
                    Moves.every(1, 0.7, q -> {
                        // A spiral of bubbles behind the shell.
                        double turn = q.tickCount * 0.9;
                        Vec3 off = new Vec3(Math.cos(turn), Math.sin(turn), Math.sin(turn)).scale(0.7);
                        Fx.burst(q.level(), ParticleTypes.BUBBLE, Fx.chest(q).add(off), 6, 0.1, 0.02);
                        Fx.burst(q.level(), ParticleTypes.NAUTILUS, Fx.chest(q).subtract(off), 2, 0.1, 0.02);
                    }).run(p);
                    Fx.sound(p, SoundEvents.NAUTILUS_DASH, 1.5f, 1);
                }).onlyInWater().lostToCurse())
                .ability(new Move("shell_spin", "Shell Spin", 20, 12,
                        Moves.pulse(4.5, Hit.damage(2).then(Hit.knock(1.5, 0.4)))
                                .and(Moves.every(1, 0.6, p -> {
                                    double turn = p.tickCount * 1.1;
                                    for (int i = 0; i < 4; i++) {
                                        double angle = turn + Math.PI * i / 2;
                                        Fx.burst(p.level(), Fx.item(Items.NAUTILUS_SHELL), p.position().add(Math.cos(angle) * 2.5, 0.8, Math.sin(angle) * 2.5), 3, 0.1, 0.05);
                                    }
                                }))
                                .and(p -> Fx.sound(p, SoundEvents.NAUTILUS_RIDING, 1.5f, 0.8f))
                                .and(p -> Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f))))
                .ultimate("Whirlpool",
                        Moves.every(10, 6, Moves.pulse(14, Hit.pull(0.2).then(Hit.effects(effect(MobEffects.SLOWNESS, 2, 2)))))
                                .and(Moves.every(20, 6, Moves.pulse(4, Hit.damage(1.5f))))
                                .and(Moves.every(2, 6, p -> {
                                    double turn = p.tickCount * 0.4;
                                    for (int i = 0; i < 16; i++) {
                                        double out = 1.5 + i * 0.7;
                                        double angle = turn - i * 0.45;
                                        Vec3 at = p.position().add(Math.cos(angle) * out, 0.3 + i * 0.12, Math.sin(angle) * out);
                                        Fx.burst(p.level(), p.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, at, 4, 0.2, 0.05);
                                        if (i % 4 == 0) Fx.burst(p.level(), ParticleTypes.NAUTILUS, at, 1, 0.1, 0.02);
                                    }
                                }))
                                .and(p -> Fx.sound(p, SoundEvents.NAUTILUS_DASH, 3, 0.5f))
                                .and(p -> Fx.sound(p, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 3, 0.8f)));
    }

    // --- Llama and Trader Llama ------------------------------------------------------------------

    public static SimpleKit llama() {
        return SimpleKit.of("llama")
                .safeFall(6)
                .allies(EntityTypes.LLAMA, EntityTypes.TRADER_LLAMA)
                .attribute(Attributes.STEP_HEIGHT, 0.5, AttributeModifier.Operation.ADD_VALUE)
                .homePassive(MobEffects.SPEED, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_FOREST, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_SAVANNA,
                        Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.STONY_PEAKS, Biomes.JAGGED_PEAKS, Biomes.FROZEN_PEAKS, Biomes.SNOWY_SLOPES,
                        Biomes.MEADOW, Biomes.GROVE, Biomes.CHERRY_GROVE))
                .onTick(Caravan::tick)
                .onRemove(p -> {
                    LlamaPack.shut(p);
                    Caravan.stop(p);
                    if (p.hasAttached(MobAttachments.LLAMA_PACK)) KitUtil.actionBar(p, "Your pack is put away until you're the Llama again.");
                })
                .ability(new Move("llama_spit", "Spit", 10, 4,
                        Moves.volley(Moves.Throwable.SPIT, 1, 1.7f, 0, Hit.damage(1).then(Hit.knock(1.4, 0.4)).then((o, t) ->
                                        Fx.burst(o.level(), ParticleTypes.SPIT, t.getEyePosition(), 20, 0.3, 0.1)), ParticleTypes.SPIT)
                                .and(p -> Fx.burst(p.level(), ParticleTypes.SPIT, p.getEyePosition().add(p.getLookAngle().scale(0.6)), 6, 0.1, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.LLAMA_SPIT, 1.5f, 1))))
                .ability(new Move("caravan", "Caravan", 0, 1, Caravan::toggle)
                        .only(Caravan::canToggle, "No llamas close by to follow you."))
                .ability(new Move("llama_pack", "Pack", 0, 0.25, p -> LlamaPack.open(p, p)).lostToCurse())
                .ultimate("Caravan Charge", Caravan::charge);
    }
}
