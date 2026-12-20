package com.reality.mobcraft.mob.kit.moves;

import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.UltimateFx;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;

/**
 * What happens to one enemy that a move reaches: a projectile landing, a
 * primed hit, or a pulse. Hits combine with then().
 */
@FunctionalInterface
public interface Hit {

    void apply(ServerPlayer owner, LivingEntity target);

    default Hit then(Hit next) {
        return (owner, target) -> {
            apply(owner, target);
            next.apply(owner, target);
        };
    }

    /** A timed effect. Seconds, and the level as players say it: 1 for Slowness I. */
    record Effect(Holder<MobEffect> effect, int seconds, int level) {
        public void give(LivingEntity target) {
            KitUtil.effect(target, effect, seconds * 20, Math.max(0, level - 1));
        }
    }

    static Effect effect(Holder<MobEffect> effect, int seconds, int level) {
        return new Effect(effect, seconds, level);
    }

    static Hit effects(Effect... effects) {
        return (owner, target) -> {
            for (Effect effect : effects) effect.give(target);
        };
    }

    /** Pushes the target away from the owner: outward along the ground, plus lift. */
    static Hit knock(double outward, double up) {
        return (owner, target) -> UltimateFx.throwFrom(target, owner.position(), outward, up);
    }

    /** Damage counted as the owner's attack, so kills and ultimate charge go to them. */
    static Hit damage(float hearts) {
        return (owner, target) -> target.hurtServer(owner.level(), owner.damageSources().playerAttack(owner), hearts * 2);
    }

    /** Freezing like powder snow, in seconds. */
    static Hit freeze(int seconds) {
        return (owner, target) -> target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze() + seconds * 20));
    }
}
