# World generation

`world/gen/ProceduralGenerator` turns a chunk position and a seed into 32³ blocks. It is
deterministic: the same seed always gives the same world, so nothing generated needs saving.
Streaming, meshing and distant terrain are in [`architecture.md`](architecture.md).

## Layers

The world descends through eight layers (`Layer`). Each has a `LayerGenConfig`: density
threshold, noise frequency and amplitude, shaft diameter and a block palette. Haze colour,
light and visibility per layer live in `render/Atmosphere`.

| Layer | Y range | Character | Shaft Ø | Noise freq |
|---|---|---|---|---|
| Surface | 512 to 0 | Mountain ring around the abyss, open sky | 600 | 0.0045 |
| The Edge | 0 to −500 | Mostly solid wall, conical crater | 1,250 | 0.020 |
| Forest Depths | −500 to −1,500 | Dense terrain with cave corridors, trees and vines | 180 | 0.009 |
| Hanging Gardens | −1,500 to −2,500 | Floating island shelves | 250 | 0.010 |
| Sky Walls | −2,500 to −3,500 | Vast open void, giant walls with ledges | 400 | 0.008 |
| Mycelium | −3,500 to −4,500 | Claustrophobic, giant mushrooms | 120 | 0.025 |
| Oceania | −4,500 to −5,500 | Underground ocean, ruins | 350 | 0.010 |
| Deep Extremes | −5,500 to −7,000 | Obsidian and crystal chaos | 150 | 0.008 |

Layer boundaries have a 192-block transition zone (`Layer.TRANSITION_SIZE`). Inside it,
`GenConfigResolver` interpolates the two layers' configs, so density and shaft width blend
instead of stepping. Atmosphere blends the same way.

## Steps for one chunk

1. **Column cache** (`ColumnNoiseCache`, 1,024 XZ entries): distance to the shaft, boundary
   noise and block-type jitter, computed once per column.
2. **Density cache** (`DensityLerpCache`): terrain and cave noise sampled on a 9 × 9 × 9 grid
   (every 4 blocks) and interpolated, so noise is evaluated 729 times instead of 32,768.
3. **Fill**: per voxel, density from `DensityFunction` and block type from `VoxelTypeResolver`,
   using the config of that Y. The shaft is part of the density function, not a separate carve.
4. **Layer feature processor** (`LayerFeatureProcessor`), chosen by the layer at the chunk's centre:

   | Processor | Adds |
   |---|---|
   | `SurfaceFeatureProcessor` | Ring-shaped mountain heightmap with ridged peaks and an inward slope to the shaft |
   | `EdgeFeatureProcessor` | Solid wall with a jagged inner face; the central void is carved with a little jitter |
   | `ForestFeatureProcessor` | Wood trunks and vine canopy on solid ground |
   | `HangingGardensFeatureProcessor` | Floating island blobs from a second, low-frequency noise |
   | `SkyWallsFeatureProcessor` | Ledges and cave pockets cut into the perimeter walls |
   | `MyceliumFeatureProcessor` | Giant mushroom stems with wide caps |
   | `OceaniaFeatureProcessor` | Eroded stone and coral ruin footprints on the ocean floor |
   | `DeepExtremesFeatureProcessor` | Crystal on cave surfaces, obsidian on thin pillars |

5. **Transition processors** (`LayerTransitionFeatureProcessor`), which work across a boundary
   and say through `shouldProcess` which chunks they touch. The only one is
   `AbyssRimProcessor`: it trims overhanging lips at the bottom of the Surface layer with the
   same void formula as the Edge (shared through `EdgeVoidGeometry`), so the rim is continuous.

The result goes into a reusable `VoxelData` buffer (float density plus one block byte per
voxel); the blocks are then copied into a `Chunk`.

## Distant terrain sampling

`LodSampler` calls `ProceduralGenerator.sampleCoarse` to take one point per coarse voxel straight
from these formulas, without generating full chunks. Small caves are left out and a solid bias
closes pockets smaller than a voxel. Open space meant to be seen from afar needs a density
clearly below −0.5. Details in
[`architecture.md`](architecture.md#distant-terrain-worldlod-renderlodmeshes).

## Rules

- Generation must stay deterministic and seedable: noise comes only from seeded `FastNoiseLite`
  instances, never from `Math.random` or shared mutable state.
- Each worker thread owns its own generator, `VoxelData` and caches (the streamers keep them in a
  `ThreadLocal`); a generator is never shared between threads.
- A processor that has to agree with another on geometry shares its constants (like
  `EdgeVoidGeometry`) instead of copying them.
- When you add or change a layer, update the table above and `Atmosphere`'s moods.
- Check a generation change with `./gradlew slice` before and after (see
  [`checking.md`](checking.md#terrain-slices-slice)); the second run draws what changed.
