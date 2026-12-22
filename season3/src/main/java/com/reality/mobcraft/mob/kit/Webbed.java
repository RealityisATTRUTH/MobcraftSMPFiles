package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.moves.Fx;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Being wrapped up in the Spider's web: stuck on the spot for a few seconds. A player can swing to tear
 * the strands one by one, and fire burns it off. Bosses and other huge things are only slowed down.
 */
public final class Webbed {

    public static final int TICKS = 80;
    public static final int STRANDS = 6;               // swings to tear free
    private static final int TEAR_EVERY = 6;           // ticks, so clicking faster than a real swing doesn't help
    private static final double STUCK = -0.95;
    private static final double SLOWED = -0.4;
    private static final double TOO_TOUGH = 150;       // max health

    /**
     * What everyone's game needs to draw it.
     *
     * @param since   game time it landed
     * @param strands how many are left
     */
    public record Web(long since, int strands) {
        public static final StreamCodec<ByteBuf, Web> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Web::since, ByteBufCodecs.VAR_INT, Web::strands, Web::new);
    }

    private static final class Hold {
        float swung;                                   // how far into a swing they were last tick, 0 when not swinging
        long nextTear;
    }

    private static final Map<LivingEntity, Hold> HELD = new HashMap<>();

    private Webbed() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HELD.clear());
    }

    static void wrap(ServerPlayer owner, LivingEntity target) {
        ServerLevel level = owner.level();
        target.setAttached(MobAttachments.WEBBED, new Web(level.getGameTime(), STRANDS));
        HELD.put(target, new Hold());
        if (target instanceof Player player && player.isFallFlying()) player.stopFallFlying();
        if (target instanceof ServerPlayer victim) KitUtil.actionBar(victim, "You're webbed! Keep swinging to tear free.");
        if (target instanceof Mob mob) KitUtil.provoke(mob, owner);
        Vec3 middle = target.getBoundingBox().getCenter();
        Fx.burst(level, ParticleTypes.ITEM_COBWEB, middle, 24, target.getBbWidth() * 0.6, 0.05);
        Fx.soundAt(level, middle, SoundEvents.COBWEB_PLACE, 1.6f, 0.6f);
        Fx.soundAt(level, middle, SoundEvents.LEAD_TIED, 1.2f, 0.8f);
    }

    private static void tick() {
        for (Iterator<Map.Entry<LivingEntity, Hold>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Hold> entry = it.next();
            LivingEntity target = entry.getKey();
            Web web = target.getAttached(MobAttachments.WEBBED);
            if (web != null && target instanceof ServerPlayer player) web = struggle(player, entry.getValue(), web);
            boolean over = web == null || web.strands() <= 0 || target.isRemoved() || !target.isAlive() || target.isOnFire()
                    || target.level().getGameTime() - web.since() >= TICKS;
            hold(target, !over);
            if (!over) continue;
            it.remove();
            target.removeAttached(MobAttachments.WEBBED);
            if (!(target.level() instanceof ServerLevel level)) continue;
            Vec3 middle = target.getBoundingBox().getCenter();
            Fx.burst(level, target.isOnFire() ? ParticleTypes.SMOKE : ParticleTypes.ITEM_COBWEB, middle, 20, target.getBbWidth() * 0.6, 0.06);
            Fx.soundAt(level, middle, SoundEvents.COBWEB_BREAK, 1.2f, 0.9f);
        }
    }

    private static void hold(LivingEntity target, boolean on) {
        double amount = slowedOnly(target) ? SLOWED : STUCK;
        KitUtil.modifier(target, Attributes.MOVEMENT_SPEED, "webbed", amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        KitUtil.modifier(target, Attributes.FLYING_SPEED, "webbed", amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        // None at all, since even a weak jump gives a sprinting player a push.
        KitUtil.modifier(target, Attributes.JUMP_STRENGTH, "webbed", slowedOnly(target) ? SLOWED : -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        // Players move themselves, so their own game does this for them (WebbedRenderer).
        if (on && target instanceof Mob) target.setDeltaMovement(pinned(target));
    }

    /** How something in a web can still move: hardly sideways, and only down. */
    public static Vec3 pinned(LivingEntity target) {
        Vec3 motion = target.getDeltaMovement();
        return slowedOnly(target) ? motion : new Vec3(motion.x * 0.3, Math.min(motion.y, 0), motion.z * 0.3);
    }

    private static boolean slowedOnly(LivingEntity target) {
        return !(target instanceof Player) && target.getMaxHealth() > TOO_TOUGH;
    }

    /** Every full swing tears one strand. */
    private static Web struggle(ServerPlayer player, Hold hold, Web web) {
        float now = player.isSwinging() ? player.getSwingAnimation(1) + 0.01f : 0;
        boolean started = now > 0 && (hold.swung == 0 || now < hold.swung);
        hold.swung = now;
        long time = player.level().getGameTime();
        if (!started || time < hold.nextTear) return web;
        hold.nextTear = time + TEAR_EVERY;
        Web torn = new Web(web.since(), web.strands() - 1);
        player.setAttached(MobAttachments.WEBBED, torn);
        Fx.sound(player, SoundEvents.COBWEB_HIT, 1.0f, 1.0f + 0.1f * (STRANDS - torn.strands()));
        Fx.burst(player.level(), ParticleTypes.ITEM_COBWEB, player.getBoundingBox().getCenter(), 6, 0.4, 0.05);
        return torn;
    }
}
