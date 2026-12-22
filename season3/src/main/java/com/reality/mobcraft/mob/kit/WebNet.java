package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.mob.kit.moves.Fx;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** A web the Spider has thrown. It wraps up the first enemy it touches, or sticks to whatever it hits for a moment. */
public final class WebNet extends ThrowableProjectile {

    private static final float SPEED = 1.4f;
    private static final double WIDE = 0.3;            // it's bigger than the point in its middle, so near misses count
    private static final int FLIGHT_TICKS = 30;
    private static final int STUCK_TICKS = 40;
    private static final int FLYING = -1;

    private static final EntityDataAccessor<Integer> DATA_STUCK = SynchedEntityData.defineId(WebNet.class, EntityDataSerializers.INT);

    public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MobCraft.id("web_net"));
    public static final EntityType<WebNet> ENTITY = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.of(WebNet::new, MobCategory.MISC).noLootTable().noSave().noSummon()
                    .sized(0.5f, 0.5f).eyeHeight(0.25f).clientTrackingRange(6).updateInterval(2).build(KEY));

    private int stuckFor;

    public WebNet(EntityType<WebNet> type, Level level) {
        super(type, level);
    }

    /** Touching the class registers the entity. Called once at startup. */
    public static void register() {}

    static void launch(ServerPlayer owner, Vec3 look) {
        WebNet net = new WebNet(ENTITY, owner.level());
        net.setOwner(owner);
        Vec3 from = owner.getEyePosition().add(look.scale(0.6 * owner.getScale()));
        net.setPos(from.x, from.y - net.getBbHeight() / 2, from.z);
        net.shoot(look.x, look.y + 0.04, look.z, SPEED, 0);
        owner.level().addFreshEntity(net);
    }

    /** What it's stuck to: the way that surface faces, or null in the air. */
    public Direction stuckOn() {
        int side = entityData.get(DATA_STUCK);
        return side == FLYING ? null : Direction.from3DDataValue(side);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STUCK, FLYING);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.02;
    }

    @Override
    public void tick() {
        if (stuckOn() != null) {
            baseTick();
            if (level() instanceof ServerLevel server && ++stuckFor > STUCK_TICKS) fallApart(server);
            return;
        }
        super.tick();
        if (!(level() instanceof ServerLevel server) || isRemoved() || stuckOn() != null) return;
        for (Entity near : server.getEntities(this, getBoundingBox().inflate(WIDE), this::canHitEntity)) {
            onHit(new EntityHitResult(near));
            return;
        }
        if (tickCount > FLIGHT_TICKS || !(getOwner() instanceof ServerPlayer)) fallApart(server);
    }

    /** Flies past teammates and anything harmless. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && getOwner() instanceof ServerPlayer owner && UltimateFx.isEnemy(owner, entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level() instanceof ServerLevel && getOwner() instanceof ServerPlayer owner && hit.getEntity() instanceof LivingEntity target) {
            Webbed.wrap(owner, target);
            discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 at = hit.getLocation();
        setPos(at.x, at.y - getBbHeight() / 2, at.z);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_STUCK, hit.getDirection().get3DDataValue());
        Fx.soundAt(server, at, SoundEvents.COBWEB_PLACE, 1.2f, 0.8f);
    }

    private void fallApart(ServerLevel level) {
        Fx.burst(level, ParticleTypes.ITEM_COBWEB, position().add(0, getBbHeight() / 2, 0), 14, 0.4, 0.03);
        Fx.soundAt(level, position(), SoundEvents.COBWEB_BREAK, 0.7f, 1.2f);
        discard();
    }
}
