# Tests

`playtest.py` builds the mod and tests it in the real game, on every version of Minecraft and every loader. It needs no Minecraft account and no graphics card.

```bash
python3 test/playtest.py --accept-eula
```

`--accept-eula` means that you agree to the [Minecraft EULA](https://aka.ms/MinecraftEULA) for the servers this starts. It ends with "Everything passed.", or with a list of what did not and where the log is. A full run takes about an hour and three quarters on four cores, with 16 GB of memory. Everything it makes is in `build/playtest`.

## What it needs

Linux, Java 25, 21, 17 and 8 in `/usr/lib/jvm` (8 is only for how Forge starts the game from Gradle), Python 3.10 or newer, and:

```bash
apt-get install -y openjdk-25-jdk-headless openjdk-21-jdk-headless openjdk-17-jdk-headless openjdk-8-jdk-headless mesa-vulkan-drivers xvfb imagemagick xdotool curl
pip install portablemc
```

## What it does

| Test | |
|:--|:--|
| `parts` | The game plays by itself, with the tests built in: it sails, dives, trades, builds a ship and rides out a storm, and checks what happens. On all eight builds |
| `jars` | The finished jars, on a real server, for all nine pairs of a version and a loader (NeoForge 1.20.1 runs the Forge jar). A world of the last release has to open with everything still in it, and a real game has to join a new one and open the creative inventory |
| `moves` | Worlds that move to a newer version of the game, on every loader: from 1.20.1 to 1.21.1 and 26.x, and from 1.21.1 to 26.x. What is in the hold, ships in bottles, crates, compasses, what players found, storms and the game rule have to come along, also for a player who stopped playing at the helm |
| `crew` | Two players on one ship, on a real server, one of them over a slow line. On Fabric, for every version |

The last release is the newest one that `releases.json` calls "published". It is built from its own commit.

To run only some of it:

```bash
python3 test/playtest.py --line 26.x --loader fabric --part ship --part storm
```

```bash
python3 test/playtest.py --accept-eula --build --test jars --line 1.21.1
```

To see how it gets on with other mods, put them in a folder of their own, with what goes into the game of each build in `<folder>/<version>-<loader>`, such as `<folder>/26.x-fabric/mods/sodium.jar`:

```bash
python3 test/playtest.py --loader fabric --part ship --part wall --beside <folder>
```

Not every mod runs when the game is started this way. Iris only does on 26.x, and Sodium not on 1.20.1.

`--part` always tests the code as it is now. `--test jars`, `--test moves` and `--test crew` use the jars in `build/release`, so add `--build` after a change.

## The parts

They are in `shared/src/stage` and `<version>/common/src/stage`, and never end up in a jar.

| Part | What it plays |
|:--|:--|
| `sea` | Where currents run, for many worlds at once |
| `sail` | Currents, the diving bell, bottles and the compass |
| `deep` | Pressure, the Tenth Stone, the conch, black bottles |
| `cargo` | The harbormaster and cargo runs |
| `storm` | Storms, wind, great waves, the eye, the hushwhale |
| `ship` | Building, sailing, walking about on deck, the hold, collisions |
| `jaw`, `rough`, `calm`, `crew` | The lanternjaw, the ship in great waves, the ship beside a hushwhale, mobs and things on deck. Only on Fabric |
| `hull`, `wall`, `harbor`, `gale`, `trench`, `views` | Only pictures, and only when asked for with `--part` |

Pictures of a part are in `build/playtest/played/<version>-<loader>-<part>/screenshots`, and those of the finished jars in `build/playtest/pictures`.

`playtest.py` also knows how many checks each part has at least. If you add one, raise that number at the top of the file.

## Known

- Three games at once keep four cores busy, and then a boat can get away from a player. A part that fails is played once more, alone, and only counts as failed if it fails again. A note at the end says which ones that were.
- A 1.21.1 world can hang while it is saved if land is still being made, also without this mod. If a part passed all of its checks and then hangs there, the run says so in a note and does not count it as failed.
- `VoyageTest` has two more parts that are not used here: `look`, which stops halfway because of a mistake in the test itself, and `ships`, which needs another mod.
