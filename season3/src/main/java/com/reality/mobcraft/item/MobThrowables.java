package com.reality.mobcraft.item;

import com.mojang.math.Transformation;
import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.effect.ModEffects;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.UltimateFx;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Scenery;
import com.reality.mobcraft.mob.kit.moves.TempBlocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Mob items you throw, for mobs from beta 5.30 on. MobRelics drops them. They fly past teammates, and the
 * areas they leave only touch enemies.
 *
 *   Ink Bladder        a cloud of ink 4 blocks wide for 2 seconds: Blindness for 4 seconds
 *   Frozen Jack        freezes everyone within 3 blocks to a crawl for 4 seconds, and leaves snow that melts
 *   Blink Mite         teleports whoever it hits up to 8 blocks away, to a random safe spot. Not bosses
 *   Bottled Spit       knocks whoever it hits about 8 blocks back, for half a heart
 *   Sticky Slimeling   a puddle 5 blocks wide for 8 seconds: slow, and no jumping
 *
 * Each has a cooldown longer than what it does to someone, so one person can't hold an enemy in place alone.
 */
public final class MobThrowables {

    private static final float SPEED = 1.3f;          // a snowball is 1.5
    private static final int SECOND = 20;
    private static final int TOO_BIG_TO_BLINK = 150;  // health. Wardens and every boss have more

    private static final double INK_RADIUS = 2;
    private static final double FROST_RADIUS = 3;
    private static final double PUDDLE_RADIUS = 2.5;
    private static final int BLINK_RANGE = 8;
    private static final int BLINK_NEAREST = 3;
    private static final double SPIT_PUSH = 1.05;
    private static final double SPIT_LIFT = 0.42;

    /** What happens where it lands. directHit is who it hit, or null for a block. */
    @FunctionalInterface
    private interface Impact {
        void land(ServerLevel level, ServerPlayer owner, Thrown thrown, Vec3 at, LivingEntity directHit);
    }

    /** Which mob drops which item, in the order they show in the creative tab. */
    static final Map<MobType, Item> ALL = new EnumMap<>(MobType.class);

    static {
        add(MobType.SQUID, "ink_bladder", "Bursts into ink: enemies inside are blinded for 4 seconds", 6 * SECOND,
                Fx.dust(0x0D121F, 0.8f), SoundEvents.SQUID_SQUIRT, MobThrowables::ink);
        add(MobType.SNOW_GOLEM, "frozen_jack", "Enemies within 3 blocks freeze and crawl for 4 seconds", 6 * SECOND,
                ParticleTypes.SNOWFLAKE, SoundEvents.SNOW_GOLEM_SHOOT, MobThrowables::frost);
        add(MobType.ENDERMITE, "blink_mite", "Teleports whoever it hits up to 8 blocks, somewhere safe", 3 * SECOND,
                ParticleTypes.PORTAL, SoundEvents.ENDERMITE_AMBIENT, MobThrowables::blink);
        add(MobType.LLAMA, "bottled_spit", "Knocks whoever it hits about 8 blocks back", 2 * SECOND,
                Fx.dust(0xEFE6C4, 0.7f), SoundEvents.LLAMA_SPIT, MobThrowables::spit);
        add(MobType.SLIME, "sticky_slimeling", "A puddle for 8 seconds: enemies are slow and can't jump", 8 * SECOND,
                ParticleTypes.ITEM_SLIME, SoundEvents.SLIME_JUMP_SMALL, MobThrowables::puddle);
    }

    /** Standing in the slimeling's puddle: Slowness III's speed, and no jumping. */
    public static final Holder<MobEffect> STUCK = ModEffects.effect("stuck",
            new MobEffect(MobEffectCategory.HARMFUL, 0x6CBF55) {}
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, MobCraft.id("stuck_speed"), -0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.JUMP_STRENGTH, MobCraft.id("stuck_jump"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MobCraft.id("mob_throwable"));
    public static final EntityType<Thrown> ENTITY = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.<Thrown>of(Thrown::new, MobCategory.MISC).noLootTable()
                    .sized(0.35f, 0.35f).clientTrackingRange(4).updateInterval(10).build(KEY));

