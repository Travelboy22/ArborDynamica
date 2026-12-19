# Third-party material

Arbor Dynamica's own code and data are MIT, Copyright (c) 2026 Travelboy22 (see LICENSE). It also contains the
following material from other projects.

## End-grain textures for thick trunks
Trunks wider than one block need a 48x48 end texture. `tools/ThickRings.java` draws the missing ones from each
log's own 16x16 end texture, and they ship under the log's own namespace:
- `assets/afc/textures/block/wood/(stripped_)log_top/*_thick.png`, from ArborFirmaCraft's textures (Therighthon,
  MIT).
- `assets/tfc/textures/block/wood/(stripped_)log_top/douglas_fir_thick.png` and `pine_thick.png`, from
  TerraFirmaCraft's textures (EUPL-1.2, https://github.com/TerraFirmaCraft/TerraFirmaCraft).

## Dynamic Trees TFC (Gaelmare and EERussianguy)
https://github.com/Gaelmare/dynamictreestfc

- The JoCodes (tree shapes for world generation) in `trees/arbordynamica/jo_codes`, copied from the TFC tree each
  AFC tree is modelled on. The eleven giants use their own grown shapes (`tools/jocodes`, Arbor Dynamica's own),
  topped up with the TFC tree's codes where too few of them fit a radius.
- Growth, leaves and family settings in `trees/arbordynamica`, taken from those same TFC trees.
- The forest entries of TFC's own trees in `data/dttfc/worldgen/configured_feature` (only their climate is changed,
  to ArborFirmaCraft's values).
- Its four cactus forest entries in the same folder, with only their rainfall range renamed to groundwater.
- Its 36 leaves loot tables in `data/dttfc/loot_table/blocks`, with only the shears and Silk Touch conditions
  rewritten for 1.21.
- The palm crown models and the palm frond texture used for the Jaggery Palm.
- Seed textures recoloured from its seeds: araucaria, columnar araucaria, parana, kauri, huangshan pine, dawn
  redwood, hardy chestnut, chinquapin, beech, rauli beech, black beech, ginkgo and mahoe.

```
MIT License

Copyright (c) 2020 Gaelmare


Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Dynamic Trees AFC (Dyno, TDino48)
https://github.com/Tdino48/dynamictreesafc

- The seed textures of the other AFC trees, renamed where AFC renamed the tree (blue gum to eucalyptus, king
  ironwood to ironwood, rusty fig to fig, slender cypress to cypress, true teak to teak). The juniper seed is its
  redcedar seed, darkened.
- Its 1.20.1 add-on was also used as a reference for which trees take conifer shapes. No code from it is used.

```
MIT License

Copyright (c) 2026 Dyno (TDino48)


Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
