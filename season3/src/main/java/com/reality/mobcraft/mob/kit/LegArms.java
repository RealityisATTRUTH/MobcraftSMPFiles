package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.mixin.LastHurtAccessor;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.SpiderHarness.Use;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Moves;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the Spider's legs do with the things they hold (SpiderHarness).
 *
 *   Weapon   strikes along with your own hit, up to two legs a hit
 *   Shield   takes one hit from the front by itself, then needs a rest
 *   Bow      shoots whoever you last hit, with arrows from your inventory. One leg holds it, the
 *            one beside it draws
 *   Tool     you mine faster
 *   Light    lights up around you
 *   Grab     the front legs seize someone, hold them up, and throw them
 *
 * Strikes, blocks and shots each cost a little energy, so the legs help in a fight without
 * fighting it for you.
 */
public final class LegArms {

    private static final double STRIKE_SHARE = 0.25;   // of what the weapon does in a hand
    private static final int STRIKES = 2;
    private static final int STRIKE_EVERY = 10;        // ticks between hits the legs join in on
    private static final float STRIKE_ENERGY = 3;

    private static final int SHIELD_REST = 160;
    private static final float SHIELD_ENERGY = 5;

    private static final int AIM_TICKS = 160;          // how long a bow leg stays on someone you hit
    private static final double AIM_RANGE = 24;
    private static final int AFTER_SHOT = 10;
    private static final int TAKE_TURNS = 14;
    private static final float SHOT_ENERGY = 3;

    private static final double MINING = 0.15;         // faster, per tool
    private static final float SAFE_FALL = 16;

    public static final double GRAB_RANGE = 5;
    private static final int GRAB_TICKS = 50;
    private static final int HITS_TO_BREAK = 2;
    private static final double TOO_WIDE = 2;
    private static final double TOO_TOUGH = 150;       // max health, so no bosses

    private static final class State {
        LivingEntity mark;                             // who the bows shoot
        int markUntil;
        int nextStrike;
        final int[] shieldReady = new int[SpiderHarness.LEGS];
        final int[] drawing = new int[2];              // by pair: which shot it's drawing, or 0
        final int[] drawnFrom = new int[2];
        final int[] drawAgain = new int[2];
        int shots;
        LivingEntity grabbed;
        int grabUntil;
        int grabHits;
        ServerLevel lightLevel;
        BlockPos light;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static boolean striking;                   // a leg's hit doesn't set off more legs

    private LegArms() {}

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    static void forget(ServerPlayer player) {
        State state = STATES.remove(player.getUUID());
        if (state != null) {
            if (state.grabbed != null) player.removeAttached(MobAttachments.SPIDER_GRAB);
            player.removeAttached(MobAttachments.SPIDER_AIM);
            darken(state);
        }
        for (int tools = 1; tools <= SpiderHarness.LEGS; tools++) mining(player, tools, false);
    }

    static void tick(ServerPlayer player) {
        boolean working = SpiderHarness.working(player) && player.isAlive() && !player.isSpectator();
        State state = state(player);
        if (state.grabbed != null) hold(player, state, working);
        int tools = 0;
        int glow = 0;
        for (int leg = 0; leg < SpiderHarness.LEGS && working; leg++) {
            ItemStack item = SpiderHarness.held(player, leg);
            if (SpiderHarness.isTool(item)) tools++;
            Use use = SpiderHarness.use(item);
            if (use == Use.LIGHT && item.getItem() instanceof BlockItem block) {
                glow = Math.max(glow, block.getBlock().defaultBlockState().getLightEmission());
            }
        }
        for (int n = 1; n <= SpiderHarness.LEGS; n++) mining(player, n, n == tools);
        light(player, state, glow);
        aim(player, state, working);
    }

    private static void mining(ServerPlayer player, int tools, boolean on) {
        KitUtil.modifier(player, Attributes.BLOCK_BREAK_SPEED, "spider_tools_" + tools, MINING * tools, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, on);
    }

    // --- Weapons -------------------------------------------------------------------------------

