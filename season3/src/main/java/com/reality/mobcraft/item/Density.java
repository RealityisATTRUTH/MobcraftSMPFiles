package com.reality.mobcraft.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How dense an item is, in kg per cubic metre, for the Creeper Essence: denser things blow up harder, and anything
 * denser than packed ice breaks blocks.
 *
 * Minecraft logic, the way players work out ice: density = mass / volume, and every block is 1 m³.
 *   A natural block is its real material:      dirt 1,300, stone 2,500, oak 600 ...
 *   Water is 0.875 m tall, so a water source is 875 kg. Freeze it: ice is 875 kg/m³.
 *   Crafting packs n items into one block:     packed ice = 9 ice = 7,875. Blue ice = 9 packed = 70,875.
 *   An ingot or gem is its real material:      iron 7,874, gold 19,300, diamond 3,510.
 *   So a storage block is 9 of them:           iron block 70,866, gold block 173,700.
 *   Netherite ingot = 4 gold + 4 scrap:        86,800. Netherite block = 9 of those: 781,200.
 * Tools, armor and the like are their material. Anything not worked out is 1,000, like water.
 *
 * Packed ice, 7,875, is the line: at or under it nothing breaks; over it, blocks go.
 */
public final class Density {

    public static final double ICE = 875;
    public static final double PACKED_ICE = 9 * ICE;            // 7,875: the line
    public static final double BLUE_ICE = 9 * PACKED_ICE;       // 70,875
    public static final double HUMAN = 985;                     // an empty inventory: just you

    private static final double IRON = 7874, GOLD = 19300, COPPER = 8960, DIAMOND = 3510, EMERALD = 2760,
            LAPIS = 2800, REDSTONE = 5300, COAL = 1500, QUARTZ = 2650, AMETHYST = 2650, RAW_IRON = 5150,
            RAW_GOLD = 12000, RAW_COPPER = 4600, SCRAP = 2400, NETHERITE = 4 * GOLD + 4 * SCRAP,
            STONE = 2500, WOOD = 600, WOOL = 150, GLASS = 2500, CLAY = 1800, BRICK = 1900, BONE = 1900,
            SLIME = 1100, HONEY = 1420, WHEAT = 200, KELP = 300, SNOW = 100, DIRT = 1300, SAND = 1600;

    /** Exact items, by id. */
    private static final Map<String, Double> EXACT = new HashMap<>();
    /** Then the first of these whose word is in the id. Order matters: "netherite" before "nether", etc. */
    private static final List<Map.Entry<String, Double>> WORDS;

