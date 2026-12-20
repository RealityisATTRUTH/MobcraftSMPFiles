# Rebuilt versions

The Fabric source for beta 5.17 to 5.29 was never saved, so it was rebuilt from the released jars on 2026-12-19.

## How

1. The saved 5.15 source rebuilds the released 5.15 jar exactly: all 366 classes come out byte for byte the same. That makes it a safe starting point.
2. Each later jar was compared with the one before it, class by class. A class that didn't change keeps its saved source, with its comments.
3. Each source file whose classes changed, or that is new, was decompiled from that version's jar with Vineflower.
4. Resources come straight from the jar.
5. Every rebuilt version was built and compared with its released jar.

## Checks on beta 5.29

| Check | Result |
| --- | --- |
| Builds | yes |
| Classes, rebuilt and released | 404 and 404 |
| Classes byte for byte the same | 334 |
| Classes that differ outside the decompiled files | none |
| Classes whose fields or methods differ | 5, each only an extra link to its outer class in an anonymous class |
| Dedicated server boot | same log warnings as the released jar |

The decompiled files work the same, but they lost their comments and original formatting. Client-side code was compiled and checked against the jar, but not played in game.

## Decompiled files

These 33 files in `season3/src/main/java` come from the decompiler. Every other file is saved source.

- `com/reality/mobcraft/MobCraft.java`
- `com/reality/mobcraft/boss/Colossus.java`
- `com/reality/mobcraft/boss/Court.java`
- `com/reality/mobcraft/boss/CourtPortal.java`
- `com/reality/mobcraft/boss/KingMoves.java`
- `com/reality/mobcraft/boss/ThornCrown.java`
- `com/reality/mobcraft/client/BatEarModel.java`
- `com/reality/mobcraft/client/ColossusModel.java`
- `com/reality/mobcraft/client/ColossusModelParts.java`
- `com/reality/mobcraft/client/ColossusRenderState.java`
- `com/reality/mobcraft/client/ColossusRenderer.java`
- `com/reality/mobcraft/client/GloamwalkerModel.java`
- `com/reality/mobcraft/client/GloamwalkerRenderState.java`
- `com/reality/mobcraft/client/GloamwalkerRenderer.java`
- `com/reality/mobcraft/client/GloamwingsClient.java`
- `com/reality/mobcraft/client/HelmetUpgradeLayer.java`
- `com/reality/mobcraft/client/MobCraftClient.java`
- `com/reality/mobcraft/client/MobLookLayer.java`
- `com/reality/mobcraft/client/ThornCrownLayer.java`
- `com/reality/mobcraft/compat/Leaves.java`
- `com/reality/mobcraft/compat/MobAttributes.java`
- `com/reality/mobcraft/compat/RenderLayers.java`
- `com/reality/mobcraft/item/Gloamite.java`
- `com/reality/mobcraft/item/ModItems.java`
- `com/reality/mobcraft/mixin/client/RabbitCameraMixin.java`
- `com/reality/mobcraft/mob/kit/AxolotlKit.java`
- `com/reality/mobcraft/outer/Gaol.java`
- `com/reality/mobcraft/outer/GaolLocate.java`
- `com/reality/mobcraft/outer/Gloamwalker.java`
- `com/reality/mobcraft/outer/Gloamwings.java`
- `com/reality/mobcraft/outer/Outer.java`
- `com/reality/mobcraft/outer/OuterBlocks.java`
- `com/reality/mobcraft/outer/OuterIslands.java`

## Not rebuilt

- **Older Minecraft versions:** `season3/versions/` stays at 5.15. Their later jars exist, but only the 26.3 source was rebuilt.
- **NeoForge after 5.16:** `season3-neoforge/` stays at 5.16.
