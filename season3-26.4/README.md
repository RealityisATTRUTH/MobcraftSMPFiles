# MobCraft Season 3 on Minecraft 26.4 and 26.4.1

There's no second copy of the source here. `port.py` turns the 26.3 source in `season3/` into the 26.4 one, so an update only has to be written once.

```
python3 port.py ../season3 ../build-26.4.1 26.4.1
python3 port.py ../season3 ../build-26.4 26.4
```

Then build the new folder with Gradle 9.8 or newer and Java 25. The two versions can't join each other's servers, so each gets its own jar.

- `port.py` renames what moved in 26.4 and converts the menus, commands, terrain file and version numbers.
- `overlay/` has the few files that are different enough to be written by hand.
- `grouped_sounds.txt` lists the block sounds that 26.4 keeps in sets.

If a change in `season3/` breaks one of the rules, the script stops and says which rule no longer matches anything.