    private MobThrowables() {}

    /** Registers the items and what they need, by loading this class. Called while items are being registered. */
    static void init() {}

    private static void add(MobType mob, String name, String does, int cooldown, ParticleOptions trail, SoundEvent sound, Impact impact) {
        ALL.put(mob, ModItems.registerMobItem(name, mob.displayName, "Throw it", does, new Item.Properties().stacksTo(16),
                properties -> new ThrowItem(properties, cooldown, trail, sound, impact)));
    }

    // --- What each one does ------------------------------------------------------------------

    private static void ink(ServerLevel level, ServerPlayer owner, Thrown thrown, Vec3 at, LivingEntity directHit) {
        Fx.soundAt(level, at, SoundEvents.SQUID_DEATH, 1f, 0.8f);
        Fx.soundAt(level, at, SoundEvents.SLIME_SQUISH, 1f, 0.6f);
        Vec3 middle = at.add(0, 0.8, 0);
        if (directHit != null) blind(directHit);
        leaveArea(level, owner, middle, INK_RADIUS, 2, 2 * SECOND, age -> {
            if (age % 4 != 0) return;
            level.sendParticles(ParticleTypes.SQUID_INK, middle.x, middle.y, middle.z, 26, 0.9, 0.5, 0.9, 0.02);
            level.sendParticles(Fx.dust(0x0D121F, 3f), middle.x, middle.y, middle.z, 10, 0.9, 0.5, 0.9, 0);
        }, MobThrowables::blind);
    }

    private static void blind(LivingEntity target) {
        KitUtil.effect(target, MobEffects.BLINDNESS, 4 * SECOND, 0);
        // A mob doesn't see through its own eyes, so losing sight of its target is what blindness means to it.
        if (target instanceof Mob mob) mob.setTarget(null);
    }

