package com.reality.mobcraft.client;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.Meteor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * The Meteor on your own screen. If you're the one doing it: your game moves you, the camera goes to third person,
 * far enough back to see all of you, and turns to look down at the target. For everyone near one, the ground shakes.
 */
public final class MeteorClient {

    private static final double SHAKES_FROM = 48;      // blocks
    private static final int LAUNCH_SHAKE = 7, LANDING_SHAKE = 15, RUMBLE = 2;
    private static final float LOOK_DOWN = 52;

    /** The part each one near us was in last tick, by entity id. */
    private static final Map<Integer, Integer> PHASES = new HashMap<>();
    private static CameraType before;
    private static int ticks;
    private static int mine;

    private MeteorClient() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(MeteorClient::tick);
    }

    private static void tick(Minecraft client) {
        LocalPlayer me = client.player;
        if (me == null || client.level == null) {
            PHASES.clear();
            mine = 0;
            before = null;
            return;
        }
        if (client.isPaused()) return;
        for (Player player : client.level.players()) shake(me, player);
        PHASES.keySet().removeIf(id -> client.level.getEntity(id) == null);

        Meteor.Flight flight = me.getAttached(MobAttachments.METEOR);
        int phase = flight == null ? 0 : flight.phase();
        if (phase != mine) {
            if (mine == 0) {
                before = client.options.getCameraType();
                client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            if (phase == 0 && before != null) {
                client.options.setCameraType(before);
                before = null;
            }
            mine = phase;
            ticks = 0;
        }
        ticks++;
        if (flight != null) fly(me, flight);
    }

    private static void shake(LocalPlayer me, Player player) {
        Meteor.Flight flight = player.getAttached(MobAttachments.METEOR);
        int phase = flight == null ? 0 : flight.phase();
        Integer last = PHASES.put(player.getId(), phase);
        double near = 1 - me.distanceTo(player) / SHAKES_FROM;
        if (phase == 0 || near <= 0) return;
        int strength = phase == Meteor.MELT ? RUMBLE : 0;
        if (last != null && last != phase) {
            if (phase == Meteor.RISE) strength = LAUNCH_SHAKE;
            if (phase == Meteor.LANDED) strength = LANDING_SHAKE;
        }
        SkybreakerClient.shake = Math.max(SkybreakerClient.shake, (int) Math.ceil(strength * near));
    }

    private static void fly(LocalPlayer me, Meteor.Flight flight) {
        Vec3 toTop = flight.top().subtract(me.position());
        Vec3 toTarget = flight.target().subtract(me.position());
        switch (flight.phase()) {
            case Meteor.MELT -> {
                me.setDeltaMovement(0, Math.min(0, me.getDeltaMovement().y), 0);
                look(me, toTarget, 8, 0.12f);
            }
            case Meteor.RISE -> {
                me.setDeltaMovement(toTop.normalize().scale(Mth.clamp(toTop.length() * 0.2, 0.35, 1.7)));
                look(me, toTarget, 30, 0.1f);
            }
            case Meteor.HANG -> {
                me.setDeltaMovement(toTop.scale(0.25));
                look(me, toTarget, LOOK_DOWN, 0.18f);
            }
            case Meteor.FALL -> {
                double speed = Math.min(3, 0.35 + ticks * 0.3);
                me.setDeltaMovement(toTarget.normalize().scale(Math.min(speed, Math.max(0.4, toTarget.length()))));
                look(me, Vec3.ZERO, 35, 0.12f);
            }
            default -> {
                me.setDeltaMovement(0, Math.min(0, me.getDeltaMovement().y), 0);
                look(me, Vec3.ZERO, 14, 0.12f);
            }
        }
    }

    /** Eases the camera round to face that way, and tips it. */
    private static void look(LocalPlayer me, Vec3 way, float pitch, float speed) {
        if (way.horizontalDistanceSqr() > 4) me.setYRot(Mth.rotLerp(speed, me.getYRot(), (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG)));
        me.setXRot(Mth.lerp(speed, me.getXRot(), pitch));
    }
}
