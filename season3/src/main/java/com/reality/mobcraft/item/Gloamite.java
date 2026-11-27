package com.reality.mobcraft.item;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.reality.mobcraft.MobCraft;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.CreativeModeTab.Output;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.phys.AABB;

public final class Gloamite {
    private static final float TEMPLATE_CHANCE = 0.16F;
    public static final Item GLOAMITE = item(
        "gloamite", Rarity.EPIC, "Duskvein that reacted with the air", "Bind it with a Dusk Binding to put it on netherite armor"
    );
    public static final Item ROSE_GOLD_INGOT = item("rose_gold_ingot", Rarity.COMMON, "Gold and copper, together");
    public static final Item DUSK_BINDING = item("dusk_binding", Rarity.RARE, "Holds Gloamite together");
    public static final Item BOUND_GLOAMITE = item(
        "bound_gloamite", Rarity.EPIC, "Use it in a smithing table with the Gloamite Upgrade", "and a piece of netherite armor"
    );
    public static final Item TEMPLATE = item("gloamite_upgrade_smithing_template", Rarity.EPIC, "Smithing template", "Netherite armor + Bound Gloamite");
    private static final Map<BlockPos, Gloamite.Pending> PENDING = new HashMap<>();
    private static final List<String> GEAR = List.of("helmet", "chestplate", "leggings", "boots", "sword", "axe", "pickaxe", "shovel", "hoe");

    private Gloamite() {
    }

    private static Item item(String name, Rarity rarity, String... lore) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MobCraft.id(name));
        List<Component> lines = new ArrayList<>();

        for (String l : lore) {
            lines.add(Component.literal(l).withStyle(ChatFormatting.GRAY));
        }

        return Registry.register(
            BuiltInRegistries.ITEM, key, new Item(new Properties().setId(key).rarity(rarity).component(DataComponents.LORE, new ItemLore(lines)))
        );
    }

    public static void register() {
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (source.isBuiltin() && key.equals(BuiltInLootTables.ANCIENT_CITY)) {
                table.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(0.16F)).add(LootItem.lootTableItem(TEMPLATE)));
            }
        });
        PlayerBlockBreakEvents.AFTER
            .register(
                (level, player, pos, state, blockEntity) -> {
                    if (level instanceof ServerLevel server && state.is(Duskvein.ORE)) {
                        boolean already = !server.getEntitiesOfClass(
                                ItemEntity.class, new AABB(pos).inflate(1.5), e -> e.getAge() <= 2 && e.getItem().is(GLOAMITE)
                            )
                            .isEmpty();
                        if (already) {
                            react(server, pos, player);
                        } else {
                            PENDING.put(pos.immutable(), new Gloamite.Pending(server.getGameTime(), player));
                        }
                    }
                }
            );
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!PENDING.isEmpty() && entity instanceof ItemEntity item && item.getItem().is(GLOAMITE)) {
                PENDING.entrySet().removeIf(e -> level.getGameTime() - e.getValue().tick() > 2L);
                BlockPos hit = null;

                for (BlockPos p : PENDING.keySet()) {
                    if (p.closerToCenterThan(item.position(), 1.5)) {
                        hit = p;
                        break;
                    }
                }

                if (hit != null) {
                    react(level, hit, PENDING.remove(hit).player());
                }
            }
        });
    }

    private static void react(ServerLevel server, BlockPos pos, Player player) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        server.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 14, 0.3, 0.3, 0.3, 0.02);
        server.sendParticles(ParticleTypes.END_ROD, x, y, z, 12, 0.3, 0.3, 0.3, 0.05);
        server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 1.6F);
        server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.4F);
        player.sendSystemMessage(Component.literal("The Duskvein reacted with the air and turned to Gloamite!").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public static boolean isGloamite(ItemStack stack) {
        Identifier model = stack.get(DataComponents.ITEM_MODEL);
        return model != null && model.getNamespace().equals("mobcraft") && model.getPath().startsWith("gloamite_");
    }

    static void addGearToTab(Provider holders, Output output) {
        RegistryOps<JsonElement> ops = holders.createSerializationContext(JsonOps.INSTANCE);

        for (String piece : GEAR) {
            String path = "/data/mobcraft/recipe/gloamite_" + piece + "_smithing.json";

            try (InputStream in = Gloamite.class.getResourceAsStream(path)) {
                if (in != null) {
                    JsonElement result = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().get("result");
                    ItemStack.CODEC.parse(ops, result).result().ifPresent(output::accept);
                }
            } catch (Exception var11) {
            }
        }
    }

    static void addBooksToTab(Provider holders, Output output) {
        holders.lookup(Registries.ENCHANTMENT)
            .ifPresent(
                enchants -> enchants.listElements()
                    .filter(h -> h.getRegisteredName().startsWith("mobcraft:"))
                    .sorted(Comparator.comparing(Holder::getRegisteredName))
                    .forEach(h -> {
                        for (int level = 1; level <= h.value().getMaxLevel(); level++) {
                            output.accept(EnchantmentHelper.createBook(new EnchantmentInstance(h, level)));
                        }
                    })
            );
    }

    static void addToTab(Output output) {
        for (Item i : List.of(GLOAMITE, ROSE_GOLD_INGOT, DUSK_BINDING, BOUND_GLOAMITE, TEMPLATE)) {
            output.accept(i);
        }

        output.accept(Shadow.ESSENCE);
        output.accept(Shadow.SHARD);
    }

    private record Pending(long tick, Player player) {
    }
}
