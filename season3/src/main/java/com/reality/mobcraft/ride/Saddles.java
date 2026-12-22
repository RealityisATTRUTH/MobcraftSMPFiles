package com.reality.mobcraft.ride;

import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.CombatTag;
import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.LlamaPack;
import com.reality.mobcraft.mob.kit.moves.Fx;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Players riding players.
 *
 *   Saddle someone     right-click them with a saddle. It goes on their head like a hat.
 *   Ride               right-click a saddled player with an empty hand
 *   Get off            Sneak, like any mount
 *   Shake a rider off  look up and punch
 *   Take it off        look up and punch with nobody on, or have someone Sneak and right-click it
 *
 * The one being ridden does the walking. Mount mobs (Horse, Camel, Strider, Nautilus, Llama) also carry
 * teammates without a saddle. A rider who wears a saddle can be ridden too, so towers work.
 *
 * Nobody can saddle or climb on someone in a fight, unless they're on the same team.
 *
 * The rider really is a passenger of the other player, so it's as smooth as riding a horse. The game
 * never expects that, so the mixins in mixin/ride cover saving and logging out.
 */
public final class Saddles {

    /** These carry teammates without a saddle. */
    private static final Set<MobType> MOUNTS = Set.of(MobType.HORSE, MobType.CAMEL, MobType.STRIDER, MobType.NAUTILUS, MobType.LLAMA, MobType.RAVAGER);
    private static final int COMBAT_TICKS = 200;
    private static final int MAX_TOWER = 5;
    private static final float LOOK_UP = -60;

    /** What each mount's own game was last told about who's on it. */
    private static final Map<UUID, List<Entity>> TOLD = new HashMap<>();
    private static final Map<UUID, Integer> PUNCHED = new HashMap<>();

