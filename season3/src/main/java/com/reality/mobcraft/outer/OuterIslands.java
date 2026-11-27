package com.reality.mobcraft.outer;

import com.reality.mobcraft.MobCraft;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

public final class OuterIslands {
    public static final ResourceKey<Biome> THORNWOOD = ResourceKey.create(Registries.BIOME, MobCraft.id("thornwood"));
    public static final ResourceKey<Biome> GLOAM_GARDENS = ResourceKey.create(Registries.BIOME, MobCraft.id("gloam_gardens"));
    public static final ResourceKey<LootTable> CAGE_LOOT = ResourceKey.create(Registries.LOOT_TABLE, MobCraft.id("chests/thorn_cage"));
    static final int CELL = 56;
    private static final int CLEAR = 48;
    private static final int REACH = 26;

    private OuterIslands() {
    }

    static long hash(long seed, long a, long b) {
        long h = seed ^ a * -7046029254386353131L ^ b * -4417276706812531889L;
        h ^= h >>> 31;
        h *= -4658895280553007687L;
        h ^= h >>> 29;
        h *= -7723592293110705685L;
        return h ^ h >>> 32;
    }

    private static double noise(long seed, int x, int z) {
        return (hash(seed, x, z) >>> 11) / 9.007199E15F;
    }

    static OuterIslands.Island island(ServerLevel level, int gx, int gz) {
        long seed = level.getSeed();
        Random r = new Random(hash(seed, gx, gz));
        if (r.nextFloat() < 0.4F) {
            return null;
        } else {
            int radius = r.nextFloat() < 0.15F ? 16 + r.nextInt(8) : 7 + r.nextInt(9);
            int x = gx * 56 + radius + 2 + r.nextInt(Math.max(1, 56 - 2 * radius - 4));
            int z = gz * 56 + radius + 2 + r.nextInt(Math.max(1, 56 - 2 * radius - 4));
            int y = 72 + r.nextInt(64);
            if (Math.hypot(x, z) < 48 + radius) {
                return null;
            } else {
                boolean thornwood = level.getBiome(new BlockPos(x, y, z)).is(THORNWOOD);
                return new OuterIslands.Island(x, y, z, radius, r.nextLong(), thornwood);
            }
        }
    }

    static int top(OuterIslands.Island is, int x, int z) {
        double d = Math.hypot(x - is.x, z - is.z) + (noise(is.seed, x, z) - 0.5) * 1.2;
        if (d > is.radius) {
            return Integer.MIN_VALUE;
        } else {
            double bump = Math.sin((x + is.seed % 17L) * 0.35) * Math.cos((z - is.seed % 13L) * 0.3);
            return is.y + (int)Math.round(bump * Math.min(1.5, is.radius / 8.0));
        }
    }

    static void buildChunk(ServerLevel level, int cx, int cz) {
        int x0 = cx * 16;
        int z0 = cz * 16;
        OuterIslands.Put put = new OuterIslands.Put(level, x0, z0);
        List<OuterIslands.Island> near = new ArrayList<>();
        int g0x = Math.floorDiv(x0 - 26, 56) - 1;
        int g1x = Math.floorDiv(x0 + 16 + 26, 56);
        int g0z = Math.floorDiv(z0 - 26, 56) - 1;
        int g1z = Math.floorDiv(z0 + 16 + 26, 56);

        for (int gx = g0x; gx <= g1x; gx++) {
            for (int gz = g0z; gz <= g1z; gz++) {
                OuterIslands.Island is = island(level, gx, gz);
                if (is != null) {
                    near.add(is);
                }
            }
        }

        for (OuterIslands.Island is : near) {
            rock(put, is);
        }

        for (OuterIslands.Island is : near) {
            if (is.thornwood) {
                thornwood(put, is);
            } else {
                gardens(put, is);
            }
        }

        put.finish();
    }

