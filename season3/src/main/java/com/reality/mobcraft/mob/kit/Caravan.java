package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.ProjectileHits;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/**
 * The Llama's caravans. The everyday one is real llamas walking behind the player in a line, and it keeps
 * the whole team moving. The ultimate is a line of eight that spits at one target.
 */
public final class Caravan {

    private static final double GATHER = 16;           // blocks
    private static final int LONGEST = 6;
    private static final double LOST = 24;             // further behind than this, a llama gives up
    private static final double SPACING = 2.6;
    private static final double HELPS = 12;            // teammates this close to the leader get Speed

    private static final int LINE = 8;
    private static final int CHARGE_TICKS = 100;
    private static final int SPIT_EVERY = 3;
    private static final double AIM = 32;
    private static final float SPEED = 1.7f;

    private static final Map<UUID, List<Llama>> FOLLOWING = new HashMap<>();

    private Caravan() {}

    // --- Real llamas ---------------------------------------------------------------------------

    public static boolean leading(ServerPlayer player) {
        return FOLLOWING.containsKey(player.getUUID());
    }

    /** Llamas close by that would come along, nearest first. Not ones someone else is leading or owns. */
    private static List<Llama> willing(ServerPlayer player) {
        List<Llama> near = player.level().getEntitiesOfClass(Llama.class, player.getBoundingBox().inflate(GATHER),
                llama -> llama.isAlive() && !llama.isBaby() && !llama.isLeashed() && !llama.isNoAi() && !taken(llama) && friendly(player, llama));
        near.sort(Comparator.comparingDouble(player::distanceToSqr));
        return near.subList(0, Math.min(LONGEST, near.size()));
    }

    private static boolean taken(Llama llama) {
        return FOLLOWING.values().stream().anyMatch(line -> line.contains(llama));
    }

    private static boolean friendly(ServerPlayer player, Llama llama) {
        if (!llama.isTamed() || llama.getOwnerReference() == null) return true;
        UUID owner = llama.getOwnerReference().getUUID();
        if (owner.equals(player.getUUID())) return true;
        ServerPlayer online = player.level().getServer().getPlayerList().getPlayer(owner);
        return online != null && online.isAlliedTo(player);
    }

    static boolean canToggle(ServerPlayer player) {
        return leading(player) || !willing(player).isEmpty();
    }

    static void toggle(ServerPlayer player) {
        if (leading(player)) {
            stop(player);
            KitUtil.actionBar(player, "The caravan stops here.");
            return;
        }
        List<Llama> line = new ArrayList<>(willing(player));
        if (line.isEmpty()) return;
        FOLLOWING.put(player.getUUID(), line);
        Fx.sound(player, SoundEvents.LLAMA_SWAG.value(), 1.5f, 1);
        Fx.sound(player, SoundEvents.LLAMA_AMBIENT, 1.2f, 1);
        for (Llama llama : line) Fx.burst(player.level(), ParticleTypes.HAPPY_VILLAGER, llama.position().add(0, 1.4, 0), 8, 0.4, 0);
        KitUtil.actionBar(player, line.size() == 1 ? "A llama joins your caravan." : line.size() + " llamas join your caravan.");
    }

    static void stop(ServerPlayer player) {
        List<Llama> line = FOLLOWING.remove(player.getUUID());
        if (line != null) for (Llama llama : line) llama.getNavigation().stop();
    }

    static void forget(UUID player) {
        FOLLOWING.remove(player);
    }

    static void tick(ServerPlayer player) {
        List<Llama> line = FOLLOWING.get(player.getUUID());
        if (line == null) return;
        line.removeIf(llama -> !llama.isAlive() || llama.isRemoved() || llama.level() != player.level() || llama.isLeashed() || llama.distanceTo(player) > LOST);
        if (line.isEmpty()) {
            FOLLOWING.remove(player.getUUID());
            KitUtil.actionBar(player, "Your caravan is gone.");
            return;
        }
        if (player.tickCount % 4 == 0) {
            Entity ahead = player;
            for (Llama llama : line) {
                double gap = llama.distanceTo(ahead);
                if (gap > SPACING) llama.getNavigation().moveTo(ahead, gap > 8 ? 2.4 : 1.9);
                else llama.getNavigation().stop();
                llama.getLookControl().setLookAt(ahead);
                ahead = llama;
            }
        }
        // Woven ropes in the team's color, from one to the next.
        if (player.tickCount % 4 == 0) {
            ParticleOptions rope = Fx.dust(player.getTeamColor(), 0.7f);
            Vec3 from = player.position().add(0, 0.9 * player.getScale(), 0);
            for (Llama llama : line) {
                Vec3 to = llama.position().add(0, 1.2, 0);
                Fx.line(player.level(), rope, from, to, 0.3);
                Fx.ring(player.level(), rope, llama.position().add(0, 1.35, 0), 0.5, 6);
                from = to;
            }
        }
        if (player.tickCount % 20 == 0) Moves.teamBuff(HELPS, effect(MobEffects.SPEED, 2, 1)).run(player);
    }

