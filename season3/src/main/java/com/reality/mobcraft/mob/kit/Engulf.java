package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Moves;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/**
 * The Slime's Engulf. It swells into a big cube of jelly round an enemy and carries them about inside,
 * eating away at them, then spits them out where it's looking. Hits meant for whoever is inside land on
 * the Slime instead, and enough of them make it cough them up. The jelly itself is drawn by client.SlimeShape.
 */
public final class Engulf {

    public static final double RANGE = 4;
    private static final int TICKS = 60;
    private static final int BITE_EVERY = 20;
    private static final float BITE = 1;               // hearts
    private static final float COUGH_UP = 8;           // damage to the Slime that frees them
    private static final int WIDTH = 30;               // tenths of a block
    private static final int GULP = 5;                 // ticks of swelling before it closes round them
    private static final double TOO_TOUGH = 150;       // max health
    private static final double TOO_WIDE = 1.5, TOO_TALL = 3;

    /**
     * On whoever is inside.
     *
     * @param slime entity id
     * @param since game time they went in
     */
    public record Inside(int slime, long since) {
        public static final StreamCodec<ByteBuf, Inside> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Inside::slime, ByteBufCodecs.VAR_LONG, Inside::since, Inside::new);
    }

    private static final class Meal {
        final ServerPlayer slime;
        final LivingEntity target;
        final float health;
        final long began;
        boolean swallowed;

        Meal(ServerPlayer slime, LivingEntity target) {
            this.slime = slime;
            this.target = target;
            this.health = slime.getHealth() + slime.getAbsorptionAmount();
            this.began = slime.level().getGameTime();
        }
    }

    private static final Map<UUID, Meal> MEALS = new HashMap<>();

    private Engulf() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> MEALS.clear());
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Engulf::allowDamage);
    }

    static boolean busy(ServerPlayer slime) {
        return MEALS.containsKey(slime.getUUID());
    }

    static boolean fits(LivingEntity target) {
        return target.getBbWidth() <= TOO_WIDE && target.getBbHeight() <= TOO_TALL && !target.hasAttached(MobAttachments.ENGULFED)
                && (target instanceof Player || target.getMaxHealth() <= TOO_TOUGH);
    }

    static void start(ServerPlayer slime) {
        LivingEntity target = Moves.aimedAt(slime, RANGE);
        if (target == null) return;
        MEALS.put(slime.getUUID(), new Meal(slime, target));
        SlimeForm.set(slime, WIDTH);
        Fx.sound(slime, SoundEvents.SLIME_SQUISH, 2, 0.6f);
    }

    /** Lets go of them where the Slime is looking. */
    static void spit(ServerPlayer slime) {
        Meal meal = MEALS.remove(slime.getUUID());
        if (meal == null) return;
        boolean held = meal.swallowed && letGo(meal);
        SlimeForm.set(slime, 0);
        if (!held) return;
        Vec3 look = Moves.flatLook(slime);
        meal.target.setDeltaMovement(look.x * 1.3, 0.45, look.z * 1.3);
        KitUtil.syncMotion(meal.target);
        Hit.effects(effect(MobEffects.SLOWNESS, 3, 2)).apply(slime, meal.target);
        Vec3 mouth = slime.position().add(look.scale(1.4)).add(0, 1.3, 0);
        Fx.burst(slime.level(), ParticleTypes.ITEM_SLIME, mouth, 50, 0.4, 0.2);
        Fx.sound(slime, SoundEvents.LLAMA_SPIT, 1.6f, 0.5f);
        Fx.sound(slime, SoundEvents.SLIME_SQUISH, 2, 1.1f);
    }

    /** The jelly bursts and they drop out where they are. */
    private static void burst(Meal meal) {
        boolean held = meal.swallowed && letGo(meal);
        SlimeForm.set(meal.slime, 0);
        if (!held) return;
        Fx.burst(meal.slime.level(), ParticleTypes.ITEM_SLIME, meal.slime.position().add(0, 1.4, 0), 90, 1, 0.25);
        Fx.sound(meal.slime, SoundEvents.SLIME_DEATH, 2, 0.7f);
    }

    /** True if they were still in there. */
    private static boolean letGo(Meal meal) {
        boolean held = meal.target.removeAttached(MobAttachments.ENGULFED) != null;
        meal.target.resetFallDistance();
        return held && meal.target.isAlive() && !meal.target.isRemoved() && !meal.slime.isRemoved();
    }

    private static void tick() {
        for (Iterator<Meal> it = MEALS.values().iterator(); it.hasNext(); ) {
            Meal meal = it.next();
            if (broken(meal)) {
                it.remove();
                burst(meal);
            }
        }
        for (Meal meal : java.util.List.copyOf(MEALS.values())) digest(meal);
    }

    private static boolean broken(Meal meal) {
        ServerPlayer slime = meal.slime;
        LivingEntity target = meal.target;
        return slime.isRemoved() || !slime.isAlive() || !PlayerMob.has(slime, MobType.SLIME) || PlayerMob.isCursed(slime) || slime.isSpectator()
                || target.isRemoved() || !target.isAlive() || target.level() != slime.level() || target.isSpectator()
                || meal.health - slime.getHealth() - slime.getAbsorptionAmount() >= COUGH_UP;
    }

    private static void digest(Meal meal) {
        ServerPlayer slime = meal.slime;
        LivingEntity target = meal.target;
        int age = (int) (slime.level().getGameTime() - meal.began);
        if (age < GULP) return;
        if (!meal.swallowed) {
            if (target.distanceTo(slime) > RANGE + 1.5 || target.hasAttached(MobAttachments.ENGULFED)) {
                spit(slime);
                KitUtil.actionBar(slime, "They got away.");
                return;
            }
            swallow(meal);
        }
        if (age >= GULP + TICKS) {
            spit(slime);
            return;
        }
        Vec3 inside = inside(slime, target);
        target.setDeltaMovement(Vec3.ZERO);
        target.resetFallDistance();
        if (target instanceof ServerPlayer victim) {
            // Their own game keeps them in place (SlimeShape). This is for when it doesn't.
            victim.connection.resetFlyingTicks();
            AntiCheat.exempt(victim, 20);
            if (age > GULP + 10 && victim.position().distanceTo(inside) > 3) victim.teleportTo(inside.x, inside.y, inside.z);
        } else {
            target.setPos(inside);
        }
        if (age % 6 == 0) Fx.burst(slime.level(), ParticleTypes.ITEM_SLIME, slime.position().add(0, 0.2, 0), 5, 1.2, 0.02);
        if ((age - GULP) % BITE_EVERY == BITE_EVERY - 1) {
            Hit.damage(BITE).apply(slime, target);
            Fx.sound(slime, SoundEvents.SLIME_SQUISH_SMALL, 1.4f, 0.6f);
        }
    }

    private static void swallow(Meal meal) {
        meal.swallowed = true;
        LivingEntity target = meal.target;
        target.stopRiding();
        target.ejectPassengers();
        if (target instanceof Player player && player.isFallFlying()) player.stopFallFlying();
        target.setAttached(MobAttachments.ENGULFED, new Inside(meal.slime.getId(), meal.slime.level().getGameTime()));
        if (target instanceof ServerPlayer victim) KitUtil.actionBar(victim, "You're inside the Slime! Hit it hard enough and it'll cough you up.");
        KitUtil.actionBar(meal.slime, "Gulp! Press again to spit them out.");
        Fx.burst(meal.slime.level(), ParticleTypes.ITEM_SLIME, meal.slime.position().add(0, 1.4, 0), 60, 1.1, 0.1);
        Fx.sound(meal.slime, SoundEvents.SLIME_BLOCK_PLACE, 2, 0.5f);
        Fx.sound(meal.slime, SoundEvents.PLAYER_BURP, 1.2f, 0.5f);
    }

    /** Where someone floats inside this Slime: right in the middle. */
    public static Vec3 inside(LivingEntity slime, LivingEntity victim) {
        double lift = Math.max(0.1, (WIDTH / 10.0 - victim.getBbHeight()) / 2);
        return slime.position().add(0, lift + 0.08 * Math.sin(slime.tickCount * 0.25), 0);
    }

    /** Only the Slime can hurt whoever is inside. Anything else has to get through the jelly, so it hurts the Slime. */
    private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
        Inside inside = victim.getAttached(MobAttachments.ENGULFED);
        if (inside == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        if (!(victim.level().getEntity(inside.slime()) instanceof ServerPlayer slime) || source.getEntity() == slime) return true;
        if (source.getEntity() != null && source.getEntity() != victim) slime.hurtServer(slime.level(), source, amount);
        return false;
    }

    /** Clears up when someone leaves or loses the mob, whichever side of the jelly they were on. */
    static void forget(ServerPlayer player) {
        Meal meal = MEALS.remove(player.getUUID());
        if (meal != null) burst(meal);
        player.removeAttached(MobAttachments.ENGULFED);
    }
}
