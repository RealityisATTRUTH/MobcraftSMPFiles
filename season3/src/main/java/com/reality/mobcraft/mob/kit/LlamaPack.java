package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The chest on a Llama's back. The Llama opens it with V and teammates by sneaking and right-clicking.
 *
 * Everyone looking in at once shares one container, and every change is saved on the Llama right away.
 * It's always shut before the Llama is saved or goes away, so nothing can be taken out of a pack that has
 * already been saved.
 */
public final class LlamaPack {

    public static final int SIZE = 27;
    private static final double REACH = 8;

    private static final Map<UUID, Pack> OPEN = new HashMap<>();

    private LlamaPack() {}

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> shut(handler.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> server.getPlayerList().getPlayers().forEach(LlamaPack::shut));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) spill(player);
        });
    }

    /** Whether they may look in: the Llama, or a teammate close by. A cursed Llama's pack stays shut. */
    public static boolean canOpen(ServerPlayer user, ServerPlayer llama) {
        return PlayerMob.has(llama, MobType.LLAMA) && !PlayerMob.isCursed(llama) && llama.isAlive() && !llama.isSpectator()
                && user.level() == llama.level() && user.distanceTo(llama) <= REACH && (user == llama || user.isAlliedTo(llama));
    }

    public static void open(ServerPlayer user, ServerPlayer llama) {
        Pack old = OPEN.get(llama.getUUID());
        if (old != null && old.llama != llama) shut(old.llama);    // from before they changed dimension
        Pack pack = OPEN.computeIfAbsent(llama.getUUID(), id -> new Pack(llama));
        user.openMenu(new SimpleMenuProvider((id, inventory, player) -> ChestMenu.threeRows(id, inventory, pack),
                Component.literal(llama.getName().getString() + "'s Pack")));
    }

    /** Closes it for everyone who's looking in. */
    static void shut(ServerPlayer llama) {
        Pack pack = OPEN.get(llama.getUUID());
        if (pack == null) return;
        for (ServerPlayer viewer : List.copyOf(pack.viewers)) viewer.closeContainer();
        pack.shut = true;
        OPEN.remove(llama.getUUID());
    }

    /** A Llama that dies drops everything it was carrying, like a real one. */
    private static void spill(ServerPlayer player) {
        shut(player);
        if (!PlayerMob.has(player, MobType.LLAMA) || player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
        List<ItemStack> items = player.removeAttached(MobAttachments.LLAMA_PACK);
        if (items == null) return;
        for (ItemStack item : items) {
            if (item.isEmpty() || EnchantmentHelper.has(item, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) continue;
            player.spawnAtLocation(player.level(), item.copy());
        }
    }

    private static final class Pack extends SimpleContainer {

        final Set<ServerPlayer> viewers = new HashSet<>();
        final ServerPlayer llama;
        boolean shut;
        private boolean loading = true;

        Pack(ServerPlayer llama) {
            super(SIZE);
            this.llama = llama;
            List<ItemStack> items = llama.getAttached(MobAttachments.LLAMA_PACK);
            for (int i = 0; items != null && i < SIZE; i++) setItem(i, items.get(i).copy());
            loading = false;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (loading || shut) return;
            if (isEmpty()) {
                llama.removeAttached(MobAttachments.LLAMA_PACK);
                return;
            }
            List<ItemStack> items = new ArrayList<>(SIZE);
            for (int i = 0; i < SIZE; i++) items.add(getItem(i).copy());
            llama.setAttached(MobAttachments.LLAMA_PACK, List.copyOf(items));
        }

        @Override
        public boolean stillValid(Player player) {
            return !shut && !llama.isRemoved() && player instanceof ServerPlayer user && canOpen(user, llama);
        }

        @Override
        public void startOpen(ContainerUser user) {
            if (!(user.getLivingEntity() instanceof ServerPlayer player)) return;
            if (viewers.isEmpty()) Fx.sound(llama, SoundEvents.LLAMA_CHEST, 0.8f, 1.1f);
            viewers.add(player);
        }

        @Override
        public void stopOpen(ContainerUser user) {
            if (!(user.getLivingEntity() instanceof ServerPlayer player)) return;
            viewers.remove(player);
            if (viewers.isEmpty()) OPEN.remove(llama.getUUID(), this);
        }
    }
}
