package com.reality.mobcraft.mob.kit.moves;

import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.UltimateFx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Plants and props an ability shows for a while. They look like blocks but
 * are display entities: nothing to break, no items to pick up, and nothing in
 * the world changes. For blocks that need to be solid, use TempBlocks.
 */
public final class Scenery {

    private static final String TAG = "mobcraft_scenery";

    private Scenery() {}

    public static void register() {
        // Scenery that was saved because the server crashed is cleared when its chunk loads.
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity.tickCount == 0 && entity.entityTags().contains(TAG) && !placing) entity.discard();
        });
    }

    private static boolean placing;

    /** count props picked from blocks, standing on the ground at random spots within radius. */
    public static Move.Action scatter(List<BlockState> blocks, int count, double radius, int seconds) {
        return player -> {
            ServerLevel level = player.level();
            for (int i = 0; i < count; i++) {
                double angle = player.getRandom().nextDouble() * Math.PI * 2;
                double out = 1 + player.getRandom().nextDouble() * (radius - 1);
                double x = Math.floor(player.getX() + Math.cos(angle) * out);
                double z = Math.floor(player.getZ() + Math.sin(angle) * out);
                double y = KitUtil.groundY(level, x, player.getY(), z);
                if (Double.isNaN(y)) continue;
                Display.BlockDisplay prop = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
                if (prop == null) continue;
                prop.setBlockState(blocks.get(player.getRandom().nextInt(blocks.size())));
                prop.setPos(x, y, z);
                show(level, prop, seconds * 20);
            }
        };
    }

    /** Adds something that's only there for show, and takes it away again after the given ticks. */
    public static void show(ServerLevel level, Entity entity, int ticks) {
        entity.addTag(TAG);
        placing = true;
        try {
            level.addFreshEntity(entity);
        } finally {
            placing = false;
        }
        UltimateFx.temporary(entity, ticks);
    }
}
