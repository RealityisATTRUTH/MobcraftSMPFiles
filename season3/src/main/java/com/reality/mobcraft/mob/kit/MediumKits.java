package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.MobKit;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Move;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.Scenery;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import com.reality.mobcraft.mob.kit.moves.TempBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/**
 * The second group of mobs built from the shared moves in kit.moves. Same
 * shape as EasyKits, but these also aim, summon packs that hunt on their own,
 * steal, climb and dig. Numbers come from the MobCraft mob roles sheet, and
 * the Mob Guide has the player-facing text for each.
 */
public final class MediumKits {

    private MediumKits() {}

    // --- Zombie, with the Husk, Drowned and Zombified Piglin as its forms ------------------

    /** The kind of zombie you are depends on where you stand. */
    private static EntityType<? extends Mob> zombieForm(ServerPlayer player) {
        if (player.isInWater()) return EntityTypes.DROWNED;
        if (player.level().dimension() == Level.NETHER) return EntityTypes.ZOMBIFIED_PIGLIN;
        if (KitUtil.inBiome(player, Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS)) return EntityTypes.HUSK;
        return EntityTypes.ZOMBIE;
    }

    public static SimpleKit zombie() {
        return SimpleKit.of("zombie")
                .undead()
                .attribute(Attributes.ARMOR, 4, AttributeModifier.Operation.ADD_VALUE)
                .allies(EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.DROWNED, EntityTypes.ZOMBIE_VILLAGER,
                        EntityTypes.ZOMBIFIED_PIGLIN, EntityTypes.GIANT)
                .passive(MobEffects.WATER_BREATHING, 1, ServerPlayer::isInWater)
                .passive(MobEffects.FIRE_RESISTANCE, 1, p -> p.level().dimension() == Level.NETHER)
                .home(p -> p.level().dimension() == Level.OVERWORLD && p.level().getSkyDarken() >= 4)
                .onMelee((owner, target) -> {
                    if (zombieForm(owner) == EntityTypes.HUSK) effect(MobEffects.HUNGER, 7, 1).give(target);
                })
                .onTick(p -> {
                    if (PlayerMob.isCursed(p)) burnInSun(p);
                })
                .ability(new Move("infect", "Infect", 15, 8,
                        Moves.prime(5, Hit.effects(effect(MobEffects.HUNGER, 8, 2), effect(MobEffects.WEAKNESS, 8, 1))
                                        .then((o, t) -> Fx.burst(o.level(), Fx.dust(0x5E8C3A, 1.4f), t.position().add(0, 1, 0), 30, 0.4, 0.02))
                                        .then((o, t) -> Fx.sound(o, SoundEvents.ZOMBIE_INFECT, 1.0f, 0.8f)))
                                .and(p -> Fx.burst(p.level(), Fx.dust(0x5E8C3A, 1.0f), Fx.chest(p), 12, 0.3, 0.02))
                                .and(p -> Fx.sound(p, SoundEvents.ZOMBIE_AMBIENT, 1.0f, 0.7f))))
                .ability(new Move("rise", "Rise", 30, 30, p -> {
                    Moves.pack(zombieForm(p), 3, 30, "", 2.5).run(p);
                    for (int i = 0; i < 3; i++) graveBurst(p, p.position().add(UltimateFx.around(i, 3, 0).scale(2.5)));
                    Fx.sound(p, SoundEvents.ROOTED_DIRT_BREAK, 2.0f, 0.5f);
                    Fx.sound(p, SoundEvents.ZOMBIE_AMBIENT, 1.2f, 0.6f);
                }).lostToCurse())
                .ultimate("Outbreak", p -> {
                    Outbreak.start(p, 10);
                    Moves.pulse(12, Hit.effects(effect(MobEffects.DARKNESS, 10, 1), effect(MobEffects.HUNGER, 10, 1))).run(p);
                    Fx.shockwave(p, Fx.dust(0x3E5C2A, 1.8f), 12, 10);
                    Moves.every(10, 10, q -> Fx.burst(q.level(), ParticleTypes.LARGE_SMOKE, q.position().add(0, 2.5, 0), 40, 5, 0.01)).run(p);
                    Fx.sound(p, SoundEvents.BELL_RESONATE, 2.0f, 0.5f);
                    Fx.sound(p, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 2.0f, 0.5f);
                })
                .onRemove(p -> Outbreak.forget(p.getUUID()));
    }

    /** Dirt flying up where something digs out of the ground. */
    static void graveBurst(ServerPlayer player, Vec3 at) {
        BlockState under = player.level().getBlockState(BlockPos.containing(at).below());
        ParticleOptions dirt = Fx.block(under.isAir() ? Blocks.DIRT : under.getBlock());
        Fx.burst(player.level(), dirt, at.add(0, 0.2, 0), 40, 0.4, 0.15);
        Fx.column(player.level(), dirt, at, 1.6, 16);
    }

    private static void burnInSun(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        if (SkeletonKit.inSunlight(player) && player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                && player.getRemainingFireTicks() < 40) {
            player.igniteForSeconds(4);
        }
    }

    // --- Spider and Cave Spider -----------------------------------------------------------

