package com.reality.mobcraft.mob;

import com.reality.mobcraft.MobCraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What each mob drops when the player dies, from the finished sheets.
 *
 * Items are looked up by name, like "rabbit_foot", so the table keeps working
 * even if Mojang moves item constants around between versions.
 * Mobs with no entry drop nothing extra. Their own inventory drops as normal.
 */
public final class MobDrops {

    /** The raid captain's banner, which the Evoker wears for the Raid Captain ability. */
    private static final String OMINOUS_BANNER = "ominous_banner";

    public record Drop(String itemId, int count) {}

    private static final Map<MobType, List<Drop>> DROPS = new EnumMap<>(MobType.class);

    static {
        DROPS.put(MobType.RABBIT, List.of(new Drop("rabbit_foot", 16), new Drop("rabbit_hide", 64)));
        DROPS.put(MobType.IRON_GOLEM, List.of(new Drop("iron_ingot", 32), new Drop("poppy", 4)));
        DROPS.put(MobType.SKELETON, List.of(new Drop("bone", 64)));
        DROPS.put(MobType.PIGLIN, List.of(new Drop("gold_ingot", 64), new Drop("crying_obsidian", 192)));
        DROPS.put(MobType.GHAST, List.of(new Drop("ghast_tear", 128), new Drop("gunpowder", 64)));
        DROPS.put(MobType.CREEPER, List.of(new Drop("gunpowder", 32)));
        DROPS.put(MobType.EVOKER, List.of(new Drop("totem_of_undying", 8), new Drop("emerald", 64)));
        DROPS.put(MobType.SHULKER, List.of(new Drop("shulker_shell", 8)));
        DROPS.put(MobType.WITHER, List.of(new Drop("nether_star", 2)));
        // Never the egg: the Ender Dragon kit removes it.
        DROPS.put(MobType.ELDER_GUARDIAN, List.of(new Drop("prismarine_shard", 64), new Drop("wet_sponge", 8)));
        DROPS.put(MobType.BLAZE, List.of(new Drop("blaze_rod", 16), new Drop("blaze_powder", 32)));
        DROPS.put(MobType.BREEZE, List.of(new Drop("breeze_rod", 4), new Drop("wind_charge", 32)));
        DROPS.put(MobType.ENDER_DRAGON, List.of(new Drop("dragon_breath", 64), new Drop("dragon_head", 1)));
        DROPS.put(MobType.CHICKEN, List.of(new Drop("feather", 64), new Drop("chicken", 32), new Drop("egg", 16)));
        DROPS.put(MobType.COW, List.of(new Drop("leather", 64), new Drop("beef", 32)));
        DROPS.put(MobType.PIG, List.of(new Drop("porkchop", 64)));
        DROPS.put(MobType.SHEEP, List.of(new Drop("white_wool", 64), new Drop("mutton", 32)));
        DROPS.put(MobType.SQUID, List.of(new Drop("ink_sac", 64)));
        DROPS.put(MobType.FISH, List.of(new Drop("cod", 32), new Drop("salmon", 32)));
        DROPS.put(MobType.TURTLE, List.of(new Drop("turtle_scute", 16), new Drop("seagrass", 64)));
        DROPS.put(MobType.SNOW_GOLEM, List.of(new Drop("snowball", 64), new Drop("carved_pumpkin", 1)));
        DROPS.put(MobType.CAT, List.of(new Drop("string", 64)));
        DROPS.put(MobType.PARROT, List.of(new Drop("feather", 32)));
        DROPS.put(MobType.PANDA, List.of(new Drop("bamboo", 64), new Drop("slime_ball", 3)));
        DROPS.put(MobType.POLAR_BEAR, List.of(new Drop("salmon", 64)));
        DROPS.put(MobType.GOAT, List.of(new Drop("goat_horn", 2), new Drop("mutton", 32)));
        DROPS.put(MobType.ZOMBIE, List.of(new Drop("rotten_flesh", 64), new Drop("iron_ingot", 8), new Drop("carrot", 4)));
        DROPS.put(MobType.SPIDER, List.of(new Drop("string", 64), new Drop("spider_eye", 16)));
        DROPS.put(MobType.WOLF, List.of(new Drop("bone", 32)));
        DROPS.put(MobType.FOX, List.of(new Drop("sweet_berries", 64)));
        DROPS.put(MobType.BEE, List.of(new Drop("honeycomb", 32), new Drop("honey_bottle", 16)));
        DROPS.put(MobType.FROG, List.of(new Drop("ochre_froglight", 1), new Drop("verdant_froglight", 1), new Drop("pearlescent_froglight", 1), new Drop("slime_ball", 16)));
        DROPS.put(MobType.ARMADILLO, List.of(new Drop("armadillo_scute", 8)));
        DROPS.put(MobType.DOLPHIN, List.of(new Drop("cod", 32)));
        DROPS.put(MobType.HOGLIN, List.of(new Drop("porkchop", 64), new Drop("leather", 16)));
        DROPS.put(MobType.WITCH, List.of(new Drop("redstone", 32), new Drop("glowstone_dust", 32), new Drop("sugar", 16)));
        DROPS.put(MobType.PILLAGER, List.of(new Drop("arrow", 64), new Drop("ominous_banner", 1)));
        DROPS.put(MobType.VINDICATOR, List.of(new Drop("emerald", 32)));
        DROPS.put(MobType.ALLAY, List.of(new Drop("amethyst_shard", 16)));
        DROPS.put(MobType.SNIFFER, List.of(new Drop("sniffer_egg", 4), new Drop("torchflower_seeds", 8)));
        DROPS.put(MobType.HORSE, List.of(new Drop("leather", 64)));
        DROPS.put(MobType.CAMEL, List.of(new Drop("leather", 32)));
        DROPS.put(MobType.STRIDER, List.of(new Drop("string", 32)));
        DROPS.put(MobType.NAUTILUS, List.of(new Drop("nautilus_shell", 8)));
        DROPS.put(MobType.LLAMA, List.of(new Drop("leather", 64)));
        DROPS.put(MobType.COPPER_GOLEM, List.of(new Drop("copper_ingot", 32)));
        DROPS.put(MobType.WITHER_SKELETON, List.of(new Drop("coal", 64), new Drop("bone", 64), new Drop("wither_skeleton_skull", 1)));
        DROPS.put(MobType.PHANTOM, List.of(new Drop("phantom_membrane", 32)));
        DROPS.put(MobType.SLIME, List.of(new Drop("slime_ball", 64)));
        DROPS.put(MobType.MAGMA_CUBE, List.of(new Drop("magma_cream", 64)));
        DROPS.put(MobType.RAVAGER, List.of(new Drop("saddle", 1), new Drop("leather", 32)));
        DROPS.put(MobType.CREAKING, List.of(new Drop("resin_clump", 4)));
        // Axolotl, Bat, Vex and Endermite drop nothing by design.
        // Silverfish, Enderman, Illusioner, Warden, Villager: not on the sheets yet.
    }

