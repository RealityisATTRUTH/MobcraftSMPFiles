package com.reality.mobcraft.mob.kit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Copper Golem's copper going green, the way a copper block does.
 *
 *   Shiny      faster
 *   Exposed    nothing special
 *   Weathered  a bit slower, a bit of armor
 *   Oxidized   slow, with a thick crust of armor
 *
 * It ages one stage at a time while you play. Honeycomb waxes it so it stays as it is, an axe scrapes the wax
 * or one stage off, and lightning makes it shiny again. The curse turns it fully green for as long as it
 * lasts, and stuck like a statue to begin with.
 */
public final class Patina {

    public static final int SHINY = 0;
    public static final int OXIDIZED = 3;

    private static final int STAGE_TICKS = 12000;      // 10 minutes
    private static final int SAVE_EVERY = 100;
    private static final int STATUE_TICKS = 200;
    private static final int UNBURNT_TICKS = 200;
    private static final double[] SPEED = {0.15, 0, -0.1, -0.2};
    private static final double[] ARMOR = {0, 0, 3, 7};
    private static final String[] NAMES = {"shiny", "exposed", "weathered", "oxidized"};

    /** @param age ticks since it was last shiny */
    public record Copper(int age, boolean waxed) {
        public static final Copper NEW = new Copper(0, false);
        public static final Codec<Copper> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("age").forGetter(Copper::age), Codec.BOOL.fieldOf("waxed").forGetter(Copper::waxed)).apply(i, Copper::new));
        public static final StreamCodec<ByteBuf, Copper> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Copper::age, ByteBufCodecs.BOOL, Copper::waxed, Copper::new);

        int stage() {
            return Math.clamp(age / STAGE_TICKS, SHINY, OXIDIZED);
        }
    }

    /** When each cursed golem can move again. */
    private static final Map<UUID, Integer> STATUES = new HashMap<>();

    private Patina() {}

    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) ->
                player instanceof ServerPlayer user && hand == InteractionHand.MAIN_HAND ? treat(user, user) : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, target, hit) ->
                player instanceof ServerPlayer user && hand == InteractionHand.MAIN_HAND && target instanceof ServerPlayer golem && user.isAlliedTo(golem)
                        ? treat(user, golem) : InteractionResult.PASS);
    }

    private static Copper copper(Player player) {
        return player.getAttachedOrElse(MobAttachments.COPPER, Copper.NEW);
    }

    /** How green they look right now. Works on both sides. */
    public static int stage(Player player) {
        return PlayerMob.isCursed(player) ? OXIDIZED : copper(player).stage();
    }

    // --- Every tick ------------------------------------------------------------------------------

    static void tick(ServerPlayer player) {
        boolean cursed = PlayerMob.isCursed(player);
        Copper copper = copper(player);
        if (!cursed && !copper.waxed() && copper.stage() < OXIDIZED && player.tickCount % SAVE_EVERY == 0) {
            Copper older = new Copper(copper.age() + SAVE_EVERY, false);
            player.setAttached(MobAttachments.COPPER, older);
            if (older.stage() != copper.stage()) {
                Fx.burst(player.level(), ParticleTypes.WAX_OFF, Fx.chest(player), 12, 0.3, 0.1);
                KitUtil.actionBar(player, "Your copper is " + NAMES[older.stage()] + " now.");
            }
        }
        int stage = stage(player);
        for (int i = SHINY; i <= OXIDIZED; i++) {
            KitUtil.modifier(player, Attributes.MOVEMENT_SPEED, "patina_" + i, SPEED[i], AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, i == stage);
            KitUtil.modifier(player, Attributes.ARMOR, "patina_" + i, ARMOR[i], AttributeModifier.Operation.ADD_VALUE, i == stage);
        }
        statue(player, cursed);
    }

    private static void statue(ServerPlayer player, boolean cursed) {
        int now = KitUtil.now(player);
        if (!cursed) {
            STATUES.remove(player.getUUID());
        } else if (!STATUES.containsKey(player.getUUID())) {
            STATUES.put(player.getUUID(), now + STATUE_TICKS);
            Fx.sound(player, SoundEvents.COPPER_GOLEM_BECOME_STATUE, 1.5f, 1);
            Fx.burst(player.level(), ParticleTypes.WAX_OFF, Fx.chest(player), 25, 0.4, 0.2);
            KitUtil.actionBar(player, "You've seized up! You can move again in 10 seconds.");
        }
        freeze(player, cursed && now < STATUES.get(player.getUUID()));
    }

    private static void freeze(ServerPlayer player, boolean on) {
        KitUtil.modifier(player, Attributes.MOVEMENT_SPEED, "copper_statue", -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        KitUtil.modifier(player, Attributes.JUMP_STRENGTH, "copper_statue", -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        KitUtil.modifier(player, Attributes.KNOCKBACK_RESISTANCE, "copper_statue", 1, AttributeModifier.Operation.ADD_VALUE, on);
    }

    static void remove(ServerPlayer player) {
        for (int i = SHINY; i <= OXIDIZED; i++) {
            KitUtil.modifier(player, Attributes.MOVEMENT_SPEED, "patina_" + i, 0, AttributeModifier.Operation.ADD_VALUE, false);
            KitUtil.modifier(player, Attributes.ARMOR, "patina_" + i, 0, AttributeModifier.Operation.ADD_VALUE, false);
        }
        freeze(player, false);
        STATUES.remove(player.getUUID());
        player.removeAttached(MobAttachments.COPPER);
    }

    static void forget(UUID player) {
        STATUES.remove(player);
    }

    // --- Waxing, scraping and lightning ----------------------------------------------------------------

    /** Honeycomb or an axe used on a golem, by itself or a teammate. */
    private static InteractionResult treat(ServerPlayer user, ServerPlayer golem) {
        ItemStack held = user.getMainHandItem();
        boolean wax = held.is(Items.HONEYCOMB);
        if (!wax && !held.is(ItemTags.AXES) || user.isSpectator() || !PlayerMob.has(golem, MobType.COPPER_GOLEM)) return InteractionResult.PASS;
        if (PlayerMob.isCursed(golem)) {
            KitUtil.actionBar(user, "Nothing gets through the curse.");
            return InteractionResult.FAIL;
        }
        Copper copper = copper(golem);
        if (wax) {
            if (copper.waxed()) return InteractionResult.PASS;
            held.consume(1, user);
            change(golem, new Copper(copper.age(), true), ParticleTypes.WAX_ON);
            Fx.sound(golem, SoundEvents.HONEYCOMB_WAX_ON, 1, 1);
            KitUtil.actionBar(user, "Waxed. The copper stays " + NAMES[copper.stage()] + ".");
        } else if (copper.waxed()) {
            held.hurtAndBreak(1, user, InteractionHand.MAIN_HAND);
            change(golem, new Copper(copper.age(), false), ParticleTypes.WAX_OFF);
            Fx.sound(golem, SoundEvents.AXE_WAX_OFF.value(), 1, 1);
            KitUtil.actionBar(user, "The wax is off.");
        } else {
            if (copper.stage() == SHINY) return InteractionResult.PASS;
            held.hurtAndBreak(1, user, InteractionHand.MAIN_HAND);
            int stage = copper.stage() - 1;
            change(golem, new Copper(stage * STAGE_TICKS, false), ParticleTypes.SCRAPE);
            Fx.sound(golem, SoundEvents.AXE_SCRAPE.value(), 1, 1);
            KitUtil.actionBar(user, "Scraped back to " + NAMES[stage] + ".");
        }
        user.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS;
    }

    private static void change(ServerPlayer golem, Copper copper, ParticleOptions sparks) {
        golem.setAttached(MobAttachments.COPPER, copper);
        Fx.burst(golem.level(), sparks, Fx.chest(golem), 20, 0.35, 0.2);
    }

    /** Lightning burns the green off, wax or not. */
    static void shine(ServerPlayer player) {
        change(player, new Copper(0, copper(player).waxed()), ParticleTypes.ELECTRIC_SPARK);
    }

    /** Lightning does a golem nothing but good. */
    static boolean conducts(ServerPlayer player, DamageSource source) {
        if (!source.is(DamageTypeTags.IS_LIGHTNING)) return false;
        player.clearFire();
        KitUtil.effect(player, MobEffects.FIRE_RESISTANCE, UNBURNT_TICKS, 0);   // the bolt leaves flames where they stand
        shine(player);
        return true;
    }
}
