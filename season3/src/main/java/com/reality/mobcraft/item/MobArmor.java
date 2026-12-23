package com.reality.mobcraft.item;

import com.reality.mobcraft.mob.MobType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mob items that go on armor, for mobs from beta 5.30 on. Each is crafted onto a piece like the older upgrades
 * (ArmorUpgradeRecipe), one per piece, and looks the same in your hand as it does on you: both models come out of
 * tools/mob_armor_models.py. What they do is in MobArmorPowers, and client/MobArmorLayer draws them.
 */
public final class MobArmor {

    public static final String CAT_EARS = "cat_ears";
    public static final String GOAT_HORNS = "goat_horns";
    public static final String PARROT_WINGS = "parrot_wings";
    public static final String WOLF_HOOD = "wolf_hood";
    public static final String ANCIENT_MOSS = "ancient_moss";
    public static final String NAUTILUS_CAP = "nautilus_cap";
    public static final String TURTLE_SHELL = "turtle_shell";
    public static final String LITTLE_ALLAY = "little_allay";
    public static final String CAMEL_HUMP = "camel_hump";
    public static final String PHANTOM_CLOAK = "phantom_cloak";
    public static final String RAVAGER_HARNESS = "ravager_harness";
    public static final String STORM_COILS = "storm_coils";
    public static final String CREAKING_HEART = "creaking_heart";
    public static final String SCUTE_GREAVES = "scute_greaves";
    public static final String RAIDERS_QUIVER = "raiders_quiver";
    public static final String SPINNERET = "spinneret";
    public static final String STRIDER_BOOTS = "strider_boots";
    public static final String WOOLLY_CUFFS = "woolly_cuffs";
    public static final String MAGMA_SOLES = "magma_soles";

    /** One of them. The name and what it does are for tooltips. */
    public record Piece(String id, EquipmentSlot slot, String name, List<String> does, Item item) {}

    /** By id, which is also the item's name and what's stored on the armor. In the order they show in the creative tab. */
    private static final Map<String, Piece> PIECES = new LinkedHashMap<>();
    /** Which mob drops which item. */
    static final Map<MobType, Item> ALL = new EnumMap<>(MobType.class);

    static {
        add(MobType.CAT, CAT_EARS, EquipmentSlot.HEAD, "Cat Ears", "Creepers and phantoms leave you alone");
        add(MobType.GOAT, GOAT_HORNS, EquipmentSlot.HEAD, "Goat Horns", "Sprint into an enemy to ram them back");
        add(MobType.PARROT, PARROT_WINGS, EquipmentSlot.HEAD, "Parrot Wings", "Squawks when an enemy comes up behind you");
        add(MobType.WOLF, WOLF_HOOD, EquipmentSlot.HEAD, "Wolf Hood", "Your pets hit 25% harder", "Wild wolves leave you alone");
        add(MobType.SNIFFER, ANCIENT_MOSS, EquipmentSlot.HEAD, "Ancient Moss", "Suspicious sand and gravel nearby sparkles for you");
        add(MobType.NAUTILUS, NAUTILUS_CAP, EquipmentSlot.HEAD, "Nautilus Cap", "Your air lasts 5 times as long");
        add(MobType.TURTLE, TURTLE_SHELL, EquipmentSlot.CHEST, "Turtle Shell", "Hits from behind do half damage");
        add(MobType.ALLAY, LITTLE_ALLAY, EquipmentSlot.CHEST, "Little Allay", "Flies around you and fetches items from 6 blocks away");
        add(MobType.CAMEL, CAMEL_HUMP, EquipmentSlot.CHEST, "Camel Hump", "You get hungry half as fast");
        add(MobType.PHANTOM, PHANTOM_CLOAK, EquipmentSlot.CHEST, "Phantom Cloak", "At night, monsters notice you from half as far away");
        add(MobType.RAVAGER, RAVAGER_HARNESS, EquipmentSlot.CHEST, "Ravager Harness", "Hitting a raised shield knocks it down for 3 seconds");
        add(MobType.COPPER_GOLEM, STORM_COILS, EquipmentSlot.CHEST, "Storm Coils", "Lightning can't hurt you, and charges your next 3 hits",
                "In a thunderstorm it finds you on its own");
        add(MobType.CREAKING, CREAKING_HEART, EquipmentSlot.CHEST, "Creaking Heart", "30% less damage while no enemy player is looking at you");
        add(MobType.ARMADILLO, SCUTE_GREAVES, EquipmentSlot.LEGS, "Scute Greaves", "40% less damage while you sneak");
        add(MobType.PILLAGER, RAIDERS_QUIVER, EquipmentSlot.LEGS, "Raider's Quiver", "Crossbows load 25% faster");
        add(MobType.SPIDER, SPINNERET, EquipmentSlot.LEGS, "Spinneret", "Cobwebs don't slow you", "Press against a wall to slide down it");
        add(MobType.STRIDER, STRIDER_BOOTS, EquipmentSlot.FEET, "Strider Boots", "Walk on lava. Sneak to sink into it");
        add(MobType.SHEEP, WOOLLY_CUFFS, EquipmentSlot.FEET, "Woolly Cuffs", "Silent steps: wardens and sculk sensors can't hear them");
        add(MobType.MAGMA_CUBE, MAGMA_SOLES, EquipmentSlot.FEET, "Magma Soles", "Land from 4 blocks or higher to burn enemies around you");
    }

    private MobArmor() {}

    /** Registers the items, by loading this class. Called while items are being registered. */
    static void init() {}

    private static void add(MobType mob, String id, EquipmentSlot slot, String name, String... does) {
        String piece = switch (slot) {
            case HEAD -> "a helmet";
            case CHEST -> "a chestplate";
            case LEGS -> "leggings";
            default -> "boots";
        };
        Item item = ModItems.registerMobItem(id, mob.displayName, "Put it on " + piece + " in a crafting grid", does[0], new Item.Properties().stacksTo(16));
        PIECES.put(id, new Piece(id, slot, name, List.of(does), item));
        ALL.put(mob, item);
    }

    /** The piece with this id, or null if it's one of the older upgrades or none at all. */
    public static Piece get(String id) {
        return id == null ? null : PIECES.get(id);
    }

    /** The id of the upgrade this item adds, or null. */
    static String idOf(ItemStack stack) {
        for (Piece piece : PIECES.values()) {
            if (stack.is(piece.item())) return piece.id();
        }
        return null;
    }

    /** Whether they're wearing it. Works on the client and the server. */
    public static boolean wears(LivingEntity entity, String id) {
        return id.equals(entity.getItemBySlot(PIECES.get(id).slot()).get(ModItems.ARMOR_UPGRADE));
    }
}
