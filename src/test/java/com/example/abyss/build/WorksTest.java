package com.example.abyss.build;

import com.example.abyss.build.Work.Sort;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A hollow in rock, six wide (z 0 to 6), four high (y 0 to 4) and six deep (x 0 to -6), open where x is over 0. */
class WorksTest {

    private World world;
    private WorldEdits edits;
    private Works works;
    private final List<Work> fallen = new ArrayList<>();
    private boolean blocked;
    private int ridden;

    @BeforeEach
    void make() {
        world = new World();
        edits = new WorldEdits();
        Air air = new Air(42);
        world.keepEdits(edits, air::age);
        for (int cx = -1; cx <= 1; cx++) {
            for (int cy = -1; cy <= 1; cy++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cx < 0 || cy < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        for (int x = -6; x < 0; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z = 0; z < 6; z++) {
                    world.setBlock(x, y, z, VoxelType.AIR);
                }
            }
        }
        works = new Works(world, new Works.Events() {
            @Override
            public void changed(int x, int y, int z) {
            }

            @Override
            public void fell(Work w) {
                fallen.add(w);
            }

            @Override
            public boolean inTheWay(double x, double y, double z) {
                return blocked;
            }

            @Override
            public void rides(Work lift, int up) {
                ridden += up;
            }
        });
    }

    private Work post(double z) {
        return works.add(Shapes.beam(works, -1, 0.25, z, -1, 3.75, z));
    }

    /** Looks from outside at the middle of the mouth, by the post. */
    private Work fill(Sort s, double y, double z) {
        Shapes.Gap g = Shapes.fill(works, s, 3, y, z, -1, 0, 0);
        assertNull(g.not());
        return works.add(g.fill());
    }

    private void close(Sort s) {
        post(3);
        fill(s, 2, 1.5);
        fill(s, 2, 4.5);
    }

    private boolean solid(double x, double y, double z) {
        return VoxelType.isSolid(works.world((int) Math.floor(x * 4), (int) Math.floor(y * 4), (int) Math.floor(z * 4)));
    }

    @Test
    void aBeamIsThereAndHeldByWhatItReaches() {
        Work b = post(3);
        works.tick(1);
        assertTrue(solid(-0.9, 2, 3.1));
        assertTrue(solid(-0.9, 0.05, 3.1), "down to the floor");
        assertTrue(solid(-0.9, 3.95, 3.1), "up to the roof");
        assertTrue(works.held(b));
        assertSame(b, works.look(3, 2, 3.1, -1, 0, 0, 9).work());
        assertTrue(fallen.isEmpty());
    }

    @Test
    void aBeamThatReachesNothingFalls() {
        works.add(Shapes.beam(works, 5, 5, 5, 9, 5, 5));
        works.tick(1);
        assertEquals(1, fallen.size());
        assertFalse(solid(7, 5, 5));
        assertEquals(144, edits.size(), "only the hollow is left of what was changed");
    }

    @Test
    void aFillTakesTheShapeOfItsGap() {
        world.setBlock(-1, 0, 0, VoxelType.STONE); // a lump on the floor
        world.setBlock(-2, 0, 0, VoxelType.STONE);
        Work left = null;
        for (Sort s : new Sort[]{Sort.PLANKS, Sort.WOVEN, Sort.STONES}) {
            if (left != null) {
                works.remove(left);
            } else {
                post(3);
            }
            left = fill(s, 2, 1.5);
            for (double y = 0.1; y < 4; y += 0.25) {
                for (double z = 0.1; z < 2.7; z += 0.25) {
                    assertTrue(solid(-0.9, y, z) || solid(-1.1, y, z), s + " leaves a hole at " + y + " " + z);
                }
            }
            assertFalse(solid(-0.9, 2, 4.5), "the other side of the post is open still");
        }
    }

    @Test
    void whatIsOpenOnASideCantBeFilled() {
        works.add(Shapes.beam(works, 2, 0.25, 3, 2, 5, 3));
        Shapes.Gap g = Shapes.fill(works, Sort.PLANKS, 6, 2, 1.5, -1, 0, 0);
        assertNull(g.fill());
        assertTrue(g.not().contains("open"));
    }

    @Test
    void aSlantingFrameIsClosedToo() {
        Work a = works.add(Shapes.beam(works, -1, 0.25, 0.25, -3, 3.75, 0.25));
        Work b = works.add(Shapes.beam(works, -1, 0.25, 5.75, -3, 3.75, 5.75));
        assertNotNull(a);
        assertNotNull(b);
        assertFalse(Closed.at(world, works, -5, 1, 3));
        fill(Sort.PLANKS, 2, 3);
        assertTrue(Closed.at(world, works, -5, 1, 3));
    }

