package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Move;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The Creaking. While it stalks, it's fast and strong as long as no enemy player has eyes on it. The moment one
 * looks, it stops dead: it can't move or attack, and nothing can hurt it. Heart Link and Pale Night are in
 * CreakingHeart and PaleNight.
 */
public final class CreakingKit {

    private static final int STALK_TICKS = 200;
    private static final double SEEN_FROM = 32;
    private static final double GAZE = 0.5;            // how near the middle of the screen counts, the same as for a real one

    private static final KitUtil.Timers STALK = new KitUtil.Timers();
    private static final KitUtil.Flags FROZEN = new KitUtil.Flags();

    private CreakingKit() {}

    public static SimpleKit creaking() {
        return SimpleKit.of("creaking")
                .scale(1.25)
                .allies(EntityTypes.CREAKING)
                .homePassive(MobEffects.RESISTANCE, 1)
                .home(p -> KitUtil.inBiome(p, Biomes.PALE_GARDEN))
                .onTick(CreakingKit::tick)
                .onRemove(CreakingKit::forget)
                .mayAttack((p, target) -> !FROZEN.is(p))
                .block((p, source, amount) -> {
                    if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
                    if (!FROZEN.is(p)) return CreakingHeart.takes(p);
                    Fx.burst(p.level(), Fx.block(Blocks.PALE_OAK_LOG), Fx.chest(p), 10, 0.3, 0.05);
                    Fx.sound(p, SoundEvents.CREAKING_SWAY, 1.2f, 1);
                    return true;
                })
                .onKey((p, slot, sneaking) -> {
                    if (slot != 0) return false;
                    if (PaleNight.active(p)) {
                        PaleNight.step(p);
                        return true;
                    }
                    if (!STALK.active(p)) return false;
                    STALK.stop(p);
                    KitUtil.actionBar(p, "You stop stalking.");
                    return true;
                })
                .ability(new Move("stalk", "Stalk", 20, 20, p -> {
                    STALK.start(p, STALK_TICKS);
                    Fx.sound(p, SoundEvents.CREAKING_ACTIVATE, 1.5f, 1);
                }).lostToCurse())
                .ability(new Move("heart_link", "Heart Link", 40, 120, CreakingHeart::place))
                .ultimate("Pale Night", PaleNight::begin);
    }

    private static void tick(ServerPlayer player) {
        boolean stalking = STALK.active(player) && !PlayerMob.isCursed(player);
        boolean frozen = stalking && watched(player);
        if (frozen != FROZEN.is(player)) {
            FROZEN.set(player, frozen);
            hold(player, frozen);
            Fx.sound(player, frozen ? SoundEvents.CREAKING_FREEZE : SoundEvents.CREAKING_UNFREEZE, 1.5f, 1);
            KitUtil.actionBar(player, frozen ? "Seen! You can't move, and nothing can hurt you." : stalking ? "Nobody's looking." : "");
        }
        KitUtil.passive(player, MobEffects.SPEED, 2, stalking && !frozen);
        KitUtil.passive(player, MobEffects.STRENGTH, 0, stalking && !frozen);
        // The eyes burn while it stalks, brighter when it's caught.
        if (stalking && player.tickCount % 3 == 0) eyes(player, frozen ? 0.9f : 0.5f);
    }

    private static void hold(ServerPlayer player, boolean on) {
        KitUtil.modifier(player, Attributes.MOVEMENT_SPEED, "creaking_frozen", -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        KitUtil.modifier(player, Attributes.JUMP_STRENGTH, "creaking_frozen", -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
    }

    /** Whether an enemy player has it in view, with nothing in between. */
    private static boolean watched(ServerPlayer player) {
        for (ServerPlayer other : player.level().players()) {
            if (other.distanceTo(player) > SEEN_FROM || !UltimateFx.isEnemy(player, other)) continue;
            if (player.isLookingAtMe(other, GAZE, false, true, player.getEyeY(), player.getY() + 0.5 * player.getScale(), (player.getEyeY() + player.getY()) / 2)) return true;
        }
        return false;
    }

    private static void eyes(ServerPlayer player, float size) {
        Vec3 look = player.getLookAngle();
        Vec3 side = new Vec3(-look.z, 0, look.x).normalize().scale(0.15 * player.getScale());
        Vec3 face = player.getEyePosition().add(look.scale(0.38 * player.getScale()));
        for (int way = -1; way <= 1; way += 2) Fx.burst(player.level(), Fx.dust(CreakingHeart.AMBER, size), face.add(side.scale(way)), 1, 0, 0);
    }

    static void forget(ServerPlayer player) {
        STALK.stop(player);
        if (FROZEN.is(player)) hold(player, false);
        FROZEN.forget(player);
        KitUtil.passive(player, MobEffects.SPEED, 2, false);
        KitUtil.passive(player, MobEffects.STRENGTH, 0, false);
        CreakingHeart.remove(player);
        PaleNight.forget(player);
    }
}
