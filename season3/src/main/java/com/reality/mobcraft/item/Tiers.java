package com.reality.mobcraft.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reality.mobcraft.MobCraft;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.ArrayList;
import java.util.List;

/**
 * Tiers, in the spirit of the Tiered mod: every weapon and tool rolls a quality the first time it lands in a player's
 * inventory. Plain changes nothing; the rest nudge damage (or mining speed), swing speed and reach. The tier shows
 * in front of the item's name.
 *
 * Rerolling: put a tool at full durability in any anvil with one of its repair material. It costs a few levels and
 * one of the material. Gloamite tools also roll two of their traits (GloamiteTraits); those are rerolled at the
 * Duskvein Anvil with a Dusk Binding, which keeps the tier.
 *
 * Every roll comes from a seed stored on the item, so the anvil preview always matches what you get, and taking the
 * item out and putting it back doesn't change the outcome.
 */
public final class Tiers {

    private Tiers() {}

    /** One tier. dmg and speed are fractions (0.06 = 6% more), reach is in blocks. */
    public record Tier(String id, String name, ChatFormatting color, int weight, double dmg, double speed, double reach) {}

    public static final List<Tier> ALL = List.of(
            new Tier("broken", "Broken", ChatFormatting.DARK_GRAY, 6, -0.15, -0.15, 0),
            new Tier("dull", "Dull", ChatFormatting.GRAY, 14, -0.08, 0, 0),
            new Tier("plain", "Plain", ChatFormatting.WHITE, 30, 0, 0, 0),
            new Tier("keen", "Keen", ChatFormatting.GREEN, 14, 0.06, 0, 0),
            new Tier("swift", "Swift", ChatFormatting.AQUA, 12, 0, 0.10, 0),
            new Tier("heavy", "Heavy", ChatFormatting.BLUE, 8, 0.12, -0.08, 0),
            new Tier("balanced", "Balanced", ChatFormatting.BLUE, 8, 0.05, 0.05, 0),
            new Tier("far_reaching", "Far-Reaching", ChatFormatting.LIGHT_PURPLE, 5, 0, 0, 0.5),
            new Tier("legendary", "Legendary", ChatFormatting.GOLD, 3, 0.15, 0.10, 0.5));

