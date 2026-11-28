package com.reality.mobcraft.outer;

import com.reality.mobcraft.MobCraft;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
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
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

public final class OuterIslands {
    public static final ResourceKey<Biome> THORNWOOD = ResourceKey.create(Registries.BIOME, MobCraft.id("thornwood"));
    public static final ResourceKey<Biome> GLOAM_GARDENS = ResourceKey.create(Registries.BIOME, MobCraft.id("gloam_gardens"));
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
                long islandSeed = r.nextLong();
                boolean gaol = thornwood && radius >= 16 && r.nextFloat() < 0.6F;
                return new OuterIslands.Island(x, y, z, radius, islandSeed, thornwood, gaol);
            }
        }
    }

    static int top(OuterIslands.Island is, int x, int z) {
        double d = Math.hypot(x - is.x, z - is.z) + (noise(is.seed, x, z) - 0.5) * 1.2;
        if (d > is.radius) {
            return Integer.MIN_VALUE;
        } else if (is.gaol && Math.hypot(x - is.x, z - is.z) <= 7.0) {
            return is.y;
        } else {
            double bump = Math.sin((x + is.seed % 17L) * 0.35) * Math.cos((z - is.seed % 13L) * 0.3);
            return is.y + (int)Math.round(bump * Math.min(1.5, is.radius / 8.0));
        }
    }

    static int depth(OuterIslands.Island is, int x, int z) {
        double t = Math.hypot(x - is.x, z - is.z) / is.radius;
        double n = noise(is.seed + 1L, x, z);
        return is.gaol
            ? Math.max(2, Math.min(6, (int)((1.0 - t) * 10.0) + 2)) + (n < 0.5 ? 0 : 1)
            : (int)(Math.pow(Math.max(0.0, 1.0 - t), 1.4) * is.radius * 1.2) + 2 + (n < 0.5 ? 0 : 1);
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

        for (OuterIslands.Island isx : near) {
            if (isx.gaol) {
                Gaol.build(put, isx);
            }
        }

        greatChains(level, put);
        put.finish();
    }

    private static void greatChains(ServerLevel level, OuterIslands.Put put) {
        int span = 112;
        int g0x = Math.floorDiv(put.x0 - span, 56) - 1;
        int g1x = Math.floorDiv(put.x0 + 16 + span, 56);
        int g0z = Math.floorDiv(put.z0 - span, 56) - 1;
        int g1z = Math.floorDiv(put.z0 + 16 + span, 56);
        int w = g1x - g0x + 2;
        int h = g1z - g0z + 2;
        OuterIslands.Island[][] grid = new OuterIslands.Island[w][h];

        for (int gx = g0x; gx <= g1x + 1; gx++) {
            for (int gz = g0z; gz <= g1z + 1; gz++) {
                grid[gx - g0x][gz - g0z] = island(level, gx, gz);
            }
        }

        for (int gx = g0x; gx <= g1x; gx++) {
            for (int gz = g0z; gz <= g1z; gz++) {
                OuterIslands.Island a = grid[gx - g0x][gz - g0z];
                if (a != null) {
                    OuterIslands.Island east = grid[gx + 1 - g0x][gz - g0z];
                    OuterIslands.Island south = grid[gx - g0x][gz + 1 - g0z];
                    if (east != null) {
                        chain(put, a, east);
                    }

                    if (south != null) {
                        chain(put, a, south);
                    }
                }
            }
        }
    }

    private static void chain(OuterIslands.Put put, OuterIslands.Island a, OuterIslands.Island b) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double m = Math.hypot(dx, dz);
        if (!(m < 1.0)) {
            double ux = dx / m;
            double uz = dz / m;
            double px = a.x + ux * (a.radius - 2);
            double py = a.y - 2;
            double pz = a.z + uz * (a.radius - 2);
            double qx = b.x - ux * (b.radius - 2);
            double qy = b.y - 2;
            double qz = b.z - uz * (b.radius - 2);
            if (!(Math.max(px, qx) + 4.0 < put.x0)
                && !(Math.min(px, qx) - 4.0 > put.x0 + 15)
                && !(Math.max(pz, qz) + 4.0 < put.z0)
                && !(Math.min(pz, qz) - 4.0 > put.z0 + 15)) {
                double len = Math.sqrt((qx - px) * (qx - px) + (qy - py) * (qy - py) + (qz - pz) * (qz - pz));
                if (!(len < 8.0)) {
                    put.structure = true;
                    double sag = Math.max(4.0, len * 0.12);
                    int n = (int)Math.ceil(len / 4.0);
                    BlockState steel = OuterBlocks.GLOOMSTEEL.defaultBlockState();

                    for (int i = 0; i <= n; i++) {
                        double t = (double)i / n;
                        double cx = px + (qx - px) * t;
                        double cy = py + (qy - py) * t - sag * 4.0 * t * (1.0 - t);
                        double cz = pz + (qz - pz) * t;
                        double tx = qx - px;
                        double ty = qy - py - sag * 4.0 * (1.0 - 2.0 * t);
                        double tz = qz - pz;
                        double tn = Math.sqrt(tx * tx + ty * ty + tz * tz);
                        link(put, cx, cy, cz, tx / tn, ty / tn, tz / tn, i % 2 == 1, steel);
                    }

                    BlockState anchor = OuterBlocks.GLOAM_BRICKS.defaultBlockState();

                    for (int k = -1; k <= 1; k++) {
                        for (int j = -1; j <= 1; j++) {
                            for (int l = -1; l <= 1; l++) {
                                put.set((int)Math.floor(px) + k, (int)Math.floor(py) + j, (int)Math.floor(pz) + l, anchor);
                                put.set((int)Math.floor(qx) + k, (int)Math.floor(qy) + j, (int)Math.floor(qz) + l, anchor);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void link(OuterIslands.Put put, double cx, double cy, double cz, double dx, double dy, double dz, boolean upright, BlockState steel) {
        double ax;
        double ay;
        double az;
        if (upright) {
            ax = -dx * dy;
            ay = 1.0 - dy * dy;
            az = -dz * dy;
        } else {
            ax = -dz;
            ay = 0.0;
            az = dx;
        }

        double an = Math.sqrt(ax * ax + ay * ay + az * az);
        if (!(an < 1.0E-6)) {
            ax /= an;
            ay /= an;
            az /= an;

            for (int a = -2; a <= 2; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (Math.abs(a) >= 2 || b != 0) {
                        int x = (int)Math.floor(cx + dx * a + ax * b + 0.5);
                        int y = (int)Math.floor(cy + dy * a + ay * b + 0.5);
                        int z = (int)Math.floor(cz + dz * a + az * b + 0.5);
                        put.setIfAir(x, y, z, steel);
                    }
                }
            }
        }
    }

    private static void rock(OuterIslands.Put put, OuterIslands.Island is) {
        BlockState ground = (is.thornwood ? OuterBlocks.THORNMOSS : OuterBlocks.GLOAM_TURF).defaultBlockState();

        for (int x = Math.max(put.x0, is.x - is.radius - 1); x <= Math.min(put.x0 + 15, is.x + is.radius + 1); x++) {
            for (int z = Math.max(put.z0, is.z - is.radius - 1); z <= Math.min(put.z0 + 15, is.z + is.radius + 1); z++) {
                int top = top(is, x, z);
                if (top != Integer.MIN_VALUE) {
                    double n = noise(is.seed + 1L, x, z);
                    int depth = depth(is, x, z);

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
            if (!is.gaol || !(Math.hypot(x - is.x, z - is.z) < 8.0)) {
                int top = top(is, x, z);
                if (top != Integer.MIN_VALUE) {
                    thornTree(put, r, x, top + 1, z, 5 + r.nextInt(4));
                }
            }
        }

        for (int ix = 0; ix < is.radius * 2; ix++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double d = r.nextDouble() * is.radius * 0.85;
            int x = is.x + (int)(Math.cos(a) * d);
            int z = is.z + (int)(Math.sin(a) * d);
            int top = top(is, x, z);
            if (top != Integer.MIN_VALUE) {
                put.setIfAir(x, top + 1, z, r.nextInt(4) == 0 ? OuterBlocks.THORN_BUD.defaultBlockState() : OuterBlocks.bramble());
            }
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
        BlockState bramble = OuterBlocks.bramble();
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

    static BlockState vanilla(String id, BlockState fallback) {
        Optional<Block> b = BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(id));
        return b.isPresent() ? b.get().defaultBlockState() : fallback;
    }

    static BlockState chainBlock() {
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

    record Island(int x, int y, int z, int radius, long seed, boolean thornwood, boolean gaol) {
    }

    static final class Put {
        final ServerLevel level;
        final int x0;
        final int z0;
        final List<BlockPos> bars = new ArrayList<>();
        final List<Object[]> containers = new ArrayList<>();
        int lowY = Integer.MAX_VALUE;
        int highY = Integer.MIN_VALUE;
        boolean structure;

        Put(ServerLevel level, int x0, int z0) {
            this.level = level;
            this.x0 = x0;
            this.z0 = z0;
        }

        boolean inside(int x, int z) {
            return x >= this.x0 && x < this.x0 + 16 && z >= this.z0 && z < this.z0 + 16;
        }

        static boolean joins(BlockState s) {
            return s.getBlock() instanceof IronBarsBlock;
        }

        void set(int x, int y, int z, BlockState s) {
            if (this.inside(x, z) && y >= this.level.getMinY() + 2 && y < this.level.getMaxY()) {
                BlockPos p = new BlockPos(x, y, z);
                this.level.setBlock(p, s, 18);
                if (joins(s)) {
                    this.bars.add(p);
                }

                this.lowY = Math.min(this.lowY, y);
                this.highY = Math.max(this.highY, y);
            }
        }

        void setIfAir(int x, int y, int z, BlockState s) {
            if (this.inside(x, z) && this.level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                this.set(x, y, z, s);
            }
        }

        void container(int x, int y, int z, BlockState s, ResourceKey<LootTable> loot) {
            if (this.inside(x, z)) {
                this.containers.add(new Object[]{new BlockPos(x, y, z), s, loot});
            }
        }

        void finish() {
            for (BlockPos p : this.bars) {
                this.join(p);
            }

            if (this.structure && this.lowY <= this.highY) {
                MutableBlockPos m = new MutableBlockPos();

                for (int k = -1; k <= 16; k++) {
                    int[][] edge = new int[][]{
                        {this.x0 - 1, this.z0 + k}, {this.x0 + 16, this.z0 + k}, {this.x0 + k, this.z0 - 1}, {this.x0 + k, this.z0 + 16}
                    };

                    for (int[] e : edge) {
                        if (this.level.hasChunk(e[0] >> 4, e[1] >> 4)) {
                            for (int y = this.lowY - 1; y <= this.highY + 1; y++) {
                                m.set(e[0], y, e[1]);
                                if (joins(this.level.getBlockState(m))) {
                                    this.join(m.immutable());
                                }
                            }
                        }
                    }
                }
            }

            for (Object[] c : this.containers) {
                BlockPos p = (BlockPos)c[0];
                this.level.setBlock(p, (BlockState)c[1], 2);
                ResourceKey<LootTable> loot = (ResourceKey<LootTable>)c[2];
                if (loot != null && this.level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity box) {
                    box.setLootTable(loot, OuterIslands.hash(this.level.getSeed(), p.getX() * 31L + p.getY(), p.getZ()));
                }
            }
        }

        private void join(BlockPos p) {
            BlockState s = Block.updateFromNeighbourShapes(this.level.getBlockState(p), this.level, p);
            this.level.setBlock(p, s, 18);
        }
    }
}
