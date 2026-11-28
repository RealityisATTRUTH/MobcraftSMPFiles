package com.reality.mobcraft.outer;

import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.item.Gloamite;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

public final class Gloamwings {
    public static final ResourceKey<EquipmentAsset> ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, MobCraft.id("gloamwings"));
    public static final int MAX_STAMINA = 120;
    public static final int FLAP_COST = 15;
    private static final Set<UUID> EXCUSED = new HashSet<>();

    private Gloamwings() {
    }

    static Item create() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id("gloamwings"));
        ItemLore lore = new ItemLore(
            List.of(
                Component.literal("Tap jump in the air to flap").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.literal("Hold jump to hover").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.literal("Let go to glide gently down").withStyle(ChatFormatting.GRAY),
                Component.literal("Stamina refills when you land").withStyle(ChatFormatting.GRAY)
            )
        );
        Properties props = new Properties()
            .setId(key)
            .durability(432)
            .rarity(Rarity.EPIC)
            .repairable(Gloamite.GLOAMITE)
            .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST).setEquipSound(SoundEvents.ARMOR_EQUIP_ELYTRA).setAsset(ASSET).build())
            .component(DataComponents.LORE, lore);
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(props));
    }

    public static boolean worn(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return chest.is(OuterBlocks.GLOAMWINGS) && !chest.nextDamageWillBreak();
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean inUse = worn(p) && !p.onGround() && !p.isInWater() && !p.isPassenger() && !p.isSpectator() && !p.isCreative();
            UUID id = p.getUUID();
            if (inUse) {
                if (!p.getAbilities().mayfly) {
                    p.getAbilities().mayfly = true;
                    EXCUSED.add(id);
                }

                AntiCheat.exempt(p, 10);
                if (p.getY() - p.yo > -0.6) {
                    p.resetFallDistance();
                }

                if (p.getLastClientInput().jump() && p.tickCount % 20 == 0) {
                    p.getItemBySlot(EquipmentSlot.CHEST).hurtAndBreak(1, p, EquipmentSlot.CHEST);
                }
            } else if (EXCUSED.remove(id)) {
                p.getAbilities().mayfly = false;
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            }
        }
    }
}
