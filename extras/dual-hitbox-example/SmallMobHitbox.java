package bosscanaan.MobSystem;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Dual-hitbox helper for small player-mobs.
 *
 * THE PROBLEM
 *   Minecraft uses ONE bounding box per entity for both physics collision
 *   and attack hit-detection. Shrinking a mob (via the SCALE attribute) makes
 *   it fit through small gaps (good — mobility identity) but ALSO makes it
 *   hard to hit (bad — unfair defensive buff).
 *
 * THE FIX
 *   Keep the real bounding box small so physics / collision / gap-fitting work
 *   as normal. Then, ONLY inside the attack + projectile hit raycast, pretend
 *   the mob has a normal player-sized box. Easy to hit, still small to move.
 *
 * TRIGGER: by SIZE, not a hardcoded list.
 *   Any player-mob whose scale makes it stand shorter than 1 block gets the
 *   dual hitbox automatically. Add a new small mob later and it just works —
 *   no list to maintain.
 *
 * The actual box swap happens in ProjectileUtilMixin, which calls into here.
 */
public final class SmallMobHitbox {

    /**
     * Height threshold, in blocks. A player-mob standing shorter than this
     * gets the dual hitbox. Mobs 1 block or taller are considered hittable
     * enough already and are left alone.
     */
    private static final double SMALL_HEIGHT_THRESHOLD = 1.0;

    /** A normal player's standing height at SCALE 1.0. */
    private static final double BASE_PLAYER_HEIGHT = 1.8;

    /** A normal player's full width, used for the inflated "hit" box. */
    private static final double NORMAL_WIDTH = 0.6;

    private SmallMobHitbox() {}

    /**
     * True if this entity is a player-mob whose scale makes it stand shorter
     * than SMALL_HEIGHT_THRESHOLD (1 block).
     *
     * Uses the SCALE attribute rather than the live bounding box, so it is NOT
     * fooled by pose (a normally-sized player crawling or swimming is briefly
     * under 1 block tall, but their SCALE is still 1.0, so they do NOT get the
     * inflated hitbox).
     *
     * ASSUMPTION: PlayerMobManager.getMob(player) returns the uppercase role
     * name, or null/""/"NORMAL" for no role. Replace with the real accessor.
     */
    public static boolean isSmallPlayerMob(Entity entity) {
        if (!(entity instanceof Player player)) return false;

        // Must actually be a mob-role player (not a plain player who happens
        // to be shrunk by some unrelated effect).
        String role = PlayerMobManager.getMob(player);          // <-- verify this API
        if (role == null || role.isEmpty() || role.equalsIgnoreCase("NORMAL")) {
            return false;
        }

        // SCALE 1.0 = normal. Short mobs have SCALE < ~0.556 (since 1.8 * 0.556 ≈ 1.0).
        double scale = 1.0;
        if (player.getAttribute(Attributes.SCALE) != null) {
            scale = player.getAttributeValue(Attributes.SCALE);
        }
        double standingHeight = BASE_PLAYER_HEIGHT * scale;
        return standingHeight < SMALL_HEIGHT_THRESHOLD;
    }

    /**
     * Builds a normal player-sized AABB standing where the small mob stands:
     * centered on the entity's X/Z, base at its feet, up to normal height.
     * This lines the hit box up with where the player visually is, so the
     * attacker's crosshair and the hit both land where expected.
     */
    public static AABB inflateToNormal(Entity e) {
        double halfW = NORMAL_WIDTH / 2.0;
        double x = e.getX();
        double z = e.getZ();
        double feetY = e.getY();
        return new AABB(
                x - halfW, feetY,                      z - halfW,
                x + halfW, feetY + BASE_PLAYER_HEIGHT, z + halfW
        );
    }

    /**
     * Given the entity and the box the game was about to use for the hit
     * raycast, return the box it SHOULD use: the inflated normal box for a
     * sub-1-block player-mob, otherwise the original unchanged.
     */
    public static AABB hitboxFor(Entity e, AABB original) {
        return isSmallPlayerMob(e) ? inflateToNormal(e) : original;
    }
}
