package com.reality.mobcraft.mob;

import com.reality.mobcraft.mob.kit.AxolotlKit;
import com.reality.mobcraft.mob.kit.EasyKits;
import com.reality.mobcraft.mob.kit.MagmaCubeKit;
import com.reality.mobcraft.mob.kit.MediumKits;
import com.reality.mobcraft.mob.kit.RideKits;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import com.reality.mobcraft.mob.kit.BatKit;
import com.reality.mobcraft.mob.kit.BlazeKit;
import com.reality.mobcraft.mob.kit.BreezeKit;
import com.reality.mobcraft.mob.kit.CopperKit;
import com.reality.mobcraft.mob.kit.CreakingKit;
import com.reality.mobcraft.mob.kit.HardKits;
import com.reality.mobcraft.mob.kit.RavagerKit;
import com.reality.mobcraft.mob.kit.CreeperKit;
import com.reality.mobcraft.mob.kit.ElderGuardianKit;
import com.reality.mobcraft.mob.kit.EnderDragonKit;
import com.reality.mobcraft.mob.kit.EndermanKit;
import com.reality.mobcraft.mob.kit.EvokerKit;
import com.reality.mobcraft.mob.kit.VillagerKit;
import com.reality.mobcraft.mob.kit.GhastKit;
import com.reality.mobcraft.mob.kit.IllusionerKit;
import com.reality.mobcraft.mob.kit.IronGolemKit;
import com.reality.mobcraft.mob.kit.PiglinKit;
import com.reality.mobcraft.mob.kit.RabbitKit;
import com.reality.mobcraft.mob.kit.ShulkerKit;
import com.reality.mobcraft.mob.kit.SilverfishKit;
import com.reality.mobcraft.mob.kit.SkeletonKit;
import com.reality.mobcraft.mob.kit.VexKit;
import com.reality.mobcraft.mob.kit.WardenKit;
import com.reality.mobcraft.mob.kit.WitherKit;

import java.util.EnumMap;
import java.util.Map;

/** Which kit each mob uses. Mobs without a kit yet get an empty one. */
public final class MobKits {

    private static final MobKit EMPTY = new MobKit() {};
    private static final Map<MobType, MobKit> KITS = new EnumMap<>(MobType.class);

    private MobKits() {}

    public static void register(MobType type, MobKit kit) {
        KITS.put(type, kit);
    }

    public static MobKit get(MobType type) {
        return type == null ? EMPTY : KITS.getOrDefault(type, EMPTY);
    }

    /** Called once at startup. Each finished mob adds a line here. */
    public static void init() {
        register(MobType.RABBIT, new RabbitKit());
        register(MobType.IRON_GOLEM, new IronGolemKit());
        register(MobType.SKELETON, new SkeletonKit());
        register(MobType.AXOLOTL, new AxolotlKit());
        register(MobType.PIGLIN, new PiglinKit());
        register(MobType.BAT, new BatKit());
        register(MobType.GHAST, new GhastKit());
        register(MobType.EVOKER, new EvokerKit());
        register(MobType.VILLAGER, new VillagerKit());
        register(MobType.WARDEN, new WardenKit());
        register(MobType.VEX, new VexKit());
        register(MobType.SHULKER, new ShulkerKit());
        register(MobType.CREEPER, new CreeperKit());
        register(MobType.SILVERFISH, new SilverfishKit());
        register(MobType.ENDERMAN, new EndermanKit());
        register(MobType.WITHER, new WitherKit());
        register(MobType.ILLUSIONER, new IllusionerKit());
        register(MobType.BLAZE, new BlazeKit());
        register(MobType.ENDER_DRAGON, new EnderDragonKit());
        register(MobType.ELDER_GUARDIAN, new ElderGuardianKit());
        register(MobType.BREEZE, new BreezeKit());

        simple(MobType.CHICKEN, EasyKits.chicken());
        simple(MobType.COW, EasyKits.cow());
        simple(MobType.PIG, EasyKits.pig());
        simple(MobType.SHEEP, EasyKits.sheep());
        simple(MobType.SQUID, EasyKits.squid());
        simple(MobType.FISH, EasyKits.fish());
        simple(MobType.TURTLE, EasyKits.turtle());
        simple(MobType.SNOW_GOLEM, EasyKits.snowGolem());
        simple(MobType.CAT, EasyKits.cat());
        simple(MobType.PARROT, EasyKits.parrot());
        simple(MobType.PANDA, EasyKits.panda());
        simple(MobType.POLAR_BEAR, EasyKits.polarBear());
        simple(MobType.GOAT, EasyKits.goat());

        simple(MobType.ZOMBIE, MediumKits.zombie());
        simple(MobType.SPIDER, MediumKits.spider());
        simple(MobType.WOLF, MediumKits.wolf());
        simple(MobType.FOX, MediumKits.fox());
        simple(MobType.BEE, MediumKits.bee());
        simple(MobType.FROG, MediumKits.frog());
        simple(MobType.ARMADILLO, MediumKits.armadillo());
        simple(MobType.DOLPHIN, MediumKits.dolphin());
        simple(MobType.HOGLIN, MediumKits.hoglin());
        simple(MobType.WITCH, MediumKits.witch());
        simple(MobType.PILLAGER, MediumKits.pillager());
        simple(MobType.VINDICATOR, MediumKits.vindicator());
        simple(MobType.ENDERMITE, MediumKits.endermite());
        simple(MobType.ALLAY, MediumKits.allay());
        simple(MobType.SNIFFER, MediumKits.sniffer());

        simple(MobType.HORSE, RideKits.horse());
        simple(MobType.CAMEL, RideKits.camel());
        simple(MobType.STRIDER, RideKits.strider());
        simple(MobType.NAUTILUS, RideKits.nautilus());
        simple(MobType.LLAMA, RideKits.llama());
        simple(MobType.COPPER_GOLEM, CopperKit.copperGolem());
        simple(MobType.WITHER_SKELETON, HardKits.witherSkeleton());
        simple(MobType.PHANTOM, HardKits.phantom());
        simple(MobType.SLIME, HardKits.slime());
        simple(MobType.RAVAGER, RavagerKit.ravager());
        simple(MobType.CREAKING, CreakingKit.creaking());
        simple(MobType.MAGMA_CUBE, MagmaCubeKit.magmaCube());
    }

    /** A kit built from shared moves. Its abilities show up in /mobcraftsettings on their own. */
    private static void simple(MobType type, SimpleKit kit) {
        register(type, kit);
        MobAbilities.register(type, kit.moves().stream()
                .map(move -> new MobAbilities.Ability(move.id, move.name)).toList());
    }
}