    /** You hit someone. Weapon legs join in, and bow legs pick them as their target. */
    public static void afterHit(ServerPlayer player, LivingEntity target) {
        if (striking || !SpiderHarness.working(player)) return;
        State state = state(player);
        int now = KitUtil.now(player);
        state.mark = target;
        state.markUntil = now + AIM_TICKS;
        if (now < state.nextStrike) return;
        state.nextStrike = now + STRIKE_EVERY;
        int strikes = 0;
        for (int leg = 0; leg < SpiderHarness.LEGS && strikes < STRIKES; leg++) {
            if (SpiderHarness.use(SpiderHarness.held(player, leg)) != Use.STRIKE) continue;
            if (!PlayerMob.spend(player, STRIKE_ENERGY)) return;
            int which = leg;
            UltimateFx.later(player, 2 + strikes++ * 3, p -> strike(p, target, which));
        }
    }

    private static void strike(ServerPlayer player, LivingEntity target, int leg) {
        ItemStack weapon = SpiderHarness.held(player, leg);
        if (!SpiderHarness.working(player) || SpiderHarness.use(weapon) != Use.STRIKE || !target.isAlive()
                || target.level() != player.level() || target.distanceTo(player) > 5) return;
        // Your own hit just landed, so the game would ignore a weaker one. Afterwards it's put back, so
        // the leg's hit doesn't leave them open to anyone else's.
        LastHurtAccessor strength = (LastHurtAccessor) target;
        int time = target.getInvulnerableTime();
        float last = strength.mobcraft$getLastHurt();
        target.setInvulnerableTime(0);
        striking = true;
        boolean landed;
        try {
            landed = target.hurtServer(player.level(), player.damageSources().playerAttack(player), (float) (SpiderHarness.weaponDamage(weapon) * STRIKE_SHARE));
        } finally {
            striking = false;
        }
        target.setInvulnerableTime(time);
        strength.mobcraft$setLastHurt(last);
        if (!landed) return;
        SpiderHarness.wear(player, leg, 1);
        Vec3 at = target.getBoundingBox().getCenter();
        Fx.burst(player.level(), ParticleTypes.CRIT, at, 10, 0.3, 0.2);
        Fx.burst(player.level(), ParticleTypes.SWEEP_ATTACK, at, 1, 0, 0);
        Fx.soundAt(player.level(), at, SoundEvents.PLAYER_ATTACK_STRONG, 0.7f, 1.5f);
    }

    // --- Shields and falls ------------------------------------------------------------------------

    /** Whether the legs take this hit for you. */
    public static boolean blocks(ServerPlayer player, DamageSource source, float amount) {
        if (!SpiderHarness.working(player) || amount <= 0) return false;
        if (source.is(DamageTypes.FALL)) return player.fallDistance <= SAFE_FALL;
        Vec3 from = source.getSourcePosition();
        if (from == null || source.is(DamageTypeTags.BYPASSES_SHIELD) || player.isBlocking()) return false;
        if (player.getInvulnerableTime() > 10) return false;   // it wouldn't hurt anyway
        Vec3 toward = from.subtract(player.position()).multiply(1, 0, 1);
        if (toward.lengthSqr() < 1.0E-4 || toward.normalize().dot(Moves.flatLook(player)) <= 0) return false;
        State state = state(player);
        int now = KitUtil.now(player);
        for (int leg = 0; leg < SpiderHarness.LEGS; leg++) {
            if (SpiderHarness.use(SpiderHarness.held(player, leg)) != Use.BLOCK || now < state.shieldReady[leg]) continue;
            if (!PlayerMob.spend(player, SHIELD_ENERGY)) return false;
            boolean axe = source.getDirectEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ItemTags.AXES);
            state.shieldReady[leg] = now + (axe ? SHIELD_REST * 2 : SHIELD_REST);
            SpiderHarness.wear(player, leg, 1 + (int) amount);
            Fx.sound(player, axe ? SoundEvents.SHIELD_BREAK.value() : SoundEvents.SHIELD_BLOCK.value(), 1, 0.9f);
            Fx.burst(player.level(), ParticleTypes.ELECTRIC_SPARK, Fx.chest(player).add(toward.normalize().scale(0.9)), 14, 0.3, 0.1);
            return true;
        }
        return false;
    }

    // --- Bows ------------------------------------------------------------------------------------

