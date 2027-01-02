# Changelog

## 0.6.4

- **On 1.21.1 and 1.20.1, ships no longer vanish behind a pier or a rock** with mods that leave out what is hidden, such as EntityCulling. They took a ship to be no bigger than the middle of her hull, so when that was out of sight, her mast and sail went with it. Great waves and the hushwhale had the same trouble.
- Every version of Minecraft has now been tried next to popular mods: Sodium, Iris with shaders, Lithium, EntityCulling and Xaero's Minimap, and Embeddium and Oculus on Forge for 1.20.1.

## 0.6.3

**Worlds can move to a newer Minecraft without losing anything from this mod**, from 1.20.1 to 1.21.1 and 26.x, and from 1.21.1 to 26.x. Use 0.6.3 or newer when you open the world in the newer version. In older releases:

- **A ship's hold lost most of what was in it** in worlds from 1.20.1: every stack came out as a single item, without its name, wear or enchantments. The same happened to anything that carried one of the mod's creatures.
- A ship in a bottle from 1.20.1 came out as a plain oak ship without a name. Crates forgot where they had to go and what they paid, and the Heart of the Sea Compass let go of its island.
- On 26.x, everything you had found was forgotten: islands, harbors, deliveries and where your ship is. Storms were forgotten too, and `farshores:storms` went back to on.
- On 26.x, the name across a ship's stern got quotes or brackets around it.

If you already moved a world to 26.x, what you had found comes back. So do ships in bottles, crates and compasses from 1.20.1, on 1.21.1 and 26.x. What a hold lost is gone, and a ship with a strange name needs a new name tag.

**Also fixed, on every version:** if you left the game on a ship and came back, you could be left behind in the water when your game was slow to load. She keeps your place now until you are in it.

## 0.6.2

- **Fixed a crash on Forge for 1.21.1 and 1.20.1, and on NeoForge for 1.20.1:** opening the creative inventory closed the game.
- The spawn eggs of the harbormaster and the lanternjaw work there now.

## 0.6.1

- **The ship has a new look**, closer to Minecraft's own: fewer and larger surfaces with hard edges, thick timbers, painted pixel planks, sails that fold in facets, and a dark outline around every part.
- Her wheel is smaller and lower, so you see more of the sea from the helm.

## 0.6.0

**Far Shores now runs on every LTS version, on every loader.**

- Minecraft 1.20.1, 1.21.1 and 26.x, each for Fabric, NeoForge and Forge. All three are LTS lines and get the same content. On 1.20.1 the Forge file is also the one for NeoForge.
- Fabric API is only needed on Fabric. NeoForge and Forge need nothing else.
- The ship moves evenly on a slow or unsteady connection. She used to hesitate whenever word from the server came late.
- Far Shores is free software now, under the MIT license.
- A new icon, banner and mod page.

## 0.5.0

- **A ship of your own.** A sloop you build plank by plank on the water, sail by the wind, and walk about on while she moves, alone or with a crew. Hold, stern lantern, dyed sails, a name across her stern.
- Ship in a bottle and the bosun's pipe.

## 0.4.0

- **Storms** that drift over the deep ocean, with wind that carries you, lightning, great waves to steer into, and a quiet eye.
- The hushwhale, the storm pearl and the storm glass.
- Lighthouses hold storms off. `/farshores storm` and a game rule to turn storms off.

## 0.3.0

- **Harbors** on stilts, with houses, villagers, cats and a lighthouse whose beam sweeps the sea.
- The harbormaster, and cargo to carry from harbor to harbor.

## 0.2.0

- **The deep ocean.** Trenches with steam vents, the lanternjaw, pressure and darkness, and the Tenth Stone at the bottom.
- Diver's helmet, cold lantern, conch, black bottle.

## 0.1.0

- Currents, messages in bottles, three kinds of island, logbooks and hidden caches.
- The diving bell and the Heart of the Sea Compass.
