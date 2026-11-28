package com.reality.mobcraft.outer;

import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.boss.Court;
import com.reality.mobcraft.mob.kit.KitUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Outer {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, MobCraft.id("outer_islands"));
    static final int LAND_Y = 110;
    private static final BlockPos LANDED_MARKER = new BlockPos(0, 2, 0);
    private static final int CHUNKS_PER_TICK = 4;
    private static final Set<Long> DONE = new HashSet<>();
    private static MinecraftServer forServer;
    private static final List<int[]> SPIRAL = new ArrayList<>();

    private Outer() {
    }

    public static void register() {
        OuterBlocks.register();
        Gloamwalker.register();
        ServerTickEvents.END_SERVER_TICK.register(Outer::tick);
    }

    public static boolean isOuter(Level level) {
        return level.dimension().equals(LEVEL);
    }

    public static void enter(ServerPlayer player) {
        ServerLevel outer = player.level().getServer().getLevel(LEVEL);
        if (outer != null) {
            buildLanding(outer);
            player.sendSystemMessage(
                Component.literal("Your arms feel heavy here. Every block in the outer islands is slow to mine.").withStyle(ChatFormatting.LIGHT_PURPLE)
            );
            player.teleport(new TeleportTransition(outer, new Vec3(0.5, 111.0, 3.5), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.PLAY_PORTAL_SOUND));
        }
    }

    private static void buildLanding(ServerLevel outer) {
        if (!outer.getBlockState(LANDED_MARKER).is(Blocks.BEDROCK)) {
            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    double d = Math.hypot(x, z);
                    if (!(d > 8.0)) {
                        int depth = (int)((1.0 - d / 8.0) * 8.0) + 2;

                        for (int y = 0; y < depth; y++) {
                            outer.setBlock(
                                new BlockPos(x, 110 - y, z),
                                (y == 0 ? OuterBlocks.GLOAM_TURF : (y < 3 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE)).defaultBlockState(),
                                2
                            );
                        }
                    }
                }
            }

            Court.buildGateway(outer, new BlockPos(0, 111, -2));
            outer.setBlock(LANDED_MARKER, Blocks.BEDROCK.defaultBlockState(), 2);
        }
    }

    private static void tick(MinecraftServer server) {
        if (forServer != server) {
            DONE.clear();
            forServer = server;
        }

        if (server.getTickCount() % 10 == 0) {
            heavyArms(server);
        }

        Gloamwings.tick(server);
        ServerLevel outer = server.getLevel(LEVEL);
        if (outer != null && !outer.players().isEmpty()) {
            int budget = 4;
            int radius = Math.min(12, Math.max(4, server.getPlayerList().getViewDistance()));

            for (ServerPlayer p : outer.players()) {
                int pcx = SectionPos.blockToSectionCoord(p.getBlockX());
                int pcz = SectionPos.blockToSectionCoord(p.getBlockZ());

                for (int[] o : SPIRAL) {
                    if (Math.max(Math.abs(o[0]), Math.abs(o[1])) <= radius) {
                        int cx = pcx + o[0];
                        int cz = pcz + o[1];
                        long key = (long)cx << 32 ^ cz & 4294967295L;
                        if (!DONE.contains(key) && outer.hasChunk(cx, cz)) {
                            DONE.add(key);
                            BlockPos marker = new BlockPos(cx * 16, outer.getMinY() + 1, cz * 16);
                            if (!outer.getBlockState(marker).is(Blocks.BARRIER)) {
                                OuterIslands.buildChunk(outer, cx, cz);
                                outer.setBlock(marker, Blocks.BARRIER.defaultBlockState(), 2);
                                if (--budget <= 0) {
                                    return;
                                }
                            }
                        }
                    }
                }
            }

            if (server.getTickCount() % 40 == 0) {
                spawn(outer);
            }
        }
    }

    private static void heavyArms(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            KitUtil.modifier(p, Attributes.BLOCK_BREAK_SPEED, "outer_heavy_arms", -0.9, Operation.ADD_MULTIPLIED_TOTAL, isOuter(p.level()));
        }
    }

    private static void spawn(ServerLevel outer) {
        for (ServerPlayer p : outer.players()) {
            if (!p.isSpectator()) {
                int near = outer.getEntitiesOfClass(Gloamwalker.class, new AABB(p.blockPosition()).inflate(64.0)).size();
                if (near < 5) {
                    for (int tries = 0; tries < 8; tries++) {
                        int gx = Math.floorDiv(p.getBlockX(), 56) + outer.getRandom().nextInt(3) - 1;
                        int gz = Math.floorDiv(p.getBlockZ(), 56) + outer.getRandom().nextInt(3) - 1;
                        OuterIslands.Island is = OuterIslands.island(outer, gx, gz);
                        if (is != null) {
                            if (is.gaol() && outer.getRandom().nextBoolean() && Math.hypot(is.x() - p.getX(), is.z() - p.getZ()) < 48.0) {
                                BlockPos at = Gaol.spot(is, outer.getRandom());
                                if (!(at.distSqr(p.blockPosition()) < 64.0)
                                    && outer.hasChunk(SectionPos.blockToSectionCoord(at.getX()), SectionPos.blockToSectionCoord(at.getZ()))
                                    && !outer.getBlockState(at.below()).isAir()
                                    && outer.getBlockState(at).isAir()
                                    && outer.getBlockState(at.above()).isAir()
                                    && outer.getBlockState(at.above(2)).isAir()) {
                                    Gloamwalker g = Gloamwalker.TYPE.create(outer, EntitySpawnReason.NATURAL);
                                    if (g != null) {
                                        g.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, outer.getRandom().nextFloat() * 360.0F, 0.0F);
                                        outer.addFreshEntity(g);
                                        break;
                                    }
                                }
                            } else {
                                double a = outer.getRandom().nextDouble() * Math.PI * 2.0;
                                double d = outer.getRandom().nextDouble() * is.radius() * 0.8;
                                int x = is.x() + (int)(Math.cos(a) * d);
                                int z = is.z() + (int)(Math.sin(a) * d);
                                if (!(Math.hypot(x - p.getX(), z - p.getZ()) < 16.0)
                                    && outer.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
                                    int top = OuterIslands.top(is, x, z);
                                    if (top != Integer.MIN_VALUE) {
                                        BlockPos at = new BlockPos(x, top + 1, z);
                                        if (OuterBlocks.isGround(outer.getBlockState(at.below()))
                                            && outer.getBlockState(at).isAir()
                                            && outer.getBlockState(at.above()).isAir()
                                            && outer.getBlockState(at.above(2)).isAir()) {
                                            Gloamwalker g = Gloamwalker.TYPE.create(outer, EntitySpawnReason.NATURAL);
                                            if (g != null) {
                                                g.snapTo(x + 0.5, at.getY(), z + 0.5, outer.getRandom().nextFloat() * 360.0F, 0.0F);
                                                outer.addFreshEntity(g);
                                                break;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    static {
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                SPIRAL.add(new int[]{dx, dz});
            }
        }

        SPIRAL.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
    }
}