    /** Each pair of legs with a bow draws, lets go, and rests a moment before the next one. */
    private static void aim(ServerPlayer player, State state, boolean working) {
        int now = KitUtil.now(player);
        LivingEntity target = state.mark;
        if (target != null && (now > state.markUntil || !target.isAlive() || target.level() != player.level()
                || target.distanceTo(player) > AIM_RANGE || !UltimateFx.isEnemy(player, target))) target = state.mark = null;
        boolean climbing = SpiderClimb.holding(player);
        boolean aiming = false;
        for (int pair = 0; pair < 2; pair++) {
            boolean able = working && target != null && SpiderHarness.canAim(player, pair, climbing) && !(pair == 0 && (state.grabbed != null || WebCast.weaving(player)));
            aiming |= able;
            int leg = SpiderHarness.bowLeg(player, pair);
            boolean ready = able && player.hasLineOfSight(target) && PlayerMob.energy(player) >= SHOT_ENERGY
                    && player.getProjectile(SpiderHarness.held(player, leg)).getItem() instanceof ArrowItem;
            if (!ready) {
                state.drawing[pair] = 0;
            } else if (state.drawing[pair] == 0) {
                // The two pairs take turns instead of moving as one.
                if (now < state.drawAgain[pair] || state.drawing[1 - pair] > 0 && now - state.drawnFrom[1 - pair] < TAKE_TURNS) continue;
                state.drawing[pair] = ++state.shots;
                state.drawnFrom[pair] = now;
            } else if (now - state.drawnFrom[pair] >= SpiderHarness.drawTicks(SpiderHarness.held(player, leg))) {
                shoot(player, target, leg, pair);
                state.drawing[pair] = 0;
                state.drawAgain[pair] = now + AFTER_SHOT;
            }
        }
        SpiderHarness.Aim aim = aiming ? new SpiderHarness.Aim(target.getId(), state.drawing[0], state.drawing[1]) : SpiderHarness.Aim.NONE;
        if (!aim.equals(player.getAttachedOrElse(MobAttachments.SPIDER_AIM, SpiderHarness.Aim.NONE))) player.setAttached(MobAttachments.SPIDER_AIM, aim);
    }

    private static void shoot(ServerPlayer player, LivingEntity target, int leg, int pair) {
        ItemStack bow = SpiderHarness.held(player, leg);
        ItemStack ammo = player.getProjectile(bow);
        if (!(ammo.getItem() instanceof ArrowItem arrows) || !PlayerMob.spend(player, SHOT_ENERGY)) return;
        boolean crossbow = bow.getItem() instanceof CrossbowItem;
        ServerLevel level = player.level();
        AbstractArrow arrow = arrows.createArrow(level, ammo.copyWithCount(1), player, bow);
        boolean free = player.hasInfiniteMaterials() || EnchantmentHelper.processAmmoUse(level, bow, ammo, 1) == 0;
        if (free) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY; else ammo.shrink(1);

        // From the bow, which the legs hold up over the head.
        double s = player.getScale();
        Vec3 middle = target.getBoundingBox().getCenter();
        Vec3 from = player.position().add(0, (pair == 0 ? 2.1 : 2.8) * s, 0);
        from = from.add(middle.subtract(from).normalize().scale(0.8 * s));
        if (level.clip(new ClipContext(player.getEyePosition(), from, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) from = player.getEyePosition();
        Vec3 to = middle.subtract(from);
        arrow.setPos(from);
        arrow.shoot(to.x, to.y + to.horizontalDistance() * 0.08, to.z, crossbow ? 2.4f : 1.8f, 3);
        level.addFreshEntity(arrow);
        SpiderHarness.wear(player, leg, 1);
        Fx.soundAt(level, from, crossbow ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT, 0.8f, 1.3f);
    }

    // --- Light ------------------------------------------------------------------------------------

    /** An invisible light that keeps up with you. It only ever replaces air or still water, and puts it back. */
    private static void light(ServerPlayer player, State state, int glow) {
        ServerLevel level = player.level();
        BlockPos at = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        if (glow > 0 && state.light != null && state.lightLevel == level && state.light.equals(at)
                && level.getBlockState(at).is(Blocks.LIGHT)) return;
        if (glow == 0 && state.light == null) return;
        darken(state);
        if (glow == 0) return;
        BlockState there = level.getBlockState(at);
        boolean water = there.is(Blocks.WATER) && there.getFluidState().isSource() && there.getFluidState().is(FluidTags.WATER);
        if (!there.isAir() && !water) return;
        level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, glow).setValue(LightBlock.WATERLOGGED, water), 2);
        state.light = at;
        state.lightLevel = level;
    }