    @Test
    void behindAWallOneIsShutInUntilTheDoorOpens() {
        for (Sort s : new Sort[]{Sort.PLANKS, Sort.WOVEN, Sort.STONES}) {
            make();
            close(s);
            assertTrue(Closed.at(world, works, -4, 1, 3), s + " closes it");
            assertFalse(Closed.at(world, works, 4, 1, 3), "outside is outside");
            Work wall = works.look(3, 1, 4.5, -1, 0, 0, 9).work();
            String[] not = {""};
            Work door = Shapes.cut(works, Sort.DOOR, wall, Shapes.cell(wall, 3, 0.1, 4.1, -1, 0, 0), Shapes.cell(wall, 3, 2.1, 5.1, -1, 0, 0), not);
            assertNotNull(door, not[0]);
            Shapes.open(works, wall, door);
            assertEquals("Door", door.name());
            assertTrue(Closed.at(world, works, -4, 1, 3), "a door that is shut is a wall");
            works.swing(door);
            works.still();
            assertTrue(door.open());
            assertFalse(solid(-0.9, 1, 4.8) || solid(-1.1, 1, 4.8), "one can walk through");
            assertFalse(Closed.at(world, works, -4, 1, 3));
            works.swing(door);
            works.still();
            assertTrue(Closed.at(world, works, -4, 1, 3));
            works.remove(door);
            assertTrue(Closed.at(world, works, -4, 1, 3), "without it the wall is whole");
        }
    }

    @Test
    void whatWasFoundHoldsUntilSomethingChangesThere() {
        close(Sort.PLANKS);
        Closed.Found in = new Closed.Found(world, works, -4, 1, 3);
        Closed.Found out = new Closed.Found(world, works, 4, 1, 3);
        assertNotNull(in.air);
        assertNull(out.air);
        assertTrue(in.holds(-5.5, 3.4, 0.6), "anywhere in the room");
        assertFalse(in.holds(4, 1, 3), "not outside");
        assertTrue(out.holds(4, 1.5, 3.5));
        assertFalse(out.holds(-4, 1, 3));
        world.setBlock(40, 40, 40, VoxelType.STONE);
        assertTrue(in.holds(-4, 1, 3), "that was somewhere else");
        world.setBlock(-6, 3, 5, VoxelType.STONE);
        assertFalse(in.holds(-4, 1, 3), "that was in the room");
        in = new Closed.Found(world, works, -4, 1, 3);
        assertTrue(in.holds(-4, 1, 3));
        works.remove(works.look(3, 2, 1.5, -1, 0, 0, 9).work());
        assertFalse(in.holds(-4, 1, 3));
        in = new Closed.Found(world, works, -4, 1, 3);
        assertNull(in.air);
        assertTrue(in.holds(-4, 1, 3), "that it is open is known, too");
        world.removeChunk(ChunkPos.pack(-1, 0, 0));
        assertFalse(in.holds(-4, 1, 3));
    }

    @Test
    void aDoorWaitsForWhoIsInItsWay() {
        close(Sort.PLANKS);
        Work wall = works.look(3, 1, 4.5, -1, 0, 0, 9).work();
        Work door = Shapes.open(works, wall, Shapes.cut(works, Sort.DOOR, wall, Shapes.cell(wall, 3, 0.1, 4.1, -1, 0, 0), Shapes.cell(wall, 3, 2.1, 5.1, -1, 0, 0), new String[1]));
        works.swing(door);
        works.still();
        blocked = true;
        works.swing(door);
        works.still();
        assertFalse(solid(-0.9, 1, 4.8), "it isn't shut on them");
        blocked = false;
        works.still();
        assertTrue(solid(-0.9, 1, 4.8) || solid(-1.1, 1, 4.8));
    }

    @Test
    void aWindowLetsLightInButNobodyThrough() {
        close(Sort.PLANKS);
        Work wall = works.look(3, 2, 4.5, -1, 0, 0, 9).work();
        Work window = Shapes.cut(works, Sort.WINDOW, wall, Shapes.cell(wall, 3, 1.6, 4.1, -1, 0, 0), Shapes.cell(wall, 3, 2.9, 5.4, -1, 0, 0), new String[1]);
        assertNotNull(window);
        Shapes.open(works, wall, window);
        boolean open = false;
        for (double y = 1.6; y < 3; y += 0.25) {
            for (double z = 4.1; z < 5.4; z += 0.25) {
                Works.Look l = works.look(3, y, z, -1, 0, 0, 9);
                open |= l == null || l.far() > 5;
            }
        }
        assertTrue(open, "one can look through");
        assertTrue(Closed.at(world, works, -4, 1, 3));
    }

