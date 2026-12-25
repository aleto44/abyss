package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Canvas.Piece;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The old hut's doors and the deep puddles of a world, and where they lead: as many as there should be, out of sight, in nobody's way, and closed all round. */
@Tag("slow")
class ElsewhereTest {

    /** How many blocks of one the middle of the abyss may see, of so many that are looked at. */
    private static final int LOOKS = 240;
    private static final int SHOWN = 6;

    private static List<Place> doors(Places places, ProceduralGenerator generator) {
        List<Place> all = new ArrayList<>();
        for (Layer l : Layer.values()) {
            all.addAll(places.elsewhere(l, Elsewhere.HUT, generator));
            all.addAll(places.elsewhere(l, Elsewhere.PUDDLE, generator));
        }
        return all;
    }

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626L})
    void theSameSeedHasThemInTheSamePlaces(long seed) {
        List<Place> all = doors(Places.of(seed), new ProceduralGenerator(seed));
        List<Place> again = doors(new Places(seed), new ProceduralGenerator(seed));
        assertEquals(all.size(), again.size());
        for (int k = 0; k < all.size(); k++) {
            Place a = all.get(k);
            Place b = again.get(k);
            assertEquals(a.key, b.key);
            assertEquals(a.moving, b.moving);
            assertEquals(a.pieces.size(), b.pieces.size());
            for (int i = 0; i < a.pieces.size(); i++) {
                assertArrayEquals(a.pieces.get(i).keys(), b.pieces.get(i).keys());
                assertArrayEquals(a.pieces.get(i).cubes(), b.pieces.get(i).cubes());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {42, 7, 1749940626L, -1155869325L})
    void aboutTwoHutsInALayerAndAFewPuddlesInAll(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        int puddles = 0;
        int huts = 0;
        for (Layer l : Layer.values()) {
            int n = Elsewhere.huts(seed, l, generator).size();
            boolean none = l == Layer.SURFACE || l == Layer.THE_SOURCE;
            assertTrue(none ? n == 0 : n >= 1 && n <= 2, l + ": " + n);
            huts += n;
            puddles += Elsewhere.puddles(seed, l, generator).size();
        }
        assertTrue(huts >= 17, "huts: " + huts);
        assertTrue(puddles == 3 || puddles == 4, "puddles: " + puddles);
    }

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626L})
    void outOfSightAndInNobodysWay(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        for (Place p : doors(Places.of(seed), generator)) {
            String at = p.name + " at " + (int) p.x + " " + (int) p.y + " " + (int) p.z;
            int shown = Cover.shown(p, generator, LOOKS);
            assertTrue(shown <= SHOWN, at + ": " + shown + " of " + LOOKS + " blocks in view from the middle");
            Set<List<Integer>> own = blocks(p);
            for (Place q : Places.of(seed).near(generator, p.x, p.y, p.z, 120)) {
                if (q.key != p.key) {
                    assertTrue(blocks(q).stream().noneMatch(own::contains), at + " stands in " + q.name);
                }
            }
        }
    }

    private static Set<List<Integer>> blocks(Place p) {
        Set<List<Integer>> out = new HashSet<>();
        for (Piece q : p.pieces) {
            for (int i : q.keys()) {
                out.add(List.of(q.cx() << 5 | i & 31, q.cy() << 5 | i >> 10, q.cz() << 5 | i >> 5 & 31));
            }
        }
        return out;
    }

    /** Whoever digs there finds rock, however far: nothing comes near, and no room leads into another. */
    @ParameterizedTest
    @ValueSource(longs = {42, 7})
    void theInsidesAreClosedAllRound(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        List<Place> insides = new ArrayList<>(List.of(Elsewhere.room(seed, generator)));
        for (int k = 0; k < Elsewhere.PUDDLES; k++) {
            insides.add(Elsewhere.pool(seed, k, generator));
        }
        for (int which = Elsewhere.IN_ROOM; which < Elsewhere.PUDDLES; which++) {
            Place p = insides.get(which + 1);
            assertTrue(Elsewhere.in(p.x));
            Place.Moving gate = Elsewhere.gate(p);
            assertNotNull(gate);
            assertEquals(which, Elsewhere.which(gate.z()));
            int[] chunks = Elsewhere.chunks(which);
            Set<List<Integer>> own = blocks(p);
            for (List<Integer> b : own) {
                assertTrue(inside(chunks, b.get(0) >> 5, b.get(1) >> 5, b.get(2) >> 5), "all of it is loaded with it: " + b + " in " + Arrays.toString(chunks));
            }
            for (int cx = chunks[0] - 1; cx <= chunks[3] + 1; cx++) {
                for (int cy = chunks[1] - 1; cy <= chunks[4] + 1; cy++) {
                    for (int cz = chunks[2] - 1; cz <= chunks[5] + 1; cz++) {
                        VoxelData d = generator.generateChunk(cx, cy, cz);
                        byte[] blocks = d.getBlocks();
                        for (int i = 0; i < blocks.length; i++) {
                            if (!VoxelType.isSolid(blocks[i]) && !own.contains(List.of(cx << 5 | i & 31, cy << 5 | i >> 10, cz << 5 | i >> 5 & 31))) {
                                throw new AssertionError(p.name + ": open at " + (cx << 5 | i & 31) + " " + (cy << 5 | i >> 10) + " " + (cz << 5 | i >> 5 & 31));
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean inside(int[] c, int x, int y, int z) {
        return x >= c[0] && x <= c[3] && y >= c[1] && y <= c[4] && z >= c[2] && z <= c[5];
    }
}
