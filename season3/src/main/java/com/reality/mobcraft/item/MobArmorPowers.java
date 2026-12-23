package com.reality.mobcraft.item;

import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.kit.Cooldowns;
import com.reality.mobcraft.mob.kit.CreakingKit;
import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.UltimateFx;
import com.reality.mobcraft.mob.kit.moves.Fx;
import com.reality.mobcraft.mob.kit.moves.GroundFx;
import com.reality.mobcraft.mob.kit.moves.Moves;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What the mob items on armor do (MobArmor). The ones that change a rule of the game itself are asked from
 * mixins: MobArmorPlayerMixin, MobArmorEntityMixin, MobArmorVisibilityMixin, and for the Strider Boots ride/LavaWalk.
 * The Little Allay has a file of its own, AllayHelper.
 */
public final class MobArmorPowers {

    private static final int SECOND = 20;

    private static final double SCARED_RANGE = 16;
    private static final double RAM_REACH = 1.8;
    private static final float RAM_DAMAGE = 2;
    private static final int RAM_COOLDOWN = 3 * SECOND;
    private static final double SQUAWK_RANGE = 10;
    private static final double SQUAWK_FORGET = 14;
    private static final int SQUAWK_COOLDOWN = 4 * SECOND;
    private static final float PET_DAMAGE = 1.25f;
    private static final int MOSS_RANGE = 12;
    private static final double AIR_BONUS = 4;             // 1 + this is how many times as long it lasts
    private static final float BEHIND_DAMAGE = 0.5f;
    private static final float UNSEEN_DAMAGE = 0.7f;
    private static final float SNEAK_DAMAGE = 0.6f;
    private static final float HUNGER = 0.5f;
    private static final double CLOAK_VISIBILITY = 0.5;
    private static final int SHIELD_DOWN = 3 * SECOND;
    private static final float CROSSBOW_TIME = 0.75f;
    private static final double SLIDE_SPEED = 0.12;
    private static final double STOMP_FALL = 4;
    private static final double STOMP_RADIUS = 3;
    private static final int STOMP_BURN = 4;                // seconds
    private static final int CHARGED_HITS = 3;
    private static final int STRUCK_TICKS = SECOND;        // how long it takes the fire of a strike to be put out
    private static final float ZAP_DAMAGE = 4;
    private static final double ZAP_JUMP = 4;
    private static final int STRIKE_CHANCE = 45;            // about once in this many seconds, out in a thunderstorm

    /** Who each Parrot Wings wearer has already been warned about. */
    private static final Map<UUID, Set<UUID>> WARNED = new HashMap<>();
    /** Hits each Storm Coils wearer has left. */
    private static final Map<UUID, Integer> CHARGE = new HashMap<>();
    /** How far each Magma Soles wearer has fallen so far. */
    private static final Map<UUID, Double> FALLS = new HashMap<>();
    private static final KitUtil.Timers STRUCK = new KitUtil.Timers();
    private static boolean zapping;

    private MobArmorPowers() {}

