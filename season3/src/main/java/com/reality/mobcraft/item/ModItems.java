package com.reality.mobcraft.item;

import com.mojang.serialization.Codec;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.effect.ModEffects;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.food.FoodProperties.Builder;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;

public final class ModItems {
    public static final Item BAT_EAR_LEFT = register("bat_ear_left");
    public static final Item BAT_EAR_RIGHT = register("bat_ear_right");
    public static final Item WARDEN_TENDRIL_LEFT = register("warden_tendril_left");
    public static final Item WARDEN_TENDRIL_RIGHT = register("warden_tendril_right");
    public static final Item ENDER_PEARL_SHARD = register("ender_pearl_shard");
    public static final Item CREAKING_SPLINTER = register("creaking_splinter");
    public static final Item STALKER_SHARD = register("stalker_shard");
    public static final Item NETHER_STAR_SHARD = register("nether_star_shard");
    public static final Item STAR_FRAGMENT = register("star_fragment");
    public static final Item CURSE_ANTIDOTE = registerAntidote();
    public static final Item LUCKY_PAW = registerMobItem(
        "lucky_paw", "Rabbit", "Put it on a helmet in a crafting grid", "Armor Power: turn into a rabbit. Mobs ignore you"
    );
    public static final Item BREEZE_CORE = registerMobItem("breeze_core", "Breeze", "Put it on boots in a crafting grid", "No fall damage");
    public static final Item IRON_HEART = registerMobItem("iron_heart", "Iron Golem", "Put it on a chestplate in a crafting grid", "Half knockback");
    public static final Item CREEPER_FUSE = registerEssence(
        "creeper_fuse", "Creeper", "creeper", "Right-click to absorb it", "B: charge what you hold and throw it. Sneak+B: blow yourself up"
    );
    public static final Item SKULL_VISOR = registerSkullVisor();
    public static final Item ILLUSION_LENS = registerMobItem(
        "illusion_lens", "Illusioner", "Put it on a helmet in a crafting grid", "Blindness and Darkness can't affect you"
    );
    public static final Item ELDER_SCALE = registerMobItem(
        "elder_scale", "Elder Guardian", "Put it on a chestplate in a crafting grid", "Spikes: hit back anyone who hits you up close"
    );
    public static final Item PIGLIN_TRUFFLE = registerFood(
        "piglin_truffle",
        "Piglin",
        "Strength and Absorption II for 2:00",
        new MobEffectInstance(MobEffects.STRENGTH, 2400, 0),
        new MobEffectInstance(MobEffects.ABSORPTION, 2400, 1)
    );
    public static final Item SILVERFISH_GRUB = registerFood(
        "silverfish_grub", "Silverfish", "Haste II for 3:00", new MobEffectInstance(MobEffects.HASTE, 3600, 1)
    );
    public static final Item VILLAGER_BREAD = registerFood(
        "villager_bread", "Villager", "Hero of the Village for 5:00", new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 6000, 0)
    );
    public static final Item AXOLOTL_ROE = registerFood(
        "axolotl_roe",
        "Axolotl",
        "Water Breathing, Regeneration, Dolphin's Grace",
        new MobEffectInstance(MobEffects.WATER_BREATHING, 6000, 0),
        new MobEffectInstance(MobEffects.REGENERATION, 600, 0),
        new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 1200, 0)
    );
    public static final Item GHAST_WISP = registerGhastWisp();
    public static final Item BLAZE_EMBER = registerMobItem(
        "blaze_ember", "Blaze", "Brew it into an Awkward Potion", "Potion of Blazing: Strength, Fire Resistance"
    );
    public static final Item VEX_WING = registerMobItem(
        "vex_wing", "Vex", "Put it on a chestplate in a crafting grid. Not with Mending", "Fly like the Vex for 3 energy a second. Kill allays to repair it"
    );
    public static final Item SHULKER_ESSENCE = registerEssence(
        "shulker_essence", "Shulker", "shulker", "Right-click to absorb it", "Then press B: a shell that blocks all damage"
    );
    public static final Item DRAGON_ESSENCE = registerEssence(
        "dragon_essence", "Ender Dragon", "dragon", "Right-click to absorb it", "Then press B: Absorption IV, Regeneration II, Resistance"
    );
    public static final Item LEGACY_DRAGON_HEART = registerEssence(
        "dragon_heart", "Ender Dragon", "dragon", "Right-click to absorb it", "Then press B: Absorption IV, Regeneration II, Resistance"
    );
    public static final Item LEGACY_SHULKER_SCALE = registerEssence(
        "shulker_scale", "Shulker", "shulker", "Right-click to absorb it", "Then press B: a shell that blocks all damage"
    );
    public static final Item BROKEN_TOTEM = registerEssence(
        "broken_totem", "Evoker", "evoker", "Right-click to absorb it. 2 uses", "B: swap places. Sneak + B: chain your next hit"
    );
    public static final Item LEGACY_EVOKER_FANG = registerEssence(
        "evoker_fang", "Evoker", "evoker", "Right-click to absorb it. 2 uses", "B: swap places. Sneak + B: chain your next hit"
    );
    public static final DataComponentType<Integer> VEX_WING_DURABILITY = Registry.register(
        BuiltInRegistries.DATA_COMPONENT_TYPE,
        MobCraft.id("vex_wing_durability"),
        DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build()
    );
    public static final DataComponentType<String> ARMOR_UPGRADE = Registry.register(
        BuiltInRegistries.DATA_COMPONENT_TYPE,
        MobCraft.id("armor_upgrade"),
        DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build()
    );
    public static final Item WEAVER_HARNESS = registerHarness();
    public static final Item STRONGHOLD_TOME = StrongholdTome.create();
    public static final Item DUSKVEIN = Duskvein.create();
    public static final ResourceKey<CreativeModeTab> TAB_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, MobCraft.id("items"));

    private ModItems() {
    }

    private static Item registerAntidote() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id("curse_antidote"));
        Properties properties = new Properties()
            .setId(key)
            .stacksTo(1)
            .food(new Builder().nutrition(6).saturationModifier(0.6F).alwaysEdible().build())
            .usingConvertsTo(Items.BOWL);
        return Registry.register(BuiltInRegistries.ITEM, key, new CurseAntidoteItem(properties));
    }

    private static Item registerHarness() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id("weaver_harness"));
        ItemLore lore = new ItemLore(
            List.of(
                Component.literal("The Spider's upgrade").withStyle(ChatFormatting.GOLD),
                Component.literal("Right-click as the Spider to put it on your legs").withStyle(ChatFormatting.GRAY),
                Component.literal("Each leg can hold an item and use it for you").withStyle(ChatFormatting.DARK_AQUA),
                Component.literal("V: grab and throw. Sneak+V: open your legs").withStyle(ChatFormatting.DARK_AQUA)
            )
        );
        return Registry.register(
            BuiltInRegistries.ITEM, key, new WeaverHarness(new Properties().setId(key).stacksTo(1).component(DataComponents.LORE, lore))
        );
    }

    private static ItemLore mobItemLore(String mob, String how, String does) {
        return new ItemLore(
            List.of(
                Component.literal(mob + "'s mob item").withStyle(ChatFormatting.GOLD),
                Component.literal(how).withStyle(ChatFormatting.GRAY),
                Component.literal(does).withStyle(ChatFormatting.DARK_AQUA)
            )
        );
    }

    private static Item registerEssence(String name, String mob, String essence, String how, String does) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id(name));
        return Registry.register(
            BuiltInRegistries.ITEM,
            key,
            new ShulkerEssence.EssenceItem(new Properties().setId(key).stacksTo(16).component(DataComponents.LORE, mobItemLore(mob, how, does)), essence)
        );
    }

    private static Item registerMobItem(String name, String mob, String how, String does) {
        return registerMobItem(name, mob, how, does, new Properties());
    }

    static Item registerMobItem(String name, String mob, String how, String does, Properties properties) {
        return registerMobItem(name, mob, how, does, properties, Item::new);
    }

    static Item registerMobItem(String name, String mob, String how, String does, Properties properties, Function<Properties, Item> kind) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, kind.apply(properties.setId(key).component(DataComponents.LORE, mobItemLore(mob, how, does))));
    }

    private static Item registerSkullVisor() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id("skull_visor"));
        ItemLore lore = new ItemLore(
            List.of(
                Component.literal("Skeleton's mob item").withStyle(ChatFormatting.GOLD),
                Component.literal("Wear it as a helmet").withStyle(ChatFormatting.GRAY),
                Component.literal("Skeletons, strays, bogged and wither skeletons can't hurt you").withStyle(ChatFormatting.DARK_AQUA),
                Component.literal("Projectiles hurt 40% less. Bows draw 25% faster").withStyle(ChatFormatting.DARK_AQUA),
                Component.literal("You burn in sunlight and see only through the slits").withStyle(ChatFormatting.RED)
            )
        );
        Properties properties = new Properties()
            .setId(key)
            .humanoidArmor(SkullVisor.MATERIAL, ArmorType.HELMET)
            .component(
                DataComponents.EQUIPPABLE,
                Equippable.builder(EquipmentSlot.HEAD)
                    .setEquipSound(SoundEvents.ARMOR_EQUIP_GENERIC)
                    .setCameraOverlay(MobCraft.id("misc/skull_visor_overlay"))
                    .build()
            )
            .component(DataComponents.LORE, lore);
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(properties));
    }

    private static Item registerGhastWisp() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id("ghast_wisp"));
        ItemLore lore = new ItemLore(
            List.of(
                Component.literal("Ghast's mob item").withStyle(ChatFormatting.GOLD),
                Component.literal("Throw it: a little fireball that bursts into wind").withStyle(ChatFormatting.GRAY),
                Component.literal("Sets what it hits on fire and pushes everything away").withStyle(ChatFormatting.DARK_AQUA),
                Component.literal("Or brew it: Potion of Drifting").withStyle(ChatFormatting.GRAY)
            )
        );
        return Registry.register(
            BuiltInRegistries.ITEM, key, new GhastWisp.WispItem(new Properties().setId(key).stacksTo(16).component(DataComponents.LORE, lore))
        );
    }

    private static Item registerFood(String name, String mob, String does, MobEffectInstance... effects) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id(name));
        Properties properties = new Properties()
            .setId(key)
            .stacksTo(16)
            .component(DataComponents.LORE, mobItemLore(mob, "Eat it", does))
            .food(
                new Builder().nutrition(4).saturationModifier(0.6F).alwaysEdible().build(),
                Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(List.of(effects))).build()
            );
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(properties));
    }

    private static Item register(String name) {
        Identifier id = MobCraft.id(name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Properties().setId(key)));
    }

    public static void init() {
        MobFood.init();
        MobBrews.init();
        MobThrowables.init();
        MobArmor.init();
        Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            TAB_KEY,
            FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.mobcraft"))
                .icon(() -> new ItemStack(STALKER_SHARD))
                .displayItems(
                    (context, output) -> {
                        output.accept(BAT_EAR_LEFT);
                        output.accept(BAT_EAR_RIGHT);
                        output.accept(WARDEN_TENDRIL_RIGHT);
                        output.accept(WARDEN_TENDRIL_LEFT);
                        output.accept(ENDER_PEARL_SHARD);
                        output.accept(CREAKING_SPLINTER);
                        output.accept(STALKER_SHARD);
                        output.accept(STAR_FRAGMENT);
                        output.accept(NETHER_STAR_SHARD);
                        output.accept(CURSE_ANTIDOTE);
                        output.accept(WEAVER_HARNESS);
                        output.accept(STRONGHOLD_TOME);
                        output.accept(DUSKVEIN);
                        output.accept(Duskvein.ORE_ITEM);
                        Gloamite.addToTab(output);
                        Gloamite.addGearToTab(context.holders(), output);
                        output.accept(DuskveinAnvil.ITEM);
                        output.accept(PotionContents.createItemStack(Items.SPLASH_POTION, ModEffects.CURSE_POTION));
                        output.accept(PotionContents.createItemStack(Items.LINGERING_POTION, ModEffects.CURSE_POTION));

                        for (Item item : List.of(
                            LUCKY_PAW,
                            BREEZE_CORE,
                            IRON_HEART,
                            CREEPER_FUSE,
                            SHULKER_ESSENCE,
                            SKULL_VISOR,
                            ILLUSION_LENS,
                            ELDER_SCALE,
                            PIGLIN_TRUFFLE,
                            SILVERFISH_GRUB,
                            VILLAGER_BREAD,
                            AXOLOTL_ROE,
                            DRAGON_ESSENCE,
                            GHAST_WISP,
                            BLAZE_EMBER,
                            VEX_WING,
                            BROKEN_TOTEM
                        )) {
                            output.accept(item);
                        }

                        MobFood.ALL.values().forEach(output::accept);
                        MobBrews.ALL.values().forEach(output::accept);
                        MobThrowables.ALL.values().forEach(output::accept);
                        MobArmor.ALL.values().forEach(output::accept);

                        for (Holder<Potion> potion : MobRelics.POTIONS) {
                            output.accept(PotionContents.createItemStack(Items.POTION, potion));
                        }

                        for (Holder<Potion> potion : MobBrews.POTIONS) {
                            output.accept(PotionContents.createItemStack(Items.POTION, potion));
                        }

                        Gloamite.addBooksToTab(context.holders(), output);
                    }
                )
                .build()
        );
    }
}
