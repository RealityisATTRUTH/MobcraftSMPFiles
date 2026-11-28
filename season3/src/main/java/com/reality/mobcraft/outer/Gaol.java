package com.reality.mobcraft.outer;

import com.reality.mobcraft.MobCraft;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

final class Gaol {
    static final ResourceKey<LootTable> CELL_LOOT = ResourceKey.create(Registries.LOOT_TABLE, MobCraft.id("chests/gaol_cell"));
    static final ResourceKey<LootTable> TREASURE_LOOT = ResourceKey.create(Registries.LOOT_TABLE, MobCraft.id("chests/gaol_treasure"));
    static final int DECK_DROP = 15;
    private static final int SHIP_DROP = 46;
    private static final int SIDE_X = 15;
    private static final int SIDE_Z = 2;
    private static final Gaol.Section[] MAIN = new Gaol.Section[]{
        new Gaol.Section(6, 7, Gaol.Kind.GUARD),
        new Gaol.Section(5, 6, Gaol.Kind.CELLS),
        new Gaol.Section(4, 6, Gaol.Kind.WARDEN),
        new Gaol.Section(3, 5, Gaol.Kind.STORES)
    };
    private static final Gaol.Section[] SIDE = new Gaol.Section[]{
        new Gaol.Section(4, 7, Gaol.Kind.CELLS), new Gaol.Section(3, 6, Gaol.Kind.CELLS), new Gaol.Section(2, 5, Gaol.Kind.SOLITARY)
    };
    private final OuterIslands.Put put;
    private final Random r;
    private final int X;
    private final int Z;
    private final int T;
    private final int DT;
    private final BlockState brick = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private final BlockState trim = OuterBlocks.GLOAM_BRICKS.defaultBlockState();
    private final BlockState base = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private final BlockState air = Blocks.AIR.defaultBlockState();
    private final BlockState bars = Blocks.IRON_BARS.defaultBlockState();
    private final BlockState pane = OuterIslands.vanilla("purple_stained_glass_pane", Blocks.IRON_BARS.defaultBlockState());
    private final BlockState chain = OuterIslands.chainBlock();
    private final BlockState lamp = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private final BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);

    private Gaol(OuterIslands.Put put, OuterIslands.Island is) {
        this.put = put;
        this.r = new Random(is.seed() ^ 27137L);
        this.X = is.x();
        this.Z = is.z();
        this.T = is.y();
        this.DT = this.T - 15;
    }

    static void build(OuterIslands.Put put, OuterIslands.Island is) {
        if (is.x() + 26 >= put.x0 && is.x() - 26 <= put.x0 + 15 && is.z() + 14 >= put.z0 && is.z() - 14 <= put.z0 + 15) {
            put.structure = true;
            new Gaol(put, is).build(is);
        }
    }

    private void set(int dx, int y, int dz, BlockState s) {
        this.put.set(this.X + dx, y, this.Z + dz, s);
    }

    private void container(int dx, int y, int dz, BlockState s, ResourceKey<LootTable> loot) {
        this.put.container(this.X + dx, y, this.Z + dz, s, loot);
    }

    private BlockState chest(Direction facing) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
    }

    private void build(OuterIslands.Island is) {
        this.gatehouse();
        this.deck(is);
        int mainBottom = this.tower(
            0,
            0,
            MAIN,
            new Direction[][]{
                {Direction.NORTH, Direction.SOUTH},
                {Direction.NORTH, Direction.SOUTH},
                this.pick(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST),
                this.pick(Direction.NORTH, Direction.EAST, Direction.WEST)
            }
        );
        this.tower(
            -15, 2, SIDE, new Direction[][]{{Direction.WEST, this.r.nextBoolean() ? Direction.NORTH : Direction.SOUTH}, {Direction.WEST}, {Direction.WEST}}
        );
        this.tower(
            15, -2, SIDE, new Direction[][]{{Direction.EAST, this.r.nextBoolean() ? Direction.NORTH : Direction.SOUTH}, {Direction.EAST}, {Direction.EAST}}
        );
        int f0 = this.DT - 1 - MAIN[0].h;
        int f1 = f0 - MAIN[1].h;
        this.bridge(-15 + SIDE[0].w + 2, -MAIN[0].w - 2, 2, f0);
        this.bridge(MAIN[0].w + 2, 15 - SIDE[0].w - 2, -2, f0);
        this.bridge(-15 + SIDE[1].w + 2, -MAIN[1].w - 2, 2, f1);
        this.bridge(MAIN[1].w + 2, 15 - SIDE[1].w - 2, -2, f1);
        this.ship(mainBottom);
    }

    private Direction[] pick(Direction... from) {
        Direction a = from[this.r.nextInt(from.length)];
        Direction b = from[this.r.nextInt(from.length)];
        return a == b ? new Direction[]{a} : new Direction[]{a, b};
    }

    private void gatehouse() {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (!(Math.hypot(dx, dz) > 5.5)) {
                    for (int y = this.T + 1; y <= this.T + 8; y++) {
                        this.set(dx, y, dz, this.air);
                    }
                }
            }
        }

        for (int dx = -3; dx <= 3; dx++) {
            for (int dzx = -3; dzx <= 3; dzx++) {
                int ring = Math.max(Math.abs(dx), Math.abs(dzx));
                this.set(dx, this.T, dzx, this.brick);

                for (int y = this.T + 1; y <= this.T + 5; y++) {
                    if (ring >= 3) {
                        boolean corner = Math.abs(dx) == 3 && Math.abs(dzx) == 3;
                        this.set(dx, y, dzx, !corner && y != this.T + 5 ? this.brick : this.trim);
                    }
                }
            }
        }

        for (int dx = -4; dx <= 4; dx++) {
            for (int dzx = -4; dzx <= 4; dzx++) {
                this.set(dx, this.T + 6, dzx, this.trim);
                if (Math.max(Math.abs(dx), Math.abs(dzx)) == 4 && (dx + dzx) % 2 == 0) {
                    this.set(dx, this.T + 7, dzx, this.brick);
                }
            }
        }

        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                this.set(4 * sx, this.T + 8, 4 * sz, OuterBlocks.THORN_BUD.defaultBlockState());
            }
        }

        for (Direction d : Plane.HORIZONTAL) {
            for (int yx = this.T + 1; yx <= this.T + 2; yx++) {
                this.set(d.getStepX() * 3, yx, d.getStepZ() * 3, this.air);
            }

            int ax = d.getStepZ();
            int az = -d.getStepX();

            for (int k = -2; k <= 2; k += 4) {
                this.set(d.getStepX() * 3 + ax * k, this.T + 3, d.getStepZ() * 3 + az * k, this.pane);
            }
        }

        this.set(2, this.T + 5, 2, this.lamp);
        this.set(-2, this.T + 5, -2, this.lamp);

        for (int yx = this.DT + 3; yx <= this.T - 1; yx++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dzxx = -1; dzxx <= 1; dzxx++) {
                    if (dx != 0 || dzxx != 0) {
                        this.set(dx, yx, dzxx, this.brick);
                    }
                }
            }
        }

        for (int yx = this.DT + 1; yx <= this.DT + 2; yx++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dzxxx = -1; dzxxx <= 1; dzxxx++) {
                    if (dx != 0 || dzxxx != 0) {
                        this.set(dx, yx, dzxxx, this.air);
                    }
                }
            }
        }

        for (int yx = this.DT - 1; yx <= this.T + 1; yx++) {
            this.set(0, yx, 1, this.brick);
        }

        for (int yx = this.DT + 1; yx <= this.T + 1; yx++) {
            this.set(0, yx, 0, this.ladder);
        }
    }

    private static boolean pad(int dx, int dz, int cx, int cz, int half, int cut) {
        int ax = Math.abs(dx - cx);
        int az = Math.abs(dz - cz);
        return ax <= half && az <= half && ax + az <= cut;
    }

    private static boolean onDeck(int dx, int dz) {
        return pad(dx, dz, 0, 0, 10, 17) || pad(dx, dz, -15, 2, 8, 13) || pad(dx, dz, 15, -2, 8, 13);
    }

    private void deck(OuterIslands.Island is) {
        for (int dx = -24; dx <= 24; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                if (onDeck(dx, dz)) {
                    boolean edge = !onDeck(dx + 1, dz) || !onDeck(dx - 1, dz) || !onDeck(dx, dz + 1) || !onDeck(dx, dz - 1);
                    this.set(dx, this.DT - 1, dz, this.base);
                    this.set(dx, this.DT, dz, edge ? this.trim : this.brick);

                    for (int y = this.DT + 1; y <= this.DT + 3; y++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) > 1) {
                            this.set(dx, y, dz, y == this.DT + 1 && edge ? this.bars : this.air);
                        }
                    }
                }
            }
        }

        int[][] chains = new int[][]{{-7, -7}, {7, -7}, {-7, 7}, {7, 7}, {-12, 0}, {12, 0}};

        for (int[] c : chains) {
            int top = OuterIslands.top(is, this.X + c[0], this.Z + c[1]);
            if (top != Integer.MIN_VALUE) {
                int under = top - OuterIslands.depth(is, this.X + c[0], this.Z + c[1]) - 1;
                this.set(c[0], this.DT + 1, c[1], this.trim);

                for (int yx = this.DT + 2; yx <= under; yx++) {
                    this.set(c[0], yx, c[1], this.chain);
                }
            }
        }
    }

    private int tower(int cx, int cz, Gaol.Section[] sections, Direction[][] cages) {
        int ceiling = this.DT - 1;

        for (int i = 0; i < sections.length; i++) {
            Gaol.Section s = sections[i];
            int floor = ceiling - s.h;
            this.section(cx, cz, ceiling, s);

            for (Direction d : cages[i]) {
                this.cage(cx, cz, floor, ceiling, s.w, d);
            }

            ceiling = floor;
        }

        Gaol.Section last = sections[sections.length - 1];
        this.crown(cx, cz, ceiling, last.w);

        for (int y = ceiling + 1; y <= this.DT - 1; y++) {
            this.set(cx, y, cz + 1, this.brick);
        }

        for (int y = ceiling + 1; y <= this.DT; y++) {
            this.set(cx, y, cz, this.ladder);
        }

        return ceiling;
    }

    private void section(int cx, int cz, int ceiling, Gaol.Section s) {
        int w = s.w;
        int floor = ceiling - s.h;

        for (int dx = -w - 2; dx <= w + 2; dx++) {
            for (int dz = -w - 2; dz <= w + 2; dz++) {
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                this.set(cx + dx, floor, cz + dz, ring < w ? this.brick : this.trim);

                for (int y = floor + 1; y < ceiling; y++) {
                    BlockState b;
                    if (ring < w) {
                        b = this.air;
                    } else if (ring == w) {
                        b = (Math.abs(dx) != w || Math.abs(dz) != w) && y != ceiling - 1 ? this.brick : this.trim;
                    } else {
                        b = ring == w + 2 && y == floor + 1 ? this.bars : this.air;
                    }

                    this.set(cx + dx, y, cz + dz, b);
                }
            }
        }

        boolean cells = s.kind == Gaol.Kind.CELLS;

        for (Direction d : Plane.HORIZONTAL) {
            int fx = d.getStepX();
            int fz = d.getStepZ();
            int ax = fz;
            int az = -fx;
            if (!cells || d.getAxis() == Axis.X) {
                for (int y = floor + 1; y <= floor + 2; y++) {
                    this.set(cx + fx * w, y, cz + fz * w, this.air);
                }
            }

            if (floor + 3 < ceiling - 1) {
                for (int k = -1; k <= 1; k += 2) {
                    int off = Math.max(1, w / 2) * k;

                    for (int y = floor + 2; y <= floor + 3; y++) {
                        this.set(cx + fx * w + ax * off, y, cz + fz * w + az * off, this.pane);
                    }
                }
            }
        }

        switch (s.kind) {
            case GUARD:
                this.guardHall(cx, cz, floor, ceiling, w);
                break;
            case CELLS:
                this.cellBlock(cx, cz, floor, ceiling, w);
                break;
            case WARDEN:
                this.wardensOffice(cx, cz, floor, ceiling);
                break;
            case STORES:
                this.stores(cx, cz, floor, w);
                break;
            case SOLITARY:
                this.solitary(cx, cz, floor);
        }
    }

    private void guardHall(int cx, int cz, int floor, int ceiling, int w) {
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int y = floor + 1; y < ceiling; y++) {
                    this.set(cx + 4 * sx, y, cz + 4 * sz, Blocks.CRYING_OBSIDIAN.defaultBlockState());
                }
            }
        }

        BlockState slab = Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState();

        for (int k = 1; k <= 3; k++) {
            this.set(cx - k, floor + 1, cz - 3, slab);
            this.set(cx + k, floor + 1, cz + 3, slab);
        }

        this.set(cx + 3, ceiling - 1, cz - 1, this.lamp);
        this.set(cx - 3, ceiling - 1, cz + 1, this.lamp);
        this.set(cx + 5, floor + 1, cz - 5, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        if (this.r.nextFloat() < 0.6F) {
            this.container(cx - 5, floor + 1, cz + 5, this.chest(Direction.EAST), CELL_LOOT);
        }
    }

    private void cellBlock(int cx, int cz, int floor, int ceiling, int w) {
        int hc = w >= 5 ? 1 : 0;

        for (int dx = -(w - 1); dx <= w - 1; dx++) {
            boolean wall = (dx + w - 1) % 3 == 2;

            for (int sgn = -1; sgn <= 1; sgn += 2) {
                for (int y = floor + 1; y < ceiling; y++) {
                    this.set(cx + dx, y, cz + sgn * (hc + 1), wall ? this.brick : this.bars);

                    for (int z = hc + 2; z <= w - 1; z++) {
                        this.set(cx + dx, y, cz + sgn * z, wall ? this.brick : this.air);
                    }
                }
            }
        }

        for (int s = -(w - 1); s <= w - 1; s += 3) {
            int e = Math.min(s + 1, w - 1);

            for (int sgn = -1; sgn <= 1; sgn += 2) {
                int gap = s == 0 && sgn * (hc + 1) == 1 ? e : s;

                for (int y = floor + 1; y <= floor + 2; y++) {
                    this.set(cx + gap, y, cz + sgn * (hc + 1), this.air);
                }

                int back = cz + sgn * (w - 1);
                float roll = this.r.nextFloat();
                if (roll < 0.12F) {
                    this.container(cx + e, floor + 1, back, this.chest(sgn > 0 ? Direction.NORTH : Direction.SOUTH), CELL_LOOT);
                } else if (roll < 0.55F) {
                    this.set(cx + e, floor + 1, back, Blocks.SOUL_LANTERN.defaultBlockState());
                } else if (roll < 0.8F) {
                    this.set(cx + e, floor + 1, back, Blocks.BONE_BLOCK.defaultBlockState());
                }

                if (this.r.nextFloat() < 0.35F) {
                    this.set(cx + s, ceiling - 1, back, this.chain);
                }
            }
        }

        this.set(cx - (w - 1), ceiling - 1, cz, this.lamp);
        this.set(cx + (w - 1), ceiling - 1, cz, this.lamp);
    }

    private void wardensOffice(int cx, int cz, int floor, int ceiling) {
        BlockState carpet = OuterIslands.vanilla("purple_carpet", Blocks.AIR.defaultBlockState());

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx != 0 || dz != 0 && dz != 1) {
                    this.set(cx + dx, floor + 1, cz + dz, carpet);
                }
            }
        }

        for (int dzx = -3; dzx <= 3; dzx++) {
            if (dzx != 0) {
                for (int y = floor + 1; y <= floor + 3; y++) {
                    this.set(cx - 3, y, cz + dzx, Blocks.BOOKSHELF.defaultBlockState());
                }
            }
        }

        for (int dzxx = -1; dzxx <= 1; dzxx++) {
            this.set(cx + 2, floor + 1, cz + dzxx, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        }

        this.set(cx + 3, floor + 1, cz - 2, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST));
        this.container(cx + 3, floor + 1, cz + 3, this.chest(Direction.WEST), CELL_LOOT);
        this.set(cx - 2, ceiling - 1, cz - 2, this.lamp);
        this.set(cx + 2, ceiling - 1, cz + 2, this.lamp);
    }

    private void stores(int cx, int cz, int floor, int w) {
        int lucky = this.r.nextInt(4);
        int k = 0;
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);

        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int x = cx + sx * (w - 1);
                int z = cz + sz * (w - 1);
                this.container(x, floor + 1, z, barrel, k++ == lucky ? CELL_LOOT : null);
                if (this.r.nextBoolean()) {
                    this.set(x, floor + 2, z, barrel);
                }
            }
        }
    }

    private void solitary(int cx, int cz, int floor) {
        if (this.r.nextFloat() < 0.5F) {
            this.container(cx - 1, floor + 1, cz - 1, this.chest(Direction.EAST), CELL_LOOT);
        } else {
            this.set(cx - 1, floor + 1, cz - 1, Blocks.SOUL_LANTERN.defaultBlockState());
        }

        this.set(cx + 1, floor + 1, cz - 1, Blocks.BONE_BLOCK.defaultBlockState());
        this.set(cx + 1, floor + 4, cz + 1, this.chain);
        this.set(cx + 1, floor + 3, cz + 1, this.chain);
    }

    private void cage(int cx, int cz, int floor, int ceiling, int w, Direction d) {
        int fx = d.getStepX();
        int fz = d.getStepZ();
        int px = cx + fx * (w + 4);
        int pz = cz + fz * (w + 4);
        this.set(cx + fx * (w + 2), floor + 1, cz + fz * (w + 2), this.air);
        this.set(cx + fx * (w + 3), ceiling, cz + fz * (w + 3), this.trim);
        this.set(px, ceiling, pz, this.trim);

        for (int y = floor + 4; y < ceiling; y++) {
            this.set(px, y, pz, this.chain);
        }

        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                this.set(px + a, floor, pz + b, this.base);
                this.set(px + a, floor + 3, pz + b, a == 0 && b == 0 ? this.trim : this.base);

                for (int y = floor + 1; y <= floor + 2; y++) {
                    this.set(px + a, y, pz + b, a == 0 && b == 0 ? this.air : this.bars);
                }
            }
        }

        for (int y = floor + 1; y <= floor + 2; y++) {
            this.set(px - fx, y, pz - fz, this.air);
        }

        if (this.r.nextFloat() < 0.3F) {
            this.container(px, floor + 1, pz, this.chest(d.getOpposite()), CELL_LOOT);
        } else {
            this.set(px, floor + 1, pz, this.r.nextBoolean() ? Blocks.SOUL_LANTERN.defaultBlockState() : Blocks.BONE_BLOCK.defaultBlockState());
        }
    }

    private void bridge(int x1, int x2, int bz, int y) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int dz = -2; dz <= 2; dz++) {
                this.set(x, y, bz + dz, this.trim);
                boolean side = Math.abs(dz) == 2;
                this.set(x, y + 1, bz + dz, side ? this.bars : this.air);
                if (!side) {
                    for (int k = 2; k <= 3; k++) {
                        this.set(x, y + k, bz + dz, this.air);
                    }
                }
            }
        }
    }

    private void crown(int cx, int cz, int bottom, int w) {
        BlockState tip = Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN);

        for (int sx = -1; sx <= 1; sx++) {
            for (int sz = -1; sz <= 1; sz++) {
                if (sx != 0 || sz != 0) {
                    int len = sx != 0 && sz != 0 ? 1 : 2;

                    for (int k = 1; k <= len; k++) {
                        this.set(cx + sx * w, bottom - k, cz + sz * w, this.trim);
                    }

                    this.set(cx + sx * w, bottom - len - 1, cz + sz * w, tip);
                }
            }
        }

        this.set(cx, bottom - 1, cz, this.lamp);
    }

    private static int beam(int x) {
        if (x >= 0) {
            return x <= 6 ? 4 : (x <= 8 ? 3 : (x == 9 ? 2 : (x <= 11 ? 1 : -1)));
        } else {
            return x >= -9 ? 4 : (x >= -11 ? 3 : -1);
        }
    }

    private void ship(int mainBottom) {
        int d = this.DT - 46;
        BlockState planks = OuterBlocks.THORNWOOD_PLANKS.defaultBlockState();
        BlockState log = OuterBlocks.THORNWOOD_LOG.defaultBlockState();
        BlockState logX = log.setValue(RotatedPillarBlock.AXIS, Axis.X);
        BlockState logZ = log.setValue(RotatedPillarBlock.AXIS, Axis.Z);
        BlockState glow = Blocks.CRYING_OBSIDIAN.defaultBlockState();

        for (int x = -11; x <= 11; x++) {
            int hw = beam(x);
            int deck = d + (x >= 7 ? 1 : 0);
            int lowest = d - 4 + (Math.abs(x) >= 10 ? 2 : (Math.abs(x) >= 9 ? 1 : 0));

            for (int y = lowest; y <= deck; y++) {
                int w = y >= d - 1 ? hw : hw - (d - 1 - y);

                for (int z = -hw; z <= hw; z++) {
                    if (Math.abs(z) > w) {
                        this.set(x, y, z, this.air);
                    } else {
                        this.set(x, y, z, planks);
                    }
                }
            }

            for (int zx = -hw; zx <= hw; zx++) {
                for (int y = deck + 1; y <= deck + 4; y++) {
                    this.set(x, y, zx, y != deck + 1 || Math.abs(zx) != hw && x != 11 ? this.air : this.trim);
                }
            }

            if (x % 3 == 0 && Math.abs(x) <= 6) {
                for (int s = -1; s <= 1; s += 2) {
                    this.set(x, d - 1, s * hw, this.pane);
                    this.set(x, d - 1, s * (hw - 1), glow);
                }
            }

            if (Math.abs(x) <= 8) {
                this.set(x, d - 5, 0, logX);
            }
        }

        for (int x = -11; x <= -6; x++) {
            for (int zx = -3; zx <= 3; zx++) {
                boolean wall = x == -11 || x == -6 || Math.abs(zx) == 3;
                boolean corner = (x == -11 || x == -6) && Math.abs(zx) == 3;

                for (int y = d + 1; y <= d + 4; y++) {
                    this.set(x, y, zx, corner ? log : (wall ? (y == d + 4 ? this.trim : planks) : this.air));
                }

                this.set(x, d + 5, zx, wall ? this.trim : planks);
            }
        }

        for (int y = d + 1; y <= d + 2; y++) {
            this.set(-6, y, 0, this.air);
        }

        for (int y = d + 2; y <= d + 3; y++) {
            for (int zx = -2; zx <= 2; zx += 2) {
                this.set(-11, y, zx, this.pane);
            }

            for (int s = -1; s <= 1; s += 2) {
                this.set(-8, y, s * 3, this.pane);
                this.set(-10, y, s * 3, this.pane);
            }
        }

        BlockState carpet = OuterIslands.vanilla("purple_carpet", this.air);

        for (int x = -9; x <= -7; x++) {
            for (int zx = -1; zx <= 1; zx++) {
                this.set(x, d + 1, zx, carpet);
            }
        }

        this.set(-10, d + 1, -2, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST));
        this.set(-10, d + 1, 2, Blocks.BOOKSHELF.defaultBlockState());
        this.set(-10, d + 2, 2, Blocks.BOOKSHELF.defaultBlockState());
        this.set(-8, d + 4, 0, this.lamp);
        this.container(-10, d + 1, 0, this.chest(Direction.EAST), TREASURE_LOOT);

        for (int s = -1; s <= 1; s += 2) {
            this.set(-11, d + 6, s * 3, Blocks.SOUL_LANTERN.defaultBlockState());
        }

        for (int y = d + 1; y <= d + 16; y++) {
            this.set(1, y, 0, log);
        }

        for (int zx = -4; zx <= 4; zx++) {
            if (zx != 0) {
                this.set(1, d + 14, zx, logZ);

                for (int y = d + 10; y <= d + 13; y++) {
                    this.set(1, y, zx, OuterBlocks.bramble());
                }

                if (Math.abs(zx) <= 3) {
                    this.set(1, d + 9, zx, logZ);

                    for (int y = d + 5; y <= d + 8; y++) {
                        this.set(1, y, zx, OuterBlocks.bramble());
                    }
                }
            }
        }

        for (int s = -1; s <= 1; s += 2) {
            this.set(1, d + 15, s * 4, OuterBlocks.THORN_BUD.defaultBlockState());
        }

        for (int x = 0; x <= 2; x++) {
            for (int zxx = -1; zxx <= 1; zxx++) {
                if (x != 1 || zxx != 0) {
                    this.set(x, d + 16, zxx, this.trim);
                }
            }
        }

        this.set(1, d + 17, 0, Blocks.SOUL_LANTERN.defaultBlockState());

        for (int x = 12; x <= 16; x++) {
            this.set(x, d + 2, 0, logX);
        }

        this.set(15, d + 1, 0, this.chain);
        this.set(15, d, 0, this.chain);

        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                this.set(15 + a, d - 1, b, a == 0 && b == 0 ? this.trim : this.base);
                this.set(15 + a, d - 4, b, this.base);

                for (int y = d - 3; y <= d - 2; y++) {
                    this.set(15 + a, y, b, a == 0 && b == 0 ? this.air : this.bars);
                }
            }
        }

        this.set(15, d - 3, 0, Blocks.SOUL_LANTERN.defaultBlockState());

        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int y = d + 2; y < mainBottom; y++) {
                    this.set(4 * sx, y, 4 * sz, this.chain);
                }
            }
        }

        for (int y = d + 1; y < mainBottom; y++) {
            this.set(0, y, 5, this.brick);
        }

        for (int y = d + 1; y <= mainBottom; y++) {
            this.set(0, y, 4, this.ladder);
        }
    }

    static BlockPos spot(OuterIslands.Island is, RandomSource rnd) {
        int dt = is.y() - 15;
        int f0 = dt - 1 - MAIN[0].h;
        int f1 = f0 - MAIN[1].h;
        int f2 = f1 - MAIN[2].h;

        return switch (rnd.nextInt(5)) {
            case 0 -> new BlockPos(is.x() + rnd.nextInt(7) - 3, f0 + 1, is.z() + rnd.nextInt(7) - 3);
            case 1 -> new BlockPos(is.x() + rnd.nextInt(9) - 4, f1 + 1, is.z() + rnd.nextInt(3) - 1);
            case 2 -> new BlockPos(is.x() + rnd.nextInt(5) - 2, f2 + 1, is.z() + rnd.nextInt(5) - 2);
            case 3 -> new BlockPos(is.x() + (rnd.nextBoolean() ? 1 : -1) * (15 + rnd.nextInt(5) - 2), f0 + 1, is.z() + (rnd.nextBoolean() ? 2 : -2));
            default -> new BlockPos(is.x() + rnd.nextInt(17) - 8, dt + 1, is.z() + rnd.nextInt(17) - 8);
        };
    }

    private static enum Kind {
        GUARD,
        CELLS,
        WARDEN,
        STORES,
        SOLITARY;
    }

    private record Section(int w, int h, Gaol.Kind kind) {
    }
}
