# Arbor Dynamica

ArborFirmaCraft's trees as Dynamic Trees, for TerraFirmaCraft worlds with Dynamic Trees TFC.

Dynamic Trees TFC turns TFC's own 20 woods into Dynamic Trees: trees that grow block by block, spread their seeds
and fall when cut. ArborFirmaCraft adds 21 more woods and 59 kinds of tree, but Dynamic Trees TFC only knows TFC's
trees. With both installed, Dynamic Trees TFC's forests replace TFC's forest generation and AFC's trees stop
generating at all.

Arbor Dynamica is a separate bridge between them. ArborFirmaCraft, Dynamic Trees and Dynamic Trees TFC are used
exactly as their authors ship them; their jars are not changed. The fixes below for Dynamic Trees TFC's world
generation are data overrides and two small mixins, applied while the game runs.

## What it does
- All 59 of AFC's trees become Dynamic Trees, on all 21 AFC woods plus the TFC woods AFC's variants grow on
  (Live Oak on oak, Coast Redwood on sequoia, and so on).
- They generate in worldgen through Dynamic Trees TFC's forests, in the climates, elevations and soils AFC gives
  them, with AFC's twigs and fallen leaves as groundcover. Dead trees and undergrowth bushes too, like TFC's.
- They grow, fall when chopped and drop their logs (AFC's own log for each tree, the one AFC builds it from), sticks
  and seeds. Leaves drop seeds; seeds plant saplings that grow into the same tree.
- Leaves change with the seasons the way Dynamic Trees TFC's do, with AFC's own leaf textures and autumn colours.
- AFC narrows the climates of TFC's own trees to make room for its new ones. Dynamic Trees TFC has its own copy of
  those climates, so Arbor Dynamica gives TFC's trees AFC's values there as well, and forests come out mixed the way
  AFC intends.

Seeds are in TFC's Natural Blocks creative tab.

## Giant trees
Most AFC trees generate with the shapes of a similar TFC tree. Eleven of them are much taller in AFC than the TFC tree
they resemble: Coast Redwood, Redcedar, Teak, Ipe, Ironwood, Columnar Araucaria, Eucalyptus, Ginkgo, Kauri, Rauli
Beech and Acacia Koa. These have their own world-generation shapes, grown in a dev world with their own (taller)
growth settings, so they generate as big trees instead of TFC-sized ones: typically 13 to 17 blocks against 11 to 12
before. Dynamic Trees growth levels off there, so the tallest (Coast Redwood, Redcedar, Teak, Ipe, Ironwood) are still
a few blocks shorter than AFC's own 18 to 24 block trees. Where a forest gap is too narrow for a giant, a smaller tree
of the TFC shape is used.

## Fixes for Dynamic Trees TFC
These are bugs in Dynamic Trees TFC 3.0.1. Arbor Dynamica's many extra trees made them show everywhere, so it carries
fixes for TFC's trees as well as AFC's.

- **Trees planted into each other.** When a new Dynamic Trees tree touches another of its kind, Dynamic Trees clears
  the joined branches away. Dynamic Trees TFC's dead-forest pass runs in every forest and drops dead trees at random
  spots, and its undergrowth bushes only look two blocks around for branches. Both kept landing in the forest's
  living trees, which left crowns floating without trunks, bare branch pieces, empty root blocks and loose leaves.
  A mixin now skips a dead tree where another tree's branches are within its reach, and keeps bushes out of the
  space they could grow into. In a test forest, broken trees went from over half to none.
- **Ordinary forests a quarter dead.** The dead-forest pass also adds as many dead trees as the forest has living
  ones, everywhere. TFC's own dead trees are small snags; Dynamic Trees TFC's are full-size bare trees. The pass now only
  runs in TFC's dead forests (patches where TFC means every tree to be dead). Living forests keep Dynamic Trees TFC's
  odd dead tree, one in 75.
- **Forests without trees.** Dynamic Trees TFC's four cactus entries give their climate as rainfall, which TFC 4 no
  longer reads, so they counted as fitting any wetness and TFC's climate matching put a cactus first everywhere from
  0 to 22 C. The cactus then failed on grass and the forest got no tree. The cactus entries are overridden with the
  same numbers as groundwater.
- **Leaves by hand.** Its leaves loot tables still use 1.20's tool conditions, which 1.21 doesn't read, so leaves
  dropped themselves when broken by hand. Those 36 tables are overridden with the same entries and only the
  shears/Silk Touch conditions rewritten (`#c:tools/shear`, 1.21's enchantment predicate).

The data overrides are generated from the Dynamic Trees TFC jar and only written while its files still need them.

## What it doesn't do
- AFC's own saplings stay AFC saplings and grow AFC's ordinary trees, the same way TFC saplings behave under
  Dynamic Trees TFC. Use the seeds for Dynamic Trees.
- Old-growth giants and krummholz: Dynamic Trees TFC doesn't use them for TFC's trees either.

## Requirements
NeoForge 1.21.1 with TerraFirmaCraft 4.2.16 or newer, ArborFirmaCraft 2.1.4, Dynamic Trees 1.7, and Dynamic Trees
TFC 3.0.1.

## Building
```
./gradlew build
```
The jar is in `build/libs`.

The tree pack, data and models are generated by `tools/gen_resources.py` from the AFC and Dynamic Trees TFC jars
(extracted), the seed textures by `tools/SeedTextures.java` and the thick trunk end textures by `tools/ThickRings.java`. Change the tables there and run them again rather
than editing the generated files. `tools/trees.txt` lists each AFC tree, the TFC tree whose shape it borrows, and
its log. The giants' own shapes are in `tools/jocodes` (made with the dev-only `/arbordev makecodes` command).

## Credits
- Travelboy22: Arbor Dynamica.
- Dynamic Trees TFC by Gaelmare and EERussianguy (MIT): the tree shapes (JoCodes), growth settings, palm crown and
  some recoloured seed textures come from it. Arbor Dynamica also uses its seasonal leaves model directly.
- Dynamic Trees AFC by Dyno (TDino48), the 1.20.1 add-on (MIT): most of the seed textures, and a reference for which
  AFC trees take conifer shapes.
- ArborFirmaCraft by Therighthon, Dynamic Trees by the DT Team, TerraFirmaCraft by the TFC team.

See THIRD_PARTY_NOTICES.md for the licences.

## Licence
MIT. See LICENSE.
