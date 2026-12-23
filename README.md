# MobcraftSMPFiles

All of MobCraft SMP's source code in one place, released under CC0. Every saved version of MobCraft Season 3 is
its own commit, so any version can be checked out or compared.

## What's here

| Folder | What it is | Newest version here |
|---|---|---|
| `season3/` | MobCraft Season 3 for Fabric 26.3. Sources for 26.2, 26.1.2 and 1.21.4 to 1.21.11 are in `season3/versions/`, at beta 5.15 | beta 5.49 |
| `season3-26.4/` | Turns `season3/` into the Fabric 26.4 and 26.4.1 versions with one script | beta 5.49 |
| `season3-neoforge/` | MobCraft Season 3 for NeoForge, 1.21.4 to 26.3, with the port scripts | beta 5.16 |
| `original-paper-plugin/` | The original MobCraft Paper plugin by Bench245, in Kotlin | final version |
| `extras/dual-hitbox-example/` | The small-mob dual hitbox example | |

The original plugin's full commit history lives in the [Mobcraft fork](https://github.com/RealityisATTRUTH/Mobcraft).

## Versions

Each saved version of Season 3 is its own commit, from the first alpha through 0.2.56 alpha, beta 1.0 to 5.10, beta 5.12 to 5.15, beta 5.17 to 5.46, beta 5.48, which holds 5.47 too, and beta 5.49. [VERSIONS.md](VERSIONS.md) lists every version with its commit. Commit dates match when each
version was saved.

To look at an older version, use its commit from VERSIONS.md:

```
git checkout <commit>
```

To see everything that changed between two versions:

```
git diff <older commit> <newer commit> -- season3
```

## Rebuilt versions

Beta 5.17 to 5.29 for Fabric 26.3 were rebuilt from their released jars, because their source was never saved.
Unchanged classes keep their saved source, and the rest were decompiled. [RECOVERED.md](RECOVERED.md) explains how
it was checked and lists the decompiled files.

## Missing versions

- **Beta 5.11:** only the source for the older Minecraft versions was saved, not the 26.3 source.
- **Beta 5.16 for Fabric:** no Fabric jar of 5.16 was kept, only the NeoForge one.
- **Older Minecraft versions after 5.15, and NeoForge after 5.16:** their jars exist but their source wasn't rebuilt.

## Building

Season 3 needs Java 25 and builds with the Gradle wrapper:

```
cd season3
./gradlew build
```

The jar lands in `season3/build/libs`.

## License

CC0 1.0. Anyone can use, change and share this code. The rose gold ingot texture in Season 3 comes from Rose Gold
Equipment by igobyjake, under MIT. Its credit is in `season3/CREDITS-rose-gold-equipment.txt`.
