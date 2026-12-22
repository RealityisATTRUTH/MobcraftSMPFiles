package com.reality.mobcraft.client;

import com.reality.mobcraft.client.SpiderStride.Body;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.SpiderHarness;
import com.reality.mobcraft.mob.kit.SpiderHarness.Aim;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Two of the Spider's legs using a bow together. One holds it up over the head, pointed at the target.
 * The other goes through each shot by hand:
 *
 *   Bow       takes an arrow from behind the back, puts it on the string, pulls, lets go
 *   Crossbow  pulls the string back until it catches, takes a bolt, lays it in, lets go
 *
 * The server says when a shot starts and when it leaves (SpiderHarness.Aim). Everything in between is
 * worked out here from the time since.
 */
final class BowArms {

    static final double SIZE = 1.25;                   // the bow, next to one in a hand
    private static final double PIXEL = SIZE / 16;

    // Along the arrow, in pixels of the bow's picture: from its middle to the grip, and to the string.
    private static final double GRIP = 3.2;
    static final double GRIP_OFFSET = GRIP * PIXEL;
    private static final double[] BOW_STRING = {1, 2.8, 4.2, 5.7};
    private static final double[] CROSSBOW_STRING = {0.5, 2.5, 4.5, 6};

    private static final double ASIDE = 0.75;

    boolean aiming;
    boolean crossbow;
    private int holder;                                // which leg has the bow
    private int target;
    private int shot;
    private int age;                                   // ticks into this shot, or since the last one
    private int length = 1;
    private boolean ceiling;
    private boolean back;
    private double aside;                              // to its holder's side. Only for your own eyes, so it isn't in the way

    void tick(Player player, int pair, Body body, boolean climbing, boolean onCeiling, boolean busy) {
        Aim aim = player.getAttachedOrElse(MobAttachments.SPIDER_AIM, Aim.NONE);
        aiming = !busy && aim.target() >= 0 && SpiderHarness.canAim(player, pair, climbing);
        if (!aiming) return;
        ItemStack bow = SpiderHarness.held(player, holder = SpiderHarness.bowLeg(player, pair));
        crossbow = bow.getItem() instanceof CrossbowItem;
        length = SpiderHarness.drawTicks(bow);
        target = aim.target();
        ceiling = onCeiling;
        back = pair == 1;
        Minecraft client = Minecraft.getInstance();
        aside = player == client.player && client.options.getCameraType().isFirstPerson() ? holder % 2 == 0 ? -ASIDE : ASIDE : 0;
        age++;
        if (aim.shot(pair) != shot) {
            shot = aim.shot(pair);
            age = 0;
        }
    }

    boolean holds(int leg) {
        return leg == holder;
    }

    // --- Where the bow is ------------------------------------------------------------------------

    /** From over the head toward the middle of whoever it's aimed at. */
    Vec3 direction(Body body, float partial) {
        Entity entity = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(target);
        if (entity == null) return body.flatAhead();
        Vec3 to = entity.getPosition(partial).add(0, entity.getBbHeight() / 2, 0).subtract(over(body));
        return to.lengthSqr() < 0.01 ? body.flatAhead() : to.normalize();
    }

    private Vec3 over(Body body) {
        return body.shoulders().add(body.right().scale(aside * body.scale())).add(0, (ceiling ? -0.7 : back ? 1.45 : 0.75) * body.scale(), 0);
    }

    /** The middle of the bow's picture. */
    private Vec3 middle(Body body, Vec3 toward) {
        return over(body).add(toward.scale(0.8 * body.scale()));
    }

    private Vec3 string(Body body, Vec3 toward, double drawn) {
        double[] steps = crossbow ? CROSSBOW_STRING : BOW_STRING;
        double pixels = Mth.lerp(drawn, steps[0], steps[steps.length - 1]);
        return middle(body, toward).subtract(toward.scale(pixels * PIXEL * body.scale()));
    }

    /** Where this leg's claw should be. */
    Vec3 claw(Body body, int leg) {
        Vec3 toward = direction(body, 1);
        if (holds(leg)) return middle(body, toward).add(toward.scale((crossbow ? 0 : GRIP) * PIXEL * body.scale()));
        double t = progress(1);
        Vec3 rest = string(body, toward, 0);
        if (shot == 0) return string(body, toward, 0.25);          // let go, a little recoil
        Vec3 quiver = body.shoulders().add(body.up().scale(0.3 * body.scale())).subtract(body.ahead().scale(0.4 * body.scale()))
                .add(body.right().scale((leg % 2 == 0 ? -0.3 : 0.3) * body.scale()));
        if (crossbow) {
            if (t < 0.5) return string(body, toward, drawn(t));
            Vec3 caught = string(body, toward, 1);
            if (t < 0.68) return arc(caught, quiver, ease((t - 0.5) / 0.18), body);
            return arc(quiver, string(body, toward, 0.5), ease((t - 0.68) / 0.2), body);
        }
        if (t < 0.2) return arc(rest, quiver, ease(t / 0.2), body);
        if (t < 0.42) return arc(quiver, rest, ease((t - 0.2) / 0.22), body);
        return string(body, toward, drawn(t));
    }

    /** Over the shoulder rather than through it. */
    private static Vec3 arc(Vec3 from, Vec3 to, double t, Body body) {
        return from.lerp(to, t).add(0, Math.sin(Math.PI * t) * 0.25 * body.scale(), 0);
    }

    // --- How far along the shot is -----------------------------------------------------------------

    private double progress(float partial) {
        return Math.clamp((age - 1 + partial) / length, 0, 1);
    }

    /** How far the string is back, 0 to 1. */
    private double drawn(double t) {
        return crossbow ? ease((t - 0.05) / 0.4) : ease((t - 0.42) / 0.43);
    }

    private static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Which of the bow's pictures to show: 0 at rest, 1 to 3 as it's pulled, 4 for a loaded crossbow. */
    int picture(float partial) {
        if (shot == 0) return 0;
        double t = progress(partial);
        if (crossbow && t > 0.86) return 4;
        double drawn = drawn(t);
        if (!crossbow && t < 0.42) return 0;
        return drawn < 0.12 ? crossbow ? 0 : 1 : drawn < 0.45 ? 1 : drawn < 0.85 ? 2 : 3;
    }

    /** There's an arrow in the claw, on its way from the back to the bow. */
    boolean carriesArrow(float partial) {
        double t = progress(partial);
        return shot != 0 && (crossbow ? t > 0.68 && t <= 0.86 : t > 0.2 && t < 0.42);
    }
}
