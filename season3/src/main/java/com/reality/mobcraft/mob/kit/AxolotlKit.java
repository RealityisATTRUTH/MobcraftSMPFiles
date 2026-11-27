package com.reality.mobcraft.mob.kit;

import com.reality.mobcraft.mob.MobAbilities;
import com.reality.mobcraft.mob.MobKit;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.level.biome.Biomes;

public final class AxolotlKit implements MobKit {
    private static final Set<EntityType<?>> ALLIES = Set.of(EntityTypes.AXOLOTL);
    private static final String PLAY_DEAD = "play_dead";
    private static final String POD = "call_the_pod";
    private static final String HUNTING_PARTNER = "hunting_partner";
    private static final int DRY_LIMIT = 6000;
    private static final int PLAY_DEAD_TICKS = 200;
    private static final int PARTNER_WINDOW = 200;
    private static final Map<UUID, Integer> DRY_TICKS = new HashMap<>();
    private static final KitUtil.Timers PLAYING_DEAD = new KitUtil.Timers();
    private static final Map<UUID, AxolotlKit.Hit> RECENT_HITS = new HashMap<>();

    @Override
    public Set<EntityType<?>> allies() {
        return ALLIES;
    }

    @Override
    public void tick(ServerPlayer player) {
        boolean cursed = PlayerMob.isCursed(player);
        boolean wet = !cursed && player.isInWaterOrRain();
        KitUtil.modifier(player, Attributes.SCALE, "axolotl_scale", -0.5, Operation.ADD_MULTIPLIED_TOTAL, true);
        KitUtil.passive(player, MobEffects.WATER_BREATHING, 0, true);
        KitUtil.passive(player, MobEffects.DOLPHINS_GRACE, 0, true);
        KitUtil.passive(player, MobEffects.REGENERATION, 1, wet);
        UUID id = player.getUUID();
        int dry = wet ? 0 : DRY_TICKS.getOrDefault(id, 0) + 1;
        DRY_TICKS.put(id, dry);
        if (dry > 6000 && dry % 40 == 0) {
            player.hurtServer(player.level(), player.damageSources().dryOut(), 1.0F);
        }

        if (dry == 6000) {
            KitUtil.actionBar(player, "You're drying out. Get wet!");
        }

        boolean dead = PLAYING_DEAD.active(player);
        KitUtil.modifier(player, Attributes.MOVEMENT_SPEED, "play_dead_still", -1.0, Operation.ADD_MULTIPLIED_TOTAL, dead);
        KitUtil.modifier(player, Attributes.JUMP_STRENGTH, "play_dead_jump", -1.0, Operation.ADD_MULTIPLIED_TOTAL, dead);
        if (dead) {
            KitUtil.calmAllies(player, 32.0, mob -> true);
        }

        KitUtil.calmAllies(player, 32.0, ALLIES);
        if (player.tickCount % 200 == 0) {
            cleanupHits(player);
        }
    }

    @Override
    public void onRemoved(ServerPlayer player) {
        KitUtil.modifier(player, Attributes.SCALE, "axolotl_scale", 0.0, Operation.ADD_MULTIPLIED_TOTAL, false);
        KitUtil.passive(player, MobEffects.WATER_BREATHING, 0, false);
        KitUtil.passive(player, MobEffects.DOLPHINS_GRACE, 0, false);
        KitUtil.passive(player, MobEffects.REGENERATION, 1, false);
        KitUtil.modifier(player, Attributes.MOVEMENT_SPEED, "play_dead_still", 0.0, Operation.ADD_MULTIPLIED_TOTAL, false);
        KitUtil.modifier(player, Attributes.JUMP_STRENGTH, "play_dead_jump", 0.0, Operation.ADD_MULTIPLIED_TOTAL, false);
        forget(player);
    }

    @Override
    public float energyRegenPerSecond(ServerPlayer player, MobType type) {
        return KitUtil.doubledAtHome(KitUtil.inBiome(player, Biomes.LUSH_CAVES), type);
    }

