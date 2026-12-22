package com.reality.mobcraft.mob.kit.moves;

import com.reality.mobcraft.mob.MobKit;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.MobLook;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.kit.KitUtil;
import com.reality.mobcraft.mob.kit.SkeletonKit;
import com.reality.mobcraft.mob.kit.UltimateFx;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A mob kit put together from shared parts instead of written by hand.
 * Everything a simple mob needs is one line on the builder:
 *
 *   SimpleKit.of("cow")
 *       .allies(EntityTypes.COW, EntityTypes.MOOSHROOM)
 *       .passive(MobEffects.REGENERATION, 1, inBiome(MUSHROOM_FIELDS))
 *       .ability(new Move("milk_share", "Milk Share", 25, 30, Moves.cleanse(6)))
 *       .ultimate("Herd Stampede", ...)
 *
 * Abilities go on R, G and V in the order they're added. Passives switch off
 * while cursed unless marked otherwise. Allies are kept calm, the home doubles
 * energy regen, and size changes give the small-mob dual hitbox on their own.
 */
public final class SimpleKit implements MobKit {

    private record Passive(Holder<MobEffect> effect, int level, Predicate<ServerPlayer> when, boolean keepWhenCursed) {}

    private record Modifier(Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation operation) {}

    private final String id;
    private Set<EntityType<?>> allies = Set.of();
    private final List<Passive> passives = new ArrayList<>();
    private final List<Modifier> modifiers = new ArrayList<>();
    private final List<Move> moves = new ArrayList<>();
    private Predicate<ServerPlayer> home = p -> false;
    private String ultimateName;
    private Move.Action ultimate;
    private Consumer<ServerPlayer> tick = p -> {};
    private Consumer<ServerPlayer> removed = p -> {};
    private float safeFallBlocks = 0;
    private boolean instantRespawn;
    private boolean undead;
    private boolean selfGiveWhileCursed = true;

    private DamageRule incoming = (player, source, amount) -> amount;
    private BiPredicate<ServerPlayer, LivingEntity> mayAttack = (player, victim) -> true;
    private Hit onMelee;
    private Consumer<ServerPlayer> hurt = p -> {};
    private Hit whenBlocked = (player, target) -> {};
    private boolean alliesTurnWhileCursed;

    /** Changes damage this mob takes. */
    @FunctionalInterface
    public interface DamageRule {
        float apply(ServerPlayer player, DamageSource source, float amount);
    }

    private KeyRule key = (player, slot, sneaking) -> false;
    private HitRule block = (player, source, amount) -> false;

    /** Handles an ability key before its move does. Return true when it's dealt with. */
    @FunctionalInterface
    public interface KeyRule {
        boolean press(ServerPlayer player, int slot, boolean sneaking);
    }

    /** Return true to stop a hit completely. */
    @FunctionalInterface
    public interface HitRule {
        boolean stops(ServerPlayer player, DamageSource source, float amount);
    }

    private final KitUtil.Flags atHome = new KitUtil.Flags();

    private SimpleKit(String id) {
        this.id = id;
    }

    /** id names this kit's size and attribute changes, so use the mob's id. */
    public static SimpleKit of(String id) {
        return new SimpleKit(id);
    }

    // --- Building ------------------------------------------------------------------

    public SimpleKit allies(EntityType<?>... types) {
        this.allies = Set.of(types);
        return this;
    }

    /** level as players say it: 1 for Speed I. Always on, off while cursed. */
    public SimpleKit passive(Holder<MobEffect> effect, int level) {
        return passive(effect, level, p -> true);
    }

    public SimpleKit passive(Holder<MobEffect> effect, int level, Predicate<ServerPlayer> when) {
        passives.add(new Passive(effect, level - 1, when, false));
        return this;
    }

    /** A passive the curse doesn't take away. */
    public SimpleKit keptPassive(Holder<MobEffect> effect, int level, Predicate<ServerPlayer> when) {
        passives.add(new Passive(effect, level - 1, when, true));
        return this;
    }

