package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.item.ModItems;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.List;

/**
 * The Weaver's Harness: the Spider's upgrade. Worn, it turns the four back legs to metal and lets each
 * one hold an item. What it holds decides what that leg does, and LegArms does it.
 *
 * The harness and the four items are kept on the player as one list, legs first (front left, front
 * right, back left, back right) and the harness last. They're only ever in that list or in an inventory,
 * so nothing can be lost or doubled: dying drops them with everything else, and becoming another mob or
 * taking the harness out hands them back.
 */
public final class SpiderHarness {

    public static final int LEGS = 4;
    static final int HARNESS = 4;
    static final int SIZE = 5;
    private static final int LIGHT_ENOUGH = 7;

    /** What a leg does with the thing it holds. */
    public enum Use { CARRY, STRIKE, BLOCK, SHOOT, LIGHT }

    private SpiderHarness() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SpiderHarness::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer player) || !player.hasAttached(MobAttachments.SPIDER_HARNESS)) return;
            if (player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
            for (ItemStack item : takeAll(player)) player.spawnAtLocation(player.level(), item);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> LegArms.allDark());
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LegArms.forget(handler.player));
    }

    // --- Reading it, on both sides ------------------------------------------------------------

    public static boolean worn(Player player) {
        return PlayerMob.has(player, MobType.SPIDER) && player.hasAttached(MobAttachments.SPIDER_HARNESS);
    }

    /** Worn, and the legs aren't hanging limp from a curse. */
    public static boolean working(Player player) {
        return worn(player) && !PlayerMob.isCursed(player);
    }

    /** What a leg is holding. Never change the stack: use set. */
    public static ItemStack held(Player player, int leg) {
        List<ItemStack> items = player.getAttached(MobAttachments.SPIDER_HARNESS);
        return items == null || leg >= items.size() || !PlayerMob.has(player, MobType.SPIDER) ? ItemStack.EMPTY : items.get(leg);
    }

    public static Use use(ItemStack item) {
        if (item.isEmpty()) return Use.CARRY;
        if (item.getItem() instanceof ShieldItem) return Use.BLOCK;
        if (item.getItem() instanceof BowItem || item.getItem() instanceof CrossbowItem) return Use.SHOOT;
        if (item.getItem() instanceof BlockItem block && block.getBlock().defaultBlockState().getLightEmission() >= LIGHT_ENOUGH) return Use.LIGHT;
        boolean digger = item.is(ItemTags.PICKAXES) || item.is(ItemTags.SHOVELS) || item.is(ItemTags.HOES);
        return !digger && weaponDamage(item) > 1 ? Use.STRIKE : Use.CARRY;
    }

    /**
     * The leg of a pair (0 front, 1 back) that has a bow it can use, or -1. A bow takes two legs: one
     * holds it and the one beside it draws, so that one has to be empty.
     */
    public static int bowLeg(Player player, int pair) {
        int left = pair * 2;
        for (int leg = left; leg <= left + 1; leg++) {
            if (use(held(player, leg)) == Use.SHOOT && held(player, leg ^ 1).isEmpty()) return leg;
        }
        return -1;
    }

    /** While climbing, one pair has to hang on, so only the first pair with a bow shoots. */
    public static boolean canAim(Player player, int pair, boolean climbing) {
        return bowLeg(player, pair) >= 0 && !(climbing && pair == 1 && bowLeg(player, 0) >= 0);
    }

    /** Who the bows are aimed at, and which shot each pair is drawing. 0 while it isn't drawing. */
    public record Aim(int target, int front, int back) {
        public static final Aim NONE = new Aim(-1, 0, 0);
        public static final StreamCodec<ByteBuf, Aim> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Aim::target, ByteBufCodecs.VAR_INT, Aim::front, ByteBufCodecs.VAR_INT, Aim::back, Aim::new);

        public int shot(int pair) {
            return pair == 0 ? front : back;
        }
    }

    /** How long one shot takes, from reaching for the arrow to letting go. */
    public static int drawTicks(ItemStack bow) {
        return bow.getItem() instanceof CrossbowItem ? 48 : 30;
    }

    /** Axes are both a tool and a weapon. */
    public static boolean isTool(ItemStack item) {
        return item.is(ItemTags.PICKAXES) || item.is(ItemTags.SHOVELS) || item.is(ItemTags.HOES) || item.is(ItemTags.AXES);
    }

    /** What a full swing with it does, before enchantments. */
    static double weaponDamage(ItemStack item) {
        double[] damage = {1};
        item.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) damage[0] += modifier.amount();
        });
        return damage[0];
    }

    // --- Changing it ---------------------------------------------------------------------------

    public static InteractionResult putOn(ServerPlayer player, ItemStack harness) {
        if (!PlayerMob.has(player, MobType.SPIDER)) {
            KitUtil.actionBar(player, "Only the Spider can wear this.");
            return InteractionResult.FAIL;
        }
        if (worn(player)) {
            KitUtil.actionBar(player, "You're already wearing one. Sneak + V to open it.");
            return InteractionResult.FAIL;
        }
        List<ItemStack> items = new ArrayList<>();
        for (int leg = 0; leg < LEGS; leg++) items.add(ItemStack.EMPTY);
        items.add(harness.copyWithCount(1));
        harness.consume(1, player);
        player.setAttached(MobAttachments.SPIDER_HARNESS, List.copyOf(items));
        Fx.sound(player, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.2f, 0.8f);
        Fx.sound(player, SoundEvents.PISTON_EXTEND, 0.7f, 1.4f);
        Fx.burst(player.level(), ParticleTypes.ELECTRIC_SPARK, Fx.chest(player), 30, 0.5, 0.1);
        KitUtil.actionBar(player, "Your legs are metal. Sneak + V to give them something to hold.");
        return InteractionResult.SUCCESS;
    }

    public static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SpiderHarnessMenu(id, inventory, player),
                Component.literal("Legs: 2 front, 2 back, harness")));
    }

    static boolean canHold(ItemStack item) {
        // A Curse of Vanishing would be dodged by keeping the item in a leg.
        return !item.is(ModItems.WEAVER_HARNESS) && !EnchantmentHelper.has(item, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP);
    }

    /** Puts a changed item back on its leg, for wear and tear. */
    static void set(ServerPlayer player, int leg, ItemStack item) {
        if (!worn(player)) return;
        List<ItemStack> items = new ArrayList<>(player.getAttached(MobAttachments.SPIDER_HARNESS));
        items.set(leg, item);
        player.setAttached(MobAttachments.SPIDER_HARNESS, List.copyOf(items));
        if (player.containerMenu instanceof SpiderHarnessMenu menu) menu.refresh(leg, item);
    }

    /** One use's worth of wear. It breaks like it would in a hand. */
    static void wear(ServerPlayer player, int leg, int amount) {
        ItemStack item = held(player, leg).copy();
        if (item.isEmpty()) return;
        item.hurtAndBreak(amount, player.level(), player, broken -> Fx.sound(player, SoundEvents.ITEM_BREAK.value(), 1, 1));
        set(player, leg, item);
    }

    /** Takes the harness off with everything it holds. */
    private static List<ItemStack> takeAll(ServerPlayer player) {
        if (player.containerMenu instanceof SpiderHarnessMenu) player.closeContainer();
        List<ItemStack> items = player.removeAttached(MobAttachments.SPIDER_HARNESS);
        LegArms.forget(player);
        if (items == null) return List.of();
        return items.stream().filter(item -> !item.isEmpty()).map(ItemStack::copy).toList();
    }

    static void giveBack(ServerPlayer player) {
        for (ItemStack item : takeAll(player)) {
            if (!player.getInventory().add(item) && !item.isEmpty()) player.spawnAtLocation(player.level(), item);
        }
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.hasAttached(MobAttachments.SPIDER_HARNESS)) continue;
            if (!PlayerMob.has(player, MobType.SPIDER)) {
                if (player.isAlive()) giveBack(player);          // they became another mob
                continue;
            }
            LegArms.tick(player);
        }
    }
}
