package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Move;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/**
 * The simple mobs, built from the shared moves in kit.moves. Each one is a
 * builder chain: passives, two abilities on R and G, and an ultimate on U.
 * Numbers come from the MobCraft mob roles sheet. The Mob Guide has the
 * player-facing text for each.
 */
public final class EasyKits {

    private EasyKits() {}

    // --- Chicken ------------------------------------------------------------------------

    public static SimpleKit chicken() {
        return SimpleKit.of("chicken")
                .scale(0.5).respawnInstantly().safeFall(Float.MAX_VALUE)
                .allies(EntityTypes.CHICKEN)
                .passive(MobEffects.SLOW_FALLING, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW))
                .noSelfGiveWhileCursed()
                .ability(new Move("egg_volley", "Egg Volley", 10, 4,
                        Moves.volley(Moves.Throwable.EGG, 3, 1.5f, 14,
                                Hit.effects(effect(MobEffects.SLOWNESS, 3, 1)), Fx.item(Items.FEATHER))
                                .and(p -> Fx.sound(p, SoundEvents.CHICKEN_EGG, 1.0f, 1.2f))).lostToCurse())
                .ability(new Move("panic_flutter", "Panic Flutter", 15, 10,
                        Moves.dash(-0.9, 0.75)
                                .and(p -> Fx.burst(p.level(), Fx.item(Items.FEATHER), Fx.chest(p), 25, 0.4, 0.08))
                                .and(p -> Fx.sound(p, SoundEvents.PARROT_FLY, 1.0f, 1.4f))))
                .ultimate("Coop Rush",
                        Moves.summon("minecraft:chicken", 8, 10, "")
                                .and(Moves.pulse(8, Hit.effects(effect(MobEffects.BLINDNESS, 6, 1))))
                                .and(p -> Fx.burst(p.level(), Fx.item(Items.FEATHER), Fx.chest(p), 120, 2.5, 0.15))
                                .and(p -> Fx.sound(p, SoundEvents.CHICKEN_EGG, 2.0f, 0.6f)));
    }

    // --- Cow and Mooshroom --------------------------------------------------------------

    public static SimpleKit cow() {
        Hit trample = Hit.knock(1.3, 0.45).then(Hit.damage(2));
        return SimpleKit.of("cow")
                .allies(EntityTypes.COW, EntityTypes.MOOSHROOM)
                .attribute(Attributes.KNOCKBACK_RESISTANCE, 0.5, AttributeModifier.Operation.ADD_VALUE)
                .passive(MobEffects.REGENERATION, 1, p -> KitUtil.inBiome(p, Biomes.MUSHROOM_FIELDS))
                .home(p -> KitUtil.inBiome(p, Biomes.PLAINS, Biomes.MUSHROOM_FIELDS))
                .ability(new Move("milk_share", "Milk Share", 25, 30,
                        Moves.cleanse(6)
                                .and(p -> Fx.ring(p.level(), ParticleTypes.SPLASH, p.position().add(0, 0.3, 0), 3, 40))
                                .and(p -> Fx.sound(p, SoundEvents.COW_MILK, 1.0f, 1.0f))).lostToCurse())
                .ability(new Move("stampede_charge", "Stampede Charge", 15, 8,
                        Moves.dash(1.2, 0.2)
                                .and(p -> UltimateFx.later(p, 5, q -> Moves.ahead(3, trample).run(q)))
                                .and(p -> Fx.burst(p.level(), Fx.block(Blocks.DIRT), p.position(), 30, 0.5, 0.1))
                                .and(p -> Fx.sound(p, SoundEvents.HORSE_GALLOP, 1.2f, 0.7f))))
                .ultimate("Herd Stampede",
                        Moves.ahead(12, Hit.knock(1.8, 0.6).then(Hit.damage(3)))
                                .and(p -> {
                                    Vec3 look = Moves.flatLook(p);
                                    for (int side = -2; side <= 2; side++) {
                                        Vec3 off = new Vec3(-look.z, 0, look.x).scale(side);
                                        Vec3 from = p.position().add(off).add(0, 0.2, 0);
                                        Fx.line(p.level(), Fx.block(Blocks.DIRT), from, from.add(look.scale(12)), 0.4);
                                    }
                                })
                                .and(p -> Fx.sound(p, SoundEvents.RAVAGER_ROAR, 1.5f, 0.6f)));
    }

    // --- Pig ----------------------------------------------------------------------------

    public static SimpleKit pig() {
        return SimpleKit.of("pig")
                .allies(EntityTypes.PIG)
                .passive(MobEffects.RESISTANCE, 1, p -> KitUtil.inBiome(p, Biomes.SWAMP, Biomes.MANGROVE_SWAMP))
                .home(p -> KitUtil.inBiome(p, Biomes.SWAMP, Biomes.MANGROVE_SWAMP))
                .ability(new Move("truffle_sniff", "Truffle Sniff", 20, 30,
                        Moves.reveal(16, 5)
                                .and(Moves.buff(effect(MobEffects.NIGHT_VISION, 5, 1)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.DUST_PLUME, p.position().add(0, 0.5, 0), 20, 0.4, 0.02))
                                .and(p -> Fx.sound(p, SoundEvents.PIG_SADDLE.value(), 1.0f, 0.6f))).lostToCurse())
                .ability(new Move("mud_slam", "Mud Slam", 20, 15,
                        Moves.pulse(5, Hit.effects(effect(MobEffects.SLOWNESS, 4, 2)))
                                .and(p -> Fx.shockwave(p, Fx.block(Blocks.MUD), 5, 6))
                                .and(p -> Fx.sound(p, SoundEvents.GENERIC_SPLASH, 1.2f, 0.5f))))
                .ultimate("Hog Wild", p -> {
                    KitUtil.modifier(p, Attributes.SCALE, "pig_hog_wild", 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, true);
                    KitUtil.effect(p, MobEffects.SPEED, 160, 1);
                    Fx.sound(p, SoundEvents.RAVAGER_ROAR, 1.5f, 1.3f);
                    for (int t = 10; t <= 160; t += 10) {
                        UltimateFx.later(p, t, q -> {
                            Moves.pulse(2.8, Hit.knock(1.1, 0.4).then(Hit.damage(1))).run(q);
                            Fx.burst(q.level(), Fx.block(Blocks.MUD), q.position(), 12, 0.6, 0.05);
                        });
                    }
                    UltimateFx.later(p, 161, q -> KitUtil.modifier(q, Attributes.SCALE, "pig_hog_wild", 0,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, false));
                })
                .onRemove(p -> KitUtil.modifier(p, Attributes.SCALE, "pig_hog_wild", 0,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, false));
    }

    // --- Sheep --------------------------------------------------------------------------

    /** Every wool color, white first. */
    private static final List<Block> WOOL = Blocks.WOOL.asList();
    private static final int[] RAINBOW = {0xFF4040, 0xFF9A30, 0xFFE040, 0x50E050, 0x40A0FF, 0x9050FF};

    public static SimpleKit sheep() {
        return SimpleKit.of("sheep")
                .allies(EntityTypes.SHEEP)
                .home(p -> KitUtil.inBiome(p, Biomes.MEADOW, Biomes.PLAINS))
                .ability(new Move("wool_wall", "Wool Wall", 20, 20, p -> {
                    Block wool = WOOL.get(p.getRandom().nextInt(WOOL.size()));
                    Moves.wall(wool.defaultBlockState(), 5, 2, 2, 10).run(p);
                    Fx.burst(p.level(), Fx.block(wool), p.position().add(Moves.flatLook(p).scale(2)).add(0, 1, 0), 40, 1.2, 0.05);
                    Fx.sound(p, SoundEvents.WOOL_PLACE, 1.5f, 0.8f);
                }).lostToCurse())
                .ability(new Move("shear_shield", "Shear Shield", 25, 40,
                        Moves.buff(effect(MobEffects.ABSORPTION, 10, 2))
                                .and(p -> Fx.burst(p.level(), Fx.block(WOOL.getFirst()), Fx.chest(p), 30, 0.5, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.SHEEP_SHEAR, 1.0f, 1.0f))))
                .ultimate("Rainbow Fleece", p -> {
                    Moves.teamBuff(8, effect(MobEffects.REGENERATION, 8, 2), effect(MobEffects.RESISTANCE, 8, 1)).run(p);
                    Fx.sound(p, SoundEvents.SHEEP_AMBIENT, 2.0f, 0.7f);
                    for (int t = 0; t < 160; t += 5) {
                        int color = RAINBOW[(t / 5) % RAINBOW.length];
                        UltimateFx.later(p, Math.max(1, t), q -> Fx.ring(q.level(), Fx.dust(color, 1.5f), q.position().add(0, 0.2, 0), 8, 60));
                    }
                });
    }

    // --- Squid and Glow Squid -----------------------------------------------------------

    private static final Map<UUID, Integer> DRY_TICKS = new HashMap<>();

    public static SimpleKit squid() {
        return SimpleKit.of("squid")
                .allies(EntityTypes.SQUID, EntityTypes.GLOW_SQUID)
                .keptPassive(MobEffects.WATER_BREATHING, 1, p -> true)
                .passive(MobEffects.DOLPHINS_GRACE, 1, ServerPlayer::isInWater)
                .home(p -> p.isInWater())
                .onTick(p -> dryOut(p, PlayerMob.isCursed(p) ? 1200 : 2400))
                .onRemove(p -> DRY_TICKS.remove(p.getUUID()))
                .ability(new Move("ink_cloud", "Ink Cloud", 20, 15,
                        Moves.pulse(5, Hit.effects(effect(MobEffects.BLINDNESS, 4, 1)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.SQUID_INK, Fx.chest(p), 120, 1.5, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.SQUID_SQUIRT, 1.5f, 0.8f))).lostToCurse())
                .ability(new Move("jet", "Jet", 10, 5, p -> {
                    p.setDeltaMovement(p.getLookAngle().scale(1.5));
                    KitUtil.syncMotion(p);
                    Fx.burst(p.level(), ParticleTypes.BUBBLE, p.position(), 30, 0.3, 0.1);
                    Fx.sound(p, SoundEvents.SQUID_SQUIRT, 1.0f, 1.4f);
                }).onlyInWater())
                .ultimate("Abyss",
                        Moves.pulse(10, Hit.effects(effect(MobEffects.BLINDNESS, 8, 1), effect(MobEffects.DARKNESS, 8, 1),
                                        effect(MobEffects.GLOWING, 8, 1)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.SQUID_INK, Fx.chest(p), 400, 5, 0.05))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.GLOW_SQUID_INK, Fx.chest(p), 80, 4, 0.02))
                                .and(p -> Fx.sound(p, SoundEvents.GLOW_SQUID_SQUIRT, 2.0f, 0.5f)));
    }

    /** Out of water and rain for longer than limit ticks: half a heart every 2 seconds until wet. */
    private static void dryOut(ServerPlayer player, int limit) {
        if (player.isInWaterOrRain() || player.isCreative() || player.isSpectator()) {
            DRY_TICKS.remove(player.getUUID());
            return;
        }
        int dry = DRY_TICKS.merge(player.getUUID(), 1, Integer::sum);
        if (dry > limit && dry % 40 == 0) {
            player.hurtServer(player.level(), player.damageSources().dryOut(), 1.0f);
            if (dry == limit + 40) KitUtil.actionBar(player, "You're drying out. Get back in the water.");
        }
    }

    // --- Fish (Cod, Salmon, Tropical Fish, Pufferfish) -----------------------------------

    public static SimpleKit fish() {
        return SimpleKit.of("fish")
                .scale(0.4).respawnInstantly()
                .allies(EntityTypes.COD, EntityTypes.SALMON, EntityTypes.TROPICAL_FISH, EntityTypes.PUFFERFISH)
                .keptPassive(MobEffects.WATER_BREATHING, 1, p -> true)
                .passive(MobEffects.DOLPHINS_GRACE, 1, ServerPlayer::isInWater)
                .keptPassive(MobEffects.SLOWNESS, 3, p -> !p.isInWater())
                .home(ServerPlayer::isInWater)
                .ability(new Move("puff_up", "Puff Up", 15, 12,
                        Moves.pulse(3, Hit.effects(effect(MobEffects.POISON, 5, 2)))
                                .and(p -> Fx.burst(p.level(), Fx.dust(0x9AD040, 1.2f), Fx.chest(p), 50, 1.0, 0.02))
                                .and(p -> Fx.sound(p, SoundEvents.PUFFER_FISH_BLOW_UP, 1.5f, 1.0f))).lostToCurse())
                .ability(new Move("school_dash", "School Dash", 10, 5, p -> {
                    p.setDeltaMovement(p.getLookAngle().scale(1.7));
                    KitUtil.syncMotion(p);
                    Fx.burst(p.level(), ParticleTypes.BUBBLE_COLUMN_UP, p.position(), 30, 0.3, 0.1);
                }).onlyInWater().lostToCurse())
                .ultimate("Shoal",
                        Moves.buff(effect(MobEffects.INVISIBILITY, 6, 1), effect(MobEffects.SPEED, 6, 2))
                                .and(Moves.summon("minecraft:cod", 10, 8, ""))
                                .and(Moves.pulse(6, Hit.effects(effect(MobEffects.POISON, 5, 1))))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.BUBBLE, Fx.chest(p), 200, 3, 0.1))
                                .and(p -> Fx.sound(p, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.5f, 1.0f)));
    }

    // --- Turtle -------------------------------------------------------------------------

    public static SimpleKit turtle() {
        return SimpleKit.of("turtle")
                .allies(EntityTypes.TURTLE)
                .keptPassive(MobEffects.WATER_BREATHING, 1, p -> true)
                .passive(MobEffects.REGENERATION, 1, p -> KitUtil.inBiome(p, Biomes.BEACH, Biomes.SNOWY_BEACH))
                .home(p -> KitUtil.inBiome(p, Biomes.BEACH, Biomes.SNOWY_BEACH))
                .ability(new Move("shell_up", "Shell Up", 20, 20,
                        Moves.buff(effect(MobEffects.RESISTANCE, 4, 3), effect(MobEffects.SLOWNESS, 4, 7))
                                .and(p -> Fx.burst(p.level(), Fx.block(Blocks.DYED_TERRACOTTA.asList().get(net.minecraft.world.item.DyeColor.GREEN.getId())), Fx.chest(p), 25, 0.4, 0.02))
                                .and(p -> Fx.sound(p, SoundEvents.TURTLE_SHAMBLE, 1.5f, 0.6f))).lostToCurse())
                .ability(new Move("scute_toss", "Scute Toss", 10, 6,
                        Moves.volley(Moves.Throwable.SNOWBALL, 1, 1.8f, 0, Hit.damage(2).then(Hit.knock(0.6, 0.3)),
                                Fx.item(Items.TURTLE_SCUTE))
                                .and(p -> Fx.sound(p, SoundEvents.TURTLE_EGG_CRACK, 1.0f, 1.2f))))
                .ultimate("Tidal Shell",
                        Moves.teamBuff(8, effect(MobEffects.RESISTANCE, 10, 2), effect(MobEffects.REGENERATION, 10, 2),
                                        effect(MobEffects.WATER_BREATHING, 60, 1))
                                .and(p -> Fx.shockwave(p, ParticleTypes.SPLASH, 8, 8))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.BUBBLE_POP, Fx.chest(p), 80, 2, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.GENERIC_SPLASH, 2.0f, 0.6f)));
    }

    // --- Snow Golem ---------------------------------------------------------------------

    public static SimpleKit snowGolem() {
        return SimpleKit.of("snow_golem")
                .allies(EntityTypes.SNOW_GOLEM)
                .home(p -> KitUtil.inBiome(p, Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.SNOWY_TAIGA, Biomes.SNOWY_SLOPES,
                        Biomes.FROZEN_PEAKS, Biomes.GROVE))
                .onTick(EasyKits::snowGolemTick)
                .ability(new Move("snowball_storm", "Snowball Storm", 15, 8,
                        Moves.volley(Moves.Throwable.SNOWBALL, 10, 1.6f, 30,
                                        Hit.knock(0.6, 0.25).then(Hit.effects(effect(MobEffects.SLOWNESS, 2, 1))), ParticleTypes.SNOWFLAKE)
                                .and(p -> Fx.sound(p, SoundEvents.SNOW_GOLEM_SHOOT, 1.5f, 0.8f))).lostToCurse())
                .ability(new Move("frost_trail", "Frost Trail", 10, 10,
                        Moves.trail(Blocks.SNOW.defaultBlockState(), 6, 8)
                                .and(Moves.buff(effect(MobEffects.SPEED, 6, 1)))
                                .and(p -> Fx.sound(p, SoundEvents.SNOW_PLACE, 1.0f, 1.0f))))
                .ultimate("Blizzard", p -> {
                    Fx.sound(p, SoundEvents.POWDER_SNOW_STEP, 2.0f, 0.5f);
                    for (int t = 0; t < 160; t += 10) {
                        UltimateFx.later(p, Math.max(1, t), q -> {
                            Moves.pulse(12, Hit.effects(effect(MobEffects.SLOWNESS, 2, 2)).then(Hit.freeze(3))).run(q);
                            Fx.burst(q.level(), ParticleTypes.SNOWFLAKE, q.position().add(0, 3, 0), 150, 6, 0.05);
                        });
                    }
                });
    }

    private static void snowGolemTick(ServerPlayer player) {
        player.setTicksFrozen(0);
        if (player.tickCount % 40 != 0 || player.isCreative() || player.isSpectator()) return;
        boolean hot = player.level().getBiome(player.blockPosition()).value().getBaseTemperature() > 1.0f;
        boolean melting = hot || player.isInWaterOrRain() || PlayerMob.isCursed(player);
        if (melting) {
            player.hurtServer(player.level(), player.damageSources().onFire(), 1.0f);
            Fx.burst(player.level(), ParticleTypes.FALLING_WATER, Fx.chest(player), 10, 0.3, 0);
        }
    }

    // --- Cat and Ocelot -----------------------------------------------------------------

    public static SimpleKit cat() {
        return SimpleKit.of("cat")
                .scale(0.5).safeFall(Float.MAX_VALUE)
                .allies(EntityTypes.CAT, EntityTypes.OCELOT)
                .passive(MobEffects.SPEED, 1, p -> KitUtil.inBiome(p, Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE))
                .home(p -> KitUtil.inBiome(p, Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE))
                .onTick(EasyKits::scareCreepers)
                .ability(new Move("pounce", "Pounce", 15, 6,
                        Moves.dash(1.1, 0.45)
                                .and(Moves.prime(3, Hit.damage(2).then((o, t) ->
                                        Fx.burst(o.level(), ParticleTypes.SWEEP_ATTACK, t.position().add(0, 1, 0), 3, 0.3, 0))))
                                .and(p -> Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.6f))))
                .ability(new Move("night_prowl", "Night Prowl", 30, 40,
                        Moves.buff(effect(MobEffects.INVISIBILITY, 6, 1), effect(MobEffects.SPEED, 6, 1))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.LARGE_SMOKE, Fx.chest(p), 30, 0.4, 0.02))
                                .and(p -> Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.8f))))
                .ultimate("Nine Lives",
                        Moves.guard(20)
                                .and(Moves.buff(effect(MobEffects.INVISIBILITY, 5, 1), effect(MobEffects.SPEED, 5, 2)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.WITCH, Fx.chest(p), 60, 0.6, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.TOTEM_USE, 0.8f, 1.6f)));
    }

    /** Creepers and phantoms won't go after a Cat, unless it's cursed. */
    private static void scareCreepers(ServerPlayer player) {
        if (player.tickCount % 10 != 0 || PlayerMob.isCursed(player)) return;
        AABB area = player.getBoundingBox().inflate(16);
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, area,
                m -> m.getType() == EntityTypes.CREEPER || m.getType() == EntityTypes.PHANTOM)) {
            KitUtil.calm(mob, player);
        }
    }

    // --- Parrot -------------------------------------------------------------------------

    private static final List<SoundEvent> MIMIC = List.of(SoundEvents.PARROT_IMITATE_CREEPER, SoundEvents.PARROT_IMITATE_ZOMBIE,
            SoundEvents.PARROT_IMITATE_SKELETON, SoundEvents.PARROT_IMITATE_SPIDER, SoundEvents.PARROT_IMITATE_WITCH,
            SoundEvents.PARROT_IMITATE_WARDEN);

    public static SimpleKit parrot() {
        return SimpleKit.of("parrot")
                .scale(0.4).respawnInstantly().safeFall(Float.MAX_VALUE)
                .allies(EntityTypes.PARROT)
                .home(p -> KitUtil.inBiome(p, Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE))
                .onTick(p -> KitUtil.flight(p, !PlayerMob.isCursed(p), 0.03f))
                .onRemove(p -> KitUtil.flight(p, false, KitUtil.DEFAULT_FLY_SPEED))
                .ability(new Move("mimic", "Mimic", 10, 10, p -> {
                    HitResult hit = p.pick(24, 0, false);
                    Vec3 at = hit.getType() == HitResult.Type.BLOCK ? Vec3.atCenterOf(((BlockHitResult) hit).getBlockPos().above())
                            : p.getEyePosition().add(p.getLookAngle().scale(24));
                    SoundEvent sound = MIMIC.get(p.getRandom().nextInt(MIMIC.size()));
                    Fx.soundAt(p.level(), at, sound, 2.0f, 1.0f);
                    Fx.burst(p.level(), ParticleTypes.NOTE, at, 8, 0.6, 1);
                }))
                .ability(new Move("squawk", "Squawk", 15, 12,
                        Moves.pulse(5, Hit.effects(effect(MobEffects.WEAKNESS, 4, 1)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.NOTE, Fx.chest(p), 20, 1.0, 1))
                                .and(p -> Fx.sound(p, SoundEvents.PARROT_IMITATE_GHAST, 1.5f, 1.4f))))
                .ultimate("Parrot Party", p -> {
                    Moves.pulse(10, Hit.effects(effect(MobEffects.NAUSEA, 8, 1), effect(MobEffects.SLOWNESS, 8, 2))).run(p);
                    for (Mob mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(10))) KitUtil.calm(mob, p);
                    for (int t = 0; t < 160; t += 4) {
                        UltimateFx.later(p, Math.max(1, t), q -> Fx.ring(q.level(), ParticleTypes.NOTE, q.position().add(0, 1.5, 0), 4, 12));
                    }
                    Fx.sound(p, SoundEvents.NOTE_BLOCK_FLUTE.value(), 2.0f, 1.0f);
                });
    }

    // --- Panda --------------------------------------------------------------------------

    private enum Personality { AGGRESSIVE, LAZY, PLAYFUL }

    private static final Map<UUID, Personality> PERSONALITY = new HashMap<>();

    public static SimpleKit panda() {
        return SimpleKit.of("panda")
                .scale(1.2)
                .allies(EntityTypes.PANDA)
                .home(p -> KitUtil.inBiome(p, Biomes.BAMBOO_JUNGLE))
                .onTick(EasyKits::pandaTick)
                .onRemove(p -> {
                    KitUtil.passive(p, MobEffects.STRENGTH, 0, false);
                    KitUtil.passive(p, MobEffects.REGENERATION, 0, false);
                    KitUtil.passive(p, MobEffects.SPEED, 0, false);
                    PERSONALITY.remove(p.getUUID());
                })
                .ability(new Move("roll", "Roll", 15, 8,
                        Moves.dash(1.0, 0.1)
                                .and(p -> UltimateFx.later(p, 5, q -> Moves.ahead(3, Hit.knock(1.0, 0.3).then(Hit.damage(1.5f))).run(q)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.POOF, p.position(), 20, 0.5, 0.02))))
                .ability(new Move("bamboo_snack", "Bamboo Snack", 20, 25,
                        Moves.heal(4)
                                .and(p -> Fx.burst(p.level(), Fx.item(Items.BAMBOO), Fx.chest(p), 20, 0.3, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.PANDA_EAT, 1.0f, 1.0f))))
                .ultimate("Bamboo Forest",
                        Moves.cage(Blocks.BAMBOO_BLOCK.defaultBlockState(), 5, 4, 8)
                                .and(Moves.pulse(5, Hit.effects(effect(MobEffects.SLOWNESS, 8, 1))))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.CHERRY_LEAVES, p.position().add(0, 3, 0), 120, 4, 0.02))
                                .and(p -> Fx.sound(p, SoundEvents.BAMBOO_PLACE, 2.0f, 0.6f)));
    }

    private static void pandaTick(ServerPlayer player) {
        Personality personality = PERSONALITY.computeIfAbsent(player.getUUID(),
                u -> Personality.values()[player.getRandom().nextInt(Personality.values().length)]);
        boolean cursed = PlayerMob.isCursed(player);
        KitUtil.passive(player, MobEffects.STRENGTH, 0, !cursed && personality == Personality.AGGRESSIVE);
        KitUtil.passive(player, MobEffects.REGENERATION, 0, !cursed && personality == Personality.LAZY);
        KitUtil.passive(player, MobEffects.SPEED, 0, !cursed && personality == Personality.PLAYFUL);
        // Weak panda while cursed: sneezes now and then, and sometimes drops what it's holding.
        if (cursed && player.tickCount % 300 == 0) {
            Fx.sound(player, SoundEvents.PANDA_SNEEZE, 1.0f, 1.0f);
            Fx.burst(player.level(), ParticleTypes.SNEEZE, player.getEyePosition(), 10, 0.2, 0.05);
            if (player.getRandom().nextInt(4) == 0 && !player.getMainHandItem().isEmpty()) {
                ItemStack held = player.getMainHandItem().copy();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.spawnAtLocation(player.level(), held);
            }
        }
    }

    // --- Polar Bear ---------------------------------------------------------------------

    public static SimpleKit polarBear() {
        return SimpleKit.of("polar_bear")
                .scale(1.3)
                .allies(EntityTypes.POLAR_BEAR)
                .passive(MobEffects.STRENGTH, 1, EasyKits::snowy)
                .passive(MobEffects.DOLPHINS_GRACE, 1, ServerPlayer::isInWater)
                .home(EasyKits::snowy)
                .onTick(p -> p.setTicksFrozen(0))
                .ability(new Move("maul", "Maul", 15, 6,
                        Moves.prime(3, Hit.damage(3).then(Hit.knock(1.0, 0.35)).then((o, t) ->
                                        Fx.burst(o.level(), Fx.block(Blocks.SNOW_BLOCK), t.position().add(0, 1, 0), 30, 0.4, 0.1)))
                                .and(p -> Fx.sound(p, SoundEvents.POLAR_BEAR_WARNING, 1.2f, 1.0f))))
                .ability(new Move("rear_up", "Rear Up", 25, 25,
                        Moves.pulse(6, Hit.effects(effect(MobEffects.SLOWNESS, 4, 2)))
                                .and(p -> Fx.shockwave(p, ParticleTypes.SNOWFLAKE, 6, 6))
                                .and(p -> Fx.sound(p, SoundEvents.POLAR_BEAR_WARNING, 2.0f, 0.6f))).lostToCurse())
                .ultimate("Avalanche",
                        Moves.ahead(10, Hit.effects(effect(MobEffects.SLOWNESS, 5, 3)).then(Hit.freeze(4))
                                        .then(Hit.knock(1.2, 0.3)).then(Hit.damage(2)))
                                .and(p -> {
                                    Vec3 look = Moves.flatLook(p);
                                    for (int i = 1; i <= 10; i++) {
                                        Vec3 at = p.position().add(look.scale(i)).add(0, 0.5, 0);
                                        UltimateFx.later(p, i, q -> Fx.burst(q.level(), Fx.block(Blocks.SNOW_BLOCK), at, 40, 1.2, 0.1));
                                    }
                                })
                                .and(p -> Fx.sound(p, SoundEvents.SNOW_BREAK, 2.0f, 0.4f)));
    }

    private static boolean snowy(ServerPlayer player) {
        return player.level().getBiome(player.blockPosition()).value().coldEnoughToSnow(player.blockPosition(),
                player.level().getSeaLevel());
    }

    // --- Goat ---------------------------------------------------------------------------

    public static SimpleKit goat() {
        return SimpleKit.of("goat")
                .allies(EntityTypes.GOAT)
                .passive(MobEffects.JUMP_BOOST, 2)
                .passive(MobEffects.SPEED, 1, EasyKits::mountains)
                .home(EasyKits::mountains)
                .safeFall(10)
                .ability(new Move("ram", "Ram", 20, 10,
                        Moves.dash(1.4, 0.15)
                                .and(p -> UltimateFx.later(p, 5, q -> {
                                    Moves.ahead(2.5, Hit.knock(2.0, 0.6).then(Hit.damage(2))).run(q);
                                    Fx.sound(q, SoundEvents.GOAT_RAM_IMPACT, 1.5f, 1.0f);
                                }))
                                .and(p -> Fx.sound(p, SoundEvents.GOAT_SCREAMING_PREPARE_RAM, 1.0f, 1.0f))).lostToCurse())
                .ability(new Move("goat_horn", "Goat Horn", 30, 45,
                        Moves.teamBuff(10, effect(MobEffects.SPEED, 10, 1), effect(MobEffects.STRENGTH, 10, 1))
                                .and(p -> Fx.shockwave(p, ParticleTypes.NOTE, 10, 8))
                                .and(p -> Fx.sound(p, SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), 3.0f, 1.0f))))
                .ultimate("Mountain's Call",
                        Moves.pulse(10, Hit.knock(2.2, 0.7).then(Hit.damage(2)))
                                .and(p -> Fx.shockwave(p, Fx.block(Blocks.STONE), 10, 8))
                                .and(p -> Fx.sound(p, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(3).value(), 4.0f, 0.8f)));
    }

    private static boolean mountains(ServerPlayer player) {
        return KitUtil.inBiome(player, Biomes.MEADOW, Biomes.GROVE, Biomes.SNOWY_SLOPES, Biomes.FROZEN_PEAKS, Biomes.JAGGED_PEAKS,
                Biomes.STONY_PEAKS, Biomes.WINDSWEPT_HILLS);
    }

    /** Clears per-player state when someone leaves. */
    public static void forget(UUID uuid) {
        DRY_TICKS.remove(uuid);
        PERSONALITY.remove(uuid);
    }
}
