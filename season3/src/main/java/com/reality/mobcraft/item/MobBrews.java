package com.reality.mobcraft.item;

import com.reality.mobcraft.effect.ModEffects;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.kit.KitUtil;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.InstantaneousMobEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.alchemy.Potion;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Mob items that brew into an Awkward Potion, for mobs from beta 5.30 on. Gunpowder and dragon's breath make
 * splash and lingering ones like any potion. The recipes are JSON in data/mobcraft/recipe/brewing, and
 * MobRelics drops the items.
 *
 *   Witch's Hat     Potion of Mischief   one good effect at random, level II for 1:00
 *   Cracked Axe     Potion of Fury       Strength II and Speed for 0:45, but you take 25% more damage
 *   Tide Pearl      Potion of Tides      Dolphin's Grace and Water Breathing for 3:00
 *   Withered Ribs   Potion of Decay      for 1:30 your melee hits give Wither for 4 seconds
 */
public final class MobBrews {

    private static final int SECOND = 20;
    private static final int MINUTE = 60 * SECOND;

    private static final int MISCHIEF_TICKS = MINUTE;
    private static final int SHORTEST_MISCHIEF = 10 * SECOND;
    private static final float RECKLESS_DAMAGE = 1.25f;
    private static final int WITHER_TICKS = 4 * SECOND;

    private static final List<Holder<MobEffect>> GOOD_EFFECTS = List.of(MobEffects.SPEED, MobEffects.STRENGTH,
            MobEffects.REGENERATION, MobEffects.HASTE, MobEffects.JUMP_BOOST, MobEffects.RESISTANCE);

    /** Which mob drops which item, in the order they show in the creative tab. */
    static final Map<MobType, Item> ALL = new EnumMap<>(MobType.class);

    static {
        add(MobType.WITCH, "witch_hat", "Potion of Mischief: one good effect at random, level II");
        add(MobType.VINDICATOR, "cracked_axe", "Potion of Fury: Strength II and Speed, but you take more damage");
        add(MobType.DOLPHIN, "tide_pearl", "Potion of Tides: Dolphin's Grace, Water Breathing");
        add(MobType.WITHER_SKELETON, "withered_ribs", "Potion of Decay: your melee hits give Wither");
    }

    public static final Holder<MobEffect> MISCHIEF = ModEffects.effect("mischief", new Mischief());
    /** The price of Fury. */
    public static final Holder<MobEffect> RECKLESS = ModEffects.effect("reckless", new MobEffect(MobEffectCategory.HARMFUL, 0xC81E1E) {});
    public static final Holder<MobEffect> WITHERING_TOUCH = ModEffects.effect("withering_touch", new MobEffect(MobEffectCategory.BENEFICIAL, 0x282A36) {});

    static final List<Holder<Potion>> POTIONS = List.of(
            ModEffects.potion("mischief", new MobEffectInstance(MISCHIEF, 1)),
            ModEffects.potion("fury", new MobEffectInstance(MobEffects.STRENGTH, 45 * SECOND, 1),
                    new MobEffectInstance(MobEffects.SPEED, 45 * SECOND, 0), new MobEffectInstance(RECKLESS, 45 * SECOND, 0)),
            ModEffects.potion("tides", new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 3 * MINUTE, 0),
                    new MobEffectInstance(MobEffects.WATER_BREATHING, 3 * MINUTE, 0)),
            ModEffects.potion("decay", new MobEffectInstance(WITHERING_TOUCH, 90 * SECOND, 0)));

    private MobBrews() {}

    /** Registers the items, effects and potions, by loading this class. Called while items are being registered. */
    static void init() {}

    private static void add(MobType mob, String name, String does) {
        ALL.put(mob, ModItems.registerMobItem(name, mob.displayName, "Brew it into an Awkward Potion", does, new Item.Properties()));
    }

    static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damage, blocked) -> {
            if (blocked || !(source.getEntity() instanceof LivingEntity attacker) || attacker == victim) return;
            if (!attacker.hasEffect(WITHERING_TOUCH) || source.getDirectEntity() != attacker || source.is(DamageTypes.THORNS)) return;
            KitUtil.effect(victim, MobEffects.WITHER, WITHER_TICKS, 0);
        });
    }

    /** Called for all damage, before it's applied (KitEvents). */
    public static float modifyDamage(LivingEntity victim, DamageSource source, float amount) {
        boolean fromSomeone = source.getEntity() != null;
        return fromSomeone && victim.hasEffect(RECKLESS) ? amount * RECKLESS_DAMAGE : amount;
    }

    /** Turns into one of the good effects the moment it's applied. */
    private static final class Mischief extends InstantaneousMobEffect {

        /** A lingering cloud touches you again every second. It only gives each person one effect. */
        private static final Map<AreaEffectCloud, Set<UUID>> TOUCHED = new WeakHashMap<>();

        Mischief() {
            super(MobEffectCategory.BENEFICIAL, 0xB46BE6);
        }

        @Override
        public void applyInstantaneousEffect(ServerLevel level, Entity source, Entity owner, LivingEntity target, int amplifier, double scale) {
            if (source instanceof AreaEffectCloud cloud && !TOUCHED.computeIfAbsent(cloud, c -> new HashSet<>()).add(target.getUUID())) return;
            give(target, scale);
        }

        /** The path commands take. */
        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity target, int amplifier) {
            give(target, 1);
            return true;
        }

        private static void give(LivingEntity target, double scale) {
            Holder<MobEffect> picked = GOOD_EFFECTS.get(target.getRandom().nextInt(GOOD_EFFECTS.size()));
            KitUtil.effect(target, picked, Math.max(SHORTEST_MISCHIEF, (int) (MISCHIEF_TICKS * scale)), 1);
        }
    }
}