    static {
        put("ice", ICE); put("packed_ice", PACKED_ICE); put("blue_ice", BLUE_ICE); put("frosted_ice", ICE);
        put("water_bucket", ICE); put("snowball", SNOW); put("snow_block", 4 * SNOW); put("snow", SNOW);
        put("iron_block", 9 * IRON); put("gold_block", 9 * GOLD); put("copper_block", 9 * COPPER);
        put("diamond_block", 9 * DIAMOND); put("emerald_block", 9 * EMERALD); put("lapis_block", 9 * LAPIS);
        put("redstone_block", 9 * REDSTONE); put("coal_block", 9 * COAL); put("netherite_block", 9 * NETHERITE);
        put("raw_iron_block", 9 * RAW_IRON); put("raw_gold_block", 9 * RAW_GOLD); put("raw_copper_block", 9 * RAW_COPPER);
        put("raw_iron", RAW_IRON); put("raw_gold", RAW_GOLD); put("raw_copper", RAW_COPPER);
        put("netherite_scrap", SCRAP); put("ancient_debris", SCRAP); put("netherite_ingot", NETHERITE);
        put("iron_nugget", IRON); put("gold_nugget", GOLD); put("copper_nugget", COPPER);
        put("quartz_block", 4 * QUARTZ); put("amethyst_block", 4 * AMETHYST); put("clay", 4 * CLAY);
        put("clay_ball", CLAY); put("bricks", 4 * BRICK); put("brick", BRICK); put("slime_block", 9 * SLIME);
        put("slime_ball", SLIME); put("honey_block", 4 * HONEY); put("honey_bottle", HONEY);
        put("hay_block", 9 * WHEAT); put("wheat", WHEAT); put("dried_kelp_block", 9 * KELP); put("dried_kelp", KELP);
        put("bone_block", 3 * BONE); put("bone", BONE); put("bone_meal", BONE / 3);
        put("obsidian", 2400); put("crying_obsidian", 2400); put("netherrack", 1500); put("end_stone", 2200);
        put("bedrock", 3000); put("feather", 50); put("paper", 800); put("book", 900); put("string", 150); put("leather", 860);
        put("gunpowder", 1700); put("flint", 2600); put("tnt", 5 * 1700 + 4 * SAND);
        put("anvil", 31 * IRON); put("chipped_anvil", 31 * IRON); put("damaged_anvil", 31 * IRON);
        put("cauldron", 7 * IRON); put("hopper", 5 * IRON); put("heavy_core", 9 * NETHERITE);
        put("mace", 9 * NETHERITE);
        WORDS = List.of(
                Map.entry("netherite", NETHERITE), Map.entry("golden", GOLD), Map.entry("gold", GOLD),
                Map.entry("iron", IRON), Map.entry("copper", COPPER), Map.entry("diamond", DIAMOND),
                Map.entry("emerald", EMERALD), Map.entry("lapis", LAPIS), Map.entry("redstone", REDSTONE),
                Map.entry("quartz", QUARTZ), Map.entry("amethyst", AMETHYST), Map.entry("coal", COAL),
                Map.entry("deepslate", 2900.0), Map.entry("blackstone", 2700.0), Map.entry("basalt", 3000.0),
                Map.entry("tuff", 2400.0), Map.entry("calcite", 2700.0), Map.entry("granite", 2700.0),
                Map.entry("diorite", 2800.0), Map.entry("andesite", 2600.0), Map.entry("prismarine", 2700.0),
                Map.entry("stone", STONE), Map.entry("cobble", STONE), Map.entry("brick", 4 * BRICK),
                Map.entry("terracotta", 2000.0), Map.entry("concrete_powder", SAND), Map.entry("concrete", 2400.0),
                Map.entry("glass", GLASS), Map.entry("sand", SAND), Map.entry("gravel", 1700.0),
                Map.entry("mud", 1700.0), Map.entry("dirt", DIRT), Map.entry("grass", DIRT), Map.entry("podzol", DIRT),
                Map.entry("mycelium", DIRT), Map.entry("farmland", DIRT), Map.entry("soul", 1500.0),
                Map.entry("nether", 1500.0), Map.entry("end_", 2200.0), Map.entry("purpur", 2200.0),
                Map.entry("wool", WOOL), Map.entry("carpet", WOOL), Map.entry("bed", WOOL),
                Map.entry("leather", 860.0), Map.entry("chain", IRON), Map.entry("bucket", IRON),
                Map.entry("_log", WOOD), Map.entry("_wood", WOOD), Map.entry("planks", WOOD), Map.entry("stem", WOOD),
                Map.entry("hyphae", WOOD), Map.entry("bamboo", 400.0), Map.entry("stick", WOOD), Map.entry("wooden", WOOD),
                Map.entry("_slab", WOOD), Map.entry("_stairs", WOOD), Map.entry("_fence", WOOD), Map.entry("_door", WOOD),
                Map.entry("sign", WOOD), Map.entry("boat", WOOD), Map.entry("chest", WOOD), Map.entry("barrel", WOOD),
                Map.entry("bow", WOOD), Map.entry("arrow", WOOD), Map.entry("leaves", 200.0), Map.entry("sapling", 200.0),
                Map.entry("flower", 100.0), Map.entry("seeds", 700.0), Map.entry("_ice", PACKED_ICE));
    }

    private static void put(String id, double density) {
        EXACT.put(id, density);
    }

    private Density() {}

    /** One item's density, kg/m³. */
    public static double of(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        return of(stack.getItem());
    }

    public static double of(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        Double exact = EXACT.get(id);
        if (exact != null) return exact;
        for (Map.Entry<String, Double> word : WORDS) {
            if (id.contains(word.getKey())) return word.getValue();
        }
        return 1000;
    }

    /** Everything a player carries, averaged by how many of each. An empty inventory is just the player. */
    public static double average(Inventory inventory) {
        double total = 0;
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            total += of(stack) * stack.getCount();
            count += stack.getCount();
        }
        return count == 0 ? HUMAN : total / count;
    }

    /** Denser than packed ice: it breaks blocks. */
    public static boolean breaksBlocks(double density) {
        return density > PACKED_ICE;
    }

    /** Blast power: `atPackedIce` for packed ice, growing with the cube root of density, within the limits. */
    public static float power(double density, float atPackedIce, float min, float max) {
        double p = atPackedIce * Math.cbrt(Math.max(density, 1) / PACKED_ICE);
        return (float) Math.max(min, Math.min(max, p));
    }

    /** Like "19,300 kg/m³". */
    public static String describe(double density) {
        return String.format("%,d kg/m³", Math.round(density));
    }
}
