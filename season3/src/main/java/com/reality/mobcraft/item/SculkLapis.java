package com.reality.mobcraft.item;

import com.reality.mobcraft.MobCraft;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

import java.util.List;
import java.util.Set;

/**
 * Sculk Lapis: lapis grown in the Deep Dark. Breaking sculk blocks in the Deep Dark sometimes drops it, and Ancient
 * City chests sometimes hold it. Put it in an enchanting table's lapis slot instead of lapis and every enchant that
 * comes out at its normal max has a chance to go past it: one level more (Unbreaking IV), and now and then two
 * (Unbreaking V). Not guaranteed. Villagers never sell anything past the normal max, and anvils keep these levels
 * when you combine items but never raise anything past the max themselves (AnvilKeepLevelsMixin).
 */
public final class SculkLapis {

    public static final String NAME = "sculk_lapis";
    private static final float BREAK_CHANCE = 0.04f;     // per sculk block broken in the Deep Dark
    private static final float CHEST_CHANCE = 0.3f;      // per Ancient City chest
    private static final float PLUS_ONE = 0.35f;         // chance a maxed enchant goes one past
    private static final float PLUS_TWO = 0.25f;         // of those, chance it goes two past

    private static final Set<Block> SCULK = Set.of(Blocks.SCULK, Blocks.SCULK_VEIN, Blocks.SCULK_CATALYST,
            Blocks.SCULK_SENSOR, Blocks.CALIBRATED_SCULK_SENSOR, Blocks.SCULK_SHRIEKER);

    private SculkLapis() {}

    static Item create() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id(NAME));
        ItemLore lore = new ItemLore(List.of(
                Component.literal("Found in the Deep Dark").withStyle(ChatFormatting.GRAY),
                Component.literal("Use it in an enchanting table instead of lapis").withStyle(ChatFormatting.DARK_AQUA),
                Component.literal("Enchants can go past their normal max. Not guaranteed").withStyle(ChatFormatting.DARK_AQUA)));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)
                .rarity(Rarity.RARE).component(net.minecraft.core.component.DataComponents.LORE, lore)));
    }

    public static void register() {
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (!source.isBuiltin() || !key.equals(BuiltInLootTables.ANCIENT_CITY)) return;
            table.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(CHEST_CHANCE))
                    .add(LootItem.lootTableItem(ModItems.SCULK_LAPIS)));
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (!(level instanceof ServerLevel server) || player.isCreative() || !SCULK.contains(state.getBlock())) return;
            if (!server.getBiome(pos).is(Biomes.DEEP_DARK) || server.getRandom().nextFloat() >= BREAK_CHANCE) return;
            Block.popResource(server, pos, new ItemStack(ModItems.SCULK_LAPIS));
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 0.6f);
        });
    }

    /**
     * The enchanting table used Sculk Lapis: each enchant on the result that's at its normal max may go past it.
     * Curses and one-level enchants (Mending, Silk Touch) stay as they are.
     */
    public static void empower(ItemStack result, Player player, RandomSource random) {
        if (result.isEmpty()) return;
        int[] raised = {0};
        EnchantmentHelper.updateEnchantments(result, enchants -> {
            for (Holder<Enchantment> e : List.copyOf(enchants.keySet())) {
                int level = enchants.getLevel(e), max = e.value().getMaxLevel();
                if (max <= 1 || level < max || e.is(EnchantmentTags.CURSE)) continue;
                if (random.nextFloat() >= PLUS_ONE) continue;
                int extra = random.nextFloat() < PLUS_TWO ? 2 : 1;
                enchants.set(e, max + extra);
                raised[0]++;
            }
        });
        if (raised[0] > 0) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.BLOCKS, 1.0f, 1.2f);
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 0.8f);
            player.sendSystemMessage(Component.literal("The Sculk Lapis pushed " + (raised[0] == 1 ? "an enchant" : raised[0] + " enchants")
                    + " past its limit.").withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    /** After an anvil combine: any enchant that was already past its max on an input keeps that level. */
    public static void keepLevels(ItemStack left, ItemStack right, ItemStack result) {
        if (result.isEmpty()) return;
        ItemEnchantments a = left.getOrDefault(EnchantmentHelper.getComponentType(left), ItemEnchantments.EMPTY);
        ItemEnchantments b = right.getOrDefault(EnchantmentHelper.getComponentType(right), ItemEnchantments.EMPTY);
        EnchantmentHelper.updateEnchantments(result, enchants -> {
            for (Holder<Enchantment> e : List.copyOf(enchants.keySet())) {
                int best = Math.max(a.getLevel(e), b.getLevel(e));
                if (best > e.value().getMaxLevel() && best > enchants.getLevel(e)) enchants.set(e, best);
            }
        });
    }

    public static boolean is(ItemStack stack) {
        return stack.is(ModItems.SCULK_LAPIS);
    }
}
