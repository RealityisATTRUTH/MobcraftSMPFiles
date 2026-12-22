package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reality.mobcraft.client.SpiderLegs.Brush;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.WebCast;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * The Spider's front legs weaving a web in the air and throwing it: spokes first, then the rings from the
 * middle out, a pull back, and the throw. The server says when it started (WebCast), and the rest is
 * worked out from the time since.
 */
final class WebArms {

    private static final double RADIUS = 0.72;         // while it's being woven, for a full-size player
    private static final double AHEAD = 1.2;
    private static final double LOW = 0.12;            // under eye level, so you can see over it a bit

    private WebArms() {}

    /** Ticks since the weaving started, or -1. */
    private static double age(Player player, float partial) {
        Long since = player.getAttached(MobAttachments.SPIDER_WEAVE);
        return since == null ? -1 : Math.max(0, player.level().getGameTime() - since + partial);
    }

    private static double spokes(double age) {
        return Mth.clamp(age / WebCast.SPOKES, 0, 1) * 4;
    }

    private static double rings(double age) {
        return Mth.clamp((age - WebCast.SPOKES) / (WebCast.RINGS - WebCast.SPOKES), 0, 1) * WebShape.RINGS;
    }

    /** Which way the web faces: its own right, up and forward. */
    private record Frame(Vec3 middle, Vec3 right, Vec3 up, Vec3 ahead) {
        static Frame of(Player player, double age, float partial) {
            double s = player.getScale();
            Vec3 ahead = player.getViewVector(partial);
            double yaw = Math.toRadians(player.getViewYRot(partial));
            Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3 up = right.cross(ahead);
            // Pulled back just before the throw, then the claws follow it out.
            double pull = Mth.clamp((age - WebCast.RINGS) / (WebCast.THROW - WebCast.RINGS), 0, 1);
            double out = Mth.clamp((age - WebCast.THROW) / 3, 0, 1);
            Vec3 middle = player.getEyePosition(partial).add(ahead.scale((AHEAD - 0.4 * pull * pull + 1.1 * out) * s))
                    .add(up.scale((-LOW + 0.2 * pull - 0.3 * out) * s));
            return new Frame(middle, right, up, ahead);
        }

        Vec3 at(Vec3 onWeb) {
            return middle.add(right.scale(onWeb.x)).add(up.scale(onWeb.y)).add(ahead.scale(onWeb.z));
        }
    }

    /** Where this front leg's claw should be. */
    static Vec3 claw(Player player, boolean right) {
        double age = age(player, 1);
        double radius = RADIUS * player.getScale();
        Vec3 spot;
        if (age < WebCast.SPOKES) spot = WebShape.spokeClaw(right, spokes(age), radius);
        else if (age < WebCast.RINGS) spot = WebShape.ringClaw(right, rings(age), radius);
        else spot = new Vec3((right ? 1 : -1) * radius * (age < WebCast.THROW ? 0.95 : 0.5), 0, 0);
        return Frame.of(player, age, 1).at(spot);
    }

    /** The web so far. Once it's thrown, it's an entity of its own. */
    static void draw(Brush brush, Player player, float partial) {
        double age = age(player, partial);
        if (age < 0 || age >= WebCast.THROW) return;
        double spokes = spokes(age);
        // The strand is stretched while the claw goes out, and stays put while it comes back.
        spokes = Math.floor(spokes) + Math.min(1, (spokes - Math.floor(spokes)) / WebShape.STRETCH);
        Frame frame = Frame.of(player, age, partial);
        PoseStack pose = brush.at(frame.middle);
        pose.rotate(new Quaternionf().setFromNormalized(new Matrix3f(frame.right.toVector3f(), frame.up.toVector3f(), frame.right.cross(frame.up).toVector3f())));
        WebShape.draw(WebShape.flat(RADIUS * player.getScale(), spokes, rings(age), 0), pose, brush.context().submitNodeCollector(), brush.light());
        pose.popPose();
    }
}