    @Test
    void whatHangsFromABeamFallsWithIt() {
        Work post = post(3);
        // Out of the mouth, held by the post alone; and one more on its end.
        Work arm = works.add(Shapes.beam(works, -1, 2, 3, 3, 2, 3));
        Work end = works.add(Shapes.beam(works, 3, 2, 3, 3, 5, 3));
        works.tick(1);
        assertTrue(fallen.isEmpty());
        assertEquals(List.of(), works.hangs(end));
        assertEquals(2, works.hangs(post).size());
        works.remove(post);
        works.tick(1);
        assertEquals(2, fallen.size());
        assertTrue(fallen.contains(arm));
        assertTrue(works.all().isEmpty());
    }

    @Test
    void rockDugAwayFromUnderItLetsItFall() {
        Work b = works.add(Shapes.beam(works, 3, 0.25, 3, 3, 3, 3));
        works.tick(1);
        assertTrue(works.held(b));
        for (int x = 2; x < 4; x++) {
            for (int z = 2; z < 4; z++) {
                world.setBlock(x, -1, z, VoxelType.AIR);
                works.changed(x, -1, z);
            }
        }
        works.tick(1);
        assertEquals(List.of(b), fallen);
    }

    @Test
    void takenDownItIsAsItWas() {
        int before = edits.size();
        close(Sort.STONES);
        for (Work w : List.copyOf(works.all())) {
            works.remove(w);
        }
        assertEquals(before, edits.size());
        for (int y = 0; y < 4; y++) {
            assertEquals(VoxelType.AIR.id(), world.getBlock(-1, y, 3));
        }
    }

    @Test
    void aBlastThroughAWallTakesItDown() {
        post(3);
        Work wall = fill(Sort.PLANKS, 2, 1.5);
        for (int y = 1; y < 4; y++) {
            for (int z = 0; z < 2; z++) {
                world.setBlock(-1, y, z, VoxelType.AIR);
                works.changed(-1, y, z);
            }
        }
        works.tick(1);
        assertEquals(List.of(wall), fallen);
        assertFalse(solid(-0.9, 0.1, 0.1));
    }

    @Test
    void itIsAllThereAfterLoading() throws IOException {
        close(Sort.WOVEN);
        Work wall = works.look(3, 1, 4.5, -1, 0, 0, 9).work();
        Work door = Shapes.open(works, wall, Shapes.cut(works, Sort.DOOR, wall, Shapes.cell(wall, 3, 0.1, 4.1, -1, 0, 0), Shapes.cell(wall, 3, 2.1, 5.1, -1, 0, 0), new String[1]));
        works.swing(door);
        works.still();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        works.write(new DataOutputStream(bytes));
        int edited = edits.size();
        Works again = new Works(world, works.events());
        again.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        works = again;
        assertEquals(4, works.all().size());
        Work same = works.byId(door.id());
        assertTrue(same.open());
        works.swing(same);
        works.still();
        assertTrue(Closed.at(world, works, -4, 1, 3));
        assertTrue(fallen.isEmpty());
        for (Work w : List.copyOf(works.all())) {
            works.remove(w);
        }
        assertEquals(144, edits.size());
        assertTrue(edited > 144);
    }

    @Test
    void aFillEndsAtABeamJustOffItsPlane() {
        post(3);
        // Across, from wall to wall, and half a block behind the middle of the post.
        Work across = works.add(Shapes.beam(works, -1.6, 2, 0.1, -1.6, 2, 5.9));
        assertNotNull(across);
        Shapes.Gap low = Shapes.fill(works, Sort.PLANKS, 3, 1, 1.5, -1, 0, 0);
        assertNull(low.not());
        for (int i = 0; i < low.fill().cubes().size(); i++) {
            assertTrue(Cubes.y(low.fill().cubes().at.get(i)) < 2.5 * 4, "it stays under the beam");
        }
    }

    @Test
    void aChinkIsNoWayOutButAHoleIs() {
        close(Sort.PLANKS);
        Work wall = works.all().stream().filter(w -> w.sort == Sort.PLANKS).findFirst().orElseThrow();
        List<Long> row = new ArrayList<>();
        for (int i = 0; i < wall.cubes().size(); i++) {
            long c = wall.cubes().at.get(i);
            if (Cubes.y(c) == 4) {
                row.add(c);
            }
        }
        works.reshape(wall, () -> row.forEach(c -> wall.cubes.remove(c)));
        assertTrue(Closed.at(world, works, -4, 1, 3), "a slit a quarter of a block high");
        works.reshape(wall, () -> row.forEach(c -> wall.cubes.remove(Cubes.key(Cubes.x(c), Cubes.y(c) + 1, Cubes.z(c)))));
        assertFalse(Closed.at(world, works, -4, 1, 3), "half a block");
    }