    private Saddles() {}

    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer user) || !(target instanceof ServerPlayer other)) return InteractionResult.PASS;
            return use(user, other);
        });
        ServerTickEvents.END_SERVER_TICK.register(Saddles::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
                // A sweep or an ability never hits the one you're riding, or your rider.
                !(source.getEntity() instanceof ServerPlayer && victim instanceof ServerPlayer
                        && source.getEntity() != victim && together(source.getEntity(), victim)));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer player)) return;
            player.ejectPassengers();
            if (!player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
                ItemStack saddle = player.removeAttached(MobAttachments.SADDLE);
                if (saddle != null) player.spawnAtLocation(player.level(), saddle);
            }
        });
        // Stopping mid-ride would save the rider up in the air, so they get off onto the ground first.
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Entity mount = player.getRootVehicle();
                if (mount == player || !(mount instanceof Player)) continue;
                player.stopRiding();
                player.snapTo(mount.position());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            handler.player.ejectPassengers();
            if (handler.player.getVehicle() instanceof Player) handler.player.stopRiding();
            TOLD.remove(handler.player.getUUID());
            PUNCHED.remove(handler.player.getUUID());
        });
    }

    public static boolean saddled(Player player) {
        return player.hasAttached(MobAttachments.SADDLE);
    }

    /** On the same mount, or one on the other. */
    public static boolean together(Entity a, Entity b) {
        return a.getRootVehicle() == b.getRootVehicle();
    }

    private static int room(ServerPlayer mount) {
        if (PlayerMob.has(mount, MobType.CAMEL)) return PlayerMob.isCursed(mount) ? 1 : 2;
        if (PlayerMob.has(mount, MobType.HORSE) && PlayerMob.isCursed(mount)) return 0;
        return 1;
    }

    // --- Using a saddle ---------------------------------------------------------------

    private static InteractionResult use(ServerPlayer user, ServerPlayer other) {
        ItemStack held = user.getMainHandItem();
        if (user.isShiftKeyDown() && !held.is(Items.SADDLE) && LlamaPack.canOpen(user, other)) {
            LlamaPack.open(user, other);
            return InteractionResult.SUCCESS;
        }
        if (held.is(Items.SADDLE)) {
            if (saddled(other)) return climbOn(user, other);
            return saddle(user, other, held);
        }
        if (!held.isEmpty()) return InteractionResult.PASS;
        if (saddled(other) && user.isShiftKeyDown()) {
            takeOff(other, user);
            return InteractionResult.SUCCESS;
        }
        MobType mob = PlayerMob.get(other);
        boolean carries = mob != null && MOUNTS.contains(mob) && user.isAlliedTo(other);
        return saddled(other) || carries ? climbOn(user, other) : InteractionResult.PASS;
    }

    private static InteractionResult saddle(ServerPlayer user, ServerPlayer other, ItemStack held) {
        if (fighting(user, other)) return InteractionResult.FAIL;
        ItemStack one = held.copyWithCount(1);
        held.consume(1, user);
        other.setAttached(MobAttachments.SADDLE, one);
        Fx.sound(other, PlayerMob.has(other, MobType.CAMEL) ? SoundEvents.CAMEL_SADDLE.value()
                : PlayerMob.has(other, MobType.STRIDER) ? SoundEvents.STRIDER_SADDLE.value() : SoundEvents.HORSE_SADDLE.value(), 1, 1);
        Fx.burst(other.level(), ParticleTypes.POOF, other.position().add(0, other.getBbHeight(), 0), 8, 0.2, 0.02);
        KitUtil.actionBar(other, user.getName().getString() + " put a saddle on you. Look up and punch to take it off.");
        KitUtil.actionBar(user, "Right-click " + other.getName().getString() + " to ride.");
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult climbOn(ServerPlayer rider, ServerPlayer mount) {
        if (rider.isPassenger() || rider.isShiftKeyDown() || together(rider, mount)) return InteractionResult.PASS;
        if (fighting(rider, mount)) return InteractionResult.FAIL;
        String name = mount.getName().getString();
        if (room(mount) == 0) {
            KitUtil.actionBar(rider, name + " is cursed and can't be ridden.");
            return InteractionResult.FAIL;
        }
        if (mount.getPassengers().size() >= room(mount)) {
            KitUtil.actionBar(rider, "Someone is already riding " + name + ".");
            return InteractionResult.FAIL;
        }
        int height = 1;
        for (Entity below = mount; below.getVehicle() != null; below = below.getVehicle()) height++;
        if (height >= MAX_TOWER) {
            KitUtil.actionBar(rider, "That tower is tall enough.");
            return InteractionResult.FAIL;
        }
        if (!rider.startRiding(mount, true, true)) return InteractionResult.FAIL;
        KitUtil.actionBar(rider, "Riding " + name + ". Sneak to get off.");
        KitUtil.actionBar(mount, rider.getName().getString() + " is riding you. Look up and punch to shake them off.");
        return InteractionResult.SUCCESS;
    }

    private static boolean fighting(ServerPlayer user, ServerPlayer other) {
        if (user.isAlliedTo(other) || !CombatTag.inCombat(user, COMBAT_TICKS) && !CombatTag.inCombat(other, COMBAT_TICKS)) return false;
        KitUtil.actionBar(user, "Not in the middle of a fight.");
        return true;
    }

    private static void takeOff(ServerPlayer wearer, ServerPlayer to) {
        wearer.ejectPassengers();
        ItemStack saddle = wearer.removeAttached(MobAttachments.SADDLE);
        if (saddle == null) return;
        if (!to.getInventory().add(saddle) && !saddle.isEmpty()) to.spawnAtLocation(to.level(), saddle);
        Fx.sound(wearer, SoundEvents.SADDLE_UNEQUIP.value(), 1, 1);
    }

    /** Throws the riders off, up and away the way the mount is facing. */
    public static void buck(ServerPlayer mount) {
        Vec3 look = mount.getLookAngle().multiply(1, 0, 1);
        for (Entity rider : List.copyOf(mount.getPassengers())) {
            rider.stopRiding();
            rider.setDeltaMovement(look.x * 0.5, 0.45, look.z * 0.5);
            KitUtil.syncMotion(rider);
            if (rider instanceof ServerPlayer player) AntiCheat.exempt(player, 60);
        }
        Fx.sound(mount, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 0.8f);
    }

    // --- Every tick ----------------------------------------------------------------------

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            lookUpAndPunch(player);
            keepRiders(player);
        }
    }

    private static void lookUpAndPunch(ServerPlayer player) {
        boolean punching = player.isSwinging() && player.getXRot() < LOOK_UP;
        int now = KitUtil.now(player);
        Integer last = PUNCHED.get(player.getUUID());
        if (!punching) return;
        PUNCHED.put(player.getUUID(), now);
        if (last != null && now - last < 10) return;      // still the same punch
        if (!player.getPassengers().isEmpty()) buck(player);
        else if (saddled(player)) takeOff(player, player);
    }

    private static void keepRiders(ServerPlayer mount) {
        List<Entity> riders = mount.getPassengers();
        if (!riders.isEmpty()) {
            boolean carrying = mount.isAlive() && !mount.isSpectator() && !mount.isSleeping();
            int room = carrying ? room(mount) : 0;
            // The last ones on are the first ones off.
            for (Entity rider : List.copyOf(riders.subList(Math.min(room, riders.size()), riders.size()))) rider.stopRiding();
            for (Entity rider : List.copyOf(mount.getPassengers())) {
                if (rider.level() != mount.level()) rider.stopRiding();
            }
        }
        // Everyone nearby is told by the game. The mount's own game has to be told here.
        List<Entity> now = List.copyOf(mount.getPassengers());
        List<Entity> before = TOLD.getOrDefault(mount.getUUID(), List.of());
        if (now.equals(before)) return;
        mount.connection.send(new ClientboundSetPassengersPacket(mount));
        for (Entity rider : before) {
            // Got off with their head in a doorway or a low ceiling: put them where the mount is.
            if (!now.contains(rider) && rider.isAlive() && !rider.isPassenger() && rider.level() == mount.level()
                    && rider.distanceTo(mount) < 6 && !rider.level().noCollision(rider)) {
                rider.teleportTo(mount.getX(), mount.getY(), mount.getZ());
            }
        }
        if (now.isEmpty()) TOLD.remove(mount.getUUID()); else TOLD.put(mount.getUUID(), now);
    }
}
