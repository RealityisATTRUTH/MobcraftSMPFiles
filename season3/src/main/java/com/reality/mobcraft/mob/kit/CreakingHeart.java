package com.reality.mobcraft.mob.kit;

import com.mojang.math.Transformation;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.Hit;
import com.reality.mobcraft.mob.kit.moves.Scenery;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CreakingHeartBlock;
import net.minecraft.world.level.block.state.properties.CreakingHeartState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.reality.mobcraft.mob.kit.moves.Hit.effect;

/**
 * The Creaking's Heart Link. A creaking heart floats where they put it, beating, and nothing can hurt them
 * while it's there and they stay near it. Every hit it takes for them shows the way to it. Enemies break it by
 * hitting it, which hurts the Creaking. It's made of display entities, not a real block, so it can't be
 * mined, moved or left behind.
 */
public final class CreakingHeart {

    private static final int TICKS = 400;
    static final double REACH = 24;
    private static final double PLACE_REACH = 10;
    private static final int HITS = 5;
    private static final int HIT_EVERY = 8;            // ticks, so clicking faster than a real swing doesn't help
    private static final int BEAT = 16;
    private static final float SMALL = 0.8f, BIG = 0.98f;
    private static final float BACKLASH = 4;           // hearts
    static final int AMBER = 0xFF7A1E;

    private static final class Heart {
        final ServerPlayer owner;
        final Display.BlockDisplay block;
        final Interaction box;
        final Vec3 at;
        int age;
        int hits = HITS;
        int nextHit;
        int nextTrail;

        Heart(ServerPlayer owner, Display.BlockDisplay block, Interaction box, Vec3 at) {
            this.owner = owner;
            this.block = block;
            this.box = box;
            this.at = at;
        }
    }

    private static final Map<UUID, Heart> HEARTS = new HashMap<>();