    /** A roll on an item: what it rolled and the seed the next roll comes from. */
    public record Rolled(List<String> names, long seed) {
        public static final Codec<Rolled> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("names").forGetter(Rolled::names),
                Codec.LONG.fieldOf("seed").forGetter(Rolled::seed)).apply(i, Rolled::new));
        public static final StreamCodec<io.netty.buffer.ByteBuf, Rolled> STREAM = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Rolled::names,
                ByteBufCodecs.VAR_LONG, Rolled::seed, Rolled::new);
    }

    public static final DataComponentType<Rolled> TIER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            MobCraft.id("tier"), DataComponentType.<Rolled>builder().persistent(Rolled.CODEC).networkSynchronized(Rolled.STREAM).build());

    public static final DataComponentType<Rolled> GLOAMITE_TRAITS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            MobCraft.id("gloamite_traits"), DataComponentType.<Rolled>builder().persistent(Rolled.CODEC).networkSynchronized(Rolled.STREAM).build());

    public static final int REROLL_COST = 3, TRAIT_REROLL_COST = 5;

    private static final Identifier DMG_ID = MobCraft.id("tier_damage"), SPEED_ID = MobCraft.id("tier_speed"),
            REACH_ID = MobCraft.id("tier_reach"), MINE_ID = MobCraft.id("tier_mining");

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Inventory inv = p.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (s.isEmpty()) continue;
                    if (needsRoll(s)) rollFresh(s, p.getRandom());
                    else if (lostModifiers(s)) applyTier(s, s.get(TIER));
                }
            }
        });
    }

    // ---------------------------------------------------------------- what gets a tier

    public static boolean melee(ItemStack s) {
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SPEARS) || s.is(Items.MACE) || s.is(Items.TRIDENT);
    }

    public static boolean miner(ItemStack s) {
        return s.is(ItemTags.PICKAXES) || s.is(ItemTags.SHOVELS) || s.is(ItemTags.HOES);
    }

    public static boolean tierable(ItemStack s) {
        return s.getCount() == 1 && (melee(s) || miner(s));
    }

    private static boolean needsRoll(ItemStack s) {
        return (tierable(s) && !s.has(TIER)) || (GloamiteTraits.kind(s) != null && !s.has(GLOAMITE_TRAITS));
    }

    /** A smithing upgrade (netherite to Gloamite) keeps the tier but replaces the attributes, so they come back here. */
    private static boolean lostModifiers(ItemStack s) {
        Tier t = tier(s);
        if (t == null || t.id().equals("plain") || !tierable(s)) return false;
        for (ItemAttributeModifiers.Entry e : s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
            Identifier id = e.modifier().id();
            if (id.equals(DMG_ID) || id.equals(SPEED_ID) || id.equals(REACH_ID) || id.equals(MINE_ID)) return false;
        }
        return true;
    }

    private static void rollFresh(ItemStack s, RandomSource random) {
        if (tierable(s) && !s.has(TIER)) applyTier(s, rollTier(random.nextLong()));
        if (GloamiteTraits.kind(s) != null && !s.has(GLOAMITE_TRAITS)) s.set(GLOAMITE_TRAITS, rollTraits(s, random.nextLong()));
    }

    // ---------------------------------------------------------------- rolling

    /** The tier a seed gives, carrying the seed for the roll after it. */
    public static Rolled rollTier(long seed) {
        RandomSource r = RandomSource.create(seed);
        int total = ALL.stream().mapToInt(Tier::weight).sum();
        int pick = r.nextInt(total);
        Tier chosen = ALL.get(0);
        for (Tier t : ALL) {
            if ((pick -= t.weight()) < 0) { chosen = t; break; }
        }
        return new Rolled(List.of(chosen.id()), r.nextLong());
    }

    /** Two different traits from this Gloamite tool's list. */
    public static Rolled rollTraits(ItemStack s, long seed) {
        RandomSource r = RandomSource.create(seed);
        List<String> pool = new ArrayList<>(GloamiteTraits.TRAITS.get(GloamiteTraits.kind(s)));
        List<String> got = new ArrayList<>();
        for (int i = 0; i < 2 && !pool.isEmpty(); i++) got.add(pool.remove(r.nextInt(pool.size())));
        return new Rolled(got, r.nextLong());
    }

    public static Tier tier(ItemStack s) {
        Rolled r = s.get(TIER);
        if (r == null || r.names().isEmpty()) return null;
        for (Tier t : ALL) if (t.id().equals(r.names().get(0))) return t;
        return null;
    }

    /** Sets the tier on the stack and rewrites its tier attribute modifiers to match. */
    public static void applyTier(ItemStack s, Rolled rolled) {
        s.set(TIER, rolled);
        Tier t = tier(s);
        ItemAttributeModifiers old = s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder();
        double weaponDamage = 0, weaponSpeed = 0;
        for (ItemAttributeModifiers.Entry e : old.modifiers()) {
            Identifier id = e.modifier().id();
            if (id.equals(DMG_ID) || id.equals(SPEED_ID) || id.equals(REACH_ID) || id.equals(MINE_ID)) continue;
            b.add(e.attribute(), e.modifier(), e.slot(), e.display());
            if (e.slot() == EquipmentSlotGroup.MAINHAND && e.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                if (e.attribute().equals(Attributes.ATTACK_DAMAGE)) weaponDamage += e.modifier().amount();
                if (e.attribute().equals(Attributes.ATTACK_SPEED)) weaponSpeed += e.modifier().amount();
            }
        }
        if (t != null) {
            if (melee(s)) {
                add(b, Attributes.ATTACK_DAMAGE, DMG_ID, t.dmg() * (1 + weaponDamage));
            } else {
                add(b, Attributes.BLOCK_BREAK_SPEED, MINE_ID, t.dmg(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            }
            add(b, Attributes.ATTACK_SPEED, SPEED_ID, t.speed() * (4 + weaponSpeed));
            add(b, melee(s) ? Attributes.ENTITY_INTERACTION_RANGE : Attributes.BLOCK_INTERACTION_RANGE, REACH_ID, t.reach());
        }
        s.set(DataComponents.ATTRIBUTE_MODIFIERS, b.build());
    }

    private static void add(ItemAttributeModifiers.Builder b, Holder<Attribute> attr, Identifier id, double amount) {
        add(b, attr, id, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void add(ItemAttributeModifiers.Builder b, Holder<Attribute> attr, Identifier id, double amount,
                            AttributeModifier.Operation op) {
        if (Math.abs(amount) < 1e-4) return;
        b.add(attr, new AttributeModifier(id, Math.round(amount * 100) / 100.0, op), EquipmentSlotGroup.MAINHAND);
    }

    // ---------------------------------------------------------------- anvil

    /** The tool with its tier rerolled, or EMPTY if this pair isn't a reroll. */
    public static ItemStack rerollTier(ItemStack left, ItemStack right) {
        if (!tierable(left) || !left.has(TIER) || left.isDamaged() || right.isEmpty() || !left.isValidRepairItem(right)) return ItemStack.EMPTY;
        ItemStack out = left.copy();
        applyTier(out, rollTier(left.get(TIER).seed()));
        return out;
    }

    /** The Gloamite tool with its traits rerolled, or EMPTY if this pair isn't a trait reroll. */
    public static ItemStack rerollTraits(ItemStack left, ItemStack right) {
        if (GloamiteTraits.kind(left) == null || !left.has(GLOAMITE_TRAITS) || !right.is(Gloamite.DUSK_BINDING)) return ItemStack.EMPTY;
        ItemStack out = left.copy();
        out.set(GLOAMITE_TRAITS, rollTraits(left, left.get(GLOAMITE_TRAITS).seed()));
        return out;
    }

    // ---------------------------------------------------------------- name

    /** The item's name with its tier in front, for items that haven't been renamed. */
    public static Component name(ItemStack s, Component original) {
        Tier t = tier(s);
        if (t == null || t.id().equals("plain") || s.has(DataComponents.CUSTOM_NAME)) return original;
        MutableComponent named = Component.empty().append(Component.literal(t.name() + " ").withStyle(t.color()));
        return named.append(original);
    }
}
