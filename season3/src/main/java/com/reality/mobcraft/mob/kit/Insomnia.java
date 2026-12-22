package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Phantom's ultimate. Six phantoms circle over you and take turns diving at your enemies. They hit
 * players who haven't slept for three days twice as hard. Real phantoms only ever go for players and
 * can't be told where to fly, so these ones have no mind of their own and are flown from here.
 */
public final class Insomnia {

    private static final int TICKS = 240;
    private static final int COUNT = 6;
    private static final double REACH = 20;
    private static final double CIRCLE = 6;
    private static final double HIGH = 8;
    private static final int ROUND = 80;               // ticks between one phantom's dives
    private static final int DIVE = 14, CLIMB = 20;
    private static final float HURT = 0.5f;            // hearts
    private static final int SLEEPLESS = 72000;        // ticks, the same three days wild phantoms go by

    private static final class Flyer {
        final Mob body;
        LivingEntity prey;
        int diving = -1;
        Vec3 from;
        Vec3 low;

        Flyer(Mob body) {
            this.body = body;
        }
    }

    private static final class Flock {
        final ServerPlayer owner;
        final List<Flyer> flyers = new ArrayList<>();
        int age;

        Flock(ServerPlayer owner) {
            this.owner = owner;
        }
    }

    private static final List<Flock> FLOCKS = new ArrayList<>();

    private Insomnia() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> FLOCKS.removeIf(Insomnia::fly));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> FLOCKS.clear());
    }

    /** Up for three days or more. Only players sleep, so only they can be. */
    static boolean sleepless(LivingEntity target) {
        return target instanceof ServerPlayer player && player.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST)) >= SLEEPLESS;
    }

    static void begin(ServerPlayer owner) {
        Flock flock = new Flock(owner);
        for (int i = 0; i < COUNT; i++) {
            Vec3 at = circling(owner, i, 0, HIGH);
            Mob phantom = UltimateFx.summonFor(owner, "minecraft:phantom", at.x, at.y, at.z,
                    "NoAI:1b,DeathLootTable:\"minecraft:empty\",size:1,active_effects:[{id:\"minecraft:fire_resistance\",duration:" + TICKS + ",show_particles:0b}]", TICKS + 5);
            if (phantom == null) continue;
            flock.flyers.add(new Flyer(phantom));
            Fx.burst(owner.level(), ParticleTypes.LARGE_SMOKE, at, 10, 0.4, 0.02);
        }
        FLOCKS.add(flock);
    }

    /** True when it's over. */
    private static boolean fly(Flock flock) {
        ServerPlayer owner = flock.owner;
        boolean over = ++flock.age > TICKS || owner.isRemoved() || !owner.isAlive();
        double high = over ? 0 : roof(owner);
        for (int i = 0; i < flock.flyers.size(); i++) {
            Flyer flyer = flock.flyers.get(i);
            Mob body = flyer.body;
            if (body.isRemoved() || !body.isAlive()) continue;
            if (over || body.level() != owner.level()) {
                Fx.burst((net.minecraft.server.level.ServerLevel) body.level(), ParticleTypes.LARGE_SMOKE, body.position(), 10, 0.4, 0.02);
                body.discard();
                continue;
            }
            // They peel off one after another, not all at once.
            if (flyer.diving < 0 && (flock.age + i * ROUND / COUNT) % ROUND == 0) pick(owner, flyer, i);
            step(flock, flyer, i, high);
        }
        return over;
    }

    private static void step(Flock flock, Flyer flyer, int i, double high) {
        Vec3 home = circling(flock.owner, i, flock.age, high);
        Vec3 to = home;
        if (flyer.diving >= 0) {
            int t = ++flyer.diving;
            if (t <= DIVE) {
                if (flyer.prey.isAlive()) flyer.low = flyer.prey.getBoundingBox().getCenter();
                double in = (double) t / DIVE;
                to = flyer.from.lerp(flyer.low, in * in);
                Fx.burst(flock.owner.level(), Fx.dust(0x5A78B0, 1.3f), flyer.body.position(), 3, 0.2, 0);
                if (t == DIVE) strike(flock.owner, flyer);
            } else if (t < DIVE + CLIMB) {
                double out = (double) (t - DIVE) / CLIMB;
                to = flyer.low.lerp(home, out * out * (3 - 2 * out));
            } else {
                flyer.diving = -1;
            }
        }
        Vec3 way = to.subtract(flyer.body.position());
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
        flyer.body.setPos(to);
        flyer.body.setYRot(yaw);
        flyer.body.setYBodyRot(yaw);
        flyer.body.setYHeadRot(yaw);
        // Wild phantoms' models tilt the other way.
        flyer.body.setXRot(-Mth.clamp(pitch, -60, 60));
    }

    private static void pick(ServerPlayer owner, Flyer flyer, int i) {
        List<LivingEntity> prey = UltimateFx.enemies(owner, REACH);
        prey.removeIf(enemy -> enemy == flyer.body || !clear(flyer.body, enemy));
        if (prey.isEmpty()) return;
        flyer.prey = prey.get((i + owner.getRandom().nextInt(prey.size())) % prey.size());
        flyer.from = flyer.body.position();
        flyer.low = flyer.prey.position();
        flyer.diving = 0;
        Fx.soundAt(owner.level(), flyer.from, SoundEvents.PHANTOM_SWOOP, 2, 1);
    }

    private static void strike(ServerPlayer owner, Flyer flyer) {
        LivingEntity prey = flyer.prey;
        if (!prey.isAlive() || prey.level() != owner.level()) return;
        boolean tired = sleepless(prey);
        // They come one after another, so the short safe spell after a hit shouldn't swallow half of them.
        prey.setInvulnerableTime(0);
        Hit.damage(tired ? HURT * 2 : HURT).then(Hit.knock(0.35, 0.3)).apply(owner, prey);
        Fx.burst(owner.level(), ParticleTypes.CRIT, flyer.low, 14, 0.3, 0.3);
        Fx.soundAt(owner.level(), flyer.low, SoundEvents.PHANTOM_BITE, 1.5f, tired ? 0.7f : 1);
    }

    /** Nothing solid between them, so nobody gets bitten through a roof. */
    private static boolean clear(Mob from, LivingEntity to) {
        return from.level().clip(new ClipContext(from.position(), to.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, from))
                .getType() == HitResult.Type.MISS;
    }

    /** How high they can circle, lower under a roof. */
    private static double roof(ServerPlayer owner) {
        Vec3 eye = owner.getEyePosition();
        HitResult hit = owner.level().clip(new ClipContext(eye, eye.add(0, HIGH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        return hit.getType() == HitResult.Type.MISS ? HIGH : Math.max(2.5, hit.getLocation().y - owner.getY() - 1);
    }

    private static Vec3 circling(ServerPlayer owner, int i, int age, double high) {
        double angle = Math.PI * 2 * i / COUNT + age * 0.06;
        return owner.position().add(Math.cos(angle) * CIRCLE, high + Math.sin(age * 0.05 + i) * 0.6, Math.sin(angle) * CIRCLE);
    }
}