    @Test
    void aBarredWindowKeepsARoomClosed() {
        close(Sort.PLANKS);
        Work wall = works.all().stream().filter(w -> w.sort == Sort.PLANKS).findFirst().orElseThrow();
        String[] why = {""};
        // Big enough that some of its blocks have nothing left in them.
        Work w = Shapes.cut(works, Sort.WINDOW, wall, Shapes.cell(wall, -3, 0.9, 0.6, 1, 0, 0), Shapes.cell(wall, -3, 3.1, 2.4, 1, 0, 0), why);
        assertNotNull(w, why[0]);
        Shapes.open(works, wall, w);
        assertNotNull(Closed.air(world, works, -3, 1.5, 1));
        works.remove(w);
        assertNotNull(Closed.air(world, works, -3, 1.5, 1), "the wall is whole again");
    }

    // ------------------------------------------------------------------ what a base is fitted out with

    private Furnish.Spot spot(double x, double y, double z, double dx, double dy, double dz) {
        return Furnish.Spot.of(works.look(x, y, z, dx, dy, dz, 9), dx, dz);
    }

    private Work put(Sort sort, Furnish.Spot s) {
        String[] why = {""};
        Work w = Furnish.at(works, sort, s, 2, why);
        assertNotNull(w, why[0]);
        return works.add(w);
    }

    @Test
    void whatStandsOrHangsInABaseIsHeldByWhatItIsPutOn() {
        put(Sort.CHEST, spot(-3, 2, 3, 0, -1, 0));
        put(Sort.SHELF, spot(-3, 2, 1, -1, 0, 0));
        put(Sort.SHELF, spot(-2, 2, 1, 0, -1, 0));
        put(Sort.LAMP, spot(-3, 2, 4, 0, 1, 0));
        put(Sort.LAMP, spot(-3, 2, 5, -1, 0, 0));
        put(Sort.BANNER, spot(-3, 3.1, 3, -1, 0, 0));
        works.tick(1);
        assertEquals(6, works.all().size());
        assertTrue(fallen.isEmpty());
        String[] why = {""};
        assertNull(Furnish.at(works, Sort.CHEST, spot(-3, 2, 3, -1, 0, 0), 0, why), "a chest doesn't hang on a wall");
        assertFalse(why[0].isEmpty());
    }

    @Test
    void aLadderGoesAsFarAsTheyLookOrThereIsRoom() {
        String[] why = {""};
        Furnish.Spot foot = spot(-3, 0.3, 3, -1, 0, 0);
        Work w = Furnish.ladder(works, foot, 2.2, why);
        assertEquals(2.5, w.by, 0.26);
        w = works.add(Furnish.ladder(works, foot, 50, why));
        assertEquals(4, w.by, 1e-6, "up to the roof");
        works.tick(1);
        assertTrue(fallen.isEmpty());
        assertNull(Furnish.ladder(works, spot(-3, 2, 1, 0, -1, 0), -9, why), "not into the floor");
    }

    @Test
    void aLiftIsCrankedDownAndUpAndTakesWhoIsOnItAlong() {
        Work beam = works.add(Shapes.beam(works, -0.5, 6, 3, 3, 6, 3)); // out over the drop
        world.setBlock(-1, 6, 3, VoxelType.STONE);
        world.setBlock(-1, 5, 3, VoxelType.STONE);
        world.setBlock(-1, 4, 3, VoxelType.STONE);
        works.settle();
        String[] why = {""};
        Work w = Furnish.lift(works, Furnish.Spot.of(works.look(2.6, 4, 3.1, 0, 1, 0, 5), 0, 1), -40, why);
        assertNotNull(w, why[0]);
        works.add(w);
        works.tick(1);
        assertTrue(works.held(beam) && works.held(w));
        assertTrue(w.atTop());
        double top = Furnish.stands(w)[1];
        assertTrue(solid(Furnish.stands(w)[0], top - 0.1, Furnish.stands(w)[2]));
        works.crank(w);
        for (int i = 0; i < 400; i++) {
            works.tick(0.2f);
        }
        assertFalse(works.moves(w));
        double low = Furnish.stands(w)[1];
        assertEquals(0.25, low, 0.01, "on the ground");
        assertEquals((low - top) * 4, ridden, 0.01);
        assertFalse(solid(Furnish.stands(w)[0], top - 0.1, Furnish.stands(w)[2]), "nothing is left where it was");
        works.crank(w);
        works.tick(0.2f);
        works.halt(w);
        assertEquals(low + 0.25, Furnish.stands(w)[1], 0.01);
        works.remove(beam);
        works.tick(1);
        assertTrue(fallen.contains(w), "it hung from the beam");
    }

