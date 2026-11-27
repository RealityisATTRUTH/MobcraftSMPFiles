package com.reality.mobcraft.boss;

import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.item.Gloamite;
import com.reality.mobcraft.outer.Outer;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CourtPortal {
    private static final ResourceKey<Block> BLOCK_KEY = ResourceKey.create(Registries.BLOCK, MobCraft.id("gloamite_block"));
    public static final Block GLOAMITE_BLOCK = Registry.register(
        BuiltInRegistries.BLOCK,
        BLOCK_KEY,
        new Block(
            Properties.of()
                .setId(BLOCK_KEY)
                .mapColor(MapColor.COLOR_PURPLE)
                .requiresCorrectToolForDrops()
                .strength(50.0F, 1200.0F)
                .sound(SoundType.NETHERITE_BLOCK)
        )
    );
    private static final ResourceKey<Item> BLOCK_ITEM_KEY = ResourceKey.create(Registries.ITEM, MobCraft.id("gloamite_block"));
    public static final Item GLOAMITE_BLOCK_ITEM = Registry.register(
        BuiltInRegistries.ITEM,
        BLOCK_ITEM_KEY,
        new BlockItem(GLOAMITE_BLOCK, new net.minecraft.world.item.Item.Properties().setId(BLOCK_ITEM_KEY).rarity(Rarity.EPIC).useBlockDescriptionPrefix())
    );
    private static final ResourceKey<Block> PORTAL_KEY = ResourceKey.create(Registries.BLOCK, MobCraft.id("gloamite_portal"));
    public static final Block PORTAL = Registry.register(
        BuiltInRegistries.BLOCK,
        PORTAL_KEY,
        new CourtPortal.PortalBlock(
            Properties.of()
                .setId(PORTAL_KEY)
                .mapColor(MapColor.COLOR_PURPLE)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .strength(-1.0F, 3600000.0F)
                .lightLevel(s -> 12)
                .sound(SoundType.GLASS)
        )
    );
    private static final int MAX = 21;
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    private CourtPortal() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack held = player.getItemInHand(hand);
            if (!held.is(Gloamite.GLOAMITE) || !level.getBlockState(hit.getBlockPos()).is(GLOAMITE_BLOCK)) {
                return InteractionResult.PASS;
            } else if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            } else {
                BlockPos start = hit.getBlockPos().relative(hit.getDirection());
                if (!light((ServerLevel)level, start)) {
                    return InteractionResult.PASS;
                } else {
                    if (!player.isCreative()) {
                        held.shrink(1);
                    }

                    return InteractionResult.SUCCESS;
                }
            }
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
            if (state.is(GLOAMITE_BLOCK) || state.is(PORTAL)) {
                close(level, pos);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(CourtPortal::tick);
    }

    static boolean light(ServerLevel level, BlockPos start) {
        for (Axis axis : new Axis[]{Axis.X, Axis.Z}) {
            Set<BlockPos> inside = frame(level, start, axis);
            if (inside != null) {
                BlockState portal = PORTAL.defaultBlockState().setValue(CourtPortal.PortalBlock.AXIS, axis);

                for (BlockPos p : inside) {
                    level.setBlock(p, portal, 18);
                }

                level.playSound(null, start, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 1.0F, 1.3F);

                for (BlockPos p : inside) {
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
                }

                return true;
            }
        }

        return false;
    }

    private static Set<BlockPos> frame(BlockGetter level, BlockPos start, Axis axis) {
        if (!empty(level.getBlockState(start))) {
            return null;
        } else {
            Direction right = axis == Axis.X ? Direction.EAST : Direction.SOUTH;
            BlockPos p = start;

            for (int i = 0; i < 21 && empty(level.getBlockState(p.below())); i++) {
                p = p.below();
            }

            if (!level.getBlockState(p.below()).is(GLOAMITE_BLOCK)) {
                return null;
            } else {
                for (int i = 0; i < 21 && empty(level.getBlockState(p.relative(right.getOpposite()))); i++) {
                    p = p.relative(right.getOpposite());
                }

                if (!level.getBlockState(p.relative(right.getOpposite())).is(GLOAMITE_BLOCK)) {
                    return null;
                } else {
                    BlockPos corner = p;

                    int width;
                    for (width = 0; width < 21 && empty(level.getBlockState(corner.relative(right, width))); width++) {
                        if (!level.getBlockState(corner.relative(right, width).below()).is(GLOAMITE_BLOCK)) {
                            return null;
                        }
                    }

                    if (width >= 2 && width < 21 && level.getBlockState(corner.relative(right, width)).is(GLOAMITE_BLOCK)) {
                        int height;
                        label102:
                        for (height = 0; height < 21; height++) {
                            BlockPos row = corner.above(height);
                            if (!level.getBlockState(row.relative(right.getOpposite())).is(GLOAMITE_BLOCK)
                                || !level.getBlockState(row.relative(right, width)).is(GLOAMITE_BLOCK)) {
                                break;
                            }

                            for (int x = 0; x < width; x++) {
                                if (!empty(level.getBlockState(row.relative(right, x)))) {
                                    break label102;
                                }
                            }
                        }

                        if (height >= 3 && height < 21) {
                            for (int xx = 0; xx < width; xx++) {
                                if (!level.getBlockState(corner.relative(right, xx).above(height)).is(GLOAMITE_BLOCK)) {
                                    return null;
                                }
                            }

                            Set<BlockPos> inside = new HashSet<>();

                            for (int y = 0; y < height; y++) {
                                for (int xxx = 0; xxx < width; xxx++) {
                                    inside.add(corner.relative(right, xxx).above(y).immutable());
                                }
                            }

                            return inside;
                        } else {
                            return null;
                        }
                    } else {
                        return null;
                    }
                }
            }
        }
    }

    private static boolean empty(BlockState s) {
        return s.isAir() || s.is(PORTAL);
    }

    private static void close(Level level, BlockPos pos) {
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        todo.add(pos);

        while (!todo.isEmpty() && seen.size() < 600) {
            BlockPos p = todo.poll();

            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (seen.add(q) && level.getBlockState(q).is(PORTAL)) {
                    level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
                    todo.add(q);
                }
            }
        }
    }

    static void buildFrame(ServerLevel level, BlockPos corner) {
        BlockState frame = GLOAMITE_BLOCK.defaultBlockState();

        for (int x = -1; x <= 2; x++) {
            level.setBlock(corner.offset(x, -1, 0), frame, 2);
            level.setBlock(corner.offset(x, 3, 0), frame, 2);
        }

        for (int y = 0; y < 3; y++) {
            level.setBlock(corner.offset(-1, y, 0), frame, 2);
            level.setBlock(corner.offset(2, y, 0), frame, 2);

            for (int x = 0; x < 2; x++) {
                level.setBlock(corner.offset(x, y, 0), PORTAL.defaultBlockState().setValue(CourtPortal.PortalBlock.AXIS, Axis.X), 18);
            }
        }
    }

    private static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isSpectator() && !p.isPassenger()) {
                Level level = p.level();
                if (level.getBlockState(p.blockPosition()).is(PORTAL) || level.getBlockState(p.blockPosition().above()).is(PORTAL)) {
                    Long last = COOLDOWN.get(p.getUUID());
                    if (last != null && now - last < 60L) {
                        COOLDOWN.put(p.getUUID(), now);
                    } else {
                        COOLDOWN.put(p.getUUID(), now);
                        if (Court.isCourt(level)) {
                            if (Court.atGateway(p)) {
                                Outer.enter(p);
                            } else {
                                Court.leave(p);
                            }
                        } else if (Outer.isOuter(level)) {
                            Court.fromOuter(p);
                        } else {
                            Court.enter(p);
                        }
                    }
                }
            }
        }
    }

    public static final class PortalBlock extends Block {
        public static final EnumProperty<Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
        private static final VoxelShape X_SHAPE = Block.box(0.0, 0.0, 6.0, 16.0, 16.0, 10.0);
        private static final VoxelShape Z_SHAPE = Block.box(6.0, 0.0, 0.0, 10.0, 16.0, 16.0);

        PortalBlock(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Axis.X));
        }

        @Override
        protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
            builder.add(AXIS);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return state.getValue(AXIS) == Axis.X ? X_SHAPE : Z_SHAPE;
        }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.empty();
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(3) == 0) {
                level.addParticle(
                    ParticleTypes.REVERSE_PORTAL,
                    pos.getX() + random.nextDouble(),
                    pos.getY() + random.nextDouble(),
                    pos.getZ() + random.nextDouble(),
                    0.0,
                    0.04,
                    0.0
                );
            }
        }
    }
}