    private CreakingHeart() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HEARTS.clear());
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                player instanceof ServerPlayer attacker && entity instanceof Interaction ? struck(attacker, entity) : InteractionResult.PASS);
    }

    /** Against whatever they're looking at, or hanging in the air if that's too far off. */
    static void place(ServerPlayer owner) {
        remove(owner);
        HitResult hit = owner.pick(PLACE_REACH, 1, false);
        Vec3 at = hit.getLocation();
        if (hit instanceof BlockHitResult face && hit.getType() == HitResult.Type.BLOCK) at = at.add(face.getDirection().getUnitVec3().scale(0.75));
        ServerLevel level = owner.level();
        Display.BlockDisplay block = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
        Interaction box = EntityTypes.INTERACTION.create(level, EntitySpawnReason.TRIGGERED);
        if (block == null || box == null) return;
        block.setBlockState(Blocks.CREAKING_HEART.defaultBlockState().setValue(CreakingHeartBlock.STATE, CreakingHeartState.AWAKE));
        block.setTransformation(sized(0.05f));
        block.setGlowColorOverride(AMBER);
        block.setGlowingTag(true);
        block.setPos(at);
        box.setWidth(BIG);
        box.setHeight(BIG);
        box.setResponse(true);
        box.setPos(at.x, at.y - BIG / 2, at.z);
        Scenery.show(level, block, TICKS + 20);
        Scenery.show(level, box, TICKS + 20);
        HEARTS.put(owner.getUUID(), new Heart(owner, block, box, at));
        Fx.line(level, Fx.dust(AMBER, 1.4f), Fx.chest(owner), at, 0.2);
        Fx.soundAt(level, at, SoundEvents.CREAKING_HEART_SPAWN, 2, 1);
        Fx.soundAt(level, at, SoundEvents.CREAKING_HEART_PLACE, 1.5f, 0.8f);
    }

    /** True if the heart takes this hit instead. */
    static boolean takes(ServerPlayer owner) {
        Heart heart = HEARTS.get(owner.getUUID());
        if (heart == null || heart.block.level() != owner.level() || owner.position().distanceTo(heart.at) > REACH) return false;
        if (heart.age >= heart.nextTrail) {
            heart.nextTrail = heart.age + 5;
            Fx.line(owner.level(), Fx.dust(AMBER, 1.2f), Fx.chest(owner), heart.at, 0.35);
            Fx.burst(owner.level(), Fx.block(Blocks.PALE_OAK_LOG), Fx.chest(owner), 12, 0.3, 0.05);
            Fx.sound(owner, SoundEvents.CREAKING_SWAY, 1.5f, 1);
            Fx.soundAt(owner.level(), heart.at, SoundEvents.CREAKING_HEART_HURT, 1.5f, 1);
        }
        return true;
    }

    private static InteractionResult struck(ServerPlayer attacker, Entity entity) {
        Heart heart = HEARTS.values().stream().filter(h -> h.box == entity).findFirst().orElse(null);
        if (heart == null) return InteractionResult.PASS;
        if (attacker == heart.owner || attacker.isAlliedTo(heart.owner) || attacker.isSpectator() || heart.age < heart.nextHit) return InteractionResult.SUCCESS;
        heart.nextHit = heart.age + HIT_EVERY;
        heart.hits--;
        ServerLevel level = attacker.level();
        Fx.burst(level, Fx.block(Blocks.RESIN_BLOCK), heart.at, 25, 0.35, 0.1);
        Fx.soundAt(level, heart.at, SoundEvents.CREAKING_HEART_HIT, 2, 1.3f - heart.hits * 0.1f);
        if (heart.hits > 0) {
            KitUtil.actionBar(heart.owner, "Someone is breaking your heart! " + heart.hits + (heart.hits == 1 ? " hit left." : " hits left."));
            return InteractionResult.SUCCESS;
        }
        ServerPlayer owner = heart.owner;
        Fx.line(level, Fx.dust(AMBER, 2), heart.at, Fx.chest(owner), 0.2);
        remove(owner);
        owner.hurtServer(owner.level(), owner.damageSources().playerAttack(attacker), BACKLASH * 2);
        Hit.effects(effect(MobEffects.SLOWNESS, 3, 3), effect(MobEffects.WEAKNESS, 3, 1)).apply(owner, owner);
        Fx.sound(owner, SoundEvents.CREAKING_TWITCH, 2, 0.8f);
        KitUtil.actionBar(owner, "Your heart broke.");
        return InteractionResult.SUCCESS;
    }

    private static void tick() {
        for (Heart heart : List.copyOf(HEARTS.values())) {
            heart.age++;
            if (heart.age >= TICKS || !heart.owner.isAlive() || heart.owner.isRemoved() || heart.block.isRemoved() || heart.box.isRemoved()) {
                remove(heart.owner);
                continue;
            }
            int beat = heart.age % BEAT;
            if (beat == 1 || beat == 5) {
                heart.block.setTransformationInterpolationDelay(0);
                heart.block.setTransformationInterpolationDuration(beat == 1 ? 3 : 9);
                heart.block.setTransformation(sized(beat == 1 ? BIG : SMALL));
            }
            if (beat == 1 && heart.block.level() instanceof ServerLevel level) {
                Fx.burst(level, Fx.dust(AMBER, 0.9f), heart.at, 4, 0.5, 0);
                Fx.soundAt(level, heart.at, SoundEvents.CREAKING_HEART_IDLE, 0.9f, 1);
            }
        }
    }

    static void remove(ServerPlayer owner) {
        Heart heart = HEARTS.remove(owner.getUUID());
        if (heart == null) return;
        if (heart.block.level() instanceof ServerLevel level) {
            Fx.burst(level, Fx.block(Blocks.CREAKING_HEART), heart.at, 40, 0.4, 0.1);
            Fx.burst(level, ParticleTypes.POOF, heart.at, 8, 0.3, 0.02);
            Fx.soundAt(level, heart.at, SoundEvents.CREAKING_HEART_BREAK, 2, 0.9f);
        }
        heart.block.discard();
        heart.box.discard();
    }

    /** About its middle. */
    private static Transformation sized(float size) {
        return new Transformation(new Vector3f(-size / 2, -size / 2, -size / 2), null, new Vector3f(size, size, size), null);
    }
}
