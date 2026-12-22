package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.moves.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The Copper Golem's sorting. Like the real one, it empties copper chests into the other chests and barrels
 * around: first wherever that item already is, then anywhere empty. It can also put away your backpack, but
 * then only where the same item is waiting, and never your hotbar.
 *
 * One stack goes at a time, with a trail of sparks. Each move takes and puts in the same moment, so nothing is
 * ever in the air to get lost or doubled, whatever happens to the chests in between.
 */
final class CopperSort {

    private static final int REACH = 12;
    private static final int REACH_UP = 6;
    private static final int EVERY = 2;                // ticks between stacks
    private static final int MOST = 64;                // stacks

    private static final int BACKPACK_FROM = 9;
    private static final int BACKPACK_TO = 36;

    /** Somewhere items can go or come from. at is its middle, for the sparks. */
    private record Store(BlockPos pos, Container items, Vec3 at) {}

    private record Load(Container from, int slot, Vec3 at, Store to) {}

    private static final class Job {
        final boolean backpack;
        int moved;
        final Set<BlockPos> used = new HashSet<>();

        Job(boolean backpack) {
            this.backpack = backpack;
        }
    }

    private CopperSort() {}

    static boolean hasWork(ServerPlayer player, boolean backpack) {
        return next(player, backpack) != null;
    }

    static void start(ServerPlayer player, boolean backpack) {
        Fx.sound(player, SoundEvents.COPPER_GOLEM_SPIN, 1.5f, 1);
        Fx.burst(player.level(), ParticleTypes.ELECTRIC_SPARK, Fx.chest(player), 16, 0.4, 0.2);
        step(player, new Job(backpack));
    }

    private static void step(ServerPlayer player, Job job) {
        Load load = job.moved < MOST ? next(player, job.backpack) : null;
        if (load == null || !move(load)) {
            KitUtil.actionBar(player, "Sorted " + job.moved + (job.moved == 1 ? " stack" : " stacks") + " into " + job.used.size() + (job.used.size() == 1 ? " chest." : " chests."));
            Fx.sound(player, SoundEvents.COPPER_GOLEM_ITEM_DROP, 1.2f, 1.2f);
            return;
        }
        job.moved++;
        if (job.used.add(load.to.pos)) Fx.soundAt(player.level(), load.to.at, SoundEvents.CHEST_OPEN, 0.5f, 1.2f);
        arc(player.level(), load.at, load.to.at);
        Fx.soundAt(player.level(), load.to.at, SoundEvents.COPPER_GOLEM_ITEM_GET, 0.7f, 0.9f + job.moved % 8 * 0.08f);
        Consumer<ServerPlayer> again = p -> {
            if (p.level() == player.level() && !PlayerMob.isCursed(p)) step(p, job);
        };
        UltimateFx.later(player, EVERY, again);
    }

    /** Takes and puts in one go. Whatever doesn't fit goes back in its slot. */
    private static boolean move(Load load) {
        ItemStack stack = load.from.getItem(load.slot);
        int before = stack.getCount();
        ItemStack left = HopperBlockEntity.addItem(null, load.to.items, stack.copy(), null);
        if (left.getCount() >= before) return false;
        load.from.setItem(load.slot, left);
        load.from.setChanged();
        load.to.items.setChanged();
        return true;
    }

    /** A jump of sparks from one to the other. */
    private static void arc(ServerLevel level, Vec3 from, Vec3 to) {
        double high = 0.6 + from.distanceTo(to) * 0.15;
        int points = (int) Math.max(6, from.distanceTo(to) * 3);
        for (int i = 0; i <= points; i++) {
            double t = (double) i / points;
            Fx.burst(level, i % 3 == 0 ? ParticleTypes.WAX_ON : ParticleTypes.ELECTRIC_SPARK, from.lerp(to, t).add(0, Math.sin(Math.PI * t) * high, 0), 1, 0.02, 0);
        }
    }

    // --- Working out what goes where ------------------------------------------------------------------