    private static void darken(State state) {
        if (state.light == null) return;
        BlockState there = state.lightLevel.getBlockState(state.light);
        if (there.is(Blocks.LIGHT)) {
            state.lightLevel.setBlock(state.light, there.getValue(LightBlock.WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        state.light = null;
    }

    /** Puts every light out, so none is saved with the world. */
    public static void allDark() {
        STATES.values().forEach(LegArms::darken);
    }

    // --- Leg Grab -----------------------------------------------------------------------------------

    /** Whether the legs can lift whoever is in front of you. */
    public static boolean canLift(ServerPlayer player) {
        LivingEntity target = Moves.aimedAt(player, GRAB_RANGE);
        return target == null || target instanceof Player || target.getBbWidth() <= TOO_WIDE && target.getMaxHealth() <= TOO_TOUGH;
    }

    public static boolean isHolding(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.grabbed != null;
    }

    static void grab(ServerPlayer player, LivingEntity target) {
        State state = state(player);
        target.stopRiding();
        target.ejectPassengers();
        state.grabbed = target;
        state.grabUntil = KitUtil.now(player) + GRAB_TICKS;
        state.grabHits = 0;
        player.setAttached(MobAttachments.SPIDER_GRAB, target.getId());
        target.hurtServer(player.level(), player.damageSources().playerAttack(player), 2);
        Fx.sound(player, SoundEvents.PISTON_EXTEND, 1, 1.6f);
        Fx.sound(player, SoundEvents.CHAIN_PLACE, 1.2f, 0.7f);
        KitUtil.actionBar(player, "Press again to throw them.");
        if (target instanceof ServerPlayer victim) KitUtil.actionBar(victim, "The Spider has you. Hit them twice to break free!");
    }

    /** Held out in front, off the ground. */
    private static void hold(ServerPlayer player, State state, boolean working) {
        LivingEntity target = state.grabbed;
        if (!working || !target.isAlive() || target.level() != player.level() || target.isSpectator() || target.distanceTo(player) > 6) {
            release(player, state);
            return;
        }
        if (KitUtil.now(player) >= state.grabUntil) {
            hurl(player);
            return;
        }
        Vec3 look = Moves.flatLook(player);
        double out = 0.9 * player.getScale() + target.getBbWidth() / 2;
        // Closer in if there's a wall there. If nothing fits they stay where they are.
        for (double closer = 1; closer >= 0.4; closer -= 0.3) {
            Vec3 at = player.position().add(look.scale(out * closer)).add(0, 0.7 * player.getScale(), 0);
            if (!player.level().noCollision(target, target.getBoundingBox().move(at.subtract(target.position())))) continue;
            target.teleportTo(at.x, at.y, at.z);
            break;
        }
        target.setDeltaMovement(Vec3.ZERO);
        target.resetFallDistance();
        if (target instanceof ServerPlayer victim) AntiCheat.exempt(victim, 60);
        if (player.tickCount % 5 == 0) Fx.burst(player.level(), ParticleTypes.ELECTRIC_SPARK, target.getBoundingBox().getCenter(), 3, 0.3, 0.02);
    }

    public static void hurl(ServerPlayer player) {
        State state = state(player);
        LivingEntity target = state.grabbed;
        release(player, state);
        if (target == null) return;
        Vec3 look = player.getLookAngle();
        target.setDeltaMovement(look.x * 1.7, Math.max(-0.6, look.y * 1.3) + 0.35, look.z * 1.7);
        KitUtil.syncMotion(target);
        if (target instanceof ServerPlayer victim) AntiCheat.exempt(victim, 80);
        Fx.sound(player, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
        Fx.sound(player, SoundEvents.PISTON_CONTRACT, 1, 1.5f);
        Fx.burst(player.level(), ParticleTypes.CLOUD, target.position().add(0, 0.8, 0), 12, 0.3, 0.05);
    }

    private static void release(ServerPlayer player, State state) {
        state.grabbed = null;
        player.removeAttached(MobAttachments.SPIDER_GRAB);
    }

    /** Whoever is being held can fight their way out. */
    public static void afterHurt(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null || state.grabbed == null || player.getLastHurtByMob() != state.grabbed) return;
        if (++state.grabHits < HITS_TO_BREAK) return;
        LivingEntity free = state.grabbed;
        release(player, state);
        KitUtil.actionBar(player, free.getName().getString() + " broke free.");
        Fx.sound(player, SoundEvents.CHAIN_BREAK, 1.2f, 1);
    }
}
