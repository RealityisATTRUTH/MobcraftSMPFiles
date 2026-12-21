package com.reality.mobcraft.mob.kit.moves;

import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.KitUtil;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * One ability on a key: its id for /mobcraftsettings, its name, energy cost,
 * cooldown and what it does. Rules like "water only" are checked before any
 * energy is spent, so a refused move costs nothing.
 *
 *   new Move("ink_cloud", "Ink Cloud", 20, 15, Moves.pulse(...)).onlyInWater()
 */
public final class Move {

    /** What a move does once it fires. */
    @FunctionalInterface
    public interface Action {
        void run(ServerPlayer player);

        default Action and(Action next) {
            return player -> {
                run(player);
                next.run(player);
            };
        }
    }

    private record Rule(Predicate<ServerPlayer> allowed, String refusal) {}

    public final String id;
    public final String name;
    private final float energy;
    private final int cooldownTicks;
    private final Action action;
    private final List<Rule> rules = new ArrayList<>();
    private boolean worksWhileCursed = true;

    /** Cooldown in seconds. */
    public Move(String id, String name, float energy, double cooldownSeconds, Action action) {
        this.id = id;
        this.name = name;
        this.energy = energy;
        this.cooldownTicks = (int) Math.round(cooldownSeconds * 20);
        this.action = action;
    }

    public Move only(Predicate<ServerPlayer> allowed, String refusal) {
        rules.add(new Rule(allowed, refusal));
        return this;
    }

    public Move onlyInWater() {
        return only(ServerPlayer::isInWater, name + " only works in water.");
    }

    /** Needs an enemy near your crosshair, up to range blocks away. Goes with Moves.aim. */
    public Move needsTarget(double range) {
        return only(p -> Moves.aimedAt(p, range) != null, "Look at an enemy within " + (int) range + " blocks.");
    }

    /** The curse switches this move off. */
    public Move lostToCurse() {
        worksWhileCursed = false;
        return this;
    }

    /** Checks the rules, spends energy, starts the cooldown and runs the move. */
    public boolean fire(ServerPlayer player) {
        if (!worksWhileCursed && PlayerMob.isCursed(player)) {
            KitUtil.actionBar(player, "Your curse stops " + name + ".");
            return false;
        }
        for (Rule rule : rules) {
            if (!rule.allowed().test(player)) {
                KitUtil.actionBar(player, rule.refusal());
                return false;
            }
        }
        if (!KitUtil.tryUse(player, id, name, energy, cooldownTicks)) return false;
        action.run(player);
        return true;
    }
}