    private static Load next(ServerPlayer player, boolean backpack) {
        List<Store> copper = new ArrayList<>();
        List<Store> others = new ArrayList<>();
        find(player, copper, others);
        if (backpack) {
            others.addAll(copper);
            for (int slot = BACKPACK_FROM; slot < BACKPACK_TO; slot++) {
                Store to = home(player.getInventory().getItem(slot), others, false);
                if (to != null) return new Load(player.getInventory(), slot, Fx.chest(player), to);
            }
            return null;
        }
        for (Store from : copper) {
            for (int slot = 0; slot < from.items.getContainerSize(); slot++) {
                Store to = home(from.items.getItem(slot), others, true);
                if (to != null) return new Load(from.items, slot, from.at, to);
            }
        }
        return null;
    }

    private static Store home(ItemStack item, List<Store> stores, boolean emptyToo) {
        if (item.isEmpty()) return null;
        for (Store store : stores) if (holds(store.items, item) && fits(store.items, item)) return store;
        if (emptyToo) for (Store store : stores) if (store.items.isEmpty()) return store;
        return null;
    }

    private static boolean holds(Container items, ItemStack item) {
        for (int i = 0; i < items.getContainerSize(); i++) if (items.getItem(i).is(item.getItem())) return true;
        return false;
    }

    private static boolean fits(Container items, ItemStack item) {
        for (int i = 0; i < items.getContainerSize(); i++) {
            ItemStack there = items.getItem(i);
            if (there.isEmpty() || ItemStack.isSameItemSameComponents(there, item) && there.getCount() < Math.min(there.getMaxStackSize(), items.getMaxStackSize())) return true;
        }
        return false;
    }

    /** Chests and barrels around the player, nearest first. Not locked ones, or ones nobody has looked in yet. */
    private static void find(ServerPlayer player, List<Store> copper, List<Store> others) {
        ServerLevel level = player.level();
        BlockPos middle = player.blockPosition();
        List<BlockEntity> found = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(middle.getX() - REACH); x <= SectionPos.blockToSectionCoord(middle.getX() + REACH); x++) {
            for (int z = SectionPos.blockToSectionCoord(middle.getZ() - REACH); z <= SectionPos.blockToSectionCoord(middle.getZ() + REACH); z++) {
                if (level.hasChunk(x, z)) found.addAll(level.getChunk(x, z).getBlockEntities().values());
            }
        }
        found.removeIf(block -> {
            BlockPos off = block.getBlockPos().subtract(middle);
            return !(block instanceof ChestBlockEntity || block instanceof BarrelBlockEntity)
                    || Math.abs(off.getX()) > REACH || Math.abs(off.getZ()) > REACH || Math.abs(off.getY()) > REACH_UP;
        });
        found.sort((a, b) -> Double.compare(a.getBlockPos().distSqr(middle), b.getBlockPos().distSqr(middle)));
        for (BlockEntity block : found) {
            Store store = store(player, level, block);
            if (store == null) continue;
            if (!(block.getBlockState().getBlock() instanceof CopperChestBlock)) others.add(store);
            else if (sees(player, store.at)) copper.add(store);  // no emptying chests through a wall
        }
    }

    private static Store store(ServerPlayer player, ServerLevel level, BlockEntity block) {
        BlockPos pos = block.getBlockPos();
        if (!usable(player, block) || !player.mayInteract(level, pos)) return null;
        BlockState state = block.getBlockState();
        if (!(state.getBlock() instanceof ChestBlock chest)) return new Store(pos, (Container) block, Vec3.atCenterOf(pos));
        if (state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return new Store(pos, (Container) block, Vec3.atCenterOf(pos));
        // Both halves are one chest, and it's listed once, under its left half.
        BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
        BlockEntity half = level.getBlockEntity(other);
        if (state.getValue(ChestBlock.TYPE) == ChestType.RIGHT && half instanceof ChestBlockEntity) return null;
        if (half != null && !usable(player, half)) return null;
        Container both = ChestBlock.getContainer(chest, state, level, pos, true);
        return both == null ? null : new Store(pos, both, Vec3.atCenterOf(pos).lerp(Vec3.atCenterOf(other), 0.5));
    }

    private static boolean usable(ServerPlayer player, BlockEntity block) {
        return !block.isRemoved() && block instanceof BaseContainerBlockEntity items && items.canOpen(player)
                && !(block instanceof RandomizableContainer loot && loot.getLootTable() != null);
    }

    private static boolean sees(ServerPlayer player, Vec3 at) {
        BlockHitResult hit = player.level().clip(new ClipContext(player.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(at) < 1.2;
    }
}
