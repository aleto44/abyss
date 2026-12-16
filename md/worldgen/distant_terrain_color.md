# Feature: Per-Column Y-Bucketed Color for Distant Terrain

## Goal

Replace the current single `densityColor(density)` per column with **N color buckets per column**, each storing the dominant solid `VoxelType` sampled at that Y sub-range. Side walls are split into bucket-height sub-quads at mesh-build time, giving the abyss walls a true layered, striated appearance that reflects actual material identity through depth.

This is critical for a vertical game: players primarily view distant terrain as **vertical walls** across the abyss shaft. A single flat color per column makes those walls look like uniform painted slabs regardless of depth.

---

## Constraints

- **No Layer–renderer coupling.** Do not add any color or rendering logic to `Layer.java`. Color is derived purely from `VoxelType.getBaseColor()`, which already lives in the data layer.
- **No extra per-column allocations.** `fillColorBuckets` writes directly into a caller-supplied `byte[]` to avoid 65 000+ small array allocations per band generation.
- **Single Y scan per column.** The existing `scanHeightmapColumn` and the new bucket scan are merged into one pass so each column is only walked once.
- **No lighting in this feature.** Lighting is handled in a separate pass. Color data stored here is raw `VoxelType` base color only.
- **`DistantQuadEmitter` API is unchanged.** The existing `emitQuadXFace` / `emitQuadZFace` signatures already accept arbitrary `wallBottom` and `height`, so the wall-loop calls them multiple times per wall without any emitter changes.

---

## Affected Files

| File | Change type |
|---|---|
| `DistantTerrainConfig.java` | Add constants |
| `ProceduralGenerator.java` | Merge scans into one pass; add `fillColorBuckets` |
| `HeightmapBand.java` | Add `columnVoxelBuckets` field |
| `DistantTerrainGenerator.java` | Allocate bucket array; call new merged scan |
| `DistantMeshBuilder.java` | Replace `densityColor`; split wall quads per bucket |
| `DistantQuadEmitter.java` | No change |

---

## Step 1 — `DistantTerrainConfig.java`

Add two new constants:

```java
/** Number of vertical color samples stored per heightmap column. */
public static final int COLOR_BUCKETS = 4;

/**
 * Voxel height of one vertical band.
 * Each color bucket covers BAND_HEIGHT_VOXELS / COLOR_BUCKETS voxels.
 */
public static final int BAND_HEIGHT_VOXELS = VERTICAL_DISTANT_TERRAIN_HEIGHT * WorldConstants.CHUNK_SIZE;
```

`BAND_HEIGHT_VOXELS` is a derived constant (like `MACRO_CHUNK_SIZE_VOXELS`) and must not be edited directly.

Memory note: with `COLOR_BUCKETS = 4` and `gridW = 256`, each band's bucket array is `256² × 4 = 256 KB`. With ~32 active bands the total is ~8 MB. Doubling `COLOR_BUCKETS` doubles this linearly.

---

## Step 2 — `ProceduralGenerator.java`: merge the two column scans

### 2a — Update `HeightmapColumnResult`

Extend the existing record to carry the per-bucket voxel type ordinals alongside the existing height and density fields:

```java
/**
 * Result of a single merged column scan produced by {@link #scanHeightmapColumn}.
 *
 * @param maxSolidY        highest world Y that is solid, or {@link Integer#MIN_VALUE} if none
 * @param minSolidY        lowest world Y that is solid, or {@link Integer#MAX_VALUE} if none
 * @param densityScore     fraction of sampled voxels that are solid [0..1]
 * @param bucketOrdinals   per-bucket dominant VoxelType ordinal, index 0 = topmost Y sub-range;
 *                         length equals the {@code bucketCount} argument passed to the scan
 */
public record HeightmapColumnResult(
        int    maxSolidY,
        int    minSolidY,
        float  densityScore,
        byte[] bucketOrdinals
) {}
```

### 2b — Update `scanHeightmapColumn` signature

Add `bucketCount` as the final parameter:

```java
public HeightmapColumnResult scanHeightmapColumn(
        int wx, int wz, int wyMin, int wyMax, int yStep, int bucketCount)
```

All existing callers that do not need bucket data pass `bucketCount = 0` and receive an empty `bucketOrdinals` array.

### 2c — Merged scan loop

Inside the existing Y loop (`for (int wy = wyMax; wy >= wyMin; wy -= yStep)`), after resolving `type` and before the existing solid-sample accounting, add bucket recording:

