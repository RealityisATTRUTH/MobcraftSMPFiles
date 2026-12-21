package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.moves.Fx;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Fox's stealing. A stolen item always comes back, and there's only ever
 * one of it.
 *
 * It never moves to the Fox. It's kept on the victim, in a slot they can't
 * reach, and saved in the same file as their inventory. So if the server
 * crashes halfway, the item is in one place or the other, never both and never
 * neither. It comes back when the time is up, when they rejoin, or just before
 * they die, so it drops or stays with the rest of their things.
 */
public final class Theft {

    private record FromMob(Mob mob, ItemStack item, int until) {}

    /** When each robbed player gets their item back. No entry means right away. */
    private static final Map<UUID, Integer> UNTIL = new HashMap<>();
    private static final List<FromMob> FROM_MOBS = new ArrayList<>();

    private Theft() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Theft::tick);
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer player) giveBack(player);
            return true;
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> giveBack(handler.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) giveBack(player);
            for (FromMob theft : FROM_MOBS) giveBack(theft);
            FROM_MOBS.clear();
            UNTIL.clear();
        });
    }

    /** Whether there's something to steal. One item at a time per player. */
    public static boolean canRob(LivingEntity victim) {
        return victim != null && !victim.getMainHandItem().isEmpty() && !victim.hasAttached(MobAttachments.STOLEN);
    }

    public static boolean steal(ServerPlayer thief, LivingEntity victim, int seconds) {
        if (!canRob(victim)) return false;
        ItemStack item = victim.getMainHandItem().copy();
        String name = item.getHoverName().getString();
        int until = KitUtil.now(thief) + seconds * 20;
        if (victim instanceof ServerPlayer player) {
            player.setAttached(MobAttachments.STOLEN, item);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            UNTIL.put(player.getUUID(), until);
            KitUtil.actionBar(player, "The Fox took your " + name + ". You'll get it back in " + seconds + "s.");
        } else if (victim instanceof Mob mob) {
            mob.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            FROM_MOBS.add(new FromMob(mob, item, until));
        } else {
            return false;
        }
        KitUtil.actionBar(thief, "You took " + victim.getName().getString() + "'s " + name + " for " + seconds + "s.");
        Fx.line(thief.level(), Fx.item(item.getItem()), victim.getEyePosition().add(0, -0.4, 0), Fx.chest(thief), 0.25);
        Fx.burst(thief.level(), net.minecraft.core.particles.ParticleTypes.POOF, Fx.chest(thief), 10, 0.2, 0.02);
        Fx.sound(thief, SoundEvents.FOX_BITE, 1.2f, 1.2f);
        return true;
    }

    private static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (now % 5 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.hasAttached(MobAttachments.STOLEN) || !player.isAlive()) continue;
            Integer until = UNTIL.get(player.getUUID());
            if (until == null || now >= until) giveBack(player);
        }
        Iterator<FromMob> it = FROM_MOBS.iterator();
        while (it.hasNext()) {
            FromMob theft = it.next();
            if (now < theft.until() && theft.mob().isAlive()) continue;
            giveBack(theft);
            it.remove();
        }
    }

    private static void giveBack(ServerPlayer player) {
        UNTIL.remove(player.getUUID());
        ItemStack item = player.removeAttached(MobAttachments.STOLEN);
        if (item == null || item.isEmpty()) return;
        String name = item.getHoverName().getString();
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
        } else if (!player.getInventory().add(item) && !item.isEmpty()) {
            player.spawnAtLocation(player.level(), item);
        }
        KitUtil.actionBar(player, "Your " + name + " is back.");
    }

    private static void giveBack(FromMob theft) {
        if (theft.mob().isAlive() && theft.mob().getMainHandItem().isEmpty()) {
            theft.mob().setItemInHand(InteractionHand.MAIN_HAND, theft.item());
        }
    }
}