    private static void rock(OuterIslands.Put put, OuterIslands.Island is) {
        BlockState ground = (is.thornwood ? OuterBlocks.THORNMOSS : OuterBlocks.GLOAM_TURF).defaultBlockState();

        for (int x = Math.max(put.x0, is.x - is.radius - 1); x <= Math.min(put.x0 + 15, is.x + is.radius + 1); x++) {
            for (int z = Math.max(put.z0, is.z - is.radius - 1); z <= Math.min(put.z0 + 15, is.z + is.radius + 1); z++) {
                int top = top(is, x, z);
                if (top != Integer.MIN_VALUE) {
                    double t = Math.hypot(x - is.x, z - is.z) / is.radius;
                    double n = noise(is.seed + 1L, x, z);
                    int depth = (int)(Math.pow(Math.max(0.0, 1.0 - t), 1.4) * is.radius * 1.2) + 2 + (n < 0.5 ? 0 : 1);

                    for (int y = top - depth; y <= top; y++) {
                        int below = top - y;
                        double m = noise(is.seed + 7L + y, x, z);
                        BlockState s;
                        if (below == 0) {
                            s = ground;
                        } else if (below < 3) {
                            s = m < 0.5 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
                        } else if (y == top - depth) {
                            s = m < 0.4 ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
                        } else {
                            s = m < 0.25 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
                        }

                        put.set(x, y, z, s);
                    }

                    if (n > 0.95) {
                        put.set(x, top - depth - 1, z, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN));
                    }
                }
            }
        }
    }

    private static void thornwood(OuterIslands.Put put, OuterIslands.Island is) {
        Random r = new Random(is.seed ^ 29703L);
        int trees = Math.max(1, is.radius / 3);

        for (int i = 0; i < trees; i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double d = r.nextDouble() * is.radius * 0.7;
            int x = is.x + (int)(Math.cos(a) * d);
            int z = is.z + (int)(Math.sin(a) * d);
            int top = top(is, x, z);
            if (top != Integer.MIN_VALUE) {
                thornTree(put, r, x, top + 1, z, 5 + r.nextInt(4));
            }
        }

        for (int ix = 0; ix < is.radius * 2; ix++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double d = r.nextDouble() * is.radius * 0.85;
            int x = is.x + (int)(Math.cos(a) * d);
            int z = is.z + (int)(Math.sin(a) * d);
            int top = top(is, x, z);
            if (top != Integer.MIN_VALUE) {
                put.setIfAir(x, top + 1, z, (r.nextInt(4) == 0 ? OuterBlocks.THORN_BUD : OuterBlocks.THORN_BRAMBLE).defaultBlockState());
            }
        }

        if (is.radius >= 10 && r.nextInt(4) == 0) {
            cages(put, r, is);
        }
    }

    private static void thornTree(OuterIslands.Put put, Random r, int x, int y, int z, int h) {
        BlockState log = OuterBlocks.THORNWOOD_LOG.defaultBlockState();

        for (int i = 0; i < h; i++) {
            put.set(x, y + i, z, log);
        }

        for (int b = 0; b < 2; b++) {
            Direction dir = Plane.HORIZONTAL.getRandomDirection(RandomSource.create(r.nextLong()));
            int by = y + h / 2 + b;

            for (int k = 1; k <= 2; k++) {
                put.set(x + dir.getStepX() * k, by + (k == 2 ? 1 : 0), z + dir.getStepZ() * k, log.setValue(RotatedPillarBlock.AXIS, dir.getAxis()));
            }
        }

        int cy = y + h;
        BlockState bramble = OuterBlocks.THORN_BRAMBLE.defaultBlockState();
        BlockState bud = OuterBlocks.THORN_BUD.defaultBlockState();

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                if (ring != 2 || Math.abs(dx) != 2 || Math.abs(dz) != 2) {
                    put.set(x + dx, cy, z + dz, bramble);
                    if (ring == 2 && (dx + dz) % 2 == 0) {
                        put.set(x + dx, cy + 1, z + dz, bramble);
                        put.set(x + dx, cy + 2, z + dz, bud);
                    } else if (ring == 2 && r.nextInt(3) == 0) {
                        for (int k = 1; k <= 1 + r.nextInt(3); k++) {
                            put.setIfAir(x + dx, cy - k, z + dz, bramble);
                        }
                    }
                }
            }
        }

        put.set(x, cy + 1, z, bud);
    }

    private static void cages(OuterIslands.Put put, Random r, OuterIslands.Island is) {
        Direction out = Direction.from2DDataValue(r.nextInt(4));
        int tx = is.x + out.getStepX() * (is.radius - 4);
        int tz = is.z + out.getStepZ() * (is.radius - 4);
        int top = top(is, tx, tz);
        if (top != Integer.MIN_VALUE) {
            BlockState log = OuterBlocks.THORNWOOD_LOG.defaultBlockState();
            int h = 12;

            for (int i = 1; i <= h; i++) {
                put.set(tx, top + i, tz, log);
            }

            int armLen = 19;
            BlockState arm = log.setValue(RotatedPillarBlock.AXIS, out.getAxis());

            for (int k = 1; k <= armLen; k++) {
                put.set(tx + out.getStepX() * k, top + h, tz + out.getStepZ() * k, arm);
            }

            BlockState chain = chainBlock();
            boolean chestDone = false;

            for (int c = 0; c < 3; c++) {
                int k = 8 + c * 5;
                int x = tx + out.getStepX() * k;
                int z = tz + out.getStepZ() * k;
                int drop = 2 + r.nextInt(4);

                for (int i = 1; i <= drop; i++) {
                    put.set(x, top + h - i, z, chain);
                }

                int cageTop = top + h - drop - 1;
                boolean chest = !chestDone && (c == 2 || r.nextInt(2) == 0);
                cage(put, r, x, cageTop, z, chest, out);
                chestDone |= chest;
            }
        }
    }

    private static void cage(OuterIslands.Put put, Random r, int x, int topY, int z, boolean chest, Direction out) {
        BlockState frame = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                put.set(x + dx, topY, z + dz, frame);
                put.set(x + dx, topY - 3, z + dz, frame);
                boolean edge = dx != 0 || dz != 0;

                for (int y = topY - 2; y <= topY - 1; y++) {
                    put.set(x + dx, y, z + dz, edge ? bars : Blocks.AIR.defaultBlockState());
                }
            }
        }

        put.set(x, topY - 2, z, Blocks.BONE_BLOCK.defaultBlockState());
        if (r.nextBoolean()) {
            put.set(x, topY - 1, z, Blocks.SKELETON_SKULL.defaultBlockState());
        }

        if (chest) {
            put.chest(x, topY - 2, z, out.getOpposite());
        }
    }

    private static BlockState chainBlock() {
        for (String id : new String[]{"iron_chain", "chain"}) {
            Optional<Block> b = BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(id));
            if (b.isPresent()) {
                return b.get().defaultBlockState();
            }
        }

        return Blocks.IRON_BARS.defaultBlockState();
    }

    private static void gardens(OuterIslands.Put put, OuterIslands.Island is) {
        Random r = new Random(is.seed ^ 27146L);

        for (int i = 0; i < is.radius * 4; i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double d = r.nextDouble() * is.radius * 0.9;
            int x = is.x + (int)(Math.cos(a) * d);
            int z = is.z + (int)(Math.sin(a) * d);
            int top = top(is, x, z);
            if (top != Integer.MIN_VALUE) {
                int pick = r.nextInt(10);
                Block plant = pick < 5 ? OuterBlocks.GLOAMBLOOM : (pick < 9 ? OuterBlocks.DUSKBLOOM : OuterBlocks.GLOAMBULB);
                put.setIfAir(x, top + 1, z, plant.defaultBlockState());
            }
        }

        for (int ix = 0; ix < 1 + is.radius / 6; ix++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double d = r.nextDouble() * is.radius * 0.7;
            int x = is.x + (int)(Math.cos(a) * d);
            int z = is.z + (int)(Math.sin(a) * d);
            int top = top(is, x, z);
            if (top != Integer.MIN_VALUE) {
                int h = 2 + r.nextInt(4);

                for (int k = 1; k <= h; k++) {
                    put.set(x, top + k, z, Blocks.AMETHYST_BLOCK.defaultBlockState());
                }

                put.set(x, top + h + 1, z, Blocks.AMETHYST_CLUSTER.defaultBlockState());
                if (r.nextBoolean()) {
                    put.set(x + 1, top + 1, z, Blocks.AMETHYST_BLOCK.defaultBlockState());
                }

                if (r.nextBoolean()) {
                    put.set(x, top + 1, z + 1, Blocks.BUDDING_AMETHYST.defaultBlockState());
                }
            }
        }
    }

    record Island(int x, int y, int z, int radius, long seed, boolean thornwood) {
    }

    private static final class Put {
        final ServerLevel level;
        final int x0;
        final int z0;
        final List<BlockPos> bars = new ArrayList<>();
        final List<Object[]> chests = new ArrayList<>();

        Put(ServerLevel level, int x0, int z0) {
            this.level = level;
            this.x0 = x0;
            this.z0 = z0;
        }

        boolean inside(int x, int z) {
            return x >= this.x0 && x < this.x0 + 16 && z >= this.z0 && z < this.z0 + 16;
        }

        void set(int x, int y, int z, BlockState s) {
            if (this.inside(x, z) && y >= this.level.getMinY() + 2 && y < this.level.getMaxY()) {
                BlockPos p = new BlockPos(x, y, z);
                this.level.setBlock(p, s, 18);
                if (s.is(Blocks.IRON_BARS)) {
                    this.bars.add(p);
                }
            }
        }

        void setIfAir(int x, int y, int z, BlockState s) {
            if (this.inside(x, z) && this.level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                this.set(x, y, z, s);
            }
        }

        void chest(int x, int y, int z, Direction facing) {
            if (this.inside(x, z)) {
                this.chests.add(new Object[]{new BlockPos(x, y, z), facing});
            }
        }

        void finish() {
            for (BlockPos p : this.bars) {
                BlockState s = Block.updateFromNeighbourShapes(this.level.getBlockState(p), this.level, p);
                this.level.setBlock(p, s, 18);
            }

            for (Object[] c : this.chests) {
                BlockPos p = (BlockPos)c[0];
                this.level.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, (Direction)c[1]), 2);
                if (this.level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity box) {
                    box.setLootTable(OuterIslands.CAGE_LOOT, OuterIslands.hash(this.level.getSeed(), p.getX(), p.getZ()));
                }
            }
        }
    }
}
