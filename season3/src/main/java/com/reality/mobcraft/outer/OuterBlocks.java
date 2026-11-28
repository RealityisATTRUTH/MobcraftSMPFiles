package com.reality.mobcraft.outer;

import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.compat.Leaves;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class OuterBlocks {
    public static final List<Item> ITEMS = new ArrayList<>();
    public static final Block THORNMOSS = block(
        "thornmoss",
        Block::new,
        Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.NYLIUM).lightLevel(s -> 3)
    );
    public static final Block GLOAM_TURF = block(
        "gloam_turf",
        Block::new,
        Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.NYLIUM).lightLevel(s -> 3)
    );
    public static final Block THORNWOOD_LOG = block(
        "thornwood_log", RotatedPillarBlock::new, Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.0F).sound(SoundType.STEM)
    );
    public static final Block THORN_BRAMBLE = block(
        "thorn_bramble",
        Leaves::create,
        Properties.of()
            .mapColor(MapColor.COLOR_PURPLE)
            .strength(0.4F)
            .sound(SoundType.WART_BLOCK)
            .noOcclusion()
            .isSuffocating(OuterBlocks::never)
            .isRedstoneConductor(OuterBlocks::never)
    );
    public static final Block THORN_BUD = block(
        "thorn_bud",
        p -> new OuterBlocks.Bud(p),
        Properties.of().mapColor(MapColor.COLOR_MAGENTA).strength(0.6F).sound(SoundType.WART_BLOCK).lightLevel(s -> 10).noOcclusion()
    );
    public static final Block THORNWOOD_PLANKS = block(
        "thornwood_planks", Block::new, Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.0F, 3.0F).sound(SoundType.STEM)
    );
    public static final Block GLOAM_BRICKS = block(
        "gloam_bricks",
        Block::new,
        Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.POLISHED_DEEPSLATE)
    );
    public static final Block GLOOMSTEEL = block(
        "gloomsteel",
        Block::new,
        Properties.of().mapColor(MapColor.COLOR_GRAY).strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> 2)
    );
    public static final Block GLOAMBLOOM = block("gloambloom", p -> new OuterBlocks.Plant(p, 5, 9), plant().lightLevel(s -> 7));
    public static final Block DUSKBLOOM = block("duskbloom", p -> new OuterBlocks.Plant(p, 5, 9), plant().lightLevel(s -> 7));
    public static final Block GLOAMBULB = block("gloambulb", p -> new OuterBlocks.Plant(p, 6, 14), plant().lightLevel(s -> 13).sound(SoundType.SHROOMLIGHT));
    public static final Item GLOAMWINGS = item(Gloamwings.create());

    private OuterBlocks() {
    }

    public static void register() {
    }

    private static boolean never(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    private static Item item(Item item) {
        ITEMS.add(item);
        return item;
    }

    private static Properties plant() {
        return Properties.of().mapColor(MapColor.COLOR_PURPLE).noCollision().instabreak().noOcclusion().sound(SoundType.GRASS);
    }

    private static Block block(String name, Function<Properties, Block> make, Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MobCraft.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, make.apply(props.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, MobCraft.id(name));
        ITEMS.add(
            Registry.register(
                BuiltInRegistries.ITEM,
                itemKey,
                new BlockItem(block, new net.minecraft.world.item.Item.Properties().setId(itemKey).useBlockDescriptionPrefix())
            )
        );
        return block;
    }

    public static BlockState bramble() {
        return THORN_BRAMBLE.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    public static boolean isGround(BlockState s) {
        return s.is(THORNMOSS) || s.is(GLOAM_TURF);
    }

    public static final class Bud extends Block {
        private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);

        Bud(Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }

    public static final class Plant extends Block {
        private final VoxelShape shape;

        Plant(Properties properties, int halfWidth, int height) {
            super(properties);
            this.shape = Block.box(8 - halfWidth, 0.0, 8 - halfWidth, 8 + halfWidth, height, 8 + halfWidth);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return this.shape;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return OuterBlocks.isGround(level.getBlockState(pos.below()));
        }
    }
}