    public static SimpleKit spider() {
        BlockState web = Blocks.COBWEB.defaultBlockState();
        return SimpleKit.of("spider")
                .scale(0.8).safeFall(8)
                .allies(EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER)
                .home(p -> p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 7)
                .onTick(SpiderClimb::tick)
                .onRemove(SpiderClimb::remove)
                .onMelee(LegArms::afterHit)
                .whenHurt(LegArms::afterHurt)
                .block(LegArms::blocks)
                .onKey(MediumKits::legKey)
                .ability(new Move("web_shot", "Web Shot", 15, 10,
                        Moves.aim(16, (o, t) -> {
                            Fx.line(o.level(), ParticleTypes.ITEM_COBWEB, o.getEyePosition().add(0, -0.2, 0), t.position().add(0, 0.8, 0), 0.25);
                            TempBlocks.place(o.level(), t.blockPosition(), web, 100);
                            TempBlocks.place(o.level(), t.blockPosition().above(), web, 100);
                            effect(MobEffects.SLOWNESS, 5, 2).give(t);
                            Fx.soundAt(o.level(), t.position(), SoundEvents.COBWEB_PLACE, 1.5f, 0.8f);
                        }).and(p -> Fx.sound(p, SoundEvents.SPIDER_AMBIENT, 1.0f, 1.5f))).needsTarget(16))
                .ability(new Move("venom_bite", "Venom Bite", 10, 5,
                        Moves.prime(3, Hit.effects(effect(MobEffects.POISON, 5, 2))
                                        .then((o, t) -> Fx.burst(o.level(), Fx.dust(0x6FA030, 1.2f), t.position().add(0, 1, 0), 25, 0.4, 0.02)))
                                .and(p -> Fx.sound(p, SoundEvents.SPIDER_HURT, 1.0f, 0.6f))))
                .ability(new Move("leg_grab", "Leg Grab", 25, 20, Moves.aim(LegArms.GRAB_RANGE, LegArms::grab))
                        .only(SpiderHarness::worn, "Your legs need a Weaver's Harness for that.")
                        .needsTarget(LegArms.GRAB_RANGE)
                        .only(LegArms::canLift, "They're too big to lift.")
                        .lostToCurse())
                .ultimate("Brood", p -> {
                    for (int i = 0; i < 45; i++) {
                        double angle = p.getRandom().nextDouble() * Math.PI * 2;
                        double out = 2 + p.getRandom().nextDouble() * 7;
                        double x = p.getX() + Math.cos(angle) * out;
                        double z = p.getZ() + Math.sin(angle) * out;
                        double y = KitUtil.groundY(p.level(), x, p.getY(), z);
                        if (!Double.isNaN(y)) TempBlocks.place(p.level(), BlockPos.containing(x, y, z), web, 200);
                    }
                    Moves.pack(EntityTypes.CAVE_SPIDER, 8, 12, "", 4).run(p);
                    Fx.burst(p.level(), ParticleTypes.ITEM_COBWEB, p.position().add(0, 4, 0), 200, 4, 0.05);
                    Fx.shockwave(p, ParticleTypes.WHITE_ASH, 9, 8);
                    Fx.sound(p, SoundEvents.SPIDER_AMBIENT, 2.0f, 0.4f);
                    Fx.sound(p, SoundEvents.COBWEB_BREAK, 2.0f, 0.5f);
                });
    }

    /** V throws whoever the legs are holding. Sneak + V opens the harness. */
    private static boolean legKey(ServerPlayer player, int slot, boolean sneaking) {
        if (slot != MobKit.ABILITY_3 || !SpiderHarness.worn(player)) return false;
        if (LegArms.isHolding(player)) LegArms.hurl(player);
        else if (sneaking) SpiderHarness.open(player);
        else return false;
        return true;
    }

    // --- Wolf -----------------------------------------------------------------------------

