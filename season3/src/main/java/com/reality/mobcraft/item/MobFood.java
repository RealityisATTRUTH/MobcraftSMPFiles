package com.reality.mobcraft.item;

import com.reality.mobcraft.mob.MobType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.RemoveStatusEffectsConsumeEffect;

/**
 * Mob items you eat, for mobs from beta 5.30 on. Eating one gives a taste of what that mob is good at, for a
 * while. They look like the vanilla food they're made of (see assets/mobcraft/items), with a glint so nobody
 * mixes them up. MobRelics drops them.
 */
public final class MobFood {

    /** Which mob drops which food, in the order they show in the creative tab. */
    static final Map<MobType, Item> ALL = new EnumMap<>(MobType.class);

    private static final int SECOND = 20;
    private static final int MINUTE = 60 * SECOND;

    static {
        food(MobType.CHICKEN, "feathered_drumstick", "Slow Falling for 5:00", effect(MobEffects.SLOW_FALLING, 5 * MINUTE, 1));
        food(MobType.COW, "marbled_steak", "4 more hearts for 3:00, Regeneration for 0:20",
                effect(MobEffects.HEALTH_BOOST, 3 * MINUTE, 2), effect(MobEffects.REGENERATION, 20 * SECOND, 1));
        food(MobType.PIG, "prize_ham", "Speed for 2:00, Regeneration for 0:20",
                effect(MobEffects.SPEED, 2 * MINUTE, 1), effect(MobEffects.REGENERATION, 20 * SECOND, 1));
        food(MobType.FISH, "deepwater_fillet", "Conduit Power for 3:00", effect(MobEffects.CONDUIT_POWER, 3 * MINUTE, 1));
        food(MobType.PANDA, "sweet_bamboo", "6 hearts of absorption for 2:00", effect(MobEffects.ABSORPTION, 2 * MINUTE, 3));
        food(MobType.POLAR_BEAR, "frostbitten_salmon", "Strength for 1:30, Resistance for 0:20",
                effect(MobEffects.STRENGTH, 90 * SECOND, 1), effect(MobEffects.RESISTANCE, 20 * SECOND, 1));
        food(MobType.ZOMBIE, "stubborn_flesh", "Resistance II and Slowness for 0:30",
                effect(MobEffects.RESISTANCE, 30 * SECOND, 2), effect(MobEffects.SLOWNESS, 30 * SECOND, 1));
        food(MobType.FOX, "frosted_berries", "Invisibility and Speed for 0:45",
                effect(MobEffects.INVISIBILITY, 45 * SECOND, 1), effect(MobEffects.SPEED, 45 * SECOND, 1));
        food(MobType.FROG, "frog_legs", "Jump Boost III for 3:00", effect(MobEffects.JUMP_BOOST, 3 * MINUTE, 3));
        food(MobType.HOGLIN, "crimson_chop", "Strength II for 0:45", effect(MobEffects.STRENGTH, 45 * SECOND, 2));
        food(MobType.HORSE, "golden_oats", "Speed II for 1:30", effect(MobEffects.SPEED, 90 * SECOND, 2));
        add(MobType.BEE, "royal_jelly", "Drink it", "Regeneration II for 0:30, and cures Poison", Consumables.defaultDrink()
                .onConsume(new RemoveStatusEffectsConsumeEffect(HolderSet.direct(MobEffects.POISON)))
                .onConsume(new ApplyStatusEffectsConsumeEffect(List.of(effect(MobEffects.REGENERATION, 30 * SECOND, 2)))).build());
    }

    private MobFood() {}

    /** Registers them all, by loading this class. Called while items are being registered. */
    static void init() {}

    private static MobEffectInstance effect(Holder<MobEffect> effect, int ticks, int level) {
        return new MobEffectInstance(effect, ticks, level - 1);
    }

    private static void food(MobType mob, String name, String does, MobEffectInstance... effects) {
        add(mob, name, "Eat it", does, Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(List.of(effects))).build());
    }

    private static void add(MobType mob, String name, String how, String does, Consumable eating) {
        ALL.put(mob, ModItems.registerMobItem(name, mob.displayName, how, does, new Item.Properties()
                .stacksTo(16)
                .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
                .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.8f).alwaysEdible().build(), eating)));
    }
}
