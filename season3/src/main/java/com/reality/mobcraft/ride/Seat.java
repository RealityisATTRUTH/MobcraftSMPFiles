package com.reality.mobcraft.ride;

import com.reality.mobcraft.mob.MobLook;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where a rider sits on another player. The seat is wherever "up" is on the body right now:
 *
 *   HEAD   standing, walking, sneaking: on top of the head, saddle worn like a hat
 *   BACK   lying flat, so swimming, crawling or gliding: on the back, and it tilts with them
 *   BELLY  a Spider on a ceiling: its back is against the ceiling, so the saddle is on its belly and
 *          the rider hangs from it by the hands
 *
 * Going from one to another follows the body as it turns, so the rider slides over instead of
 * jumping. The client and the server both work this out from the same poses, and the saddle is
 * drawn with the same blend (SaddleLayer).
 */
public final class Seat {

    private static final double CHEST = 1.0;           // up the body from the feet, level with the saddle
    private static final double BEHIND = 0.3;          // out from the middle of the body to its back
    private static final double SADDLE = 0.08;         // the saddle's own thickness

    private static final double BELLY = 0.6;           // how far a Spider's belly is below the ceiling
    private static final double REACH = 1.9;           // from a player's feet to their hands held up
    private static final int SWITCH_TICKS = 6;

    /** How far each Spider has got from the floor to the ceiling, and when that was last worked out. */
    private static final Map<Player, Turn> TURNS = Collections.synchronizedMap(new WeakHashMap<>());

    private record Turn(float amount, int tick) {}

    private Seat() {}

    /** Where the rider's hips go. */
    public static Vec3 position(Player mount, Entity rider) {
        double s = mount.getScale();
        double yaw = Math.toRadians(mount.isVisuallySwimming() || mount.isFallFlying() ? mount.getYRot() : mount.yBodyRot);
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        int index = Math.max(0, mount.getPassengers().indexOf(rider));

        // On the head. The second rider holds on behind, a bit lower.
        Vec3 head = new Vec3(0, mount.getBbHeight() + SADDLE * s, 0);
        if (index > 0) head = head.add(ahead.scale(-0.45 * s)).add(0, -0.35 * s, 0);
        double under = ceiling(mount);
        if (under > 0) {
            // The rider's hands reach the belly. Their feet go wherever that leaves them.
            double grip = mount.getBbHeight() - BELLY * s - REACH * rider.getBbHeight() / 1.8;
            Vec3 hanging = new Vec3(0, grip + rider.getVehicleAttachmentPoint(mount).y, 0).subtract(ahead.scale(index * 0.7 * s));
            return mount.position().add(head.lerp(hanging, under));
        }

        float flat = flat(mount);
        if (flat <= 0) return mount.position().add(head);
        // The same turn the player renderer makes when it lays the body flat.
        double turn = -Math.toRadians(90 + (mount.isInWater() || mount.isFallFlying() ? mount.getXRot() : 0)) * flat;
        double up = CHEST - index * 0.6;
        double back = BEHIND;
        if (mount.isVisuallySwimming()) {
            up -= 1.0;
            back += 0.3;
        }
        double y = up * Math.cos(turn) - back * Math.sin(turn);
        double z = up * Math.sin(turn) + back * Math.cos(turn);
        Vec3 onBack = ahead.scale(-z * s).add(0, y * s, 0);
        return mount.position().add(head.lerp(onBack, flat));
    }

    /** 0 standing up, 1 lying flat. */
    public static float flat(Player mount) {
        if (mount.isFallFlying()) {
            int ticks = mount.getFallFlyingTicks();
            return Mth.clamp(ticks * ticks / 100f, 0, 1);
        }
        return mount.getSwimAmount(1);
    }

    public static boolean onCeiling(Player mount) {
        return PlayerMob.has(mount, MobType.SPIDER) && (MobLook.get(mount) & MobLook.ON_CEILING) != 0;
    }

    /** The same, but it takes a moment to change, so the rider swings over instead of jumping. */
    private static float ceiling(Player mount) {
        if (!PlayerMob.has(mount, MobType.SPIDER)) return 0;
        Turn last = TURNS.getOrDefault(mount, new Turn(0, mount.tickCount));
        float step = (float) Mth.clamp(mount.tickCount - last.tick(), 0, SWITCH_TICKS) / SWITCH_TICKS;
        float amount = Mth.clamp(last.amount() + (onCeiling(mount) ? step : -step), 0, 1);
        TURNS.put(mount, new Turn(amount, mount.tickCount));
        return amount;
    }
}