    /** A passive for home only. Uses the once-a-second home check, so homes inside structures stay cheap. */
    public SimpleKit homePassive(Holder<MobEffect> effect, int level) {
        return passive(effect, level, atHome::is);
    }

    /** 0.5 is half size, 1.3 is 30% bigger. */
    public SimpleKit scale(double scale) {
        return attribute(Attributes.SCALE, scale - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    public SimpleKit attribute(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        modifiers.add(new Modifier(attribute, id + "_" + modifiers.size(), amount, operation));
        return this;
    }

    /** Where this mob is at home: double energy regen there. */
    public SimpleKit home(Predicate<ServerPlayer> isHome) {
        this.home = isHome;
        return this;
    }

    /** Adds the next ability key: R first, then G, then V. */
    public SimpleKit ability(Move move) {
        if (moves.size() >= 3) throw new IllegalStateException(id + " already has three abilities");
        moves.add(move);
        return this;
    }

    public SimpleKit ultimate(String name, Move.Action action) {
        this.ultimateName = name;
        this.ultimate = action;
        return this;
    }

    /** Falls up to this many blocks do no damage. Use a big number for none at all. */
    public SimpleKit safeFall(float blocks) {
        this.safeFallBlocks = blocks;
        return this;
    }

    /** Skips the death screen, like the Rabbit and the Bat. */
    public SimpleKit respawnInstantly() {
        this.instantRespawn = true;
        return this;
    }

    public SimpleKit undead() {
        this.undead = true;
        return this;
    }

    public SimpleKit noSelfGiveWhileCursed() {
        this.selfGiveWhileCursed = false;
        return this;
    }

    public SimpleKit incoming(DamageRule rule) {
        this.incoming = rule;
        return this;
    }

    /** Return false to stop a hit, like a cursed Vindicator's axe. */
    public SimpleKit mayAttack(BiPredicate<ServerPlayer, LivingEntity> rule) {
        this.mayAttack = rule;
        return this;
    }

    /** Every melee hit on an enemy also does this, while not cursed. */
    public SimpleKit onMelee(Hit hit) {
        this.onMelee = hit;
        return this;
    }

    /** When a shield stops this mob's melee hit. */
    public SimpleKit whenBlocked(Hit then) {
        this.whenBlocked = then;
        return this;
    }

    public SimpleKit whenHurt(Consumer<ServerPlayer> hurt) {
        this.hurt = hurt;
        return this;
    }

    /** For a key that does something else at times, like throwing whoever you're holding. */
    public SimpleKit onKey(KeyRule key) {
        this.key = key;
        return this;
    }

    public SimpleKit block(HitRule rule) {
        this.block = rule;
        return this;
    }

    /** While cursed, this mob's own kind no longer leaves it alone. */
    public SimpleKit alliesTurnWhileCursed() {
        this.alliesTurnWhileCursed = true;
        return this;
    }

    /** Anything extra each tick, like drying out or melting. */
    public SimpleKit onTick(Consumer<ServerPlayer> tick) {
        this.tick = tick;
        return this;
    }

    /** Cleans up what onTick did when the player loses the mob. */
    public SimpleKit onRemove(Consumer<ServerPlayer> removed) {
        this.removed = removed;
        return this;
    }

    /** The ability ids and names, in key order, for /mobcraftsettings. */
    public List<Move> moves() {
        return List.copyOf(moves);
    }

    public boolean atHome(ServerPlayer player) {
        return atHome.is(player);
    }

    // --- MobKit --------------------------------------------------------------------

    @Override
    public Set<EntityType<?>> allies() {
        return allies;
    }

    @Override
    public void tick(ServerPlayer player) {
        boolean cursed = PlayerMob.isCursed(player);
        if (player.tickCount % 20 == 0) atHome.set(player, home.test(player));
        for (Passive passive : passives) {
            boolean on = (passive.keepWhenCursed() || !cursed) && passive.when().test(player);
            KitUtil.passive(player, passive.effect(), passive.level(), on);
        }
        for (Modifier m : modifiers) KitUtil.modifier(player, m.attribute(), m.name(), m.amount(), m.operation(), true);
        if (!allies.isEmpty() && player.tickCount % 10 == 0 && !(cursed && alliesTurnWhileCursed)) KitUtil.calmAllies(player, 32, allies);
        tick.accept(player);
        // Opens the wings of the ones that have them.
        MobLook.set(player, MobLook.FLYING, player.getAbilities().flying);
    }

    @Override
    public void onRemoved(ServerPlayer player) {
        for (Passive passive : passives) KitUtil.passive(player, passive.effect(), passive.level(), false);
        for (Modifier m : modifiers) KitUtil.modifier(player, m.attribute(), m.name(), m.amount(), m.operation(), false);
        atHome.forget(player);
        Moves.forget(player);
        removed.accept(player);
    }

    @Override
    public float energyRegenPerSecond(ServerPlayer player, MobType type) {
        return KitUtil.doubledAtHome(atHome.is(player), type);
    }

    @Override
    public void onAbility(ServerPlayer player, int slot, boolean sneaking) {
        if (key.press(player, slot, sneaking)) return;
        if (slot < 0 || slot >= moves.size()) {
            KitUtil.actionBar(player, "No ability on that key.");
            return;
        }
        moves.get(slot).fire(player);
    }

    @Override
    public boolean canSelfGive(ServerPlayer player, String itemId) {
        return selfGiveWhileCursed || !PlayerMob.isCursed(player);
    }

    @Override
    public void afterAttack(ServerPlayer player, LivingEntity victim, DamageSource source, float damage) {
        if (source.getDirectEntity() != player) return;
        Moves.usePrimed(player, victim);
        Moves.useFrenzy(player, victim);
        if (onMelee != null && !PlayerMob.isCursed(player) && UltimateFx.isEnemy(player, victim)) onMelee.apply(player, victim);
    }

    @Override
    public boolean allowAttack(ServerPlayer player, LivingEntity victim, DamageSource source) {
        return source.getDirectEntity() != player || mayAttack.test(player, victim);
    }

    @Override
    public void afterBlocked(ServerPlayer player, LivingEntity victim) {
        whenBlocked.apply(player, victim);
    }

    @Override
    public void afterHurt(ServerPlayer player, DamageSource source, float damage) {
        hurt.accept(player);
    }

    @Override
    public float modifyIncomingDamage(ServerPlayer player, DamageSource source, float amount) {
        return incoming.apply(player, source, undead ? SkeletonKit.smitten(player, source, amount) : amount);
    }

    @Override
    public boolean allowHurt(ServerPlayer player, DamageSource source, float amount) {
        if (safeFallBlocks > 0 && source.is(DamageTypes.FALL) && player.fallDistance <= safeFallBlocks) return false;
        if (block.stops(player, source, amount)) return false;
        if (Moves.useGuard(player, amount)) {
            Fx.sound(player, SoundEvents.TOTEM_USE, 0.8f, 1.4f);
            Fx.burst(player.level(), net.minecraft.core.particles.ParticleTypes.POOF, Fx.chest(player), 30, 0.4, 0.05);
            if (source.getEntity() instanceof LivingEntity attacker && attacker != player) {
                net.minecraft.world.phys.Vec3 behind = attacker.position().subtract(attacker.getLookAngle().multiply(1.5, 0, 1.5));
                player.teleportTo(behind.x, attacker.getY(), behind.z);
            }
            return false;
        }
        return true;
    }

    @Override
    public boolean hasUltimate() {
        return ultimate != null;
    }

    @Override
    public String ultimateName() {
        return ultimateName == null ? "Ultimate" : ultimateName;
    }

    @Override
    public boolean onUltimate(ServerPlayer player) {
        if (ultimate == null) return false;
        ultimate.run(player);
        KitUtil.actionBar(player, ultimateName + "!");
        return true;
    }

    @Override
    public boolean isUndead() {
        return undead;
    }

    @Override
    public boolean instantRespawn() {
        return instantRespawn;
    }
}
