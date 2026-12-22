package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Web Shot. The Spider's front legs weave a web in front of it, strand by strand, then throw it (WebNet).
 * Whoever it catches is wrapped up in it (Webbed).
 *
 * The server only keeps the time. The weaving is drawn on each player's own game (WebArms).
 */
public final class WebCast {

    /** The web's size once it's flying, for a full-size player. */
    public static final double RADIUS = 0.95;

    // Ticks since it started.
    public static final int SPOKES = 10;               // the lines out from the middle are done
    public static final int RINGS = 28;                // and the rings
    public static final int THROW = 33;                // after pulling it back a moment
    public static final int DONE = 41;                 // the legs have followed through

    private WebCast() {}

    static void start(ServerPlayer player) {
        player.setAttached(MobAttachments.SPIDER_WEAVE, player.level().getGameTime());
        Fx.sound(player, SoundEvents.SPIDER_AMBIENT, 0.8f, 1.5f);
        for (int tick = 2; tick < RINGS; tick += 4) {
            float pitch = 1.1f + tick * 0.025f;
            UltimateFx.later(player, tick, p -> {
                if (weaving(p)) Fx.sound(p, SoundEvents.COBWEB_PLACE, 0.7f, pitch);
            });
        }
        UltimateFx.later(player, THROW, WebCast::fling);
        UltimateFx.later(player, DONE, WebCast::stop);
    }

    /** Whether the front legs are busy with a web. Works on both sides. */
    public static boolean weaving(Player player) {
        return player.hasAttached(MobAttachments.SPIDER_WEAVE);
    }

    private static void fling(ServerPlayer player) {
        if (!weaving(player)) return;
        if (!player.isAlive() || player.isSpectator() || !PlayerMob.has(player, MobType.SPIDER) || PlayerMob.isCursed(player)) {
            stop(player);
            return;
        }
        Vec3 look = player.getLookAngle();
        WebNet.launch(player, look);
        Fx.sound(player, SoundEvents.FISHING_BOBBER_THROW, 1.2f, 0.6f);
        Fx.sound(player, SoundEvents.SPIDER_AMBIENT, 1.0f, 1.8f);
        Fx.burst(player.level(), ParticleTypes.ITEM_COBWEB, player.getEyePosition().add(look), 8, 0.3, 0.05);
    }

    static void stop(ServerPlayer player) {
        player.removeAttached(MobAttachments.SPIDER_WEAVE);
    }
}