    private static void growl(ServerPlayer player, float volume, float pitch) {
        Fx.sound(player, SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.ANGRY).adultSounds().growlSound().value(), volume, pitch);
    }

    public static SimpleKit wolf() {
        return SimpleKit.of("wolf")
                .scale(0.5)
                .allies(EntityTypes.WOLF)
                .passive(MobEffects.SPEED, 1)
                .homePassive(MobEffects.STRENGTH, 1)
                .home(MediumKits::woods)
                .ability(new Move("howl", "Howl", 30, 30,
                        Moves.pack(EntityTypes.WOLF, 3, 30, "", 3)
                                .and(p -> Fx.shockwave(p, Fx.dust(0xE6ECFF, 1.5f), 10, 12))
                                .and(p -> Fx.column(p.level(), ParticleTypes.END_ROD, p.position().add(0, 1, 0), 6, 30))
                                .and(p -> growl(p, 2.5f, 0.5f))).lostToCurse())
                .ability(new Move("lunge", "Lunge", 15, 6,
                        Moves.dash(1.2, 0.35)
                                .and(Moves.prime(3, Hit.damage(1.5f).then((o, t) ->
                                        Fx.burst(o.level(), ParticleTypes.SWEEP_ATTACK, t.position().add(0, 0.8, 0), 3, 0.3, 0))))
                                .and(p -> growl(p, 1.0f, 1.2f))))
                .ultimate("Pack Hunt",
                        Moves.pack(EntityTypes.WOLF, 10, 15, "", 9)
                                .and(Moves.buff(effect(MobEffects.SPEED, 15, 2)))
                                .and(Moves.reveal(24, 15))
                                .and(p -> Fx.shockwave(p, Fx.dust(0xC02020, 1.8f), 16, 14))
                                .and(p -> growl(p, 4.0f, 0.4f)));
    }

    private static boolean woods(ServerPlayer player) {
        return KitUtil.inBiome(player, Biomes.TAIGA, Biomes.SNOWY_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA,
                Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.DAPPLED_FOREST, Biomes.DARK_FOREST, Biomes.GROVE);
    }

    // --- Fox ------------------------------------------------------------------------------

    public static SimpleKit fox() {
        return SimpleKit.of("fox")
                .scale(0.5).safeFall(8)
                .allies(EntityTypes.FOX)
                .keptPassive(MobEffects.NIGHT_VISION, 1, p -> true)
                .attribute(Attributes.SNEAKING_SPEED, 0.45, AttributeModifier.Operation.ADD_VALUE)
                .homePassive(MobEffects.SPEED, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.TAIGA, Biomes.SNOWY_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA))
                .ability(new Move("snatch", "Snatch", 25, 40, Moves.aim(5, (o, t) -> Theft.steal(o, t, 10)))
                        .needsTarget(5)
                        .only(p -> Theft.canRob(Moves.aimedAt(p, 5)), "They have nothing in their hand to take.")
                        .lostToCurse())
                .ability(new Move("fox_leap", "Fox Leap", 15, 6,
                        Moves.dash(0.9, 0.8)
                                .and(Moves.prime(3, Hit.damage(1.5f).then((o, t) ->
                                        Fx.burst(o.level(), Fx.dust(0xE8792B, 1.3f), t.position().add(0, 0.8, 0), 25, 0.4, 0.02))))
                                .and(Moves.every(1, 0.6, p -> Fx.burst(p.level(), Fx.dust(0xE8792B, 1.2f), Fx.chest(p), 4, 0.1, 0)))
                                .and(p -> Fx.sound(p, SoundEvents.FOX_AGGRO, 1.0f, 1.1f))))
                .ultimate("Night Raid",
                        Moves.buff(effect(MobEffects.INVISIBILITY, 10, 1), effect(MobEffects.SPEED, 10, 2))
                                .and(Moves.onHits(10, (o, t) -> Theft.steal(o, t, 10)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.LARGE_SMOKE, Fx.chest(p), 60, 0.6, 0.04))
                                .and(p -> Fx.burst(p.level(), Fx.dust(0xE8792B, 1.5f), Fx.chest(p), 40, 0.8, 0.02))
                                .and(p -> Fx.sound(p, SoundEvents.FOX_SCREECH, 2.0f, 0.8f)));
    }

    // --- Bee ------------------------------------------------------------------------------

    public static SimpleKit bee() {
        return SimpleKit.of("bee")
                .scale(0.35).respawnInstantly().safeFall(Float.MAX_VALUE)
                .allies(EntityTypes.BEE)
                .homePassive(MobEffects.REGENERATION, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.FLOWER_FOREST, Biomes.MEADOW, Biomes.CHERRY_GROVE, Biomes.SUNFLOWER_PLAINS))
                .onTick(p -> KitUtil.flight(p, !PlayerMob.isCursed(p), 0.03f))
                .onRemove(p -> KitUtil.flight(p, false, KitUtil.DEFAULT_FLY_SPEED))
                .ability(new Move("sting", "Sting", 15, 8,
                        Moves.prime(4, Hit.effects(effect(MobEffects.POISON, 5, 2))
                                        .then((o, t) -> Fx.burst(o.level(), Fx.dust(0xFFD83A, 1.4f), t.position().add(0, 1, 0), 25, 0.3, 0.02))
                                        .then((o, t) -> Fx.sound(o, SoundEvents.BEE_STING, 1.5f, 1.0f)))
                                .and(p -> Fx.sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 1.0f, 1.2f))))
                .ability(new Move("pollinate", "Pollinate", 20, 20, MediumKits::pollinate))
                .ultimate("The Swarm",
                        Moves.pack(EntityTypes.BEE, 10, 12, "", 2)
                                .and(Moves.every(4, 12, p -> Fx.burst(p.level(), Fx.dust(0xFFD83A, 1.0f), Fx.chest(p), 10, 1.5, 0.02)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.FALLING_HONEY, p.position().add(0, 2, 0), 60, 1.5, 0))
                                .and(p -> Fx.sound(p, SoundEvents.BEEHIVE_EXIT, 2.0f, 0.6f))
                                .and(p -> Fx.sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 3.0f, 0.8f)));
    }

    /** Crops within 5 blocks grow one stage, in a wave going outward. Only plants a vanilla bee can grow. */
    private static void pollinate(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos center = player.blockPosition();
        for (BlockPos spot : BlockPos.betweenClosed(center.offset(-5, -3, -5), center.offset(5, 2, 5))) {
            double distance = Math.sqrt(spot.distSqr(center));
            if (distance > 5.5 || nextStage(level.getBlockState(spot)) == null) continue;
            BlockPos pos = spot.immutable();
            UltimateFx.later(player, 1 + (int) (distance * 3), p -> {
                BlockState grown = nextStage(level.getBlockState(pos));
                if (grown == null) return;
                level.setBlockAndUpdate(pos, grown);
                Fx.burst(level, ParticleTypes.HAPPY_VILLAGER, Vec3.atCenterOf(pos), 6, 0.3, 0);
            });
        }
        Fx.burst(level, ParticleTypes.FALLING_NECTAR, player.position().add(0, 2, 0), 120, 3, 0);
        Fx.sound(player, SoundEvents.BEE_POLLINATE, 1.5f, 1.0f);
    }

    /** The plant one stage older, or null if it isn't a growing crop. */
    private static BlockState nextStage(BlockState state) {
        if (!state.is(BlockTags.BEE_GROWABLES) || state.is(BlockTags.CAVE_VINES)) return null;
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                int now = state.getValue(age);
                return age.getPossibleValues().contains(now + 1) ? state.setValue(age, now + 1) : null;
            }
        }
        return null;
    }

    // --- Frog -----------------------------------------------------------------------------

    public static SimpleKit frog() {
        return SimpleKit.of("frog")
                .scale(0.5).safeFall(12)
                .allies(EntityTypes.FROG, EntityTypes.TADPOLE)
                .passive(MobEffects.JUMP_BOOST, 2)
                .keptPassive(MobEffects.WATER_BREATHING, 1, p -> true)
                .passive(MobEffects.DOLPHINS_GRACE, 1, ServerPlayer::isInWater)
                .home(p -> KitUtil.inBiome(p, Biomes.SWAMP, Biomes.MANGROVE_SWAMP))
                .ability(new Move("tongue_grab", "Tongue Grab", 20, 12,
                        // Damage first: a hit's own knockback would cancel the pull.
                        Moves.aim(12, Hit.damage(1).then(Hit.pull(0.4)).then((o, t) -> {
                            Fx.line(o.level(), Fx.dust(0xE87A9A, 1.3f), o.getEyePosition().add(0, -0.1, 0), t.position().add(0, t.getBbHeight() * 0.6, 0), 0.12);
                            Fx.soundAt(o.level(), t.position(), SoundEvents.FROG_EAT, 1.0f, 0.9f);
                        })).and(p -> Fx.sound(p, SoundEvents.FROG_TONGUE, 1.5f, 1.0f))).needsTarget(12).lostToCurse())
                .ability(new Move("frog_leap", "Leap", 10, 4,
                        Moves.dash(1.3, 0.65)
                                .and(p -> Fx.burst(p.level(), ParticleTypes.ITEM_SLIME, p.position(), 20, 0.3, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.FROG_LONG_JUMP, 1.2f, 1.0f))))
                .ultimate("Swamp Song",
                        Moves.every(20, 8, Moves.pulse(12, Hit.effects(effect(MobEffects.SLOWNESS, 2, 3)))
                                .and(p -> Fx.shockwave(p, ParticleTypes.SPLASH, 12, 8))
                                .and(p -> Fx.shockwave(p, Fx.dust(0x5C7A3A, 1.6f), 12, 8))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.NOTE, p.position().add(0, 2, 0), 6, 1.5, 1))
                                .and(p -> Fx.sound(p, SoundEvents.FROG_AMBIENT, 3.0f, 0.5f + p.getRandom().nextFloat() * 0.5f))));
    }

    // --- Armadillo ------------------------------------------------------------------------

    private static final KitUtil.Timers ROLLED = new KitUtil.Timers();

    public static SimpleKit armadillo() {
        return SimpleKit.of("armadillo")
                .scale(0.5)
                .allies(EntityTypes.ARMADILLO)
                .homePassive(MobEffects.SPEED, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA, Biomes.BADLANDS,
                        Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS))
                .incoming((p, source, amount) -> fromWolf(source) ? amount * 0.5f : amount)
                .onTick(p -> {
                    if (p.tickCount % 10 != 0 || PlayerMob.isCursed(p)) return;
                    KitUtil.calmAllies(p, 16, mob -> mob.getType() == EntityTypes.WOLF);
                })
                .whenHurt(p -> {
                    if (!ROLLED.active(p)) return;
                    Fx.burst(p.level(), ParticleTypes.ELECTRIC_SPARK, Fx.chest(p), 25, 0.4, 0.3);
                    Fx.sound(p, SoundEvents.ARMADILLO_HURT_REDUCED, 1.5f, 1.0f);
                })
                .onRemove(p -> ROLLED.forget(p.getUUID()))
                .ability(new Move("roll_up", "Roll Up", 20, 15,
                        Moves.buff(effect(MobEffects.RESISTANCE, 5, 4), effect(MobEffects.SLOWNESS, 5, 7))
                                .and(p -> ROLLED.start(p, 100))
                                .and(p -> Fx.burst(p.level(), Fx.item(Items.ARMADILLO_SCUTE), Fx.chest(p), 25, 0.3, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.ARMADILLO_ROLL, 1.5f, 0.8f))).lostToCurse())
                .ability(new Move("scute_shed", "Scute Shed", 30, 60, p -> {
                    p.spawnAtLocation(p.level(), new ItemStack(Items.ARMADILLO_SCUTE));
                    Fx.sound(p, SoundEvents.ARMADILLO_SCUTE_DROP, 1.5f, 1.0f);
                    Fx.burst(p.level(), Fx.item(Items.ARMADILLO_SCUTE), Fx.chest(p), 10, 0.3, 0.05);
                }))
                .ultimate("Living Boulder", p -> {
                    KitUtil.effect(p, MobEffects.RESISTANCE, 160, 2);
                    ROLLED.start(p, 160);
                    Fx.sound(p, SoundEvents.ARMADILLO_ROLL, 2.5f, 0.5f);
                    Moves.every(4, 8, q -> {
                        Vec3 look = Moves.flatLook(q);
                        q.setDeltaMovement(look.x * 0.6, q.onGround() ? 0.08 : q.getDeltaMovement().y, look.z * 0.6);
                        KitUtil.syncMotion(q);
                        Moves.pulse(2.5, Hit.knock(1.5, 0.5).then(Hit.damage(1.5f))).run(q);
                        Fx.burst(q.level(), Fx.block(Blocks.COARSE_DIRT), q.position().add(0, 0.2, 0), 14, 0.4, 0.05);
                    }).run(p);
                });
    }

    private static boolean fromWolf(DamageSource source) {
        if (source.getEntity() == null) return false;
        return source.getEntity().getType() == EntityTypes.WOLF
                || (source.getEntity() instanceof ServerPlayer player && PlayerMob.has(player, MobType.WOLF));
    }

    // --- Dolphin --------------------------------------------------------------------------

    public static SimpleKit dolphin() {
        return SimpleKit.of("dolphin")
                .allies(EntityTypes.DOLPHIN)
                .keptPassive(MobEffects.WATER_BREATHING, 1, p -> true)
                .passive(MobEffects.DOLPHINS_GRACE, 1, ServerPlayer::isInWater)
                .home(ServerPlayer::isInWater)
                .onTick(p -> {
                    EasyKits.dryOut(p, 2400);
                    if (p.tickCount % 20 != 0 || !p.isInWater() || PlayerMob.isCursed(p)) return;
                    for (ServerPlayer ally : UltimateFx.allies(p, 10)) {
                        if (ally != p && ally.isInWater()) KitUtil.effect(ally, MobEffects.DOLPHINS_GRACE, 60, 0);
                    }
                })
                .onRemove(p -> EasyKits.forget(p.getUUID()))
                .ability(new Move("treasure_sense", "Treasure Sense", 30, 60, MediumKits::treasureSense))
                .ability(new Move("dolphin_leap", "Leap", 10, 4, p -> {
                    Vec3 look = p.getLookAngle();
                    p.setDeltaMovement(look.x * 1.3, Math.max(0.9, look.y * 1.3), look.z * 1.3);
                    KitUtil.syncMotion(p);
                    Fx.burst(p.level(), ParticleTypes.SPLASH, p.position(), 60, 0.5, 0.2);
                    Moves.every(1, 0.8, q -> Fx.burst(q.level(), ParticleTypes.FALLING_WATER, Fx.chest(q), 5, 0.2, 0)).run(p);
                    Fx.sound(p, SoundEvents.DOLPHIN_JUMP, 1.5f, 1.0f);
                }).onlyInWater())
                .ultimate("Pod Rush",
                        Moves.pack(EntityTypes.DOLPHIN, 6, 12, "", 3)
                                .and(Moves.teamBuff(12, effect(MobEffects.DOLPHINS_GRACE, 12, 1), effect(MobEffects.WATER_BREATHING, 60, 1),
                                        effect(MobEffects.SPEED, 12, 2)))
                                .and(Moves.every(8, 6, p -> {
                                    Vec3 look = p.getLookAngle();
                                    for (ServerPlayer ally : UltimateFx.allies(p, 12)) {
                                        if (!ally.isInWater()) continue;
                                        ally.setDeltaMovement(look.scale(1.1));
                                        KitUtil.syncMotion(ally);
                                        Fx.burst(ally.level(), ParticleTypes.BUBBLE_COLUMN_UP, ally.position(), 12, 0.4, 0.1);
                                    }
                                }))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.DOLPHIN, Fx.chest(p), 150, 3, 0.1))
                                .and(p -> Fx.sound(p, SoundEvents.DOLPHIN_PLAY, 3.0f, 0.9f)));
    }

    private static final String[] COMPASS = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};

    /** A trail of bubbles runs off toward the nearest shipwreck or ocean ruin for 10 seconds. */
    private static void treasureSense(ServerPlayer player) {
        BlockPos found = player.level().findNearestMapStructure(StructureTags.DOLPHIN_LOCATED, player.blockPosition(), 50, false);
        Fx.sound(player, SoundEvents.DOLPHIN_AMBIENT_WATER, 1.5f, 1.2f);
        if (found == null) {
            KitUtil.actionBar(player, "No shipwreck or ruin anywhere near.");
            return;
        }
        Moves.every(10, 10, p -> {
            Vec3 to = new Vec3(found.getX() + 0.5 - p.getX(), 0, found.getZ() + 0.5 - p.getZ());
            double distance = to.length();
            if (distance > 2) {
                Vec3 dir = to.normalize();
                Vec3 from = p.getEyePosition().add(dir);
                Fx.line(p.level(), p.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.NAUTILUS, from, from.add(dir.scale(10)), 0.4);
                Fx.line(p.level(), ParticleTypes.GLOW, from, from.add(dir.scale(10)), 1.5);
            }
            int point = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-to.x, to.z)) / 45), 8);
            KitUtil.actionBar(p, "Treasure: " + (int) distance + " blocks " + COMPASS[point] + ".");
        }).run(player);
    }

    // --- Hoglin and Zoglin ------------------------------------------------------------------

    public static SimpleKit hoglin() {
        return SimpleKit.of("hoglin")
                .scale(1.25)
                .allies(EntityTypes.HOGLIN, EntityTypes.ZOGLIN).alliesTurnWhileCursed()
                .attribute(Attributes.KNOCKBACK_RESISTANCE, 0.5, AttributeModifier.Operation.ADD_VALUE)
                .homePassive(MobEffects.STRENGTH, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.CRIMSON_FOREST))
                .onTick(p -> {
                    // Warped fungus, warped portals and respawn anchors scare hoglins, and you.
                    if (p.tickCount % 40 != 0 || p.isCreative() || p.isSpectator()) return;
                    BlockPos at = p.blockPosition();
                    if (BlockPos.betweenClosedStream(at.offset(-7, -4, -7), at.offset(7, 4, 7))
                            .noneMatch(pos -> p.level().getBlockState(pos).is(BlockTags.HOGLIN_REPELLENTS))) return;
                    KitUtil.effect(p, MobEffects.WEAKNESS, 60, 0);
                    KitUtil.actionBar(p, "Something warped nearby scares you.");
                })
                .ability(new Move("toss", "Toss", 15, 8,
                        Moves.aim(4.5, Hit.damage(2).then(Hit.knock(0.35, 1.05)).then((o, t) -> {
                            Fx.ring(o.level(), Fx.dust(0xC03030, 1.6f), t.position().add(0, 0.2, 0), 1.2, 24);
                            Fx.column(o.level(), Fx.dust(0xC03030, 1.4f), t.position(), 4, 24);
                        })).and(p -> Fx.sound(p, SoundEvents.HOGLIN_ATTACK, 1.5f, 0.9f))).needsTarget(4.5))
                .ability(new Move("tusk_charge", "Charge", 20, 12,
                        Moves.dash(1.5, 0.15)
                                .and(p -> UltimateFx.later(p, 5, q -> Moves.ahead(3.5, Hit.knock(1.5, 0.45).then(Hit.damage(2.5f))).run(q)))
                                .and(Moves.every(2, 0.6, p -> Fx.burst(p.level(), Fx.block(Blocks.CRIMSON_NYLIUM), p.position(), 12, 0.4, 0.05)))
                                .and(p -> Fx.sound(p, SoundEvents.HOGLIN_ANGRY, 1.5f, 0.8f))).lostToCurse())
                .ultimate("Stampede",
                        Moves.pack(EntityTypes.HOGLIN, 6, 12, "IsImmuneToZombification:1b", 4)
                                .and(Moves.pulse(8, Hit.knock(1.2, 0.6).then(Hit.damage(2))))
                                .and(p -> Fx.shockwave(p, Fx.block(Blocks.CRIMSON_NYLIUM), 8, 8))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.CRIMSON_SPORE, p.position().add(0, 2, 0), 200, 5, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.HOGLIN_ANGRY, 3.0f, 0.5f)));
    }

    // --- Witch ----------------------------------------------------------------------------

    private static final List<Hit.Effect> HEXES = List.of(effect(MobEffects.POISON, 6, 2), effect(MobEffects.SLOWNESS, 8, 3),
            effect(MobEffects.WEAKNESS, 10, 1), effect(MobEffects.BLINDNESS, 4, 1), effect(MobEffects.MINING_FATIGUE, 10, 2));
    private static final int[] HEX_COLORS = {0x4E9331, 0x5A6C81, 0x484D48, 0x1F1F23, 0x4A4217};
    private static final List<Hit.Effect> BREWS = List.of(effect(MobEffects.SPEED, 20, 2), effect(MobEffects.STRENGTH, 15, 1),
            effect(MobEffects.REGENERATION, 10, 2), effect(MobEffects.RESISTANCE, 15, 1), effect(MobEffects.INVISIBILITY, 15, 1),
            effect(MobEffects.FIRE_RESISTANCE, 60, 1));

    private static Move.Action hex(int count, float spread) {
        return p -> {
            int pick = p.getRandom().nextInt(HEXES.size());
            Moves.potions(count, spread, HEX_COLORS[pick], Hit.effects(HEXES.get(pick))).run(p);
        };
    }

    public static SimpleKit witch() {
        return SimpleKit.of("witch")
                .allies(EntityTypes.WITCH)
                .homePassive(MobEffects.REGENERATION, 1)
                .home(p -> KitUtil.inStructure(p, BuiltinStructures.SWAMP_HUT))
                .incoming((p, source, amount) -> !PlayerMob.isCursed(p)
                        && (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)) ? amount * 0.5f : amount)
                .ability(new Move("hex_splash", "Hex Splash", 15, 8,
                        hex(1, 0)
                                .and(p -> Fx.burst(p.level(), ParticleTypes.WITCH, Fx.chest(p), 20, 0.4, 0.05))
                                .and(p -> Fx.sound(p, SoundEvents.WITCH_THROW, 1.2f, 0.8f))))
                .ability(new Move("brew", "Brew", 25, 30, p -> {
                    List<Hit.Effect> shelf = PlayerMob.isCursed(p) ? HEXES : BREWS;   // cursed, the brew always goes wrong
                    Hit.Effect brew = shelf.get(p.getRandom().nextInt(shelf.size()));
                    brew.give(p);
                    KitUtil.actionBar(p, "You brewed " + brew.effect().value().getDisplayName().getString() + ".");
                    Fx.sound(p, SoundEvents.WITCH_DRINK, 1.5f, 1.0f);
                    Fx.burst(p.level(), ParticleTypes.WITCH, p.getEyePosition(), 25, 0.3, 0.1);
                    Fx.burst(p.level(), Fx.dust(brew.effect().value().getColor(), 1.2f), Fx.chest(p), 30, 0.4, 0.02);
                }))
                .ultimate("Coven",
                        Moves.pack(EntityTypes.WITCH, 3, 15, "", 3)
                                .and(Moves.every(40, 8, hex(5, 70)
                                        .and(p -> Fx.ring(p.level(), ParticleTypes.WITCH, p.position().add(0, 0.3, 0), 3, 40))
                                        .and(p -> Fx.sound(p, SoundEvents.WITCH_THROW, 1.5f, 0.6f))))
                                .and(p -> Fx.shockwave(p, ParticleTypes.WITCH, 6, 8))
                                .and(p -> Fx.sound(p, SoundEvents.WITCH_CELEBRATE, 3.0f, 0.7f)));
    }

    // --- Pillager -------------------------------------------------------------------------

    private static final EntityType<?>[] ILLAGERS = {EntityTypes.PILLAGER, EntityTypes.VINDICATOR, EntityTypes.EVOKER,
            EntityTypes.ILLUSIONER, EntityTypes.RAVAGER};

    private static final String CROSSBOW = "equipment:{mainhand:{id:\"minecraft:crossbow\",count:1}}";
    private static final String IRON_AXE = "equipment:{mainhand:{id:\"minecraft:iron_axe\",count:1}}";

    public static SimpleKit pillager() {
        return SimpleKit.of("pillager")
                .allies(ILLAGERS)
                .homePassive(MobEffects.STRENGTH, 1)
                .home(p -> KitUtil.inStructure(p, BuiltinStructures.PILLAGER_OUTPOST))
                .ability(new Move("crossbow_volley", "Volley", 25, 40,
                        Moves.every(10, 2, Moves.arrows(5, 3.0f, 24, ParticleTypes.SMALL_FLAME)
                                .and(p -> Fx.burst(p.level(), ParticleTypes.FLAME, p.getEyePosition().add(p.getLookAngle()), 12, 0.15, 0.04))
                                .and(p -> Fx.sound(p, SoundEvents.CROSSBOW_SHOOT, 1.5f, 0.9f))))
                        .only(p -> p.isHolding(Items.CROSSBOW), "Hold a crossbow to fire a Volley.").lostToCurse())
                .ability(new Move("call_raid", "Call Raid", 40, 120,
                        Moves.pack(EntityTypes.PILLAGER, 3, 45, CROSSBOW, 3)
                                .and(p -> Fx.shockwave(p, Fx.dust(0xA02020, 1.8f), 10, 12))
                                .and(p -> Fx.sound(p, SoundEvents.RAID_HORN.value(), 48.0f, 1.0f))))
                .ultimate("Raid Night",
                        Moves.pack(EntityTypes.PILLAGER, 4, 30, CROSSBOW, 5)
                                .and(Moves.pack(EntityTypes.VINDICATOR, 2, 30, IRON_AXE, 3))
                                .and(Moves.pack(EntityTypes.RAVAGER, 1, 30, "", 4))
                                .and(Moves.pulse(16, Hit.effects(effect(MobEffects.DARKNESS, 6, 1), effect(MobEffects.GLOWING, 20, 1))))
                                .and(Moves.every(10, 6, p -> Fx.burst(p.level(), Fx.dust(0x801818, 2.2f), p.position().add(0, 2, 0), 60, 6, 0.01)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.RAID_OMEN, Fx.chest(p), 60, 2, 0.1))
                                .and(p -> Fx.sound(p, SoundEvents.RAID_HORN.value(), 64.0f, 0.7f)));
    }

    // --- Vindicator -----------------------------------------------------------------------

    public static SimpleKit vindicator() {
        return SimpleKit.of("vindicator")
                .allies(ILLAGERS)
                .homePassive(MobEffects.STRENGTH, 1)
                .home(p -> KitUtil.inStructure(p, BuiltinStructures.WOODLAND_MANSION))
                .mayAttack((p, victim) -> {
                    if (!PlayerMob.isCursed(p) || !p.getMainHandItem().is(ItemTags.AXES)) return true;
                    KitUtil.actionBar(p, "Your curse won't let you swing an axe.");
                    return false;
                })
                .ability(new Move("cleave", "Cleave", 20, 8,
                        Moves.ahead(3.8, Hit.damage(3).then(Hit.knock(0.8, 0.3)))
                                .and(p -> {
                                    Vec3 look = Moves.flatLook(p);
                                    double facing = Math.atan2(look.z, look.x);
                                    for (int i = -8; i <= 8; i++) {
                                        double angle = facing + Math.toRadians(i * 6);
                                        for (double r : new double[]{2.2, 2.8, 3.4}) {
                                            Fx.burst(p.level(), Fx.dust(0xD02020, 1.5f), p.position().add(Math.cos(angle) * r, 1.1, Math.sin(angle) * r), 1, 0.03, 0);
                                        }
                                    }
                                    Fx.burst(p.level(), ParticleTypes.SWEEP_ATTACK, p.position().add(look.scale(2)).add(0, 1.1, 0), 3, 0.5, 0);
                                })
                                .and(p -> Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f))))
                .ability(new Move("heres_johnny", "Here's Johnny", 35, 45,
                        Moves.buff(effect(MobEffects.SPEED, 8, 1), effect(MobEffects.STRENGTH, 8, 1))
                                .and(Moves.every(4, 8, p -> Fx.burst(p.level(), Fx.dust(0xFF2020, 0.8f), p.getEyePosition().add(p.getLookAngle().scale(0.4)), 4, 0.1, 0)))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.ANGRY_VILLAGER, p.getEyePosition().add(0, 0.4, 0), 6, 0.4, 0))
                                .and(p -> Fx.sound(p, SoundEvents.VINDICATOR_CELEBRATE, 2.0f, 0.7f))))
                .ultimate("Breach",
                        Moves.dash(1.7, 0.2)
                                .and(Moves.buff(effect(MobEffects.STRENGTH, 8, 2), effect(MobEffects.RESISTANCE, 8, 1)))
                                .and(MediumKits::breakDoors)
                                .and(p -> UltimateFx.later(p, 6, q -> {
                                    breakDoors(q);
                                    Moves.pulse(5, Hit.knock(1.8, 0.5).then(Hit.damage(3))).run(q);
                                    Fx.shockwave(q, Fx.dust(0xD02020, 1.8f), 5, 5);
                                    Fx.shockwave(q, Fx.block(Blocks.OAK_PLANKS), 5, 5);
                                    Fx.sound(q, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 2.0f, 0.7f);
                                }))
                                .and(p -> Fx.sound(p, SoundEvents.VINDICATOR_CELEBRATE, 3.0f, 0.5f)));
    }

    /** Wooden doors within 5 blocks break and drop, unless the server has mob griefing off. */
    private static void breakDoors(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        BlockPos center = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, -2, -5), center.offset(5, 3, 5))) {
            if (level.getBlockState(pos).is(BlockTags.WOODEN_DOORS) && player.mayInteract(level, pos)) level.destroyBlock(pos.immutable(), true, player);
        }
    }

    // --- Endermite ------------------------------------------------------------------------

    private static final KitUtil.Timers INFESTING = new KitUtil.Timers();
    private static final Predicate<Mob> WILD_ENDERMAN = mob -> mob.getType() == EntityTypes.ENDERMAN
            && !mob.hasAttached(com.reality.mobcraft.mob.MobAttachments.OWNER);

    public static SimpleKit endermite() {
        return SimpleKit.of("endermite")
                .scale(0.35).respawnInstantly()
                .allies(EntityTypes.ENDERMITE)
                .homePassive(MobEffects.SPEED, 1)
                .home(p -> p.level().dimension() == Level.END)
                .onTick(p -> {
                    // Endermen hate endermites, just like in vanilla.
                    if (p.tickCount % 40 != 0 || p.isCreative() || p.isSpectator() || INFESTING.active(p)) return;
                    for (Mob enderman : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12), WILD_ENDERMAN)) {
                        if (enderman.getTarget() == null) KitUtil.provoke(enderman, p);
                    }
                })
                .onRemove(p -> INFESTING.forget(p.getUUID()))
                .ability(new Move("blink", "Blink", 10, 4, p -> {
                    Vec3 from = Fx.chest(p);
                    Moves.blink(8).run(p);
                    Fx.line(p.level(), ParticleTypes.REVERSE_PORTAL, from, Fx.chest(p), 0.2);
                    Fx.burst(p.level(), ParticleTypes.PORTAL, Fx.chest(p), 30, 0.3, 0.3);
                    Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.8f);
                }).only(p -> Moves.blinkSpot(p, 8) != null, "No room to blink that way.").lostToCurse())
                .ability(new Move("gnaw", "Gnaw", 15, 10,
                        Moves.prime(4, Hit.effects(effect(MobEffects.MINING_FATIGUE, 10, 2)).then(Hit.damage(1))
                                        .then((o, t) -> Fx.burst(o.level(), Fx.dust(0x7A3FA0, 1.2f), t.position().add(0, 0.6, 0), 25, 0.3, 0.02)))
                                .and(p -> Fx.sound(p, SoundEvents.ENDERMITE_AMBIENT, 1.5f, 0.7f))))
                .ultimate("Infestation",
                        Moves.pack(EntityTypes.ENDERMITE, 12, 15, "", 2.5)
                                .and(p -> INFESTING.start(p, 300))
                                .and(Moves.every(20, 15, MediumKits::sendEndermen))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.PORTAL, Fx.chest(p), 250, 2, 0.6))
                                .and(p -> Fx.shockwave(p, Fx.dust(0x7A3FA0, 1.6f), 8, 8))
                                .and(p -> Fx.sound(p, SoundEvents.ENDERMAN_STARE, 2.0f, 0.8f)));
    }

    /** Wild endermen within 32 blocks forget the Endermite and go for the enemy nearest to them. */
    private static void sendEndermen(ServerPlayer player) {
        List<LivingEntity> enemies = UltimateFx.enemies(player, 32).stream().filter(e -> e.getType() != EntityTypes.ENDERMAN).toList();
        for (Mob enderman : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32), WILD_ENDERMAN)) {
            KitUtil.calm(enderman, player);
            enemies.stream().min(Comparator.comparingDouble(enderman::distanceToSqr)).ifPresent(e -> KitUtil.provoke(enderman, e));
        }
    }

    // --- Allay ----------------------------------------------------------------------------

    private static final KitUtil.Flags NEAR_MUSIC = new KitUtil.Flags();

    public static SimpleKit allay() {
        return SimpleKit.of("allay")
                .scale(0.35).respawnInstantly().safeFall(Float.MAX_VALUE)
                .allies(EntityTypes.ALLAY)
                .passive(MobEffects.REGENERATION, 1, NEAR_MUSIC::is)
                .home(NEAR_MUSIC::is)
                .onTick(p -> {
                    KitUtil.flight(p, !PlayerMob.isCursed(p), 0.03f);
                    if (p.tickCount % 40 == 0) NEAR_MUSIC.set(p, musicPlaying(p));
                })
                .onRemove(p -> {
                    KitUtil.flight(p, false, KitUtil.DEFAULT_FLY_SPEED);
                    NEAR_MUSIC.forget(p);
                })
                .ability(new Move("collect", "Collect", 20, 20, MediumKits::collect)
                        .only(p -> !collectable(p).isEmpty(), "Nothing to collect within 16 blocks."))
                .ability(new Move("lullaby", "Lullaby", 25, 30,
                        Moves.teamBuff(8, effect(MobEffects.REGENERATION, 6, 2))
                                .and(p -> Fx.shockwave(p, Fx.dust(0x57C8F0, 1.3f), 8, 8))
                                .and(p -> Fx.burst(p.level(), ParticleTypes.NOTE, Fx.chest(p), 12, 1, 1))
                                .and(p -> Fx.sound(p, SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 2.0f, 1.0f))))
                .ultimate("Choir",
                        Moves.summon("minecraft:allay", 6, 8, "", 2)
                                .and(Moves.every(20, 8, Moves.teamBuff(12, effect(MobEffects.ABSORPTION, 10, 1))
                                        .and(p -> {
                                            for (ServerPlayer ally : UltimateFx.allies(p, 12)) {
                                                ally.heal(2);
                                                Fx.burst(ally.level(), ParticleTypes.HEART, ally.position().add(0, ally.getBbHeight() + 0.3, 0), 2, 0.3, 0);
                                            }
                                            Fx.ring(p.level(), ParticleTypes.NOTE, p.position().add(0, 1.5, 0), 3, 14);
                                        })))
                                .and(Moves.every(3, 8, p -> Fx.burst(p.level(), Fx.dust(0x57C8F0, 1.2f), Fx.chest(p), 6, 1.5, 0.02)))
                                .and(p -> Fx.sound(p, SoundEvents.NOTE_BLOCK_CHIME.value(), 3.0f, 1.0f))
                                .and(p -> Fx.sound(p, SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 3.0f, 0.8f)));
    }

    /** A jukebox with a song on, within 12 blocks. */
    private static boolean musicPlaying(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos at = player.blockPosition();
        for (int cx = (at.getX() - 12) >> 4; cx <= (at.getX() + 12) >> 4; cx++) {
            for (int cz = (at.getZ() - 12) >> 4; cz <= (at.getZ() + 12) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (var block : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (block instanceof JukeboxBlockEntity jukebox && jukebox.getSongPlayer().isPlaying()
                            && block.getBlockPos().closerThan(at, 12)) return true;
                }
            }
        }
        return false;
    }

    /**
     * The items Collect would fetch: every item of the kind in your hand, or of
     * the nearest kind if your hand is empty. Freshly dropped ones are left
     * alone, the same as walking over them.
     */
    private static List<ItemEntity> collectable(ServerPlayer player) {
        List<ItemEntity> near = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16),
                item -> item.isAlive() && !item.hasPickUpDelay() && item.distanceTo(player) <= 16);
        if (near.isEmpty()) return near;
        ItemStack held = player.getMainHandItem();
        Item kind = !held.isEmpty() ? held.getItem()
                : near.stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElseThrow().getItem().getItem();
        return near.stream().filter(item -> item.getItem().is(kind)).toList();
    }

    private static void collect(ServerPlayer player) {
        for (ItemEntity item : collectable(player)) {
            Fx.line(player.level(), Fx.dust(0x57C8F0, 0.9f), item.position().add(0, 0.2, 0), Fx.chest(player), 0.5);
            item.setPos(player.getX(), player.getY(), player.getZ());
            item.setDeltaMovement(Vec3.ZERO);
        }
        Fx.sound(player, SoundEvents.ALLAY_ITEM_TAKEN, 1.5f, 1.0f);
    }

    // --- Sniffer --------------------------------------------------------------------------

    public static SimpleKit sniffer() {
        return SimpleKit.of("sniffer")
                .scale(1.6)
                .allies(EntityTypes.SNIFFER)
                .attribute(Attributes.MOVEMENT_SPEED, -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .attribute(Attributes.MAX_HEALTH, 10, AttributeModifier.Operation.ADD_VALUE)
                .attribute(Attributes.KNOCKBACK_RESISTANCE, 0.6, AttributeModifier.Operation.ADD_VALUE)
                .attribute(Attributes.STEP_HEIGHT, 0.5, AttributeModifier.Operation.ADD_VALUE)
                .home(p -> KitUtil.inBiome(p, Biomes.LUSH_CAVES, Biomes.MEADOW, Biomes.FLOWER_FOREST, Biomes.CHERRY_GROVE))
                .ability(new Move("dig", "Dig", 30, 60, p -> {
                    BlockPos ground = p.getOnPos();
                    ParticleOptions dirt = Fx.block(p.level().getBlockState(ground).getBlock());
                    Fx.sound(p, SoundEvents.SNIFFER_DIGGING, 2.0f, 1.0f);
                    Moves.every(3, 2, q -> Fx.burst(q.level(), dirt, Vec3.atCenterOf(ground).add(0, 0.7, 0), 25, 0.5, 0.15)).run(p);
                    UltimateFx.later(p, 40, q -> {
                        Item seed = q.getRandom().nextBoolean() ? Items.TORCHFLOWER_SEEDS : Items.PITCHER_POD;
                        ItemEntity found = new ItemEntity(q.level(), ground.getX() + 0.5, ground.getY() + 1.1, ground.getZ() + 0.5, new ItemStack(seed));
                        found.setDefaultPickUpDelay();
                        q.level().addFreshEntity(found);
                        Fx.sound(q, SoundEvents.SNIFFER_DROP_SEED, 2.0f, 1.0f);
                    });
                }).only(p -> p.level().getBlockState(p.getOnPos()).is(BlockTags.SNIFFER_DIGGABLE_BLOCK), "Stand on dirt, grass, moss or mud to dig.")
                        .lostToCurse())
                .ability(new Move("stomp", "Stomp", 20, 15,
                        Moves.pulse(6, Hit.knock(0.5, 0.6).then(Hit.effects(effect(MobEffects.SLOWNESS, 4, 2))).then(Hit.damage(1.5f)))
                                .and(p -> Fx.shockwave(p, Fx.block(p.level().getBlockState(p.getOnPos()).isAir() ? Blocks.DIRT
                                        : p.level().getBlockState(p.getOnPos()).getBlock()), 6, 7))
                                .and(p -> Fx.sound(p, SoundEvents.SNIFFER_STEP, 3.0f, 0.4f))
                                .and(p -> Fx.sound(p, SoundEvents.WARDEN_HEARTBEAT, 2.0f, 0.5f))))
                .ultimate("Ancient Garden",
                        Scenery.scatter(List.of(Blocks.TORCHFLOWER.defaultBlockState(), Blocks.PITCHER_PLANT.defaultBlockState(),
                                        Blocks.TORCHFLOWER.defaultBlockState(), Blocks.FERN.defaultBlockState()), 40, 8, 12)
                                .and(Moves.every(20, 12, Moves.teamBuff(8, effect(MobEffects.REGENERATION, 3, 2), effect(MobEffects.RESISTANCE, 3, 1))
                                        .and(p -> Fx.burst(p.level(), ParticleTypes.HAPPY_VILLAGER, p.position().add(0, 0.8, 0), 25, 4, 0))
                                        .and(p -> Fx.burst(p.level(), ParticleTypes.SPORE_BLOSSOM_AIR, p.position().add(0, 3, 0), 20, 4, 0))))
                                .and(p -> Fx.shockwave(p, Fx.block(Blocks.MOSS_BLOCK), 8, 10))
                                .and(p -> Fx.sound(p, SoundEvents.SNIFFER_HAPPY, 3.0f, 0.8f)));
    }

    /** Clears per-player state when someone leaves. */
    public static void forget(ServerPlayer player) {
        UUID uuid = player.getUUID();
        ROLLED.forget(uuid);
        INFESTING.forget(uuid);
        SpiderClimb.forget(uuid);
        NEAR_MUSIC.forget(player);
        Outbreak.forget(uuid);
    }
}
