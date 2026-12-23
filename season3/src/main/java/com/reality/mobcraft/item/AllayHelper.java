package com.reality.mobcraft.item;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.moves.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Little Allay's work. It flies to an item near you, picks it up and carries it back, one at a time. It
 * leaves alone what you dropped yourself, and what you have no room for.
 *
 * The allay isn't a mob, so nothing can hurt it or get in its way: this moves the item, and everyone's own game
 * draws the allay flying to it (client/AllayFlight). MobAttachments.ALLAY_FETCHING says which item it's after.
 */
final class AllayHelper {

    private static final double RANGE = 6;
    private static final double TOO_FAR = 12;
    private static final double FLIGHT_SPEED = 0.55;       // blocks a tick on the way there
    private static final double CARRY_SPEED = 0.45;
    private static final double HANDED_OVER = 1.1;
    private static final int GIVES_UP = 60;

    private static final class Trip {
        private final ItemEntity item;
        private final int picksUp;          // when it gets there, in server ticks
        private final int gaveUp;

        private Trip(ItemEntity item, int now, double distance) {
            this.item = item;
            this.picksUp = now + Math.max(6, (int) (distance / FLIGHT_SPEED));
            this.gaveUp = picksUp + GIVES_UP;
        }
    }

    private static final Map<UUID, Trip> TRIPS = new HashMap<>();

    private AllayHelper() {}

    static void tick(ServerPlayer player) {
        Trip trip = TRIPS.get(player.getUUID());
        boolean wearing = player.isAlive() && !player.isSpectator() && MobArmor.wears(player, MobArmor.LITTLE_ALLAY);
        if (trip != null) {
            if (wearing && carry(player, trip)) return;
            forget(player);
        }
        if (!wearing || player.tickCount % 5 != 0) return;
        ServerLevel level = player.level();
        level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(RANGE), item -> wants(player, item))
                .stream().min(Comparator.comparingDouble(player::distanceToSqr)).ifPresent(item -> {
                    TRIPS.put(player.getUUID(), new Trip(item, level.getServer().getTickCount(), item.distanceTo(player)));
                    player.setAttached(MobAttachments.ALLAY_FETCHING, item.getId());
                });
    }

    private static boolean wants(ServerPlayer player, ItemEntity item) {
        if (!item.isAlive() || item.hasPickUpDelay() || item.getOwner() == player || item.distanceTo(player) > RANGE) return false;
        if (item.distanceTo(player) < 1.5 || taken(item)) return false; // you'd pick it up anyway, or another allay has it
        return player.getInventory().getFreeSlot() >= 0 || player.getInventory().getSlotWithRemainingSpace(item.getItem()) >= 0;
    }

    private static boolean taken(ItemEntity item) {
        for (Trip trip : TRIPS.values()) {
            if (trip.item == item) return true;
        }
        return false;
    }

    /** False once the trip is over, one way or another. */
    private static boolean carry(ServerPlayer player, Trip trip) {
        ItemEntity item = trip.item;
        int now = player.level().getServer().getTickCount();
        if (!item.isAlive() || item.level() != player.level() || item.distanceTo(player) > TOO_FAR || now > trip.gaveUp) return false;
        if (now < trip.picksUp) return true;
        if (now == trip.picksUp) {
            item.setNoGravity(true);
            Fx.soundAt(player.level(), item.position(), SoundEvents.ALLAY_ITEM_TAKEN, 0.5f, 1.2f);
        }
        Vec3 way = player.position().add(0, player.getBbHeight() * 0.6, 0).subtract(item.position());
        if (way.length() < HANDED_OVER) {
            Fx.soundAt(player.level(), item.position(), SoundEvents.ALLAY_ITEM_GIVEN, 0.5f, 1.2f);
            item.playerTouch(player);
            return false;
        }
        item.setDeltaMovement(way.normalize().scale(CARRY_SPEED));
        KitUtil.syncMotion(item);
        return true;
    }

    static void forget(ServerPlayer player) {
        Trip trip = TRIPS.remove(player.getUUID());
        if (trip != null && trip.item.isAlive()) trip.item.setNoGravity(false);
        player.removeAttached(MobAttachments.ALLAY_FETCHING);
    }
}
