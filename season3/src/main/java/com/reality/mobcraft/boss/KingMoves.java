package com.reality.mobcraft.boss;

import com.reality.mobcraft.AntiCheat;
import com.reality.mobcraft.mob.kit.KitUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class KingMoves {
    static final int NONE = 0;
    static final int HOOK = 1;
    static final int YANK = 2;
    static final int GRAB = 3;
    static final int ARM_NONE = 0;
    static final int ARM_LEFT = 1;
    static final int ARM_RIGHT = 2;
    private static final int HOOK_AIM = 10;
    private static final int HOOK_FLY = 6;
    private static final int HOOK_PULL = 30;
    private static final float HOOK_DAMAGE = 6.0F;
    private static final int YANK_AIM = 8;
    private static final int YANK_LASH = 6;
    private static final int YANK_END = 26;
    private static final float CHUNK_DAMAGE = 18.0F;
    private static final float CHUNK_SPLASH = 8.0F;
    private static final int GRAB_REACH = 10;
    private static final int GRAB_HOLD = 20;
    private static final int GRAB_END = 36;
    private static final float GRAB_DAMAGE = 6.0F;
    private static final float WALL_DAMAGE = 16.0F;
    private static final int STARE_WARN = 20;
    private static final int STARE_FREEZE = 50;
    private static final int FROZEN = 60;
    private final Colossus king;
    private int move = 0;
    private int tick;
    private Player target;
    private boolean hooked;
    private boolean grabbed;
    private BlockPos pillar;
    private int hookCooldown = 100;
    private int yankCooldown = 160;
    private int grabCooldown = 120;
    private final List<FallingBlockEntity> chunk = new ArrayList<>();
    private final Map<UUID, Integer> stare = new HashMap<>();
    private final Map<UUID, KingMoves.Thrown> thrown = new HashMap<>();

    KingMoves(Colossus king) {
        this.king = king;
    }

    boolean busy() {
        return this.move != 0;
    }

    void tickAlways(ServerLevel level) {
        if (this.hookCooldown > 0) {
            this.hookCooldown--;
        }

        if (this.yankCooldown > 0) {
            this.yankCooldown--;
        }

        if (this.grabCooldown > 0) {
            this.grabCooldown--;
        }

        this.tickStare(level);
        this.tickChunk(level);
        this.tickThrown(level);
    }

    boolean tryStart(ServerLevel level, Player p, double dist) {
        if (dist < 6.5 && this.grabCooldown <= 0 && this.king.getRandom().nextInt(3) == 0) {
            this.start(3, p);
            this.grabCooldown = 300;
            this.king
                .level()
                .playSound(null, this.king.getX(), this.king.getY(), this.king.getZ(), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 2.0F, 0.5F);
            return true;
        } else if (dist > 10.0 && dist < 30.0 && this.hookCooldown <= 0 && this.king.hasLineOfSight(p)) {
            this.start(1, p);
            this.hookCooldown = 200;
            this.king.level().playSound(null, this.king.getX(), this.king.getY(), this.king.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 3.0F, 0.5F);
            return true;
        } else {
            if (dist > 8.0 && dist < 34.0 && this.yankCooldown <= 0 && Court.isCourt(level)) {
                BlockPos top = Court.pillarTop(level, this.king.position(), 30.0);
                if (top != null) {
                    this.start(2, p);
                    this.pillar = top;
                    this.yankCooldown = 240;
                    return true;
                }
            }

            return false;
        }
    }

    private void start(int which, Player p) {
        this.move = which;
        this.tick = 0;
        this.target = p;
        this.hooked = this.grabbed = false;
        this.king.startMove();
        this.king.getNavigation().stop();
        this.sync(0, Vec3.ZERO, 0.0F);
    }

    private void end() {
        this.move = 0;
        this.target = null;
        this.sync(0, Vec3.ZERO, 0.0F);
    }

    private void sync(int arm, Vec3 end, float out) {
        this.king.getEntityData().set(Colossus.DATA_MOVE, this.move);
        this.king.getEntityData().set(Colossus.DATA_MOVE_TICK, this.tick);
        this.king.getEntityData().set(Colossus.DATA_CHAIN_ARM, arm);
        this.king.getEntityData().set(Colossus.DATA_CHAIN_X, (float)end.x);
        this.king.getEntityData().set(Colossus.DATA_CHAIN_Y, (float)end.y);
        this.king.getEntityData().set(Colossus.DATA_CHAIN_Z, (float)end.z);
        this.king.getEntityData().set(Colossus.DATA_CHAIN, out);
    }

    void tick(ServerLevel level, Player ignored) {
        if (this.target != null && this.target.isAlive() && !this.target.isSpectator() && !this.target.isCreative() && this.target.level() == level) {
            this.king.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
            switch (this.move) {
                case 1:
                    this.tickHook(level);
                    break;
                case 2:
                    this.tickYank(level);
                    break;
                case 3:
                    this.tickGrab(level);
                    break;
                default:
                    this.end();
            }

            if (this.move != 0) {
                this.tick++;
            }
        } else {
            this.end();
        }
    }

    private void tickHook(ServerLevel level) {
        Vec3 at = this.target.position().add(0.0, 1.0, 0.0);
        if (this.tick < 10) {
            this.sync(1, at, 0.0F);
        } else if (this.tick < 16) {
            this.sync(1, at, (this.tick - 10 + 1.0F) / 6.0F);
        } else if (this.tick == 16) {
            if (!this.king.hasLineOfSight(this.target) || this.king.distanceTo(this.target) > 34.0F) {
                this.tick = 46;
            } else if (this.target.isBlocking()) {
                this.target.stopUsingItem();
                level.playSound(null, this.target.getX(), this.target.getY(), this.target.getZ(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1.5F, 0.8F);
                this.tick = 46;
            } else {
                this.hooked = true;
                this.target.hurtServer(level, this.king.damageSources().mobAttack(this.king), 6.0F);
                level.playSound(null, this.target.getX(), this.target.getY(), this.target.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
            }

            this.sync(1, at, 1.0F);
        } else if (this.hooked && this.tick < 46) {
            Vec3 front = this.king.position().add(Vec3.directionFromRotation(0.0F, this.king.getYRot()).scale(3.5));
            Vec3 to = front.subtract(this.target.position());
            if (to.horizontalDistance() < 2.5) {
                this.tick = 46;
            } else {
                Vec3 pull = new Vec3(to.x, 0.0, to.z).normalize().scale(1.1).add(0.0, this.target.onGround() ? 0.35 : 0.05, 0.0);
                push(this.target, pull);
            }

            this.sync(1, at, 1.0F);
        } else {
            int back = this.tick - 46;
            float out = 1.0F - (back + 1.0F) / 6.0F;
            if (out <= 0.0F) {
                this.end();
                return;
            }

            this.sync(1, at, out);
        }
    }

    private void tickYank(ServerLevel level) {
        Vec3 top = Vec3.atCenterOf(this.pillar);
        if (this.tick < 8) {
            this.sync(2, top, 0.0F);
        } else if (this.tick < 14) {
            this.sync(2, top, (this.tick - 8 + 1.0F) / 6.0F);
        } else if (this.tick == 14) {
            if (!this.rip(level)) {
                this.end();
                return;
            }

            this.sync(2, top, 1.0F);
        } else if (this.tick < 26) {
            Vec3 at = this.chunk.isEmpty() ? top : this.chunk.get(0).position();
            float out = this.tick < 20 ? 1.0F : (26 - this.tick) / 6.0F;
            this.sync(2, at, out);
        } else {
            this.end();
        }
    }

    private boolean rip(ServerLevel level) {
        List<BlockPos> blocks = new ArrayList<>();

        for (int dy = 0; dy >= -1; dy--) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = this.pillar.offset(dx, dy, dz);
                    if (!level.getBlockState(p).isAir()) {
                        blocks.add(p);
                    }
                }
            }
        }

        if (blocks.isEmpty()) {
            return false;
        } else {
            Vec3 from = Vec3.atCenterOf(this.pillar);
            Vec3 aim = this.target.position().add(0.0, 1.0, 0.0).add(this.target.getDeltaMovement().scale(8.0));
            Vec3 d = aim.subtract(from);
            double flat = Math.sqrt(d.x * d.x + d.z * d.z);
            double time = Mth.clamp(flat / 1.1, 8.0, 30.0);
            double drag = (1.0 - Math.pow(0.98, time)) / (time * 0.02);
            Vec3 v = new Vec3(d.x / time / drag, (d.y + 0.02 * time * time) / time / drag, d.z / time / drag);
            this.chunk.clear();

            for (BlockPos p : blocks) {
                FallingBlockEntity e = FallingBlockEntity.fall(level, p, level.getBlockState(p));
                e.disableDrop();
                e.setDeltaMovement(Vec3.ZERO);
                e.push(v.x, v.y, v.z);
                this.chunk.add(e);
            }

            level.playSound(null, from.x, from.y, from.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 3.0F, 0.4F);
            level.playSound(null, from.x, from.y, from.z, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 3.0F, 0.5F);
            level.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()),
                from.x,
                from.y,
                from.z,
                40,
                1.0,
                1.0,
                1.0,
                0.1
            );
            return true;
        }
    }

    private void tickChunk(ServerLevel level) {
        if (!this.chunk.isEmpty()) {
            boolean shatter = false;
            Player hit = null;

            for (FallingBlockEntity e : this.chunk) {
                if (e.isRemoved() || e.onGround() || e.horizontalCollision || e.tickCount > 80) {
                    shatter = true;
                }

                for (Player p : level.getEntitiesOfClass(Player.class, e.getBoundingBox().inflate(0.9))) {
                    if (!p.isCreative() && !p.isSpectator()) {
                        hit = p;
                        shatter = true;
                    }
                }
            }

            if (shatter) {
                FallingBlockEntity lead = this.chunk.get(0);
                Vec3 at = lead.position();
                if (hit != null) {
                    hit.hurtServer(level, this.king.damageSources().mobAttack(this.king), 18.0F);
                    push(hit, lead.getDeltaMovement().normalize().scale(1.2).add(0.0, 0.5, 0.0));
                }

                for (Player px : level.getEntitiesOfClass(Player.class, new AABB(at, at).inflate(3.0))) {
                    if (px != hit && !px.isCreative() && !px.isSpectator()) {
                        px.hurtServer(level, this.king.damageSources().mobAttack(this.king), 8.0F);
                    }
                }

                for (FallingBlockEntity e : this.chunk) {
                    BlockState s = e.getBlockState();
                    BlockPos where = e.blockPosition();
                    if (level.getBlockState(where).is(s.getBlock())) {
                        level.setBlock(where, Blocks.AIR.defaultBlockState(), 3);
                    }

                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), e.getX(), e.getY() + 0.5, e.getZ(), 30, 0.5, 0.5, 0.5, 0.15);
                    e.discard();
                }

                level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0F, 0.7F);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.HOSTILE, 3.0F, 0.6F);
                this.chunk.clear();
            }
        }
    }

    private void tickGrab(ServerLevel level) {
        if (this.tick < 10) {
            this.sync(0, Vec3.ZERO, 0.0F);
        } else {
            if (this.tick == 10) {
                if (this.king.distanceTo(this.target) > 7.5 || !this.king.hasLineOfSight(this.target)) {
                    this.tick = 32;
                    return;
                }

                this.grabbed = true;
                this.target.hurtServer(level, this.king.damageSources().mobAttack(this.king), 6.0F);
                level.playSound(
                    null, this.target.getX(), this.target.getY(), this.target.getZ(), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 2.0F, 0.6F
                );
            }

            if (this.grabbed && this.tick < 30) {
                Vec3 hand = this.hand();
                this.target.setDeltaMovement(Vec3.ZERO);
                this.target.resetFallDistance();
                if (this.target instanceof ServerPlayer sp) {
                    AntiCheat.exempt(sp, 80);
                    sp.teleportTo(hand.x, hand.y, hand.z);
                } else {
                    this.target.teleportTo(hand.x, hand.y, hand.z);
                }
            } else if (this.grabbed && this.tick == 30) {
                Vec3 from = this.target.position();
                Vec3 at = Court.isCourt(level) ? Court.nearestPillar(level, from, 30.0) : null;
                Vec3 dir = at != null ? at.subtract(from) : Vec3.directionFromRotation(0.0F, this.king.getYRot() + 90.0F);
                dir = new Vec3(dir.x, 0.0, dir.z).normalize();
                push(this.target, dir.scale(1.9).add(0.0, 0.3, 0.0));
                if (this.target instanceof ServerPlayer sp) {
                    this.thrown.put(sp.getUUID(), new KingMoves.Thrown(sp, dir, this.king.tickCount + 30));
                }

                level.playSound(null, from.x, from.y, from.z, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3.0F, 0.6F);
                this.grabbed = false;
            } else if (this.tick >= 36) {
                this.end();
            }
        }
    }

    private Vec3 hand() {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.king.yBodyRot);
        Vec3 side = Vec3.directionFromRotation(0.0F, this.king.yBodyRot + 90.0F);
        return this.king.position().add(fwd.scale(4.4)).add(side.scale(1.6)).add(0.0, 5.4, 0.0);
    }

    private void tickThrown(ServerLevel level) {
        this.thrown
            .values()
            .removeIf(
                t -> {
                    ServerPlayer p = t.player();
                    if (p.isAlive() && p.level() == level && this.king.tickCount <= t.until()) {
                        for (double up : new double[]{0.3, 1.3}) {
                            BlockPos ahead = BlockPos.containing(p.getX() + t.dir().x * 0.8, p.getY() + up, p.getZ() + t.dir().z * 0.8);
                            BlockState s = level.getBlockState(ahead);
                            if (!s.isAir() && !s.getCollisionShape(level, ahead).isEmpty()) {
                                p.hurtServer(level, this.king.damageSources().mobAttack(this.king), 16.0F);
                                KitUtil.effect(p, MobEffects.SLOWNESS, 60, 1);
                                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.5F, 0.5F);
                                level.sendParticles(
                                    new BlockParticleOption(ParticleTypes.BLOCK, s),
                                    ahead.getX() + 0.5,
                                    ahead.getY() + 0.5,
                                    ahead.getZ() + 0.5,
                                    40,
                                    0.5,
                                    0.5,
                                    0.5,
                                    0.2
                                );
                                if (s.is(Blocks.POLISHED_BLACKSTONE_BRICKS)) {
                                    level.setBlock(ahead, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 3);
                                }

                                push(p, t.dir().scale(-0.3).add(0.0, 0.2, 0.0));
                                return true;
                            }
                        }

                        return p.onGround() && this.king.tickCount > t.until() - 24;
                    } else {
                        return true;
                    }
                }
            );
    }

    private void tickStare(ServerLevel level) {
        Vec3 eyes = this.king.getEyePosition().add(0.0, 0.6, 0.0);

        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, this.king.getBoundingBox().inflate(40.0))) {
            if (!p.isCreative() && !p.isSpectator()) {
                Vec3 to = eyes.subtract(p.getEyePosition());
                double d = to.length();
                boolean looking = d > 1.0 && p.getViewVector(1.0F).dot(to.scale(1.0 / d)) > Math.cos(Math.atan2(1.6, d)) && p.hasLineOfSight(this.king);
                int prev = this.stare.getOrDefault(p.getUUID(), 0);
                int s = prev < 0 ? prev + 1 : Math.max(0, prev + (looking ? 1 : -2));
                if (s == 20 && looking) {
                    level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.5F, 0.6F);
                    p.sendSystemMessage(Component.literal("Don't look into its eyes.").withStyle(ChatFormatting.DARK_PURPLE), true);
                }

                if (s >= 50) {
                    s = -40;
                    KitUtil.effect(p, MobEffects.SLOWNESS, 60, 9);
                    KitUtil.effect(p, MobEffects.DARKNESS, 100, 0);
                    KitUtil.effect(p, MobEffects.WEAKNESS, 60, 1);
                    level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2.0F, 0.5F);
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1.0, p.getZ(), 60, 0.4, 0.8, 0.4, 0.05);
                    p.sendSystemMessage(Component.literal("You looked into its eyes.").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
                }

                if (s == 0) {
                    this.stare.remove(p.getUUID());
                } else {
                    this.stare.put(p.getUUID(), s);
                }
            } else {
                this.stare.remove(p.getUUID());
            }
        }
    }

    private static void push(Entity e, Vec3 v) {
        e.setDeltaMovement(v);
        e.resetFallDistance();
        if (e instanceof ServerPlayer sp) {
            sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
            AntiCheat.exempt(sp, 80);
        }
    }

    void stop() {
        for (FallingBlockEntity e : this.chunk) {
            e.discard();
        }

        this.chunk.clear();
        this.thrown.clear();
        this.end();
    }

    private record Thrown(ServerPlayer player, Vec3 dir, int until) {
    }
}
