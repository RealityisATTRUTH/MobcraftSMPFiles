package com.reality.mobcraft.mob.kit.moves;

import com.reality.mobcraft.mob.kit.UltimateFx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Gives thrown things a payload. A volley's snowballs or eggs are watched
 * every tick: while they fly they leave a trail, and when one lands, every
 * enemy within a small splash of where it landed gets the hit.
 *
 * Watching instead of hooking each projectile type means any vanilla
 * projectile works the same way, with no mixin per type.
 */
public final class ProjectileHits {

    private static final double SPLASH = 1.6;
    private static final int MAX_FLIGHT_TICKS = 200;

    private static final class Tracked {
        final Projectile projectile;
        final UUID owner;
        final Hit hit;
        final ParticleOptions trail;
        final double splash;
        Vec3 last;
        int age;

        Tracked(Projectile projectile, UUID owner, Hit hit, ParticleOptions trail, double splash) {
            this.projectile = projectile;
            this.owner = owner;
            this.hit = hit;
            this.trail = trail;
            this.splash = splash;
            this.last = projectile.position();
        }
    }

    private static final List<Tracked> FLYING = new ArrayList<>();

    private ProjectileHits() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ProjectileHits::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> FLYING.clear());
    }

    /** A fast one is last seen up to a tick's flight short of what it hit, so it needs a wider splash. */
    public static double reach(float speed) {
        return Math.max(SPLASH, speed + 0.2);
    }

    /** trail may be null for none. */
    public static void watch(ServerPlayer owner, Projectile projectile, Hit hit, ParticleOptions trail) {
        watch(owner, projectile, hit, trail, SPLASH);
    }

    /** splash is how far from the landing spot enemies are hit, in blocks. */
    public static void watch(ServerPlayer owner, Projectile projectile, Hit hit, ParticleOptions trail, double splash) {
        FLYING.add(new Tracked(projectile, owner.getUUID(), hit, trail, splash));
    }

    private static void tick(MinecraftServer server) {
        if (FLYING.isEmpty()) return;
        Iterator<Tracked> it = FLYING.iterator();
        while (it.hasNext()) {
            Tracked t = it.next();
            t.age++;
            if (!t.projectile.isRemoved() && t.age < MAX_FLIGHT_TICKS) {
                t.last = t.projectile.position();
                if (t.trail != null && t.projectile.level() instanceof ServerLevel level) {
                    level.sendParticles(t.trail, t.last.x, t.last.y, t.last.z, 1, 0.02, 0.02, 0.02, 0);
                }
                continue;
            }
            it.remove();
            if (t.age >= MAX_FLIGHT_TICKS) {
                t.projectile.discard();
                continue;
            }
            ServerPlayer owner = server.getPlayerList().getPlayer(t.owner);
            if (owner == null || owner.level() != t.projectile.level()) continue;
            AABB splash = new AABB(t.last, t.last).inflate(t.splash);
            for (LivingEntity target : owner.level().getEntitiesOfClass(LivingEntity.class, splash,
                    e -> UltimateFx.isEnemy(owner, e))) {
                t.hit.apply(owner, target);
            }
        }
    }
}
