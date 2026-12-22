package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Move;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/**
 * The Ravager. Teammates ride it, it roars everyone away, and with Trample on it runs straight through
 * leaves, crops and people. In Siege it charges and can't stop, smashing anything soft in the way until
 * it runs out or hits a real wall, which stuns it. Nothing breaks if mobs aren't allowed to break blocks.
 */
public final class RavagerKit {

    private static final int SIEGE_TICKS = 160;
    private static final double SIEGE_SPEED = 0.72;
    private static final double TURN = Math.toRadians(4);   // each tick
    private static final float SOFT = 0.6f;                 // as hard as grass blocks: dirt, sand, glass, plants
    private static final int GET_GOING = 12;                // ticks before being slow counts as hitting a wall
    private static final int HIT_AGAIN = 20;

    private static final class Siege {
        Vec3 way;
        int age;
        int stuck;
        final Map<UUID, Integer> hit = new HashMap<>();
    }

    private static final Map<UUID, Siege> SIEGES = new HashMap<>();
    private static final KitUtil.Flags TRAMPLING = new KitUtil.Flags();

    private RavagerKit() {}

    public static SimpleKit ravager() {
        return SimpleKit.of("ravager")
                .scale(1.35).safeFall(6)
                .allies(EntityTypes.RAVAGER, EntityTypes.PILLAGER, EntityTypes.VINDICATOR, EntityTypes.EVOKER, EntityTypes.ILLUSIONER, EntityTypes.WITCH)
                .attribute(Attributes.KNOCKBACK_RESISTANCE, 1, AttributeModifier.Operation.ADD_VALUE)
                .attribute(Attributes.STEP_HEIGHT, 0.5, AttributeModifier.Operation.ADD_VALUE)
                .homePassive(MobEffects.STRENGTH, 1)
                .home(p -> KitUtil.inStructure(p, BuiltinStructures.PILLAGER_OUTPOST))
                .onTick(RavagerKit::tick)
                .onRemove(RavagerKit::forget)
                .whenBlocked((p, target) -> {
                    if (PlayerMob.isCursed(p)) stun(p, 2);
                })
                .ability(new Move("roar", "Roar", 30, 30,
                        ((Move.Action) p -> Fx.sound(p, SoundEvents.RAVAGER_ROAR, 3, 1))
                                .and(p -> UltimateFx.later(p, 8, RavagerKit::roar))))
                .ability(new Move("trample", "Trample", 0, 0.5, p -> {
                    TRAMPLING.set(p, !TRAMPLING.is(p));
                    KitUtil.actionBar(p, TRAMPLING.is(p) ? "Trample on: sprint through leaves, crops and enemies." : "Trample off.");
                    Fx.sound(p, SoundEvents.RAVAGER_STEP, 1.5f, TRAMPLING.is(p) ? 0.8f : 1.2f);
                }))
                .ultimate("Siege", p -> {
                    Siege siege = new Siege();
                    siege.way = Moves.flatLook(p);
                    SIEGES.put(p.getUUID(), siege);
                    Fx.sound(p, SoundEvents.RAVAGER_ROAR, 4, 0.7f);
                    Fx.sound(p, SoundEvents.RAID_HORN.value(), 16, 0.9f);
                });
    }

    private static void roar(ServerPlayer player) {
        Moves.pulse(8, Hit.damage(2).then(Hit.knock(1.7, 0.5)).then(Hit.effects(effect(MobEffects.SLOWNESS, 3, 2)))).run(player);
        Fx.shockwave(player, ParticleTypes.POOF, 8, 6);
        Fx.shockwave(player, Fx.block(Blocks.COARSE_DIRT), 8, 6);
        Fx.burst(player.level(), ParticleTypes.POOF, player.position().add(0, 0.4, 0), 60, 1.5, 0.15);
    }

    /** Stuck and weak, with stars round the head like a real one. */
    private static void stun(ServerPlayer player, int seconds) {
        Hit.effects(effect(MobEffects.SLOWNESS, seconds, 7), effect(MobEffects.WEAKNESS, seconds, 3)).apply(player, player);
        Fx.sound(player, SoundEvents.RAVAGER_STUNNED, 2, 1);
        Moves.every(4, seconds, p -> Fx.ring(p.level(), ParticleTypes.CRIT, p.getEyePosition().add(0, 0.6, 0), 0.6, 6)).run(player);
        KitUtil.actionBar(player, "You're stunned!");
    }

    private static void tick(ServerPlayer player) {
        Siege siege = SIEGES.get(player.getUUID());
        if (siege != null) {
            charge(player, siege);
            return;
        }
        if (!TRAMPLING.is(player) || !player.isSprinting() || player.isPassenger()) return;
        clear(player, Moves.flatLook(player), (state, soft) -> state.is(BlockTags.LEAVES) || state.is(BlockTags.CROPS) || state.is(BlockTags.FLOWERS) || soft && state.canBeReplaced());
        if (player.tickCount % 10 == 0) Moves.ahead(2.4, Hit.damage(1).then(Hit.knock(0.7, 0.35))).run(player);
        if (player.tickCount % 6 == 0) Fx.sound(player, SoundEvents.RAVAGER_STEP, 0.6f, 1);
    }