    static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damage, blocked) -> {
            if (!(source.getEntity() instanceof ServerPlayer attacker) || source.getDirectEntity() != attacker || attacker == victim) return;
            if (source.is(DamageTypes.THORNS)) return;
            if (blocked) knockShieldDown(attacker, victim);
            else zap(attacker, victim);
        });
    }

    /** Every tick, from ArmorUpgrades. */
    static void tick(ServerPlayer player) {
        KitUtil.modifier(player, Attributes.OXYGEN_BONUS, "mob_item_nautilus_cap", AIR_BONUS, AttributeModifier.Operation.ADD_VALUE,
                MobArmor.wears(player, MobArmor.NAUTILUS_CAP));
        AllayHelper.tick(player);
        if (MobArmor.wears(player, MobArmor.STORM_COILS)) coils(player);
        else CHARGE.remove(player.getUUID());
        if (MobArmor.wears(player, MobArmor.MAGMA_SOLES)) stomp(player);
        else FALLS.remove(player.getUUID());
        // The sliding itself happens on the player's own game. From here it's a fall this slow.
        if (MobArmor.wears(player, MobArmor.SPINNERET) && player.getKnownMovement().y >= -SLIDE_SPEED * 1.5) player.resetFallDistance();
        MobArmor.Piece head = MobArmor.get(player.getItemBySlot(EquipmentSlot.HEAD).get(ModItems.ARMOR_UPGRADE));
        if (head == null) return;
        switch (head.id()) {
            case MobArmor.CAT_EARS -> {
                if (player.tickCount % 10 == 0) {
                    KitUtil.calmAllies(player, SCARED_RANGE, Set.of(EntityTypes.CREEPER, EntityTypes.PHANTOM));
                }
            }
            case MobArmor.WOLF_HOOD -> {
                if (player.tickCount % 10 == 0) KitUtil.calmAllies(player, SCARED_RANGE, Set.of(EntityTypes.WOLF));
            }
            case MobArmor.GOAT_HORNS -> ram(player);
            case MobArmor.PARROT_WINGS -> {
                if (player.tickCount % 5 == 0) lookBehind(player);
            }
            case MobArmor.ANCIENT_MOSS -> {
                if (player.tickCount % 20 == 0) sparkle(player);
            }
            default -> { }
        }
    }

    static void forget(ServerPlayer player) {
        WARNED.remove(player.getUUID());
        CHARGE.remove(player.getUUID());
        FALLS.remove(player.getUUID());
        STRUCK.stop(player);
        AllayHelper.forget(player);
    }

    // --- Helmets -------------------------------------------------------------------------------

    private static void ram(ServerPlayer player) {
        if (!player.isSprinting() || Cooldowns.remaining(player, MobArmor.GOAT_HORNS) > 0) return;
        Vec3 way = Moves.flatLook(player);
        for (LivingEntity enemy : UltimateFx.enemies(player, RAM_REACH + 1)) {
            Vec3 to = enemy.position().subtract(player.position()).multiply(1, 0, 1);
            if (to.length() > RAM_REACH || to.lengthSqr() > 1.0E-4 && to.normalize().dot(way) < 0.6) continue;
            Cooldowns.start(player, MobArmor.GOAT_HORNS, RAM_COOLDOWN);
            enemy.hurtServer(player.level(), player.damageSources().mobAttack(player), RAM_DAMAGE);
            UltimateFx.throwFrom(enemy, player.position(), 1.0, 0.4);
            Fx.sound(player, SoundEvents.GOAT_RAM_IMPACT, 1.2f, 1);
            Fx.burst(player.level(), ParticleTypes.CLOUD, enemy.position().add(0, 0.6, 0), 8, 0.3, 0.05);
            return;
        }
    }

    /** Warns about each enemy once, until they've gone away again. Monsters only count when they're after you. */
    private static void lookBehind(ServerPlayer player) {
        Set<UUID> warned = WARNED.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
        List<LivingEntity> near = UltimateFx.enemies(player, SQUAWK_FORGET);
        warned.removeIf(id -> near.stream().noneMatch(e -> e.getUUID().equals(id)));
        Vec3 look = Moves.flatLook(player);
        for (LivingEntity enemy : near) {
            if (enemy.distanceTo(player) > SQUAWK_RANGE || enemy instanceof Mob mob && mob.getTarget() != player) continue;
            Vec3 to = enemy.position().subtract(player.position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 1.0E-4 || to.normalize().dot(look) > -0.25 || !warned.add(enemy.getUUID())) continue;
            if (Cooldowns.remaining(player, MobArmor.PARROT_WINGS) > 0) continue;
            Cooldowns.start(player, MobArmor.PARROT_WINGS, SQUAWK_COOLDOWN);
            Fx.sound(player, SoundEvents.PARROT_AMBIENT, 1, 1.3f);
            Fx.sound(player, SoundEvents.PARROT_HURT, 0.8f, 1.2f);
            KitUtil.actionBar(player, "Squawk! Something's behind you.");
        }
    }

    /** Only the wearer sees it: a sparkle on each one, and a trail up to the open air if it's buried. */
    private static void sparkle(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos at = player.blockPosition();
        for (int x = SectionPos.blockToSectionCoord(at.getX() - MOSS_RANGE); x <= SectionPos.blockToSectionCoord(at.getX() + MOSS_RANGE); x++) {
            for (int z = SectionPos.blockToSectionCoord(at.getZ() - MOSS_RANGE); z <= SectionPos.blockToSectionCoord(at.getZ() + MOSS_RANGE); z++) {
                if (!level.hasChunk(x, z)) continue;
                for (BlockEntity block : level.getChunk(x, z).getBlockEntities().values()) {
                    if (!(block instanceof BrushableBlockEntity) || !block.getBlockPos().closerThan(at, MOSS_RANGE)) continue;
                    BlockPos open = block.getBlockPos().above();
                    for (int up = 0; up < MOSS_RANGE && level.getBlockState(open).isSolidRender(); up++) open = open.above();
                    level.sendParticles(player, ParticleTypes.GLOW, true, true, open.getX() + 0.5, open.getY() + 0.25, open.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
                    level.sendParticles(player, ParticleTypes.WAX_ON, true, true, open.getX() + 0.5, open.getY() + 0.1, open.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0);
                }
            }
        }
    }

    // --- Boots ---------------------------------------------------------------------------------

    /** Landing after a long enough fall burns everyone close by. The fall still hurts the wearer as usual. */
    private static void stomp(ServerPlayer player) {
        if (!player.onGround()) {
            FALLS.put(player.getUUID(), player.isInWater() ? 0 : (double) player.fallDistance);
            return;
        }
        Double fell = FALLS.remove(player.getUUID());
        if (fell == null || fell < STOMP_FALL) return;
        Moves.pulse(STOMP_RADIUS, (owner, target) -> target.igniteForSeconds(STOMP_BURN)).run(player);
        Fx.shockwave(player, ParticleTypes.FLAME, STOMP_RADIUS, 4);
        GroundFx.cracks(player, player.position(), 4, STOMP_RADIUS, 40);
        Fx.sound(player, SoundEvents.FIRECHARGE_USE, 1, 0.7f);
        Fx.sound(player, SoundEvents.MACE_SMASH_GROUND, 0.7f, 0.8f);
    }

    // --- Damage --------------------------------------------------------------------------------------

    /** Called for all damage, before it's applied (ArmorUpgrades.modifyIncoming). */
    static float modifyDamage(LivingEntity victim, DamageSource source, float amount) {
        if (source.getEntity() instanceof Mob pet && ownerOf(pet) instanceof Player owner && MobArmor.wears(owner, MobArmor.WOLF_HOOD)) amount *= PET_DAMAGE;
        if (!(victim instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        if (player.isShiftKeyDown() && MobArmor.wears(player, MobArmor.SCUTE_GREAVES)) amount *= SNEAK_DAMAGE;
        if (MobArmor.wears(player, MobArmor.TURTLE_SHELL) && fromBehind(player, source)) {
            amount *= BEHIND_DAMAGE;
            Fx.sound(player, SoundEvents.SHIELD_BLOCK.value(), 0.6f, 0.7f);
        }
        if (source.getEntity() != null && MobArmor.wears(player, MobArmor.CREAKING_HEART) && !CreakingKit.watched(player)) amount *= UNSEEN_DAMAGE;
        return amount;
    }

    private static Entity ownerOf(Mob pet) {
        String owner = pet.getAttached(MobAttachments.OWNER);
        if (owner != null) return pet.level().getServer().getPlayerList().getPlayer(UUID.fromString(owner));
        return pet instanceof OwnableEntity ownable ? ownable.getOwner() : null;
    }

    private static boolean fromBehind(ServerPlayer player, DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null) return false;
        Vec3 to = from.subtract(player.position()).multiply(1, 0, 1);
        return to.lengthSqr() > 1.0E-4 && to.normalize().dot(Moves.flatLook(player)) < -0.3;
    }

    private static void knockShieldDown(ServerPlayer attacker, LivingEntity victim) {
        if (!MobArmor.wears(attacker, MobArmor.RAVAGER_HARNESS) || !(victim instanceof ServerPlayer blocker) || !blocker.isUsingItem()) return;
        blocker.getCooldowns().addCooldown(blocker.getUseItem(), SHIELD_DOWN);
        blocker.stopUsingItem();
        Fx.sound(blocker, SoundEvents.SHIELD_BREAK.value(), 1, 0.8f);
        Fx.sound(attacker, SoundEvents.RAVAGER_ATTACK, 0.8f, 1.2f);
    }

    // --- Storm Coils ------------------------------------------------------------------------------------

    /** Lightning doesn't hurt a Storm Coils wearer, and nor does the fire it starts. It fills the coils. */
    static boolean blocksDamage(LivingEntity victim, DamageSource source) {
        if (!(victim instanceof ServerPlayer player) || !MobArmor.wears(player, MobArmor.STORM_COILS)) return false;
        if (source.is(DamageTypeTags.IS_FIRE)) return STRUCK.active(player); // what the lightning set alight
        if (!source.is(DamageTypeTags.IS_LIGHTNING)) return false;
        charge(player);
        return true;
    }

    private static void charge(ServerPlayer player) {
        CHARGE.put(player.getUUID(), CHARGED_HITS);
        STRUCK.start(player, STRUCK_TICKS);
        Fx.sound(player, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.8f);
        KitUtil.actionBar(player, "Storm Coils charged: your next " + CHARGED_HITS + " hits zap.");
    }

    private static void coils(ServerPlayer player) {
        ServerLevel level = player.level();
        if (STRUCK.active(player)) {
            player.clearFire();
            if (level.getBlockState(player.blockPosition()).is(BlockTags.FIRE)) level.removeBlock(player.blockPosition(), false);
        }
        int charge = CHARGE.getOrDefault(player.getUUID(), 0);
        if (charge > 0 && player.tickCount % 4 == 0) {
            Vec3 back = player.position().add(0, 1.9 * player.getScale(), 0).subtract(Moves.flatLook(player).scale(0.35));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, back.x, back.y, back.z, charge, 0.3, 0.15, 0.3, 0.02);
        }
        if (charge == 0 && player.tickCount % SECOND == 0 && level.isThundering() && level.canSeeSky(player.blockPosition().above())
                && player.getRandom().nextInt(STRIKE_CHANCE) == 0) {
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt == null) return;
            bolt.setPos(player.position());
            bolt.setVisualOnly(true); // no fire, and nobody else gets hurt
            level.addFreshEntity(bolt);
            charge(player);
        }
    }

    /** A charged hit: the enemy and up to two more near them take 2 hearts of lightning. */
    private static void zap(ServerPlayer attacker, LivingEntity victim) {
        int charge = CHARGE.getOrDefault(attacker.getUUID(), 0);
        if (zapping || charge <= 0) return;
        ServerLevel level = attacker.level();
        CHARGE.put(attacker.getUUID(), charge - 1);
        KitUtil.actionBar(attacker, charge == 1 ? "Storm Coils empty." : "Storm Coils: " + (charge - 1) + " left.");
        DamageSource lightning = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.LIGHTNING_BOLT), null, attacker);
        List<LivingEntity> hit = new ArrayList<>(List.of(victim));
        UltimateFx.enemiesAround(attacker, victim.position(), ZAP_JUMP).stream().filter(e -> e != victim).limit(2).forEach(hit::add);
        zapping = true;
        try {
            Vec3 from = Fx.chest(attacker);
            for (LivingEntity target : hit) {
                Vec3 middle = target.getBoundingBox().getCenter();
                Fx.line(level, ParticleTypes.ELECTRIC_SPARK, from, middle, 0.25);
                Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, middle, 14, 0.3, 0.2);
                target.setInvulnerableTime(0);
                target.hurtServer(level, lightning, ZAP_DAMAGE);
                from = middle;
            }
        } finally {
            zapping = false;
        }
        Fx.soundAt(level, victim.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 0.7f, 1.6f);
    }

    // --- Asked from mixins ----------------------------------------------------------------------------------

    /** How much of the hunger from moving around counts. */
    public static float hunger(Player player) {
        return MobArmor.wears(player, MobArmor.CAMEL_HUMP) ? HUNGER : 1;
    }

    /** How far off monsters notice someone, as a share of the usual. */
    public static double visibility(LivingEntity entity) {
        return entity instanceof Player player && MobArmor.wears(player, MobArmor.PHANTOM_CLOAK) && player.level().isDarkOutside() ? CLOAK_VISIBILITY : 1;
    }

    public static int crossbowTicks(LivingEntity user, int ticks) {
        return user != null && MobArmor.wears(user, MobArmor.RAIDERS_QUIVER) ? Math.max(1, Math.round(ticks * CROSSBOW_TIME)) : ticks;
    }

    public static boolean silentSteps(Entity entity) {
        return entity instanceof Player player && MobArmor.wears(player, MobArmor.WOOLLY_CUFFS);
    }

    /** Pressed against a wall and falling, a Spinneret wearer slides down it slowly. Runs where the movement does. */
    public static void slideDownWalls(Player player) {
        Vec3 moving = player.getDeltaMovement();
        if (moving.y >= -SLIDE_SPEED || !player.horizontalCollision || player.onGround() || player.isFallFlying() || player.isInWater()) return;
        if (!MobArmor.wears(player, MobArmor.SPINNERET)) return;
        player.setDeltaMovement(moving.x, -SLIDE_SPEED, moving.z);
    }
}