    // --- Caravan Charge --------------------------------------------------------------------------

    static void charge(ServerPlayer player) {
        List<Mob> line = new ArrayList<>();
        for (int i = 0; i < LINE; i++) {
            Mob llama = UltimateFx.summonFor(player, "minecraft:llama", player.getX(), player.getY(), player.getZ(),
                    Moves.NO_LOOT + ",NoAI:1b,Invulnerable:1b,Silent:1b,Tame:1b,Variant:" + i % 4, CHARGE_TICKS + 10);
            if (llama != null) line.add(llama);
        }
        if (line.isEmpty()) return;
        LivingEntity[] target = {Moves.aimedAt(player, AIM)};
        int[] shots = {0};
        Moves.every(1, CHARGE_TICKS / 20.0, p -> {
            if (target[0] == null || !target[0].isAlive() || target[0].level() != p.level() || target[0].distanceTo(p) > AIM) target[0] = Moves.aimedAt(p, AIM);
            Vec3 at = target[0] == null ? p.getEyePosition().add(p.getLookAngle().scale(AIM)) : target[0].getBoundingBox().getCenter();
            line(p, line, at);
            if (p.tickCount % SPIT_EVERY != 0) return;
            Mob llama = line.get(shots[0]++ * 3 % line.size());    // 3 along each time, so it doesn't just run down the line
            if (!llama.isRemoved() && llama.level() == p.level()) spit(p, llama, at);
        }).run(player);
        Fx.sound(player, SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), 3, 1.2f);
        Fx.sound(player, SoundEvents.LLAMA_ANGRY, 3, 0.8f);
    }

    /** Shoulder to shoulder behind the player, all looking at the target. */
    private static void line(ServerPlayer player, List<Mob> line, Vec3 at) {
        Vec3 ahead = at.subtract(player.position()).multiply(1, 0, 1);
        ahead = ahead.lengthSqr() < 0.01 ? Moves.flatLook(player) : ahead.normalize();
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        for (int i = 0; i < line.size(); i++) {
            Mob llama = line.get(i);
            if (llama.isRemoved() || llama.level() != player.level()) continue;
            Vec3 spot = player.position().add(side.scale((i - (line.size() - 1) / 2.0) * 1.5)).subtract(ahead.scale(1.4));
            double ground = KitUtil.groundY(player.level(), spot.x, player.getY(), spot.z);
            float yaw = (float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z));
            llama.snapTo(spot.x, Double.isNaN(ground) ? player.getY() : ground, spot.z, yaw, 0);
            llama.setYHeadRot(yaw);
            llama.setYBodyRot(yaw);
        }
    }

    private static void spit(ServerPlayer player, Mob llama, Vec3 at) {
        Vec3 mouth = llama.getEyePosition().add(llama.getLookAngle().multiply(0.8, 0, 0.8));
        Vec3 way = at.subtract(mouth);
        LlamaSpit spit = Moves.spit(player, mouth);
        spit.shoot(way.x, way.y + way.horizontalDistance() * 0.06, way.z, SPEED, 4);
        player.level().addFreshEntity(spit);
        ProjectileHits.watch(player, spit,
                Hit.damage(0.75f).then(Hit.effects(effect(MobEffects.SLOWNESS, 2, 2))).then(Hit.knock(0.2, 0.05)), ParticleTypes.SPIT, ProjectileHits.reach(SPEED));
        Fx.burst(player.level(), ParticleTypes.SPIT, mouth, 4, 0.1, 0.05);
        Fx.soundAt(player.level(), mouth, SoundEvents.LLAMA_SPIT, 1.2f, 0.9f + player.getRandom().nextFloat() * 0.3f);
    }
}