    private static void charge(ServerPlayer player, Siege siege) {
        siege.age++;
        if (!player.isAlive() || siege.age > SIEGE_TICKS || player.isPassenger()) {
            stop(player);
            return;
        }
        siege.way = turned(siege.way, Moves.flatLook(player));
        Vec3 moved = player.getKnownMovement();
        clear(player, siege.way, (state, soft) -> soft);
        siege.stuck = siege.age > GET_GOING && moved.horizontalDistance() < 0.2 && walled(player, siege.way) ? siege.stuck + 1 : 0;
        if (siege.stuck >= 4) {
            stop(player);
            Moves.pulse(5, Hit.damage(2).then(Hit.knock(1, 0.6))).run(player);
            Fx.shockwave(player, ParticleTypes.POOF, 5, 5);
            Fx.sound(player, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7f);
            stun(player, 2);
            return;
        }
        double fall = player.onGround() ? -0.08 : Math.min(0, moved.y) * 0.98 - 0.08;
        player.setDeltaMovement(siege.way.x * SIEGE_SPEED, fall, siege.way.z * SIEGE_SPEED);
        KitUtil.syncMotion(player);
        fling(player, siege);
        Fx.burst(player.level(), Fx.block(Blocks.COARSE_DIRT), player.position(), 10, 0.5, 0.1);
        Fx.burst(player.level(), ParticleTypes.POOF, player.position().subtract(siege.way), 2, 0.4, 0.02);
        if (siege.age % 5 == 0) Fx.sound(player, SoundEvents.RAVAGER_STEP, 2, 0.7f);
    }

    /** Something in front too tall to step up. Going slow isn't enough by itself, since lag looks just like that. */
    private static boolean walled(ServerPlayer player, Vec3 way) {
        return !player.level().noCollision(player, player.getBoundingBox().move(way.x * 0.6, player.maxUpStep() + 0.05, way.z * 0.6));
    }

    /** Off to whichever side they're on, and up. */
    private static void fling(ServerPlayer player, Siege siege) {
        for (LivingEntity enemy : UltimateFx.enemiesAround(player, player.position().add(siege.way), 2.6)) {
            Integer last = siege.hit.get(enemy.getUUID());
            if (last != null && siege.age - last < HIT_AGAIN) continue;
            siege.hit.put(enemy.getUUID(), siege.age);
            Hit.damage(3).apply(player, enemy);
            Vec3 side = new Vec3(-siege.way.z, 0, siege.way.x);
            double which = enemy.position().subtract(player.position()).dot(side) < 0 ? -0.7 : 0.7;
            enemy.setDeltaMovement(siege.way.scale(0.9).add(side.scale(which)).add(0, 0.8, 0));
            KitUtil.syncMotion(enemy);
            Fx.burst(player.level(), ParticleTypes.CRIT, enemy.getBoundingBox().getCenter(), 20, 0.3, 0.4);
            Fx.sound(player, SoundEvents.RAVAGER_ATTACK, 2, 1);
        }
    }

    private static void stop(ServerPlayer player) {
        if (SIEGES.remove(player.getUUID()) == null) return;
        player.setDeltaMovement(player.getDeltaMovement().multiply(0.2, 1, 0.2));
        KitUtil.syncMotion(player);
    }

    /** Turns from one flat direction toward another, a little at a time, so a charge can be dodged. */
    private static Vec3 turned(Vec3 from, Vec3 to) {
        double off = Math.atan2(from.x * to.z - from.z * to.x, from.dot(to));
        double by = Math.clamp(off, -TURN, TURN);
        return new Vec3(from.x * Math.cos(by) - from.z * Math.sin(by), 0, from.x * Math.sin(by) + from.z * Math.cos(by)).normalize();
    }

    /** Breaks the blocks in the way that pass, given the block and whether it's soft. */
    private static void clear(ServerPlayer player, Vec3 way, BiPredicate<BlockState, Boolean> which) {
        ServerLevel level = player.level();
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        AABB body = player.getBoundingBox();
        // A little wider than you are, and never the floor you're running on.
        AABB ahead = body.setMinY(body.minY + 0.1).expandTowards(way.scale(1.3)).inflate(0.4, 0, 0.4);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(ahead.minX, ahead.minY, ahead.minZ), BlockPos.containing(ahead.maxX, ahead.maxY, ahead.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty()) continue;
            float hard = state.getDestroySpeed(level, pos);
            boolean soft = hard >= 0 && hard <= SOFT && !state.hasBlockEntity();
            if (which.test(state, soft) && level.mayInteract(player, pos)) level.destroyBlock(pos, true, player);
        }
    }

    static void forget(ServerPlayer player) {
        SIEGES.remove(player.getUUID());
        TRAMPLING.forget(player);
    }
}
