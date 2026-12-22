package com.reality.mobcraft.item;

import com.reality.mobcraft.mob.kit.SpiderHarness;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The Weaver's Harness. Right-click it as the Spider to put it on your legs. See SpiderHarness. */
public final class WeaverHarness extends Item {

    public WeaverHarness(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) return SpiderHarness.putOn(server, player.getItemInHand(hand));
        return InteractionResult.SUCCESS;
    }
}