    // ------------------------------------------------------------------ what the layer does to it

    private Overgrowth growth(boolean rooms) {
        var air = Closed.air(world, works, -3, 1.5, 1);
        return new Overgrowth(works, c -> {
            Long bits = rooms && air != null ? air.get(Cubes.block(c)) : null;
            return bits != null && (bits >>> com.example.abyss.world.voxel.FineBlocks.sub(Cubes.x(c) & 3, Cubes.y(c) & 3, Cubes.z(c) & 3) & 1) != 0;
        });
    }

    @Test
    void itIsGrownOverFromOutsideMoreAndMoreAndInsideNothingGrows() {
        close(Sort.PLANKS);
        works.settle();
        Work wall = works.all().stream().filter(w -> w.sort == Sort.PLANKS).findFirst().orElseThrow();
        Overgrowth o = growth(true);
        double slow = Overgrowth.STEP / Overgrowth.fast(wall.ay);
        o.grow(wall, 0.2 * slow);
        assertNull(o.on(wall), "not at once");
        o.grow(wall, 0.9 * slow);
        int some = o.on(wall).cubes().size();
        assertTrue(some > 5 && some < wall.cubes().size() * 0.8, some + " of " + wall.cubes().size());
        o.grow(wall, 4 * slow);
        Work g = o.on(wall);
        assertTrue(g.cubes().size() > wall.cubes().size(), "closed over");
        for (int i = 0; i < g.cubes().size(); i++) {
            assertTrue(Cubes.x(g.cubes().at(i)) >= -5, "outside, or in the wall itself");
        }
        works.tick(1);
        assertTrue(fallen.isEmpty());
        assertNotNull(Closed.air(world, works, -3, 1.5, 1), "it is still closed");
    }

    @Test
    void growthIsCutBackAndComesAgainOnlyLater() {
        close(Sort.PLANKS);
        Work wall = works.all().stream().filter(w -> w.sort == Sort.PLANKS).findFirst().orElseThrow();
        Overgrowth o = growth(true);
        double late = 4 * Overgrowth.STEP / Overgrowth.fast(wall.ay);
        o.grow(wall, late);
        int all = o.on(wall).cubes().size();
        Work g = o.on(wall);
        assertTrue(o.cut(g, g.cubes().at(0), 0.95, late).size() > 3);
        assertTrue(g.cubes().size() < all);
        for (int i = 0; i < 200 && o.on(wall) != null; i++) {
            o.cut(g, g.cubes().at(0), 0.95, late);
        }
        assertNull(o.on(wall));
        assertEquals(0, Overgrowth.far(wall, late), 1e-9, "it begins again");
        assertTrue(fallen.isEmpty());
        assertNotNull(Closed.air(world, works, -3, 1.5, 1), "and the wall is whole");
    }

    @Test
    void whatIsInAndOnThingsIsKept() throws IOException {
        Work chest = put(Sort.CHEST, spot(-3, 2, 3, 0, -1, 0));
        chest.bag.add(new com.example.abyss.item.Item(com.example.abyss.item.Kind.PICK));
        Work shelf = put(Sort.SHELF, spot(-3, 2, 1, -1, 0, 0));
        shelf.shown = new com.example.abyss.item.Item(com.example.abyss.item.Kind.EMBER_HEART);
        Work wall = post(3);
        growth(false).grow(wall, 9 * Overgrowth.STEP);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        works.write(new DataOutputStream(out));
        Works again = new Works(world, works.events());
        again.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        assertEquals(works.all().size(), again.all().size());
        assertTrue(again.byId(chest.id()).bag.has(com.example.abyss.item.Kind.PICK));
        assertEquals(com.example.abyss.item.Kind.EMBER_HEART, again.byId(shelf.id()).shown.kind());
        assertTrue(again.all().stream().anyMatch(w -> w.sort == Sort.GROWTH));
        again.tick(1);
        assertTrue(fallen.stream().allMatch(w -> w.id() == wall.id() || w.sort == Sort.GROWTH), "only what growth may carry off");
    }
}