    private MobDrops() {}

    public static List<Drop> get(MobType type) {
        return DROPS.getOrDefault(type, List.of());
    }

    /** Drops a mob's items at the player's feet. Returns how many items were dropped. */
    public static int dropAt(ServerPlayer player, MobType type) {
        Level level = player.level();
        int total = 0;
        for (Drop drop : get(type)) {
            if (drop.itemId().equals(OMINOUS_BANNER)) {
                // A white banner with a pattern on it, not an item of its own.
                ItemStack banner = Raid.getOminousBannerInstance(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
                level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), banner));
                total++;
                continue;
            }
            Identifier id = Identifier.fromNamespaceAndPath("minecraft", drop.itemId());
            Item item = BuiltInRegistries.ITEM.containsKey(id) ? BuiltInRegistries.ITEM.getValue(id) : null;
            if (item == null) {
                MobCraft.LOGGER.warn("Unknown drop item {} for {}", drop.itemId(), type.id());
                continue;
            }
            // Split into normal stack sizes so 192 crying obsidian becomes 3 stacks.
            int left = drop.count();
            while (left > 0) {
                ItemStack stack = new ItemStack(item, 1);
                int size = Math.min(left, stack.getMaxStackSize());
                stack.setCount(size);
                level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack));
                left -= size;
                total += size;
            }
        }
        return total;
    }

    /** Short description for the test menu, like "16 rabbit_foot, 64 rabbit_hide". */
    public static String describe(MobType type) {
        List<Drop> drops = get(type);
        if (drops.isEmpty()) return "nothing";
        StringBuilder out = new StringBuilder();
        for (Drop drop : drops) {
            if (!out.isEmpty()) out.append(", ");
            out.append(drop.count()).append(' ').append(drop.itemId());
        }
        return out.toString();
    }
}
