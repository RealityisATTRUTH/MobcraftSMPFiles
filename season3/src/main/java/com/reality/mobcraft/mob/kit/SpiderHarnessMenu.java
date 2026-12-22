package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.item.ModItems;
import com.reality.mobcraft.mob.MobAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Four slots for the legs and one for the harness itself. Players' own games see a hopper's screen, so it
 * needs nothing of its own there. Every change is saved on the player right away.
 */
final class SpiderHarnessMenu extends AbstractContainerMenu {

    private final ServerPlayer player;
    private final SimpleContainer legs = new SimpleContainer(SpiderHarness.SIZE) {
        @Override
        public void setChanged() {
            super.setChanged();
            save();
        }
    };
    private boolean loading = true;

    SpiderHarnessMenu(int id, Inventory inventory, ServerPlayer player) {
        super(MenuType.HOPPER, id);
        this.player = player;
        List<ItemStack> items = player.getAttached(MobAttachments.SPIDER_HARNESS);
        for (int i = 0; items != null && i < SpiderHarness.SIZE; i++) legs.setItem(i, items.get(i).copy());
        for (int i = 0; i < SpiderHarness.SIZE; i++) {
            boolean harness = i == SpiderHarness.HARNESS;
            addSlot(new Slot(legs, i, 44 + i * 18, 20) {
                @Override
                public boolean mayPlace(ItemStack item) {
                    return harness ? item.is(ModItems.WEAVER_HARNESS) : SpiderHarness.canHold(item);
                }

                @Override
                public int getMaxStackSize() {
                    return harness ? 1 : super.getMaxStackSize();
                }
            });
        }
        addStandardInventorySlots(inventory, 8, 51);
        loading = false;
    }

    /** Taking the harness out takes it off, and whatever the legs held comes back too. */
    private void save() {
        if (loading || !SpiderHarness.worn(player)) return;
        if (legs.getItem(SpiderHarness.HARNESS).isEmpty()) {
            loading = true;
            List<ItemStack> held = legs.removeAllItems();
            player.removeAttached(MobAttachments.SPIDER_HARNESS);
            LegArms.forget(player);
            for (ItemStack item : held) {
                if (!player.getInventory().add(item) && !item.isEmpty()) player.spawnAtLocation(player.level(), item);
            }
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < SpiderHarness.SIZE; i++) items.add(legs.getItem(i).copy());
        player.setAttached(MobAttachments.SPIDER_HARNESS, List.copyOf(items));
    }

    /** A leg's item changed while the menu was open, like a shield taking a hit. */
    void refresh(int leg, ItemStack item) {
        loading = true;
        legs.setItem(leg, item.copy());
        loading = false;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        for (int leg = 0; leg < SpiderHarness.LEGS; leg++) {
            if (SpiderHarness.use(SpiderHarness.held(player, leg)) != SpiderHarness.Use.SHOOT || SpiderHarness.held(player, leg ^ 1).isEmpty()) continue;
            KitUtil.actionBar(player, "A bow needs the leg beside it empty, to pull the string.");
            return;
        }
    }

    @Override
    public boolean stillValid(Player p) {
        return p.isAlive() && SpiderHarness.worn(p);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack item = slot.getItem();
        ItemStack before = item.copy();
        boolean moved = index < SpiderHarness.SIZE
                ? moveItemStackTo(item, SpiderHarness.SIZE, slots.size(), true)
                : moveItemStackTo(item, 0, SpiderHarness.SIZE, false);
        if (!moved) return ItemStack.EMPTY;
        if (item.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return before;
    }
}
