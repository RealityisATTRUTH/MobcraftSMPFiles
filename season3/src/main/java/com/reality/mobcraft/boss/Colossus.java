package com.reality.mobcraft.boss;

import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.compat.MobAttributes;
import com.reality.mobcraft.item.Gloamite;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class Colossus extends Monster {
    public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MobCraft.id("colossus"));
    public static final EntityType<Colossus> TYPE = Registry.register(
        BuiltInRegistries.ENTITY_TYPE,
        KEY,
        Builder.of(Colossus::new, MobCategory.MONSTER).sized(4.0F, 9.5F).eyeHeight(8.0F).fireImmune().clientTrackingRange(16).build(KEY)
    );
    public static final float SCALE = 1.8F;
    public static final int SLAM_TIME = 34;
    public static final int SLAM_IMPACT = 20;
    private static final int SLAM_COOLDOWN = 140;
    private static final float SLAM_DAMAGE = 24.0F;
    private static final float WAVE_SPEED = 0.55F;
    private static final float WAVE_RANGE = 20.0F;
    private static final float MELEE_DAMAGE = 30.0F;
    private static final float STRIDE = 2.6F;
    private static final EntityDataAccessor<Integer> DATA_SLAM = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SPIN = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SWING = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.INT);
    public static final int SWING_TIME = 12;
    static final EntityDataAccessor<Integer> DATA_MOVE = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> DATA_MOVE_TICK = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> DATA_CHAIN_ARM = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Float> DATA_CHAIN_X = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> DATA_CHAIN_Y = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> DATA_CHAIN_Z = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> DATA_CHAIN = SynchedEntityData.defineId(Colossus.class, EntityDataSerializers.FLOAT);
    public static BiConsumer<Vec3, Float> quake = (pos, strength) -> {};
    private final ServerBossEvent bossBar = new ServerBossEvent(
        UUID.randomUUID(), Component.translatable("entity.mobcraft.colossus"), BossBarColor.PURPLE, BossBarOverlay.NOTCHED_10
    );
    private final List<Colossus.Wave> waves = new ArrayList<>();
    private int slamCooldown = 60;
    private int meleeCooldown;
    private int lastStride;
    private int spinTicks;
    private int repathTicks;
    private Path route;
    private final KingMoves moves = new KingMoves(this);
    public static final int MOVE_HOOK = 1;
    public static final int MOVE_YANK = 2;
    public static final int MOVE_GRAB = 3;

    public Colossus(EntityType<? extends Colossus> type, Level level) {
        super(type, level);
        this.xpReward = 500;
        this.setPersistenceRequired();
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 1500.0)
            .add(Attributes.ATTACK_DAMAGE, 30.0)
            .add(Attributes.ARMOR, 20.0)
            .add(Attributes.ARMOR_TOUGHNESS, 12.0)
            .add(Attributes.MOVEMENT_SPEED, 0.24)
            .add(Attributes.FOLLOW_RANGE, 64.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.STEP_HEIGHT, 2.5)
            .add(Attributes.FALL_DAMAGE_MULTIPLIER, 0.0);
    }

    public static void register() {
        MobAttributes.register(TYPE, Colossus::createAttributes);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SLAM, -1);
        builder.define(DATA_SPIN, 0);
        builder.define(DATA_SWING, 0);
        builder.define(DATA_MOVE, 0);
        builder.define(DATA_MOVE_TICK, 0);
        builder.define(DATA_CHAIN_ARM, 0);
        builder.define(DATA_CHAIN_X, 0.0F);
        builder.define(DATA_CHAIN_Y, 0.0F);
        builder.define(DATA_CHAIN_Z, 0.0F);
        builder.define(DATA_CHAIN, 0.0F);
    }

    public int slamTick() {
        return this.entityData.get(DATA_SLAM);
    }

    public int move() {
        return this.entityData.get(DATA_MOVE);
    }

    public int moveTick() {
        return this.entityData.get(DATA_MOVE_TICK);
    }

    public int chainArm() {
        return this.entityData.get(DATA_CHAIN_ARM);
    }

    public Vec3 chainEnd() {
        return new Vec3(
            this.entityData.get(DATA_CHAIN_X).floatValue(), this.entityData.get(DATA_CHAIN_Y).floatValue(), this.entityData.get(DATA_CHAIN_Z).floatValue()
        );
    }

    public float chainOut() {
        return this.entityData.get(DATA_CHAIN);
    }

    public int swingTicks() {
        return this.entityData.get(DATA_SWING);
    }

    public int spinTicks() {
        return this.entityData.get(DATA_SPIN);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WARDEN_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.45F;
    }

    @Override
    protected float getSoundVolume() {
        return 4.0F;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    public void tick() {
        super.tick();
        int stride = (int)(this.walkAnimation.position() / 2.6F);
        if (stride != this.lastStride) {
            this.lastStride = stride;
            if (this.walkAnimation.speed() > 0.15F) {
                this.footfall(0.6F);
            }
        }

        if (this.level().isClientSide()) {
            int slam = this.slamTick();
            if (slam == 20) {
                quake.accept(this.position(), 1.6F);
            }
        }
    }

    private void footfall(float strength) {
        if (this.level().isClientSide()) {
            quake.accept(this.position(), strength);

            for (int i = 0; i < 12; i++) {
                double a = this.random.nextDouble() * (float) (Math.PI * 2);
                this.level()
                    .addParticle(
                        ParticleTypes.LARGE_SMOKE,
                        this.getX() + Math.cos(a) * 2.5,
                        this.getY() + 0.1,
                        this.getZ() + Math.sin(a) * 2.5,
                        Math.cos(a) * 0.08,
                        0.02,
                        Math.sin(a) * 0.08
                    );
            }
        } else {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WARDEN_STEP, SoundSource.HOSTILE, 3.0F, 0.45F);
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 2.0F, 0.5F);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (Court.isCourt(level) && this.getY() < 60.0) {
            this.teleportTo(0.5, 103.0, 0.5);
        }

        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        if (this.spinTicks > 0) {
            this.entityData.set(DATA_SPIN, --this.spinTicks);
        }

        int sw = this.swingTicks();
        if (sw > 0) {
            this.entityData.set(DATA_SWING, sw - 1);
        }

        Player target = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 64.0, e -> e instanceof Player p && !p.isCreative() && !p.isSpectator());
        int slam = this.slamTick();
        this.moves.tickAlways(level);
        if (slam < 0 && this.moves.busy()) {
            this.moves.tick(level, target);
            this.tickWaves(level);
        } else {
            if (slam >= 0) {
                this.getNavigation().stop();
                if (target != null) {
                    this.getLookControl().setLookAt(target);
                }

                if (slam == 20) {
                    this.impact(level);
                }

                this.entityData.set(DATA_SLAM, slam + 1 >= 34 ? -1 : slam + 1);
            } else if (target != null) {
                this.getLookControl().setLookAt(target, 30.0F, 30.0F);
                double dist = this.distanceTo(target);
                if (this.moves.tryStart(level, target, dist)) {
                    this.tickWaves(level);
                    return;
                }

                if (--this.slamCooldown <= 0 && dist < 14.0) {
                    this.startMove();
                    this.entityData.set(DATA_SLAM, 0);
                    this.slamCooldown = 140;
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4.0F, 0.5F);
                } else if (dist < 5.5 && --this.meleeCooldown <= 0) {
                    this.startMove();
                    this.entityData.set(DATA_SWING, 12);
                    this.doHurtTarget(level, target);
                    this.meleeCooldown = 30;
                } else if (dist > 4.5) {
                    this.walkTowards(target);
                } else {
                    this.getNavigation().stop();
                    this.turnTowards(target);
                }
            }

            this.tickWaves(level);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.level().isClientSide()) {
            this.moves.stop();
        }

        if (this.level() instanceof ServerLevel server) {
            for (ItemStack stack : List.of(new ItemStack(Gloamite.TEMPLATE), new ItemStack(ThornCrown.ITEM))) {
                ItemEntity item = new ItemEntity(server, this.getX(), this.getY() + 2.0, this.getZ(), stack);
                item.setGlowingTag(true);
                item.setUnlimitedLifetime();
                server.addFreshEntity(item);
            }

            server.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY() + 4.0, this.getZ(), 400, 2.0, 4.0, 2.0, 0.4);
            server.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 5.0F, 0.4F);
            Court.killed(server);
        }
    }

    private void walkTowards(Player target) {
        if (this.distanceTo(target) < 28.0F && this.hasLineOfSight(target) && this.groundAhead(target)) {
            this.route = null;
            this.getNavigation().stop();
            this.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
        } else {
            boolean moved = this.route != null && this.route.getEndNode() != null && this.route.getEndNode().asBlockPos().distSqr(target.blockPosition()) > 9.0;
            if (this.route == null || this.route.isDone() || --this.repathTicks <= 0 && moved) {
                this.repathTicks = 20;
                this.route = this.getNavigation().createPath(target, 1);
                this.getNavigation().stop();
                if (this.route != null && !this.route.isDone()) {
                    this.route.advance();
                }
            }

            if (this.route != null) {
                while (!this.route.isDone()) {
                    Vec3 at = this.route.getEntityPosAtNode(this, this.route.getNextNodeIndex());
                    double dx = at.x - this.getX();
                    double dz = at.z - this.getZ();
                    if (dx * dx + dz * dz > 6.25) {
                        break;
                    }

                    this.route.advance();
                }

                if (!this.route.isDone()) {
                    Vec3 at = this.route.getNextEntityPos(this);
                    this.getMoveControl().setWantedPosition(at.x, at.y, at.z, 1.0);
                }
            }
        }
    }

    private boolean groundAhead(Player target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.01) {
            return true;
        } else {
            BlockPos ahead = BlockPos.containing(this.getX() + dx / len * 3.0, this.getY() - 0.5, this.getZ() + dz / len * 3.0);

            for (int i = 0; i < 4; i++) {
                if (!this.level().getBlockState(ahead.below(i)).isAir()) {
                    return true;
                }
            }

            return false;
        }
    }

    private void turnTowards(Player target) {
        float want = (float)(Mth.atan2(target.getZ() - this.getZ(), target.getX() - this.getX()) * 180.0F / (float)Math.PI) - 90.0F;
        this.setYRot(Mth.approachDegrees(this.getYRot(), want, 8.0F));
        this.setYBodyRot(this.getYRot());
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide()) {
            this.moves.stop();
        }

        super.remove(reason);
    }

    void startMove() {
        this.spinTicks = 20;
        this.entityData.set(DATA_SPIN, this.spinTicks);
    }

    private void impact(ServerLevel level) {
        Vec3 front = Vec3.directionFromRotation(0.0F, this.getYRot()).scale(3.0);
        Vec3 at = this.position().add(front);
        this.waves.add(new Colossus.Wave(at, 0.0F, new HashSet<>()));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3.0F, 0.4F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 1, 0.0, 0.0, 0.0, 0.0);
    }

    private void tickWaves(ServerLevel level) {
        this.waves.removeIf(wx -> wx.radius > 20.0F);

        for (Colossus.Wave w : this.waves) {
            w.radius += 0.55F;
            int points = Math.max(16, (int)(w.radius * 7.0F));

            for (int i = 0; i < points; i++) {
                double a = i * (float) (Math.PI * 2) / points;
                double x = w.center.x + Math.cos(a) * w.radius;
                double z = w.center.z + Math.sin(a) * w.radius;
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, w.center.y + 0.2, z, 1, 0.05, 0.1, 0.05, 0.0);
                if (i % 3 == 0) {
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, x, w.center.y + 0.1, z, 1, 0.0, 0.05, 0.0, 0.01);
                }
            }

            for (Player p : level.players()) {
                if (!p.isSpectator() && !p.isCreative() && !w.hit.contains(p.getUUID())) {
                    double dx = p.getX() - w.center.x;
                    double dz = p.getZ() - w.center.z;
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (!(Math.abs(d - w.radius) > 0.8) && !(Math.abs(p.getY() - w.center.y) > 2.5) && p.onGround()) {
                        w.hit.add(p.getUUID());
                        p.hurtServer(level, this.damageSources().mobAttack(this), 24.0F);
                        p.push(dx / d * 0.6, 1.1, dz / d * 0.6);
                        if (p instanceof ServerPlayer sp) {
                            sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
                        }
                    }
                }
            }
        }
    }

    private static final class Wave {
        final Vec3 center;
        float radius;
        final Set<UUID> hit;

        Wave(Vec3 center, float radius, Set<UUID> hit) {
            this.center = center;
            this.radius = radius;
            this.hit = hit;
        }
    }
}
