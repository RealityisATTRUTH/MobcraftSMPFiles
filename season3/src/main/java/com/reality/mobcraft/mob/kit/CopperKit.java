package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobKit;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Move;
import com.reality.mobcraft.mob.kit.moves.Moves;
import com.reality.mobcraft.mob.kit.moves.SimpleKit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/** The Copper Golem: sorts chests (CopperSort), works redstone from afar, and slowly turns green (Patina). */
public final class CopperKit {

    private static final double PRESS_RANGE = 24;
    private static final int ROD_RANGE = 10;
    private static final int LAMP_TICKS = 80;

    /** Shares Sort's id, so the two share a cooldown and a switch in the settings. */
    private static final Move STASH = new Move("copper_sort", "Sort", 20, 30, p -> CopperSort.start(p, true))
            .only(p -> CopperSort.hasWork(p, true), "No chest near you has any of what's in your backpack.").lostToCurse();

    private CopperKit() {}

    public static SimpleKit copperGolem() {
        return SimpleKit.of("copper_golem")
                .scale(0.6).safeFall(5)
                .allies(EntityTypes.COPPER_GOLEM)
                .home(p -> KitUtil.inStructure(p, BuiltinStructures.TRIAL_CHAMBERS))
                .onTick(Patina::tick)
                .onRemove(Patina::remove)
                .block((player, source, amount) -> Patina.conducts(player, source))
                .onKey(CopperKit::stash)
                .ability(new Move("copper_sort", "Sort", 20, 30, p -> CopperSort.start(p, false))
                        .only(p -> CopperSort.hasWork(p, false), "Nothing to sort. Put things in a copper chest you can see, with other chests around.")
                        .lostToCurse())
                .ability(new Move("remote_press", "Remote Press", 10, 5, CopperKit::press)
                        .only(p -> pressable(p) != null, "Look at a button or lever within " + (int) PRESS_RANGE + " blocks."))
                .ultimate("Lightning Rod", CopperKit::lightningRod);
    }

    /** Sneak + R puts away the backpack instead. */
    private static boolean stash(ServerPlayer player, int slot, boolean sneaking) {
        if (slot != MobKit.ABILITY_1 || !sneaking) return false;
        STASH.fire(player);
        return true;
    }

    // --- Remote Press -----------------------------------------------------------------------------

    private static boolean works(BlockState state) {
        return state.getBlock() instanceof LeverBlock || state.getBlock() instanceof ButtonBlock && !state.getValue(ButtonBlock.POWERED);
    }

    /** The button or lever being looked at, or one right beside that spot, since they're small from far away. */
    private static BlockPos pressable(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(PRESS_RANGE)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos best = null;
        double nearest = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(hit.getBlockPos().offset(-1, -1, -1), hit.getBlockPos().offset(1, 1, 1))) {
            if (!works(player.level().getBlockState(pos)) || !player.mayInteract(player.level(), pos)) continue;
            double off = pos.equals(hit.getBlockPos()) ? -1 : Vec3.atCenterOf(pos).distanceTo(hit.getLocation());
            if (off >= nearest) continue;
            nearest = off;
            best = pos.immutable();
        }
        return best;
    }

    private static void press(ServerPlayer player) {
        BlockPos pos = pressable(player);
        if (pos == null) return;
        ServerLevel level = player.level();
        use(level, pos, level.getBlockState(pos), player);
        Fx.line(level, ParticleTypes.ELECTRIC_SPARK, player.getEyePosition().add(0, 0.2, 0), Vec3.atCenterOf(pos), 0.35);
        Fx.burst(level, ParticleTypes.WAX_ON, Vec3.atCenterOf(pos), 8, 0.2, 0.1);
        Fx.sound(player, SoundEvents.COPPER_GOLEM_ITEM_NO_GET, 1, 1.3f);
    }

    private static void use(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        if (state.getBlock() instanceof LeverBlock lever) lever.pull(state, level, pos, null);
        else if (state.getBlock() instanceof ButtonBlock button) button.press(state, level, pos, null);
    }

    // --- Lightning Rod ------------------------------------------------------------------------------

    /** Lightning comes down on the golem and runs out along the ground, through enemies and redstone alike. */
    private static void lightningRod(ServerPlayer player) {
        ServerLevel level = player.level();
        LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
        bolt.snapTo(player.position());
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
        Patina.shine(player);
        Fx.shockwave(player, ParticleTypes.ELECTRIC_SPARK, ROD_RANGE, 8);
        Fx.sound(player, SoundEvents.TRIDENT_THUNDER.value(), 3, 1.2f);
        Hit shock = Hit.damage(2.5f).then(Hit.effects(effect(MobEffects.SLOWNESS, 4, 7), effect(MobEffects.WEAKNESS, 4, 2), effect(MobEffects.MINING_FATIGUE, 4, 3)));
        for (LivingEntity target : UltimateFx.enemies(player, ROD_RANGE)) {
            Vec3 at = target.getBoundingBox().getCenter();
            Fx.line(level, ParticleTypes.ELECTRIC_SPARK, Fx.chest(player), at, 0.25);
            shock.apply(player, target);
            Moves.every(5, 4, p -> {
                if (target.isAlive()) Fx.burst(p.level(), ParticleTypes.ELECTRIC_SPARK, target.getBoundingBox().getCenter(), 6, 0.4, 0.1);
            }).run(player);
        }
        power(player, level);
    }

    /** Rods fire, buttons get pressed, and lamps light up for a few seconds. */
    private static void power(ServerPlayer player, ServerLevel level) {
        BlockPos middle = player.blockPosition();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-ROD_RANGE, -5, -ROD_RANGE), middle.offset(ROD_RANGE, 5, ROD_RANGE))) {
            BlockState state = level.getBlockState(at);
            Block block = state.getBlock();
            boolean lamp = block instanceof RedstoneLampBlock && !state.getValue(RedstoneLampBlock.LIT);
            boolean button = block instanceof ButtonBlock && works(state);
            if (!lamp && !button && !(block instanceof LightningRodBlock)) continue;
            BlockPos pos = at.immutable();
            if (!player.mayInteract(level, pos)) continue;
            if (block instanceof LightningRodBlock rod) rod.onLightningStrike(state, level, pos);
            else if (button) use(level, pos, state, player);
            else {
                level.setBlock(pos, state.setValue(RedstoneLampBlock.LIT, true), 2);
                level.scheduleTick(pos, block, LAMP_TICKS);
            }
            Fx.line(level, ParticleTypes.ELECTRIC_SPARK, Fx.chest(player), Vec3.atCenterOf(pos), 0.5);
        }
    }
}
