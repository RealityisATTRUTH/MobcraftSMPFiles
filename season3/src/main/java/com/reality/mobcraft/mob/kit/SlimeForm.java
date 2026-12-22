package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Moves;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Slime turned into a big cube of jelly: how wide it is, for everyone's game to draw (client.SlimeShape),
 * and Gelatinous Flood, where it's huge and bounds along flattening everything it lands on. Also the bounce
 * a Slime has all the time.
 */
public final class SlimeForm {

    private static final int FLOOD_TICKS = 160;
    private static final int FLOOD_WIDTH = 50;         // tenths of a block
    private static final double SLAM_RADIUS = 6.5;
    private static final float SLAM = 1.5f;            // hearts
    private static final int CROUCH = 6;               // ticks on the ground between bounds
    private static final double TALL = 1.8;            // a player's height

    private static final class Flood {
        int left = FLOOD_TICKS;
        int grounded;
        boolean jumped;
        int inAir;
    }

    private static final Map<UUID, Flood> FLOODS = new HashMap<>();

    private SlimeForm() {}

    /** In tenths of a block. 0 turns back into a person. */
    static void set(ServerPlayer slime, int width) {
        if (width > 0) slime.setAttached(MobAttachments.SLIME_SHAPE, width);
        else slime.removeAttached(MobAttachments.SLIME_SHAPE);
        // As tall as the jelly, so the eyes are near the top of it and it can't go where the jelly wouldn't.
        KitUtil.modifier(slime, Attributes.SCALE, "slime_jelly", width / 10.0 * 0.92 / TALL - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, width > 0);
        // Jelly soaks up a shove, so whoever is inside can't knock it about.
        KitUtil.modifier(slime, Attributes.KNOCKBACK_RESISTANCE, "slime_jelly", 1, AttributeModifier.Operation.ADD_VALUE, width > 0);
        KitUtil.modifier(slime, Attributes.MOVEMENT_SPEED, "slime_jelly", -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, width > 0);
    }

    static boolean isJelly(ServerPlayer slime) {
        return slime.hasAttached(MobAttachments.SLIME_SHAPE);
    }

    // --- Bouncing ----------------------------------------------------------------------

    /** Instead of fall damage. Sneak to land flat. */
    static void bounce(ServerPlayer slime) {
        Fx.burst(slime.level(), ParticleTypes.ITEM_SLIME, slime.position(), 20, 0.4, 0.05);
        Fx.sound(slime, SoundEvents.SLIME_BLOCK_FALL, 1.2f, 0.8f);
        if (slime.isShiftKeyDown() || FLOODS.containsKey(slime.getUUID())) return;
        Vec3 motion = slime.getKnownMovement();
        slime.setDeltaMovement(motion.x, Math.min(1.1, 0.28 * Math.sqrt(slime.fallDistance)), motion.z);
        KitUtil.syncMotion(slime);
    }

    // --- Gelatinous Flood ----------------------------------------------------------------

    static void flood(ServerPlayer slime) {
        Engulf.spit(slime);
        FLOODS.put(slime.getUUID(), new Flood());
        set(slime, FLOOD_WIDTH);
        Fx.burst(slime.level(), ParticleTypes.ITEM_SLIME, slime.position().add(0, 2, 0), 150, 1.8, 0.2);
        Fx.sound(slime, SoundEvents.SLIME_SQUISH, 4, 0.4f);
    }

    static boolean flooding(ServerPlayer slime) {
        return FLOODS.containsKey(slime.getUUID());
    }

    static void tick(ServerPlayer slime) {
        Flood flood = FLOODS.get(slime.getUUID());
        if (flood == null) return;
        boolean landed = slime.onGround() || slime.isInWater();
        // It always comes down before it ends.
        if (!slime.isAlive() || PlayerMob.isCursed(slime) || --flood.left <= 0 && landed || flood.left < -60) {
            end(slime);
            return;
        }
        if (!landed) {
            flood.grounded = 0;
            flood.inAir++;
            return;
        }
        if (flood.jumped && flood.inAir > 3) slam(slime);
        flood.jumped = false;
        flood.inAir = 0;
        if (++flood.grounded < CROUCH) return;
        flood.grounded = 0;
        flood.jumped = true;
        Moves.dash(0.75, 0.95).run(slime);
        Fx.sound(slime, SoundEvents.SLIME_JUMP, 3, 0.5f);
    }

    private static void slam(ServerPlayer slime) {
        Moves.pulse(SLAM_RADIUS, Hit.damage(SLAM).then(Hit.knock(0.5, 0.75))).run(slime);
        Fx.shockwave(slime, ParticleTypes.ITEM_SLIME, SLAM_RADIUS, 6);
        Fx.burst(slime.level(), ParticleTypes.ITEM_SLIME, slime.position().add(0, 0.3, 0), 120, 2.2, 0.2);
        Fx.sound(slime, SoundEvents.SLIME_BLOCK_FALL, 4, 0.4f);
        Fx.sound(slime, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, 0.6f);
    }

    static void end(ServerPlayer slime) {
        if (FLOODS.remove(slime.getUUID()) == null) return;
        set(slime, 0);
        Fx.burst(slime.level(), ParticleTypes.ITEM_SLIME, slime.position().add(0, 1.5, 0), 120, 1.6, 0.25);
        Fx.sound(slime, SoundEvents.SLIME_DEATH, 2, 0.6f);
    }

    /** Back to normal when they lose the mob or leave. */
    static void forget(ServerPlayer player) {
        Engulf.forget(player);
        FLOODS.remove(player.getUUID());
        if (isJelly(player)) set(player, 0);
    }
}
