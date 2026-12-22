package com.reality.mobcraft.mob.kit;

import com.mojang.math.Transformation;
import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.Scenery;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/**
 * The Creaking's ultimate. Pale oaks rise round it, enemies can barely see, and R steps from tree to tree:
 * out of one, into the one you're looking at, clawing at whoever is beside it. The trees aren't solid, so
 * standing in one hides you.
 */
public final class PaleNight {

    private static final int SECONDS = 12;
    private static final int TREES = 9;
    private static final int TALL = 5;
    private static final double NEAREST = 4, FURTHEST = 12;
    private static final double SIGHT = 20;
    private static final int STEP_EVERY = 16;
    private static final int RISE = 14;

    private static final class Night {
        final List<Vec3> trees = new ArrayList<>();
        ServerLevel level;
        int until;
        int nextStep;
    }

    private static final Map<UUID, Night> NIGHTS = new HashMap<>();

    private PaleNight() {}

    static void begin(ServerPlayer player) {
        Night night = new Night();
        night.level = player.level();
        night.until = KitUtil.now(player) + SECONDS * 20;
        for (int i = 0; i < TREES; i++) {
            double angle = Math.PI * 2 * (i + player.getRandom().nextDouble() * 0.6) / TREES;
            double out = NEAREST + player.getRandom().nextDouble() * (FURTHEST - NEAREST);
            double x = Math.floor(player.getX() + Math.cos(angle) * out) + 0.5;
            double z = Math.floor(player.getZ() + Math.sin(angle) * out) + 0.5;
            double y = KitUtil.groundY(night.level, x, player.getY(), z);
            if (Double.isNaN(y)) continue;
            Vec3 at = new Vec3(x, y, z);
            if (!fits(player, at)) continue;
            night.trees.add(at);
            grow(player, at);
        }
        NIGHTS.put(player.getUUID(), night);
        Moves.pulse(SIGHT, Hit.effects(effect(MobEffects.DARKNESS, SECONDS, 1), effect(MobEffects.BLINDNESS, 3, 1))).run(player);
        Moves.every(4, SECONDS, p -> {
            Fx.burst(p.level(), ParticleTypes.PALE_OAK_LEAVES, p.position().add(0, 5, 0), 14, 6, 0);
            Fx.burst(p.level(), Fx.dust(0xB9BDB8, 3.5f), p.position().add(0, 0.6, 0), 14, 6, 0);
        }).run(player);
        Fx.sound(player, SoundEvents.CREAKING_SPAWN, 3, 0.6f);
        Fx.sound(player, SoundEvents.CREAKING_ACTIVATE, 3, 0.6f);
        UltimateFx.later(player, 30, p -> KitUtil.actionBar(p, "Look at a tree and press Stalk to step into it."));
    }

    static boolean active(ServerPlayer player) {
        Night night = NIGHTS.get(player.getUUID());
        if (night == null) return false;
        if (KitUtil.now(player) < night.until && night.level == player.level()) return true;
        NIGHTS.remove(player.getUUID());
        return false;
    }

    /** Into the tree closest to where they're looking. */
    static void step(ServerPlayer player) {
        Night night = NIGHTS.get(player.getUUID());
        int now = KitUtil.now(player);
        if (night == null || now < night.nextStep) return;
        Vec3 look = Moves.flatLook(player);
        Vec3 best = null;
        double closest = 0.5;                          // about 60 degrees either side
        for (Vec3 tree : night.trees) {
            Vec3 to = tree.subtract(player.position()).multiply(1, 0, 1);
            if (to.length() < 1.5 || !fits(player, tree)) continue;
            double facing = to.normalize().dot(look);
            if (facing <= closest) continue;
            closest = facing;
            best = tree;
        }
        if (best == null) {
            KitUtil.actionBar(player, "Look at one of the trees.");
            return;
        }
        night.nextStep = now + STEP_EVERY;
        leaves(player);
        AntiCheat.exempt(player, 40);
        player.teleportTo(best.x, best.y, best.z);
        player.resetFallDistance();
        leaves(player);
        Moves.pulse(3.5, Hit.damage(2).then(Hit.knock(0.5, 0.3)).then(Hit.effects(effect(MobEffects.SLOWNESS, 2, 2)))).run(player);
        Fx.sound(player, SoundEvents.CREAKING_TWITCH, 1.6f, 1.2f);
        Fx.sound(player, SoundEvents.CREAKING_ATTACK, 1.6f, 0.8f);
    }

    private static void leaves(ServerPlayer player) {
        Fx.burst(player.level(), Fx.block(Blocks.PALE_OAK_LEAVES), Fx.chest(player), 40, 0.5, 0.1);
        Fx.burst(player.level(), Fx.dust(CreakingHeart.AMBER, 1.2f), Fx.chest(player), 12, 0.4, 0);
    }

    private static boolean fits(ServerPlayer player, Vec3 at) {
        return player.level().noCollision(player, player.getBoundingBox().move(at.subtract(player.position())).deflate(0.05));
    }

    private static void grow(ServerPlayer player, Vec3 at) {
        BlockState log = Blocks.PALE_OAK_LOG.defaultBlockState(), leaf = Blocks.PALE_OAK_LEAVES.defaultBlockState();
        for (int up = 0; up < TALL; up++) part(player, at, 0, up, 0, log);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                part(player, at, x, TALL, z, leaf);
                if (x == 0 ^ z == 0) part(player, at, x, TALL - 1, z, leaf);
            }
        }
        part(player, at, 0, TALL + 1, 0, leaf);
        Fx.burst(player.level(), Fx.block(Blocks.PALE_MOSS_BLOCK), at, 25, 0.6, 0.1);
        Fx.soundAt(player.level(), at, SoundEvents.CREAKING_HEART_SPAWN, 1, 0.7f);
    }

    /** One block of a tree, pushing up out of the ground. */
    private static void part(ServerPlayer player, Vec3 at, int x, int y, int z, BlockState state) {
        Display.BlockDisplay block = EntityTypes.BLOCK_DISPLAY.create(player.level(), EntitySpawnReason.TRIGGERED);
        if (block == null) return;
        block.setBlockState(state);
        block.setPos(at.x, at.y, at.z);
        block.setTransformation(moved(x, y - TALL - 2, z));
        Scenery.show(player.level(), block, SECONDS * 20);
        UltimateFx.later(player, 2, p -> {
            block.setTransformationInterpolationDelay(0);
            block.setTransformationInterpolationDuration(RISE);
            block.setTransformation(moved(x, y, z));
        });
        UltimateFx.later(player, SECONDS * 20 - RISE - 1, p -> {
            block.setTransformationInterpolationDelay(0);
            block.setTransformationInterpolationDuration(RISE);
            block.setTransformation(moved(x, y - TALL - 2, z));
        });
    }

    private static Transformation moved(int x, int y, int z) {
        return new Transformation(new Vector3f(x - 0.5f, y, z - 0.5f), null, null, null);
    }

    static void forget(ServerPlayer player) {
        NIGHTS.remove(player.getUUID());
    }
}
