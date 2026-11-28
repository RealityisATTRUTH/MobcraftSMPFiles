package com.reality.mobcraft.outer;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;

public final class GaolLocate {
    public static final String NAME = "mobcraft:hanging_gaol";
    private static final int MAX_RINGS = 120;

    private GaolLocate() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("locate").then(Commands.literal("structure").then(Commands.literal("mobcraft:hanging_gaol").executes(c -> locate(c.getSource()))))
        );
    }

    private static int locate(CommandSourceStack source) throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        SimpleCommandExceptionType none = new SimpleCommandExceptionType(Component.translatable("commands.locate.structure.not_found", "mobcraft:hanging_gaol"));
        if (!Outer.isOuter(level)) {
            throw none.create();
        } else {
            BlockPos from = BlockPos.containing(source.getPosition());
            int gx0 = Math.floorDiv(from.getX(), 56);
            int gz0 = Math.floorDiv(from.getZ(), 56);
            OuterIslands.Island best = null;
            double bestDist = Double.MAX_VALUE;
            int stopAt = 120;

            for (int ring = 0; ring <= stopAt; ring++) {
                for (int gx = gx0 - ring; gx <= gx0 + ring; gx++) {
                    for (int gz = gz0 - ring; gz <= gz0 + ring; gz++) {
                        if (Math.max(Math.abs(gx - gx0), Math.abs(gz - gz0)) == ring) {
                            OuterIslands.Island is = OuterIslands.island(level, gx, gz);
                            if (is != null && is.gaol()) {
                                double dist = Math.hypot(is.x() - from.getX(), is.z() - from.getZ());
                                if (dist < bestDist) {
                                    bestDist = dist;
                                    best = is;
                                }
                            }
                        }
                    }
                }

                if (best != null && stopAt == 120) {
                    stopAt = Math.min(120, ring + 2);
                }
            }

            if (best == null) {
                throw none.create();
            } else {
                int x = best.x();
                int y = best.y() + 1;
                int z = best.z();
                int dist = (int)Math.round(bestDist);
                Component where = ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", x, y, z)).withStyle(ChatFormatting.GREEN);
                source.sendSuccess(() -> Component.translatable("commands.locate.structure.success", "mobcraft:hanging_gaol", where, dist), false);
                return dist;
            }
        }
    }
}
