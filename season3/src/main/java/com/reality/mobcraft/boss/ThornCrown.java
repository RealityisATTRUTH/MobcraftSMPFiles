package com.reality.mobcraft.boss;

import com.reality.mobcraft.MobCraft;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.Equippable;

public final class ThornCrown {
    private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, MobCraft.id("thorn_crown"));
    public static final Item ITEM = Registry.register(
        BuiltInRegistries.ITEM,
        KEY,
        new Item(
            new Properties()
                .setId(KEY)
                .rarity(Rarity.EPIC)
                .stacksTo(1)
                .fireResistant()
                .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setEquipSound(SoundEvents.ARMOR_EQUIP_NETHERITE).build())
                .component(
                    DataComponents.LORE,
                    new ItemLore(
                        List.of(
                            Component.literal("Taken from the King of the Last Chain")
                                .withStyle(s -> s.withColor(ChatFormatting.LIGHT_PURPLE).withItalic(false)),
                            Component.literal("Wear it on your head").withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false))
                        )
                    )
                )
        )
    );

    private ThornCrown() {
    }

    public static void register() {
    }
}
