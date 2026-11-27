package com.reality.mobcraft.boss;

import com.reality.mobcraft.MobCraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Court {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, MobCraft.id("shattered_court"));
    public static final int ARENA_Y = 100;
    public static final int ARENA_RADIUS = 26;
    public static final BlockPos ARRIVAL = new BlockPos(0, 97, -60);
    private static final BlockPos BUILT_MARKER = new BlockPos(0, 40, 0);
    private static final BlockPos SEEDED_MARKER = new BlockPos(1, 40, 0);
    private static final BlockPos DEFEATED_MARKER = new BlockPos(2, 40, 0);
    private static final BlockPos GATEWAY = new BlockPos(0, 103, 0);
    private static final int VOID_Y = 60;
    private static final int RESPAWN_COOLDOWN = 3600;
    public static final AttachmentType<GlobalPos> RETURN = AttachmentRegistry.create(
        MobCraft.id("court_return"), builder -> builder.persistent(GlobalPos.CODEC)
    );
    private static long lastKill = -3600L;
    private static long lastRise = -1000L;
    private static final Map<UUID, Long> RESCUED = new HashMap<>();

    private Court() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Court::tick);
    }

    public static boolean isCourt(Level level) {
        return level.dimension().equals(LEVEL);
    }

    public static void enter(ServerPlayer player) {
        ServerLevel court = player.level().getServer().getLevel(LEVEL);
        if (court != null) {
            build(court);
            if (!isCourt(player.level())) {
                player.setAttached(RETURN, GlobalPos.of(player.level().dimension(), player.blockPosition()));
            }

            player.teleport(
                new TeleportTransition(court, Vec3.atBottomCenterOf(ARRIVAL).add(0.0, 0.0, 3.0), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.PLAY_PORTAL_SOUND)
            );
        }
    }

    public static void leave(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        GlobalPos back = (GlobalPos)player.getAttached(RETURN);
        ServerLevel level = back == null ? null : server.getLevel(back.dimension());
        Vec3 at;
        if (level != null && !isCourt(level)) {
            at = Vec3.atBottomCenterOf(back.pos()).add(1.5, 0.0, 0.0);
        } else {
            level = server.overworld();
            at = Vec3.atBottomCenterOf(level.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.ZERO));
        }

        player.teleport(new TeleportTransition(level, at, Vec3.ZERO, player.getYRot(), 0.0F, TeleportTransition.PLAY_PORTAL_SOUND));
    }

    private static void tick(MinecraftServer server) {
        ServerLevel court = server.getLevel(LEVEL);
        if (court != null && !court.players().isEmpty()) {
            List<Colossus> bosses = court.getEntitiesOfClass(Colossus.class, new AABB(BlockPos.ZERO).inflate(200.0));
            long now = court.getGameTime();

            for (ServerPlayer p : court.players()) {
                if (!p.isSpectator()) {
                    if (p.getY() < 60.0 && !p.isCreative()) {
                        rescue(court, p, bosses.isEmpty() ? null : bosses.get(0), now);
                    }

                    if (bosses.isEmpty() && !defeated(court) && now - lastRise > 200L && court.isPositionEntityTicking(new BlockPos(0, 100, 0))) {
                        lastRise = now;
                        bosses = List.of(rise(court));
                    }
                }
            }

            for (Colossus boss : bosses) {
                if (boss.getY() < 60.0) {
                    boss.teleportTo(0.5, 103.0, 0.5);
                }
            }
        }
    }

    private static void rescue(ServerLevel court, ServerPlayer p, Colossus boss, long now) {
        Vec3 to;
        if (boss != null) {
            RandomSource r = p.getRandom();
            double a = r.nextDouble() * (float) (Math.PI * 2);
            double d = 12.0 + r.nextDouble() * 6.0;
            to = new Vec3(Math.cos(a) * d + 0.5, 102.0, Math.sin(a) * d + 0.5);
            p.sendSystemMessage(
                Component.literal(boss.getName().getString() + " drags you back. It won't let the fight end like that.").withStyle(ChatFormatting.LIGHT_PURPLE),
                true
            );
            court.playSound(null, to.x, to.y, to.z, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.0F, 0.6F);
        } else {
            to = Vec3.atBottomCenterOf(ARRIVAL).add(0.0, 1.0, 3.0);
        }

        p.teleport(new TeleportTransition(court, to, Vec3.ZERO, p.getYRot(), p.getXRot(), TeleportTransition.DO_NOTHING));
        p.resetFallDistance();
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        court.sendParticles(ParticleTypes.REVERSE_PORTAL, to.x, to.y + 1.0, to.z, 60, 0.5, 1.0, 0.5, 0.2);
        RESCUED.put(p.getUUID(), now);
    }

    private static Colossus rise(ServerLevel court) {
        repairPillars(court);
        Colossus boss = Colossus.TYPE.create(court, EntitySpawnReason.EVENT);
        boss.snapTo(0.5, 103.0, 0.5, 180.0F, 0.0F);
        court.addFreshEntity(boss);
        court.playSound(null, 0.0, 100.0, 0.0, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 5.0F, 0.5F);
        court.playSound(null, 0.0, 100.0, 0.0, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 5.0F, 0.45F);
        court.sendParticles(ParticleTypes.REVERSE_PORTAL, 0.5, 104.0, 0.5, 300, 2.0, 4.0, 2.0, 0.3);

        for (ServerPlayer p : court.players()) {
            p.sendSystemMessage(Component.literal(boss.getName().getString() + " rises.").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
        }

        return boss;
    }

    static void killed(ServerLevel level) {
        lastKill = level.getGameTime();
        if (isCourt(level)) {
            level.setBlock(DEFEATED_MARKER, Blocks.BEDROCK.defaultBlockState(), 2);
            buildGateway(level, GATEWAY);
            level.playSound(null, GATEWAY.getX(), GATEWAY.getY(), GATEWAY.getZ(), SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 4.0F, 0.8F);

            for (ServerPlayer p : level.players()) {
                p.sendSystemMessage(Component.literal("The last chain breaks. A gateway opens on the dais.").withStyle(ChatFormatting.LIGHT_PURPLE), false);
            }
        }
    }

    public static boolean defeated(ServerLevel court) {
        return court.getBlockState(DEFEATED_MARKER).is(Blocks.BEDROCK);
    }

    public static boolean atGateway(ServerPlayer p) {
        return Math.hypot(p.getX() - 1.0, p.getZ()) < 6.0 && p.getY() > 100.0;
    }

    public static void buildGateway(ServerLevel level, BlockPos corner) {
        BlockState frame = Blocks.CRYING_OBSIDIAN.defaultBlockState();

        for (int x = -1; x <= 2; x++) {
            level.setBlock(corner.offset(x, -1, 0), frame, 2);
            level.setBlock(corner.offset(x, 3, 0), frame, 2);
        }

        for (int y = 0; y < 3; y++) {
            level.setBlock(corner.offset(-1, y, 0), frame, 2);
            level.setBlock(corner.offset(2, y, 0), frame, 2);

            for (int x = 0; x < 2; x++) {
                level.setBlock(corner.offset(x, y, 0), CourtPortal.PORTAL.defaultBlockState().setValue(CourtPortal.PortalBlock.AXIS, Axis.X), 18);
            }
        }
    }

    public static void fromOuter(ServerPlayer player) {
        ServerLevel court = player.level().getServer().getLevel(LEVEL);
        if (court != null) {
            player.teleport(
                new TeleportTransition(
                    court, new Vec3(GATEWAY.getX() + 1, GATEWAY.getY(), GATEWAY.getZ() + 3.5), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.PLAY_PORTAL_SOUND
                )
            );
        }
    }

    private static BlockState block(String id, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(id)).orElse(fallback).defaultBlockState();
    }

    public static void build(ServerLevel court) {
        if (court.getBlockState(BUILT_MARKER).is(Blocks.BEDROCK)) {
            if (!court.getBlockState(SEEDED_MARKER).is(Blocks.BEDROCK)) {
                upgrade(court);
            }
        } else {
            long seed = court.getSeed();
            RandomSource r = RandomSource.create(seed ^ 1263095367L);
            int cracks = 5 + r.nextInt(5);
            double crackTurn = r.nextDouble() * (float) (Math.PI * 2);
            BlockState chain = block("iron_chain", Blocks.IRON_BARS);
            if (chain.is(Blocks.IRON_BARS)) {
                chain = block("chain", Blocks.IRON_BARS);
            }

            island(court, r, 0, 100, 0, 26, true, 0);

            for (int x = -26; x <= 26; x++) {
                for (int z = -26; z <= 26; z++) {
                    double d = Math.hypot(x, z);
                    if (!(d > 24.5)) {
                        BlockState floor;
                        if (Math.abs(d - 9.0) < 0.7 || Math.abs(d - 17.0) < 0.7) {
                            floor = Blocks.DEEPSLATE_TILES.defaultBlockState();
                        } else if (crack(x, z, d, cracks, crackTurn)) {
                            floor = Blocks.CRYING_OBSIDIAN.defaultBlockState();
                        } else {
                            floor = r.nextInt(5) == 0 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.POLISHED_BLACKSTONE.defaultBlockState();
                        }

                        court.setBlock(new BlockPos(x, 100, z), floor, 2);
                    }
                }
            }

            disk(court, 0, 101, 0, 6.5, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            disk(court, 0, 102, 0, 3.6, Blocks.DEEPSLATE_TILES.defaultBlockState());
            court.setBlock(new BlockPos(0, 102, 0), Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);

            for (Court.Pillar p : pillars(seed)) {
                p.build(court);
            }

            for (int k = 0; k < 6; k++) {
                double a = r.nextDouble() * (float) (Math.PI * 2);
                double d = 10.0 + r.nextDouble() * 9.0;
                int x = (int)(Math.cos(a) * d);
                int zx = (int)(Math.sin(a) * d);
                boolean alongX = r.nextBoolean();

                for (int i = 0; i < 3 + r.nextInt(3); i++) {
                    court.setBlock(
                        new BlockPos(x + (alongX ? i : 0), 101, zx + (alongX ? 0 : i)),
                        (r.nextBoolean() ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState(),
                        2
                    );
                }
            }

            for (int k = 0; k < 9; k++) {
                double a = r.nextDouble() * (float) (Math.PI * 2);
                double d = 23.0 - r.nextDouble() * 3.0;
                crystal(court, r, (int)(Math.cos(a) * d), 101, (int)(Math.sin(a) * d));
            }

            island(court, r, ARRIVAL.getX(), ARRIVAL.getY() - 1, ARRIVAL.getZ(), 8, true, 3);
            CourtPortal.buildFrame(court, ARRIVAL.offset(-2, 0, -4));
            int[] stones = new int[]{-51, -44, -37, -31};
            int sway = r.nextBoolean() ? 1 : -1;

            for (int i = 0; i < stones.length; i++) {
                island(court, r, sway * (i % 2 == 0 ? -2 : 2) + r.nextInt(3) - 1, ARRIVAL.getY() - 1 + i, stones[i], 3, true, 0);
            }

            for (int[] f : outerIslands(r)) {
                island(court, r, f[0], f[1], f[2], f[3], false, 3);

                for (int c = 0; c < 4; c++) {
                    int x = f[0] + r.nextInt(f[3]) - f[3] / 2;
                    int zx = f[2] + r.nextInt(f[3]) - f[3] / 2;
                    int top = f[1] - (int)(f[3] * 0.6) - 1;
                    int len = 4 + r.nextInt(8);

                    for (int y = 0; y < len; y++) {
                        court.setBlock(new BlockPos(x, top - y, zx), chain, 2);
                    }
                }
            }

            court.setBlock(BUILT_MARKER, Blocks.BEDROCK.defaultBlockState(), 2);
            court.setBlock(SEEDED_MARKER, Blocks.BEDROCK.defaultBlockState(), 2);
        }
    }

    private static void upgrade(ServerLevel court) {
        for (int k = 0; k < 10; k++) {
            double a = k * (float) (Math.PI * 2) / 10.0F;
            int px = (int)Math.round(Math.cos(a) * 21.0);
            int pz = (int)Math.round(Math.sin(a) * 21.0);

            for (int y = 101; y <= 118; y++) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        court.setBlock(new BlockPos(px + dx, y, pz + dz), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }

        for (Court.Pillar p : pillars(court.getSeed())) {
            p.build(court);
        }

        court.setBlock(SEEDED_MARKER, Blocks.BEDROCK.defaultBlockState(), 2);
    }

    private static List<int[]> outerIslands(RandomSource r) {
        List<int[]> out = new ArrayList<>();
        int want = 6 + r.nextInt(4);

        for (int tries = 0; tries < 400 && out.size() < want; tries++) {
            double a = r.nextDouble() * (float) (Math.PI * 2);
            double d = 42.0 + r.nextDouble() * 26.0;
            int x = (int)(Math.cos(a) * d);
            int z = (int)(Math.sin(a) * d);
            int rad = 6 + r.nextInt(5);
            int y = 86 + r.nextInt(30);
            if (Math.abs(x) >= 16 + rad || z >= -20) {
                boolean clear = true;

                for (int[] o : out) {
                    if (Math.hypot(o[0] - x, o[2] - z) < o[3] + rad + 8) {
                        clear = false;
                        break;
                    }
                }

                if (clear) {
                    out.add(new int[]{x, y, z, rad});
                }
            }
        }

        return out;
    }

    static List<Court.Pillar> pillars(long seed) {
        RandomSource r = RandomSource.create(seed ^ 1346980940L);
        int count = 8 + r.nextInt(5);
        double turn = r.nextDouble() * (float) (Math.PI * 2);
        double radius = 20.0 + r.nextDouble() * 2.0;
        List<Court.Pillar> out = new ArrayList<>();

        for (int k = 0; k < count; k++) {
            double a = turn + k * (float) (Math.PI * 2) / count + (r.nextDouble() - 0.5) * 0.12;
            out.add(
                new Court.Pillar(
                    (int)Math.round(Math.cos(a) * radius), (int)Math.round(Math.sin(a) * radius), 7 + r.nextInt(10), r.nextInt(3) != 0, r.nextLong()
                )
            );
        }

        return out;
    }

    static void repairPillars(ServerLevel court) {
        for (Court.Pillar p : pillars(court.getSeed())) {
            p.repair(court);
        }
    }

    static BlockPos pillarTop(ServerLevel court, Vec3 pos, double range) {
        BlockPos best = null;
        double bestD = range;

        for (Court.Pillar p : pillars(court.getSeed())) {
            double d = p.centre().distanceTo(new Vec3(pos.x, 101.0, pos.z));
            if (!(d >= bestD)) {
                BlockPos top = p.top(court);
                if (top != null) {
                    best = top;
                    bestD = d;
                }
            }
        }

        return best;
    }

    static Vec3 nearestPillar(ServerLevel court, Vec3 pos, double range) {
        Vec3 best = null;
        double bestD = range;

        for (Court.Pillar p : pillars(court.getSeed())) {
            Vec3 c = p.centre().add(0.0, 2.0, 0.0);
            double d = c.distanceTo(pos);
            if (d < bestD) {
                best = c;
                bestD = d;
            }
        }

        return best;
    }

    private static boolean crack(int x, int z, double d, int cracks, double turn) {
        if (!(d < 4.0) && !(d > 23.0)) {
            double a = Math.atan2(z, x);

            for (int k = 0; k < cracks; k++) {
                double ca = turn + k * (float) (Math.PI * 2) / cracks + Math.sin(d * 0.35 + k) * 0.08;
                double diff = Math.abs(Mth.wrapDegrees(Math.toDegrees(a - ca)));
                if (diff * (float) (Math.PI / 180.0) * d < 0.6) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private static void disk(ServerLevel level, int cx, int y, int cz, double r, BlockState state) {
        int n = (int)Math.ceil(r);

        for (int x = -n; x <= n; x++) {
            for (int z = -n; z <= n; z++) {
                if (Math.hypot(x, z) <= r) {
                    level.setBlock(new BlockPos(cx + x, y, cz + z), state, 2);
                }
            }
        }
    }

    private static void island(ServerLevel level, RandomSource r, int cx, int cy, int cz, int radius, boolean flat, int crystals) {
        for (int x = -radius - 1; x <= radius + 1; x++) {
            for (int z = -radius - 1; z <= radius + 1; z++) {
                double d = Math.hypot(x, z) + (r.nextDouble() - 0.5) * 1.2;
                if (!(d > radius)) {
                    double t = d / radius;
                    int top = cy + (flat ? 0 : (int)Math.round(Math.sin(x * 0.7 + z * 0.4) * 0.8));
                    int depth = (int)(Math.pow(1.0 - t, 1.4) * radius * 1.3) + 2 + r.nextInt(2);

                    for (int y = top - depth; y <= top; y++) {
                        int below = top - y;
                        BlockState s;
                        if (below == 0) {
                            s = r.nextInt(14) == 0
                                ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
                                : (r.nextInt(3) == 0 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                        } else if (below < 3) {
                            s = r.nextBoolean() ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
                        } else if (y == top - depth) {
                            s = Blocks.OBSIDIAN.defaultBlockState();
                        } else {
                            s = r.nextInt(4) == 0 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
                        }

                        level.setBlock(new BlockPos(cx + x, y, cz + z), s, 2);
                    }

                    if (r.nextInt(18) == 0) {
                        level.setBlock(
                            new BlockPos(cx + x, top - depth - 1, cz + z),
                            Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN),
                            2
                        );
                    }
                }
            }
        }

        for (int k = 0; k < crystals; k++) {
            double a = r.nextDouble() * (float) (Math.PI * 2);
            double d = r.nextDouble() * radius * 0.7;
            crystal(level, r, cx + (int)(Math.cos(a) * d), cy + 1, cz + (int)(Math.sin(a) * d));
        }
    }

    private static void crystal(ServerLevel level, RandomSource r, int x, int y, int z) {
        int h = 1 + r.nextInt(3);

        for (int i = 0; i < h; i++) {
            level.setBlock(new BlockPos(x, y + i, z), Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
        }

        level.setBlock(new BlockPos(x, y + h, z), Blocks.AMETHYST_CLUSTER.defaultBlockState(), 2);
        if (r.nextBoolean()) {
            level.setBlock(new BlockPos(x + 1, y, z), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
        }
    }

    private static void pillar(ServerLevel level, RandomSource r, int cx, int y0, int cz, int h, boolean broken) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) != 2 || Math.abs(z) != 2) {
                    level.setBlock(new BlockPos(cx + x, y0, cz + z), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 2);
                }
            }
        }

        for (int y = 1; y < h; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int zx = -1; zx <= 1; zx++) {
                    if (!broken || y <= h - 3 || r.nextInt(3) != 0) {
                        BlockState s = r.nextInt(5) == 0
                            ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
                            : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                        level.setBlock(new BlockPos(cx + x, y0 + y, cz + zx), s, 2);
                    }
                }
            }
        }

        if (!broken) {
            for (int x = -2; x <= 2; x++) {
                for (int zxx = -2; zxx <= 2; zxx++) {
                    if (Math.abs(x) != 2 || Math.abs(zxx) != 2) {
                        level.setBlock(new BlockPos(cx + x, y0 + h, cz + zxx), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 2);
                    }
                }
            }

            level.setBlock(new BlockPos(cx, y0 + h + 1, cz), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
        }
    }

    record Pillar(int x, int z, int height, boolean broken, long seed) {
        Vec3 centre() {
            return new Vec3(this.x + 0.5, 101.0, this.z + 0.5);
        }

        void build(ServerLevel court) {
            Court.pillar(court, RandomSource.create(this.seed), this.x, 101, this.z, this.height, this.broken);
        }

        void repair(ServerLevel court) {
            for (int y = 102; y <= 100 + this.height + 3; y++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        court.setBlock(new BlockPos(this.x + dx, y, this.z + dz), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }

            this.build(court);
        }

        BlockPos top(ServerLevel court) {
            for (int y = 100 + this.height + 2; y > 104; y--) {
                BlockPos p = new BlockPos(this.x, y, this.z);
                if (!court.getBlockState(p).isAir()) {
                    return p;
                }
            }

            return null;
        }
    }
}
