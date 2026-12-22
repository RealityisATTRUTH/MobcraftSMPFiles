package com.reality.mobcraft.mob.kit.moves;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Blocks a move puts down for a while: wool walls, bamboo cages, snow trails.
 *
 * Only air is ever replaced, so a move can't destroy builds. The one exception is
 * lava, which the Strider hardens and which comes back. When the time is up the
 * block goes back to what was there, but only if it's still the block the move
 * placed: a player who broke or changed it keeps what they did. Everything
 * is cleared when the server stops, so no temporary block is saved by mistake.
 */
public final class TempBlocks {

    private record Placed(ServerLevel level, BlockPos pos, BlockState state, BlockState before, int removeAt) {}

    private static final List<Placed> PLACED = new ArrayList<>();

    private TempBlocks() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(TempBlocks::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            for (Placed p : PLACED) restore(p);
            PLACED.clear();
        });
    }

    /** Places the block if the spot is air. Returns whether it was placed. */
    public static boolean place(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
        if (!level.getBlockState(pos).isAir() || !level.isInWorldBounds(pos)) return false;
        level.setBlockAndUpdate(pos, state);
        PLACED.add(new Placed(level, pos.immutable(), state, Blocks.AIR.defaultBlockState(), level.getServer().getTickCount() + ticks));
        return true;
    }

    /** Turns a lava block into something solid for a while. It's lava again afterwards. */
    public static boolean hardenLava(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
        BlockState lava = level.getBlockState(pos);
        if (!lava.is(Blocks.LAVA) || !level.isInWorldBounds(pos)) return false;
        level.setBlockAndUpdate(pos, state);
        PLACED.add(new Placed(level, pos.immutable(), state, lava, level.getServer().getTickCount() + ticks));
        return true;
    }

    private static void tick(MinecraftServer server) {
        if (PLACED.isEmpty()) return;
        int now = server.getTickCount();
        Iterator<Placed> it = PLACED.iterator();
        while (it.hasNext()) {
            Placed p = it.next();
            if (now < p.removeAt()) continue;
            restore(p);
            it.remove();
        }
    }

    private static void restore(Placed p) {
        if (p.level().getBlockState(p.pos()) == p.state()) {
            p.level().setBlockAndUpdate(p.pos(), p.before());
        }
    }
}