```java
if (bucketCount > 0 && type.isSolid()) {
    int bucketSpan   = (wyMax - wyMin + 1) / bucketCount;
    // Bucket 0 is the topmost sub-range (closest to wyMax).
    int bucketIdx    = (wyMax - wy) / Math.max(1, bucketSpan);
    int clampedIdx   = Math.min(bucketIdx, bucketCount - 1);
    // Record only the first (topmost) solid found in each bucket.
    if (bucketOrdinals[clampedIdx] == (byte) VoxelType.AIR.ordinal()) {
        bucketOrdinals[clampedIdx] = (byte) type.ordinal();
    }
}
```

Allocate `bucketOrdinals` at the top of the method, pre-filled with `(byte) VoxelType.AIR.ordinal()`.

### 2d — Empty-bucket fallback

After the scan loop, propagate the nearest non-air bucket downward so that void pockets (caves, open sections) do not produce black stripes at the mesh level:

```java
// Propagate downward: if a bucket is still AIR, inherit the nearest filled bucket above it.
byte lastKnown = (byte) VoxelType.STONE.ordinal(); // safe default for fully-empty columns
for (int i = 0; i < bucketCount; i++) {
    if (bucketOrdinals[i] != (byte) VoxelType.AIR.ordinal()) {
        lastKnown = bucketOrdinals[i];
    } else {
        bucketOrdinals[i] = lastKnown;
    }
}
```

---

## Step 3 — `HeightmapBand.java`

Add `columnVoxelBuckets` as a new field in the record:

```java
/**
 * Per-column, per-bucket dominant VoxelType ordinals.
 * Indexed as {@code [colIdx * COLOR_BUCKETS + bucketIndex]}, bucket 0 = topmost Y sub-range.
 * Length = columnCount × {@link DistantTerrainConfig#COLOR_BUCKETS}.
 */
public record HeightmapBand(
        int    bandIndex,
        int[]  maxHeight,
        int[]  minHeight,
        float[] densityScore,
        byte[] columnVoxelBuckets
) {}
```

---

## Step 4 — `DistantTerrainGenerator.java`

### 4a — `allocateBand`

Allocate the new array alongside the existing ones:

```java
private HeightmapBand allocateBand(int bandIndex, int gridW) {
    int columnCount     = gridW * gridW;
    int bucketArraySize = columnCount * DistantTerrainConfig.COLOR_BUCKETS;
    int[]   maxH        = new int[columnCount];
    int[]   minH        = new int[columnCount];
    float[] density     = new float[columnCount];
    byte[]  buckets     = new byte[bucketArraySize];
    Arrays.fill(maxH, Integer.MIN_VALUE);
    Arrays.fill(minH, Integer.MAX_VALUE);
    Arrays.fill(buckets, (byte) VoxelType.AIR.ordinal());
    return new HeightmapBand(bandIndex, maxH, minH, density, buckets);
}
```

### 4b — `scanBandColumn`

Call the merged scan with `COLOR_BUCKETS`, then write results into `band.columnVoxelBuckets`:

```java
private void scanBandColumn(HeightmapBand band, int colIdx,
                             int wx, int wz,
                             int chunkYBase, int bandUnits, int chunkSize) {
    int wyMin = chunkYBase * chunkSize;
    int wyMax = wyMin + bandUnits * chunkSize - 1;

    ProceduralGenerator.HeightmapColumnResult result =
            proceduralGenerator.scanHeightmapColumn(
                    wx, wz, wyMin, wyMax, 2, DistantTerrainConfig.COLOR_BUCKETS);

    band.maxHeight()[colIdx]    = result.maxSolidY();
    band.minHeight()[colIdx]    = result.minSolidY();
    band.densityScore()[colIdx] = result.densityScore();

    int bucketOffset = colIdx * DistantTerrainConfig.COLOR_BUCKETS;
    System.arraycopy(result.bucketOrdinals(), 0,
                     band.columnVoxelBuckets(), bucketOffset,
                     DistantTerrainConfig.COLOR_BUCKETS);
}
```

---

## Step 5 — `DistantMeshBuilder.java`

### 5a — Replace `densityColor`

Remove `densityColor(float density)` entirely. Add two focused helpers:

```java
/** Top-face color: VoxelType at bucket 0 (topmost Y sub-range) for this column. */
private static Color topFaceColor(HeightmapBand band, int colIdx) {
    int offset  = colIdx * DistantTerrainConfig.COLOR_BUCKETS;
    int ordinal = Byte.toUnsignedInt(band.columnVoxelBuckets()[offset]);
    return VoxelType.values()[ordinal].getBaseColor();
}

/** Wall-segment color: VoxelType at the given bucket index for this column. */
private static Color wallSegmentColor(HeightmapBand band, int colIdx, int bucketIdx) {
    int offset  = colIdx * DistantTerrainConfig.COLOR_BUCKETS + bucketIdx;
    int ordinal = Byte.toUnsignedInt(band.columnVoxelBuckets()[offset]);
    return VoxelType.values()[ordinal].getBaseColor();
}
```

### 5b — Update `emitBandGeometry`

Replace the `densityColor(density)` call with `topFaceColor(band, idx)` for the top face:

```java
Color topColor = topFaceColor(band, idx);
emitTopFace(opaque, lx, ly, lz, cellW, cellH, topColor, sampleStep);
emitSideWalls(opaque, band, gx, gz, cellW, cellH, lx, ly, lz,
              topmostWorldY, bandWorldBaseY, gridW);
```

`color` is no longer passed into `emitSideWalls` — the method resolves its own colors per bucket.

### 5c — Update `emitSideWalls` signature

Remove the `Color color` parameter. Add `bandWorldBaseY` (already in scope at the call site, but now needed inside the method):

```java
private static void emitSideWalls(DistantMeshSectionBuilder opaque,
                                   HeightmapBand band,
                                   int gx, int gz, int cellW, int cellH,
                                   float lx, float ly, float lz,
                                   int topmostWorldY,
                                   int bandWorldBaseY, int gridW)
```

### 5d — Bucket-split wall emission

For each of the four wall directions, replace the single `emitQuadXFace` / `emitQuadZFace` call with a bucket loop. The pattern is identical for all four sides — shown here for the negative-Z wall:

```java
if (negZIsLower) {
    float overallBottom = wallBottom(negZNeighbourY, bandWorldBaseY);
    int   buckets       = DistantTerrainConfig.COLOR_BUCKETS;
    int   bucketSpan    = DistantTerrainConfig.BAND_HEIGHT_VOXELS / buckets;

    for (int b = 0; b < buckets; b++) {
        // Bucket 0 maps to the topmost Y sub-range; convert to local Y coordinates.
        float bucketTopLocal    = ly - (float) b * bucketSpan;
        float bucketBottomLocal = ly - (float) (b + 1) * bucketSpan;

        float segTop    = Math.min(bucketTopLocal,    ly);
        float segBottom = Math.max(bucketBottomLocal, overallBottom);

        boolean hasHeight = segTop > segBottom;
        if (!hasHeight) {
            continue;
        }

        Color segColor = wallSegmentColor(band, gz * gridW + gx, b);
        DistantQuadEmitter.emitQuadZFace(opaque, lx, segBottom, lz,
                segTop - segBottom, cellW, segColor, false);
    }
}
```

Apply the same pattern to the positive-Z, negative-X, and positive-X walls.

---

## Data Flow Summary

```
ProceduralGenerator.scanHeightmapColumn(... bucketCount=4)
  └─ single Y loop → HeightmapColumnResult { maxSolidY, minSolidY, densityScore, bucketOrdinals[4] }

DistantTerrainGenerator.scanBandColumn
  └─ writes maxHeight, minHeight, densityScore, columnVoxelBuckets into HeightmapBand

DistantMeshBuilder.build(HeightmapBand)
  ├─ top face  → topFaceColor(band, colIdx)            → VoxelType bucket[0].getBaseColor()
  └─ each wall → wallSegmentColor(band, colIdx, b)     → VoxelType bucket[b].getBaseColor()
                 split into up to COLOR_BUCKETS sub-quads clamped to [wallBottom, ly]
```

---

## Testing Notes

- Existing `HeightmapColumnResult` consumers (e.g., any direct `scanHeightmapColumn` calls in tests) must be updated to pass `bucketCount = 0` and handle the new fourth record component.
- A unit test for the empty-bucket fallback should verify that a fully-void column (all AIR) does not produce an `AIR`-colored bucket after the propagation step.
- A unit test for the bucket index math should verify that `wyMax` maps to bucket 0 and `wyMin` maps to bucket `COLOR_BUCKETS - 1`.
