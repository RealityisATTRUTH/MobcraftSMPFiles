package bosscanaan.com.mixin;

import bosscanaan.MobSystem.SmallMobHitbox;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Dual-hitbox mixin.
 *
 * ProjectileUtil.getEntityHitResult is the shared raycast used by:
 *   - the client crosshair entity pick (what your cursor targets for melee)
 *   - arrow / trident / thrown-projectile hit detection
 *
 * Inside that method, for each candidate entity, the game grabs
 * entity.getBoundingBox() and clips the ray against it. We wrap ONLY that
 * getBoundingBox() call: for small player-mobs we hand back the inflated
 * normal-sized box, so the ray can hit them at full size. Physics never sees
 * this — getBoundingBox() everywhere else is untouched.
 *
 * Because this single method serves BOTH the client pick AND projectile
 * collision, and runs on BOTH sides, wrapping it here keeps client and server
 * consistent for free — which is the main pitfall of the dual-hitbox approach.
 *
 * STILL TO HANDLE SEPARATELY (see notes at bottom):
 *   - server-side MELEE validation (not a raycast; a distance check)
 *   - the broad-phase search box, in edge cases
 *
 * MC 26.x NOTE: getEntityHitResult has several overloads. The @WrapOperation
 * below targets the main one by its descriptor. If the mapping/descriptor
 * differs in your exact version, the mixin will fail to apply and tell you the
 * real signature — adjust the `method` string to match.
 */
@Mixin(ProjectileUtil.class)
public class ProjectileUtilMixin {

    @WrapOperation(
            method = "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"
            )
    )
    private static AABB mobcraft$inflateSmallMobHitbox(Entity target, Operation<AABB> original) {
        AABB realBox = original.call(target);
        // Swap to the inflated box only for small player-mobs.
        return SmallMobHitbox.hitboxFor(target, realBox);
    }
}

/*
================================================================================
INTEGRATION NOTES — the full dual-hitbox system
================================================================================

This mixin covers the RAYCAST path (client crosshair pick + all projectiles).
That alone fixes projectile hits and makes your crosshair lock onto small mobs
at normal size. But two more spots matter for melee:

1. SERVER-SIDE MELEE VALIDATION
   When a player melee-attacks, the client sends "I hit entity X" and the
   server validates it in ServerGamePacketListenerImpl (handleInteract /
   the attack path). Modern MC checks the squared distance from the attacker
   to the TARGET'S BOUNDING BOX, using the small box — which would make melee
   require getting closer than the visual model suggests.

   Fix: a second mixin into the server-side distance/reach check that, for a
   small player-mob target, measures against the inflated box instead. Look for
   where it calls something like `player.isWithinMeleeAttackRange(target)` or a
   `distanceToSqr` against the target. Wrap the box there the same way.

2. BROAD-PHASE SEARCH (edge case)
   getEntityHitResult first does level.getEntities(entity, searchBox, filter)
   to gather candidates, then clips each. The searchBox is the attacker's reach
   area, already inflated, so a normally-positioned small mob is still gathered.
   Only matters if a mob is right at the far edge of reach — then the small
   mob's center might fall just outside the search box even though its inflated
   box would be in range. If you see "can't hit at max reach" bugs, inflate the
   search box slightly for these mobs too. Usually not needed.

================================================================================
WIRING
================================================================================

- Register this mixin in mobcraft-season-2.mixins.json (server/common list):
      "ProjectileUtilMixin"
  The same file the noclip mod registers its ProjectileUtilMixin in — note that
  mod touches this exact class, so if both are present make sure the two mixins
  don't fight (they target different injection points, so they should coexist).

- Requires MixinExtras for @WrapOperation. Fabric Loader bundles it; if the
  import doesn't resolve, add the dependency. Alternatively rewrite as a plain
  @Redirect on the same getBoundingBox() call — slightly less composable but no
  MixinExtras needed.

- SmallMobHitbox.SMALL_MOBS is the single source of truth for which roles get
  the treatment. Add/remove roles there; no code changes elsewhere.

================================================================================
WHY THIS SHAPE
================================================================================

Wrapping getBoundingBox() *inside the hit method* (rather than overriding the
entity's getBoundingBox() globally) is what keeps physics correct. The entity
still collides, falls, and fits through gaps using its real small box; only the
act of being targeted by an attack sees the big box. One wrap, one method, both
network sides — minimal surface area, minimal desync risk.
*/