    private static void frost(ServerLevel level, ServerPlayer owner, Thrown thrown, Vec3 at, LivingEntity directHit) {
        Fx.soundAt(level, at, SoundEvents.GLASS_BREAK, 1f, 1.3f);
        Fx.soundAt(level, at, SoundEvents.PLAYER_HURT_FREEZE, 1f, 0.8f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.6, at.z, 90, 1.1, 0.6, 1.1, 0.12);
        level.sendParticles(Fx.block(Blocks.PACKED_ICE), at.x, at.y + 0.4, at.z, 30, 0.9, 0.3, 0.9, 0.1);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 10, 0.5, 0.2, 0.5, 0.08);
        Hit crawl = Hit.effects(Hit.effect(MobEffects.SLOWNESS, 4, 4));
        Hit longCrawl = Hit.effects(Hit.effect(MobEffects.SLOWNESS, 8, 4)); // cold is what a Magma Cube can't stand
        Hit freeze = Hit.freeze(8) // frost thaws two ticks at a time
                .then((thrower, frozen) -> (frozen instanceof Player player && PlayerMob.has(player, MobType.MAGMA_CUBE) ? longCrawl : crawl).apply(thrower, frozen));
        for (LivingEntity enemy : enemiesIn(level, owner, at, FROST_RADIUS, 2)) freeze.apply(owner, enemy);
        if (directHit != null) freeze.apply(owner, directHit);
        BlockState snow = Blocks.SNOW.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at.add(-FROST_RADIUS, -1, -FROST_RADIUS)),
                BlockPos.containing(at.add(FROST_RADIUS, 1, FROST_RADIUS)))) {
            double x = pos.getX() + 0.5 - at.x, z = pos.getZ() + 0.5 - at.z;
            if (x * x + z * z <= FROST_RADIUS * FROST_RADIUS && snow.canSurvive(level, pos)) TempBlocks.place(level, pos, snow, 8 * SECOND);
        }
    }

    private static void blink(ServerLevel level, ServerPlayer owner, Thrown thrown, Vec3 at, LivingEntity directHit) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 24, 0.2, 0.2, 0.2, 0.05);
        BlockPos spot = directHit == null || isBoss(directHit) ? null : safeSpotNear(level, directHit);
        if (spot == null) {
            Fx.soundAt(level, at, SoundEvents.ENDERMITE_DEATH, 0.8f, 1.2f);
            return;
        }
        blinkFx(level, directHit);
        directHit.stopRiding();
        if (directHit instanceof ServerPlayer player) AntiCheat.exempt(player, SECOND);
        directHit.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        directHit.resetFallDistance();
        blinkFx(level, directHit);
    }

    private static void blinkFx(ServerLevel level, LivingEntity who) {
        Vec3 middle = who.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.PORTAL, middle.x, middle.y, middle.z, 50, 0.3, 0.6, 0.3, 0.5);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, middle.x, middle.y, middle.z, 30, 0.3, 0.6, 0.3, 0.03);
        Fx.soundAt(level, middle, SoundEvents.CHORUS_FRUIT_TELEPORT, 1f, 1.1f);
    }

    private static boolean isBoss(LivingEntity target) {
        return !(target instanceof Player) && target.getMaxHealth() >= TOO_BIG_TO_BLINK;
    }

    /** A random spot within range they fit in, on solid ground, with nothing harmful in it. Null if there's nowhere. */
    private static BlockPos safeSpotNear(ServerLevel level, LivingEntity target) {
        RandomSource random = target.getRandom();
        BlockPos from = target.blockPosition();
        for (int attempt = 0; attempt < 40; attempt++) {
            int x = random.nextInt(BLINK_RANGE * 2 + 1) - BLINK_RANGE, z = random.nextInt(BLINK_RANGE * 2 + 1) - BLINK_RANGE;
            int flat = x * x + z * z;
            if (flat < BLINK_NEAREST * BLINK_NEAREST || flat > BLINK_RANGE * BLINK_RANGE) continue;
            // Level ground first, then further up and down.
            for (int step = 0; step <= 8; step++) {
                BlockPos feet = from.offset(x, step % 2 == 0 ? -step / 2 : (step + 1) / 2, z);
                if (feet.distSqr(from) <= BLINK_RANGE * BLINK_RANGE && isSafe(level, target, feet)) return feet;
            }
        }
        return null;
    }

    private static boolean isSafe(ServerLevel level, LivingEntity target, BlockPos feet) {
        if (!KitUtil.standable(level, feet) || !level.getWorldBorder().isWithinBounds(feet)) return false;
        BlockState floor = level.getBlockState(feet.below()), at = level.getBlockState(feet);
        if (floor.is(Blocks.MAGMA_BLOCK) || floor.is(BlockTags.CAMPFIRES) || floor.is(Blocks.CACTUS)) return false;
        if (at.is(BlockTags.FIRE) || at.is(Blocks.POWDER_SNOW) || at.is(BlockTags.PORTALS)) return false;
        if (!at.getFluidState().isEmpty() || !level.getFluidState(feet.above()).isEmpty()) return false;
        Vec3 move = Vec3.atBottomCenterOf(feet).subtract(target.position());
        return level.noCollision(target, target.getBoundingBox().move(move).deflate(1.0E-3));
    }

    private static void spit(ServerLevel level, ServerPlayer owner, Thrown thrown, Vec3 at, LivingEntity directHit) {
        level.sendParticles(ParticleTypes.SPIT, at.x, at.y, at.z, 16, 0.25, 0.3, 0.25, 0.05);
        Fx.soundAt(level, at, SoundEvents.GLASS_BREAK, 0.8f, 1.1f);
        Fx.soundAt(level, at, SoundEvents.LLAMA_SPIT, 1f, 0.8f);
        if (directHit == null) return;
        // Which way it was flying, before anything moves them. A shield stops the hit, and the push with it.
        Vec3 behind = directHit.position().subtract(thrown.getDeltaMovement());
        if (!directHit.hurtServer(level, thrown.damageSources().thrown(thrown, owner), 1)) return;
        // Off the ground first, then away: pushed along the ground, friction would eat half of it.
        UltimateFx.throwFrom(directHit, behind, SPIT_PUSH / 4, SPIT_LIFT);
        everyTick(level, 4, age -> {
            if (age == 3 && directHit.isAlive()) UltimateFx.throwFrom(directHit, behind, SPIT_PUSH, SPIT_LIFT * 0.6);
        });
    }

    private static void puddle(ServerLevel level, ServerPlayer owner, Thrown thrown, Vec3 at, LivingEntity directHit) {
        Fx.soundAt(level, at, SoundEvents.SLIME_SQUISH, 1.2f, 0.7f);
        Fx.soundAt(level, at, SoundEvents.SLIME_BLOCK_PLACE, 1f, 0.7f);
        level.sendParticles(ParticleTypes.ITEM_SLIME, at.x, at.y + 0.3, at.z, 40, 0.9, 0.2, 0.9, 0.1);
        double ground = KitUtil.groundY(level, at.x, at.y - 0.9, at.z);
        if (Double.isNaN(ground)) return; // hit something high up: it just splats
        Vec3 middle = new Vec3(at.x, ground, at.z);
        int lasts = 8 * SECOND;
        for (int i = 0; i < 9; i++) blob(level, middle, i, lasts);
        leaveArea(level, owner, middle, PUDDLE_RADIUS, 1, lasts, age -> {
            if (age % 10 == 0) level.sendParticles(ParticleTypes.ITEM_SLIME, middle.x, middle.y + 0.15, middle.z, 4, 1.2, 0.05, 1.2, 0);
        }, enemy -> KitUtil.effect(enemy, STUCK, 12, 0));
    }

    /** One flat blob of the puddle: a big one in the middle and eight round it, each spreading out as it lands. */
    private static void blob(ServerLevel level, Vec3 middle, int i, int ticks) {
        RandomSource random = level.getRandom();
        boolean centre = i == 0;
        double angle = Math.PI * 2 * i / 8 + random.nextDouble() * 0.4;
        double out = centre ? 0 : 1.35 + random.nextDouble() * 0.35;
        double x = middle.x + Math.cos(angle) * out, z = middle.z + Math.sin(angle) * out;
        double y = KitUtil.groundY(level, x, middle.y - 1, z);
        if (Double.isNaN(y)) return;
        Display.BlockDisplay slime = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
        if (slime == null) return;
        float size = centre ? 3f : 1.3f + random.nextFloat() * 0.5f;
        float height = 0.09f + i * 0.006f; // no two at the same height, or their tops would flicker
        slime.setBlockState(Blocks.SLIME_BLOCK.defaultBlockState());
        slime.setTransformation(flat(0.3f, height * 3));
        slime.setPos(x, y + 0.005, z);
        Scenery.show(level, slime, ticks);
        everyTick(level, 3, age -> {
            if (age != 2) return;
            slime.setTransformationInterpolationDelay(0);
            slime.setTransformationInterpolationDuration(6);
            slime.setTransformation(flat(size, height));
        });
    }

    private static Transformation flat(float size, float height) {
        return new Transformation(new Vector3f(-size / 2, 0, -size / 2), null, new Vector3f(size, height, size), null);
    }

    // --- Who it touches ----------------------------------------------------------------------

    private static List<LivingEntity> enemiesIn(ServerLevel level, ServerPlayer owner, Vec3 middle, double radius, double height) {
        AABB box = new AABB(middle, middle).inflate(radius, height, radius);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> {
            double x = Math.max(0, Math.abs(e.getX() - middle.x) - e.getBbWidth() / 2), z = Math.max(0, Math.abs(e.getZ() - middle.z) - e.getBbWidth() / 2);
            return x * x + z * z <= radius * radius && UltimateFx.isEnemy(owner, e);
        });
    }

    // --- Areas left behind ---------------------------------------------------------------------

    private static final List<Area> AREAS = new ArrayList<>();

    /** Something that stays for a while. Each tick gets how old it is, in ticks. */
    private record Area(int started, int ticks, IntConsumer onTick) {}

    /** Touches every enemy inside, four times a second. */
    private static void leaveArea(ServerLevel level, ServerPlayer owner, Vec3 middle, double radius, double height, int ticks,
                                  IntConsumer show, Consumer<LivingEntity> touch) {
        everyTick(level, ticks, age -> {
            show.accept(age);
            if (age % 5 == 0) enemiesIn(level, owner, middle, radius, height).forEach(touch);
        });
    }

    private static void everyTick(ServerLevel level, int ticks, IntConsumer onTick) {
        AREAS.add(new Area(level.getServer().getTickCount(), ticks, onTick));
    }

    private static void tickAreas(MinecraftServer server) {
        AREAS.removeIf(area -> {
            int age = server.getTickCount() - area.started();
            if (age < area.ticks()) area.onTick().accept(age);
            return age >= area.ticks();
        });
    }

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(MobThrowables::tickAreas);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> AREAS.clear());
    }

    // --- The item and the thing in the air -------------------------------------------------------

    private static final class ThrowItem extends Item {
        private final int cooldown;
        private final ParticleOptions trail;
        private final SoundEvent sound;
        private final Impact impact;

        ThrowItem(Properties properties, int cooldown, ParticleOptions trail, SoundEvent sound, Impact impact) {
            super(properties);
            this.cooldown = cooldown;
            this.trail = trail;
            this.sound = sound;
            this.impact = impact;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            float pitch = 1f / (level.getRandom().nextFloat() * 0.4f + 0.8f);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5f, 0.5f * pitch);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.5f, pitch);
            if (level instanceof ServerLevel server) {
                Projectile.spawnProjectileFromRotation(Thrown::new, server, stack, player, 0f, SPEED, 1f);
            }
            player.getCooldowns().addCooldown(stack, cooldown);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
    }

    /** Any of them in flight. Which one it is comes from the item it carries. */
    public static final class Thrown extends ThrowableItemProjectile {

        public Thrown(EntityType<? extends Thrown> type, Level level) {
            super(type, level);
        }

        Thrown(Level level, LivingEntity owner, ItemStack stack) {
            super(ENTITY, owner, level, stack);
        }

        @Override
        protected Item getDefaultItem() {
            return ALL.get(MobType.SQUID);
        }

        /** It flies past teammates and their mounts. */
        @Override
        protected boolean canHitEntity(Entity entity) {
            if (!super.canHitEntity(entity) || entity instanceof Player player && player.isCreative()) return false;
            return !(getOwner() instanceof ServerPlayer owner) || !UltimateFx.isFriend(owner, entity);
        }

        @Override
        public void tick() {
            super.tick();
            if (level().isClientSide() && getItem().getItem() instanceof ThrowItem item) {
                level().addParticle(item.trail, getX(), getY() + 0.15, getZ(), 0, 0, 0);
            }
        }

        @Override
        protected void onHit(HitResult hit) {
            super.onHit(hit);
            if (!(level() instanceof ServerLevel level) || isRemoved()) return;
            LivingEntity directHit = hit instanceof EntityHitResult on && on.getEntity() instanceof LivingEntity living ? living : null;
            if (getOwner() instanceof ServerPlayer owner && getItem().getItem() instanceof ThrowItem item) {
                item.impact.land(level, owner, this, directHit == null ? hit.getLocation() : directHit.position(), directHit);
            }
            discard();
        }
    }
}