    @Override
    public void onAbility(ServerPlayer player, int slot, boolean sneaking) {
        if (slot == 0) {
            if (!player.isInWater()) {
                KitUtil.actionBar(player, "You can only Play Dead in water.");
                return;
            }

            if (!KitUtil.tryUse(player, "play_dead", "Play Dead", 25.0F, 900)) {
                return;
            }

            PLAYING_DEAD.start(player, 200);
            KitUtil.effect(player, MobEffects.REGENERATION, 200, 2);
            player.level().playSound(null, player.blockPosition(), SoundEvents.AXOLOTL_DEATH, SoundSource.PLAYERS, 0.8F, 1.1F);
            KitUtil.actionBar(player, "Playing dead for 10 seconds.");
        } else if (slot == 1) {
            if (PlayerMob.isCursed(player)) {
                KitUtil.actionBar(player, "You can't call your pod while cursed.");
                return;
            }

            if (!player.isInWater()) {
                KitUtil.actionBar(player, "You can only call your pod in water.");
                return;
            }

            if (!KitUtil.tryUse(player, "call_the_pod", "Call the Pod", 30.0F, 600)) {
                return;
            }

            for (int i = 0; i < 3; i++) {
                double angle = (Math.PI * 2.0 / 3.0) * i;
                KitUtil.summon(player, "minecraft:axolotl", player.getX() + Math.cos(angle), player.getY(), player.getZ() + Math.sin(angle), "");
            }

            player.level().playSound(null, player.blockPosition(), SoundEvents.AXOLOTL_SPLASH, SoundSource.PLAYERS, 1.0F, 1.0F);
            KitUtil.actionBar(player, "Your pod is here.");
        } else {
            KitUtil.actionBar(player, "The Axolotl has no third ability.");
        }
    }

    @Override
    public boolean allowAttack(ServerPlayer player, LivingEntity victim, DamageSource source) {
        return !PLAYING_DEAD.active(player);
    }

    @Override
    public void afterAttack(ServerPlayer player, LivingEntity victim, DamageSource source, float damage) {
        RECENT_HITS.put(victim.getUUID(), new AxolotlKit.Hit(player.getUUID(), KitUtil.now(player)));
    }

    @Override
    public boolean instantRespawn() {
        return true;
    }

    static void onDeath(LivingEntity victim, DamageSource source) {
        AxolotlKit.Hit hit = RECENT_HITS.remove(victim.getUUID());
        if (hit != null) {
            if (source.getEntity() instanceof ServerPlayer killer) {
                if (!killer.getUUID().equals(hit.axolotl())) {
                    if (KitUtil.now(killer) - hit.tick() <= 200) {
                        ServerPlayer axolotl = killer.level().getServer().getPlayerList().getPlayer(hit.axolotl());
                        if (axolotl != null && PlayerMob.has(axolotl, MobType.AXOLOTL)) {
                            if (MobAbilities.isEnabled(axolotl, "hunting_partner")) {
                                if (killer.isAlliedTo(axolotl)) {
                                    KitUtil.effect(killer, MobEffects.REGENERATION, 100, 0);
                                    killer.removeEffect(MobEffects.MINING_FATIGUE);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void cleanupHits(ServerPlayer player) {
        int now = KitUtil.now(player);
        RECENT_HITS.values().removeIf(hit -> now - hit.tick() > 200);
    }

    static void forget(ServerPlayer player) {
        DRY_TICKS.remove(player.getUUID());
        PLAYING_DEAD.forget(player.getUUID());
    }

    @Override
    public boolean hasUltimate() {
        return true;
    }

    @Override
    public String ultimateName() {
        return "Tidal Surge";
    }

    @Override
    public boolean onUltimate(ServerPlayer player) {
        ServerLevel level = player.level();

        for (ServerPlayer friend : UltimateFx.allies(player, 10.0)) {
            KitUtil.effect(friend, MobEffects.REGENERATION, 200, 2);
            KitUtil.effect(friend, MobEffects.RESISTANCE, 200, 0);
        }

        for (LivingEntity enemy : UltimateFx.enemies(player, 10.0)) {
            UltimateFx.throwFrom(enemy, player.position(), 1.0, 0.4);
            KitUtil.effect(enemy, MobEffects.SLOWNESS, 160, 1);
        }

        level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 1.0, player.getZ(), 150, 4.0, 1.0, 4.0, 0.3);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.5F, 0.8F);
        KitUtil.actionBar(player, "Tidal Surge!");
        return true;
    }

    private record Hit(UUID axolotl, int tick) {
    }
}
