package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.moves.Moves;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Zombie's ultimate: while it lasts, any mob or player that dies near the
 * Zombie leaves a zombie behind that fights for them. Mobs someone already
 * owns don't rise, so zombies can't rise again and again.
 */
public final class Outbreak {

    private static final double RADIUS = 12;
    private static final int MAX_RISEN = 8;
    private static final int RISEN_SECONDS = 20;

    private static final class Active {
        final int until;
        int risen;

        Active(int until) {
            this.until = until;
        }
    }

    private static final Map<UUID, Active> ACTIVE = new HashMap<>();

    private Outbreak() {}

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!ACTIVE.isEmpty() && entity.level() instanceof ServerLevel level) rise(level, entity);
        });
    }

    static void start(ServerPlayer player, int seconds) {
        ACTIVE.put(player.getUUID(), new Active(KitUtil.now(player) + seconds * 20));
    }

    static void forget(UUID uuid) {
        ACTIVE.remove(uuid);
    }

    private static void rise(ServerLevel level, LivingEntity dead) {
        if (!(dead instanceof Mob) && !(dead instanceof ServerPlayer)) return;
        if (dead.hasAttached(MobAttachments.OWNER)) return;
        for (ServerPlayer player : level.players()) {
            Active active = ACTIVE.get(player.getUUID());
            if (active == null || player == dead) continue;
            if (KitUtil.now(player) > active.until) {
                ACTIVE.remove(player.getUUID());
                continue;
            }
            if (active.risen >= MAX_RISEN || dead.distanceTo(player) > RADIUS) continue;
            active.risen++;
            Vec3 at = dead.position();
            // A second later, once the body has gone.
            UltimateFx.later(player, 20, p -> {
                Mob risen = UltimateFx.summonFor(p, "minecraft:zombie", at.x, at.y, at.z, Moves.NO_LOOT, RISEN_SECONDS * 20);
                MediumKits.graveBurst(p, at);
                com.reality.mobcraft.mob.kit.moves.Fx.soundAt(p.level(), at, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.0f, 0.8f);
                if (risen != null) Moves.hunt(24, RISEN_SECONDS, risen.getType()).run(p);
            });
            return;
        }
    }
}
