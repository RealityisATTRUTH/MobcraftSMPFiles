# MobcraftSMPFiles

All of MobCraft SMP's source code in one place, released under CC0. Every saved version of MobCraft Season 3 is
its own commit with a tag, so any version can be checked out or compared.

## What's here

| Folder | What it is | Newest version here |
|---|---|---|
| `season3/` | MobCraft Season 3 for Fabric 26.3, with sources for 26.2, 26.1.2 and 1.21.4 to 1.21.11 in `season3/versions/` | beta 5.15 |
| `season3-neoforge/` | MobCraft Season 3 for NeoForge, 1.21.4 to 26.3, with the port scripts | beta 5.16 |
| `original-paper-plugin/` | The original MobCraft Paper plugin by Bench245, in Kotlin | final version |
| `extras/dual-hitbox-example/` | The small-mob dual hitbox example | |

The original plugin's full commit history lives in the [Mobcraft fork](https://github.com/RealityisATTRUTH/Mobcraft).

## Versions

Each saved version of Season 3 is a tag, oldest to newest:

- `s3-alpha`, then `s3-0.2.2-alpha` to `s3-0.2.56-alpha`
- `s3-beta-1.0` to `s3-beta-5.10`
- `s3-beta-5.12` to `s3-beta-5.15`
- `s3-neoforge-beta-5.16`

Commit dates match when each version was saved.

To look at an older version:

```
git checkout s3-beta-4.0
```

To see everything that changed between two versions:

```
git diff s3-beta-5.0 s3-beta-5.15 -- season3
```

## Missing versions

- **Beta 5.11:** only the source for the older Minecraft versions was saved, not the 26.3 source.
- **Beta 5.16 to 5.29 for Fabric:** the jars were built and released, but their source wasn't saved.
  Builds of every version are on Modrinth as [mobcraftseason3](https://modrinth.com/mod/mobcraftseason3).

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
