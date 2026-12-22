package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.Model.Paint;
import com.example.abyss.world.gen.island.TownPlan.Age;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What every {@link Kind} of building looks like, as a {@link Model} drawn in quarter-block cubes,
 * inside and out. A design has a few variants, so one street's houses aren't copies; each is
 * drawn once and shared.
 * <p>
 * The age sets the materials: field stone under thatch, plaster in dark frames under tiles, planks
 * under slate, canvas on poles. Doorways stand open, a block and a quarter wide and over two high.
 */
public final class Buildings {

    /** Cubes from one floor to the next: three and a half blocks and the boards, so that nobody meets a ceiling on the stairs. */
    static final int STOREY = 15;
    private static final int VARIANTS = 4;

    private static final Map<String, Model> DRAWN = new ConcurrentHashMap<>();

    private final Kind kind;
    private final Age age;
    /** Cubes the back of the building stands above its front, up the hill (the town hall). */
    private final int rise;
    /** On legs: nothing of stone at the foot of its walls. */
    private final boolean raised;
    private final int salt;
    private final Model m;
    /** The plot's last cube across and back. */
    private final int r;
    private final int b;

    private Buildings(Kind kind, Age age, int variant, int rise, boolean raised) {
        this.kind = kind;
        this.age = age;
        this.rise = rise;
        this.raised = raised && !onArches(kind, age);
        this.salt = kind.ordinal() * 31 + variant;
        m = new Model(kind.front, kind.deep, kind == Kind.TOWN_HALL ? 46 : kind == Kind.LIGHTHOUSE ? 32 : 24);
        r = m.width - 1;
        b = m.depth - 1;
    }

    /** The model for a building; {@code dice} picks the variant. */
    static Model of(Kind kind, Age age, int dice, int rise, boolean raised) {
        int variant = Math.floorMod(dice, VARIANTS);
        return DRAWN.computeIfAbsent(kind + "/" + age + "/" + variant + "/" + rise + "/" + raised, k -> {
            Buildings one = new Buildings(kind, age, variant, rise, raised);
            one.draw();
            return one.m.finish();
        });
    }

    /**
     * What a building stands on where the ground falls away: {@code tall} blocks from the lowest ground to
     * under its floor. Stone stands on arches; the rest on braced posts.
     */
    static Model legs(Kind kind, Age age, int tall) {
        boolean stone = onArches(kind, age);
        return DRAWN.computeIfAbsent("legs/" + kind.front + "/" + kind.deep + "/" + stone + "/" + tall, k -> {
            Buildings one = new Buildings(kind, age, 0, 0, true);
            Model m = new Model(kind.front, kind.deep, tall);
            if (stone) {
                one.arches(m, tall * 4 - 1);
            } else {
                posts(m, tall * 4 - 1);
            }
            return m.finish();
        });
    }

    /** Whether legs are of stone: under stone walls, a trough full of water, or an oven. */
    static boolean onArches(Kind kind, Age age) {
        return age == Age.FIELD_STONE || kind == Kind.WASH_HOUSE || kind == Kind.BAKERY;
    }

    /** Where legs stand along a side: the first cube of each, from edge to edge, about three and a half blocks apart. */
    private static int[] bays(int size, int thick) {
        int n = Math.max(1, Math.round((size - thick) / 14f));
        int[] at = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            at[i] = Math.round((size - thick) * i / (float) n);
        }
        return at;
    }

    private static void posts(Model m, int top) {
        int[] xs = bays(m.width, 3);
        int[] zs = bays(m.depth, 3);
        for (int x : xs) {
            m.box(x, top - 1, 0, x + 2, top, m.depth - 1, TIMBER);
        }
        for (int z : zs) {
            m.box(0, top - 1, z, m.width - 1, top, z + 2, TIMBER);
        }
        for (int x : xs) {
            for (int z : zs) {
                m.box(x, 0, z, x + 2, top, z + 2, TIMBER);
                // Braces from the post out to the beams, in the outer rows.
                for (int k = 1; k <= 5; k++) {
                    int y = top - 7 + k;
                    if (z == zs[0] || z == zs[zs.length - 1]) {
                        brace(m, x + 2 + k, y, z + 1, x + 2 + k < m.width);
                        brace(m, x - k, y, z + 1, x - k >= 0);
                    }
                    if (x == xs[0] || x == xs[xs.length - 1]) {
                        brace(m, x + 1, y, z + 2 + k, z + 2 + k < m.depth);
                        brace(m, x + 1, y, z - k, z - k >= 0);
                    }
                }
            }
        }
    }

    private static void brace(Model m, int x, int y, int z, boolean fits) {
        if (fits && y >= 0) {
            m.box(x, y, z, x, y + 1, z, TIMBER);
        }
    }

    private void arches(Model m, int top) {
        int[] xs = bays(m.width, 4);
        int[] zs = bays(m.depth, 4);
        m.box(0, 0, 0, m.width - 1, top, m.depth - 1, (x, y, z) -> {
            boolean alongX = z < 4 || z >= m.depth - 4;
            boolean alongZ = x < 4 || x >= m.width - 4;
            return alongX && !arch(xs, x, y, top) || alongZ && !arch(zs, z, y, top) ? stone(x, y, z) : null;
        });
    }

    /** Whether a cube of a wall is in the opening between two piers, round at the top. */
    private static boolean arch(int[] piers, int at, int y, int top) {
        for (int i = 1; i < piers.length; i++) {
            float half = (piers[i] - piers[i - 1] - 4) / 2f;
            float off = Math.abs(at + 0.5f - (piers[i - 1] + 4 + half));
            if (off < half) {
                return y < top - 1 - half + Math.sqrt(half * half - off * off);
            }
        }
        return false;
    }

    private void draw() {
        switch (kind) {
            case TOWN_HALL -> townHall();
            case SQUARE -> square();
            case YARD -> yard();
            case ROPE_STATION -> ropeStation();
            case HOIST_HOUSE -> hoistHouse();
            case WALL_OF_NAMES -> wallOfNames();
            case INN -> inn(3);
            case TAVERN -> inn(2);
            case OUTFITTER, CHANDLER -> shop();
            case ASSAYER -> assayer();
            case MAP_HOUSE -> mapHouse();
            case SMITHY -> smithy();
            case SAWMILL -> sawmill();
            case WASH_HOUSE -> washHouse();
            case BAKERY -> bakery();
            case GRANARY -> granary();
            case FARM -> farm();
            case FIELD, CUTTING -> {
                // They follow the ground: Town draws them.
            }
            case HOUSE, LONG_HOUSE, SMALL_HOUSE -> home();
            case TENT -> tent();
            case WAREHOUSE -> warehouse();
            case HARBOUR_OFFICE -> harbourOffice();
            case BOAT_SHED -> boatShed();
            case FISH_RACKS -> fishRacks();
            case LIGHTHOUSE -> lighthouse();
        }
    }

    // ------------------------------------------------------------------ materials

    private int hash(int x, int y, int z) {
        return IslandShape.mix(IslandShape.mix(salt, x, y), z) >>> 6 & 1023;
    }

    /** Laid stones of a few shades, in patches the size of a block: the stones themselves are the texture's. */
    private VoxelType stone(int x, int y, int z) {
        int row = Math.floorDiv(y, 4);
        int h = hash(Math.floorDiv(x + z + (row & 1) * 2, 5), row, 5);
        return h < 480 ? COBBLE : h < 800 ? STONE : RUBBLE;
    }

    private VoxelType slate(int x, int y, int z) {
        return hash(Math.floorDiv(x, 7), y / 3, Math.floorDiv(z, 7)) < 90 ? SHALE : SLATE;
    }

    private VoxelType boards(int x, int y, int z) {
        return hash(Math.floorDiv(x + z, 11), y / 2, 3) < 150 ? DEADWOOD : PLANK;
    }

    private Paint wall() {
        return switch (age) {
            case FIELD_STONE -> this::stone;
            case PLASTER -> (x, y, z) -> PLASTER;
            case PLANK -> this::boards;
            case CANVAS -> (x, y, z) -> CANVAS;
        };
    }

    private Paint roof() {
        return switch (age) {
            case FIELD_STONE -> (x, y, z) -> THATCH;
            case PLASTER -> (x, y, z) -> TILE;
            case PLANK -> salt % 3 == 0 ? this::boards : this::slate;
            case CANVAS -> (x, y, z) -> CANVAS;
        };
    }

    // ------------------------------------------------------------------ parts

    /** Where a house's walls run, in cubes. */
    private record Walls(int x0, int z0, int x1, int z1, int top) {
    }

    /**
     * The shell of a house: a floor, {@code storeys} of walls with windows, floors between, a roof and
     * a doorway in the middle of the front. Its upper floors stand out over the street when plastered.
     */
    private Walls house(int x0, int z0, int x1, int z1, int storeys, boolean ridgeAlongX, float pitch) {
        Paint wall = wall();
        boolean framed = age != Age.FIELD_STONE;
        m.box(x0, -DOWN(), z0, x1, -1, z1, (x, y, z) -> age == Age.FIELD_STONE || y < -1 && !raised ? COBBLE : y < -1 ? TIMBER : boards(x, 0, z));
        int out = 0;
        for (int s = 0; s < storeys; s++) {
            if (s > 0 && age == Age.PLASTER) {
                out = 1;
            }
            int y0 = s * STOREY;
            int a0 = x0 - out;
            int a1 = x1 + out;
            int c0 = z0 - out;
            int c1 = z1 + out;
            int level = s;
            if (s > 0) {
                m.box(a0, y0 - 1, c0, a1, y0 - 1, c1, (x, y, z) -> x == a0 || x == a1 || z == c0 || z == c1 ? TIMBER : boards(x, 0, z));
            }
            m.walls(a0, y0, c0, a1, y0 + STOREY - 2, c1, 2, (x, y, z) -> {
                if (level == 0 && y < 3 && age != Age.CANVAS && !raised) {
                    return stone(x, y, z);
                }
                if (framed) {
                    boolean corner = (x < a0 + 2 || x > a1 - 2) && (z < c0 + 2 || z > c1 - 2);
                    int along = z < c0 + 2 || z > c1 - 2 ? x - a0 : z - c0;
                    boolean post = age == Age.PLASTER && along % 9 == 0;
                    if (corner || post || y == y0 + STOREY - 2 || y == y0 + 3 && level == 0) {
                        return TIMBER;
                    }
                }
                return wall.at(x, y, z);
            });
            windows(a0, c0, a1, c1, y0);
        }
        int top = storeys * STOREY - 1;
        m.box(x0 - out + 2, top, z0 - out + 2, x1 + out - 2, top, z1 + out - 2, this::boards);
        int ridge = m.gable(x0 - out, z0 - out, x1 + out, z1 + out, top, ridgeAlongX, pitch, 3, roof(), wall);
        doorway((x0 + x1) / 2, z0);
        return new Walls(x0, z0, x1, z1, ridge);
    }

    private static int DOWN() {
        return Model.DOWN;
    }

    /** Windows in all four walls of a storey, one to a bay of nine, where nothing but wall is. */
    private void windows(int x0, int z0, int x1, int z1, int y) {
        for (int x = x0 + 5; x <= x1 - 5; x += 9) {
            window(x - 1, y + 5, z0, true);
            window(x - 1, y + 5, z1 - 1, true);
        }
        for (int z = z0 + 5; z <= z1 - 5; z += 9) {
            window(x0, y + 5, z - 1, false);
            window(x1 - 1, y + 5, z - 1, false);
        }
    }

    /** A pane three wide and four tall in a wall two thick, with a sill and a lintel. */
    private void window(int x, int y, int z, boolean alongX) {
        int w = alongX ? 2 : 1;
        int d = alongX ? 1 : 2;
        m.box(x, y - 1, z, x + w, y - 1, z + d, TIMBER);
        m.box(x, y + 4, z, x + w, y + 4, z + d, TIMBER);
        m.box(x, y, z, x + w, y + 3, z + d, GLASS);
    }

    /** An opening with its frame, a door standing open inwards, a step and a lamp. */
    private void doorway(int x, int z) {
        m.box(x - 3, 0, z, x + 3, 10, z + 1, TIMBER);
        m.box(x - 2, 0, z - 2, x + 2, 9, z + 2, AIR);
        m.box(x + 3, 0, z + 2, x + 3, 9, z + 6, (a, y, c) -> y == 1 || y == 8 ? IRON : TIMBER);
        m.box(x - 3, -1, z - 1, x + 3, -1, z + 1, COBBLE);
        m.box(x - 5, 9, z - 1, x - 5, 9, z - 1, IRON);
        m.box(x - 5, 7, z - 1, x - 5, 8, z - 1, LAMP);
    }

    /** A hearth against the wall at the left, and its chimney up through the roof. */
    private void hearth(Walls w, int z, int above) {
        int x = w.x0 + 2;
        m.box(x, 0, z - 4, x + 4, 7, z + 4, this::stone);
        m.box(x + 1, 1, z - 2, x + 4, 4, z + 2, AIR);
        m.box(x + 1, 1, z - 1, x + 2, 1, z + 1, LAMP);
        m.box(x + 1, 2, z, x + 1, 2, z, LAMP);
        chimney(x, z, 7, above);
    }

    private void chimney(int x, int z, int from, int top) {
        m.box(x, from, z - 2, x + 3, top, z + 2, this::stone);
        m.box(x - 1, top + 1, z - 3, x + 4, top + 1, z + 3, COBBLE);
        m.box(x + 1, top + 1, z - 1, x + 2, top + 1, z + 1, IRON);
    }

    private void table(int x0, int z0, int x1, int z1) {
        m.box(x0, 2, z0, x1, 2, z1, PLANK);
        for (int k = 0; k < 4; k++) {
            int x = (k & 1) == 0 ? x0 : x1;
            int z = k < 2 ? z0 : z1;
            m.box(x, 0, z, x, 1, z, TIMBER);
        }
    }

    private void stool(int x, int z) {
        m.box(x, 0, z, x + 1, 1, z + 1, TIMBER);
    }

    private void bed(int x, int y, int z, VoxelType blanket) {
        m.box(x, y, z, x + 3, y + 1, z + 7, PLANK);
        m.box(x, y + 2, z, x + 3, y + 2, z + 5, blanket);
        m.box(x, y + 2, z + 6, x + 3, y + 2, z + 7, CANVAS);
    }

    private void barrel(int x, int y, int z) {
        m.round(x + 1.5f, z + 1.5f, 2f, y, y + 4, 0, (a, c, d) -> c == y + 1 || c == y + 3 ? IRON : PLANK);
    }

    private void crate(int x, int y, int z, int size) {
        m.box(x, y, z, x + size, y + size, z + size, (a, c, d) -> {
            int edges = (a == x || a == x + size ? 1 : 0) + (c == y || c == y + size ? 1 : 0) + (d == z || d == z + size ? 1 : 0);
            return edges > 1 ? TIMBER : PLANK;
        });
    }

    /** Shelves along the back wall, with things on them. */
    private void shelves(int x0, int x1, int z) {
        VoxelType[] goods = {GOLD, CLOTH, CANVAS, IRON, GLASS, STEM, TILE};
        for (int y = 3; y <= 9; y += 3) {
            m.box(x0, y, z - 1, x1, y, z, PLANK);
            for (int x = x0; x <= x1; x++) {
                if (hash(x, y, 1) < 620) {
                    m.box(x, y + 1, z, x, y + 1 + (hash(x, y, 2) & 1), z, goods[hash(x / 2, y, 3) % goods.length]);
                }
            }
        }
    }

    /** Stairs up along the right wall to the floor above, and the hole they come up through, open over all of them. */
    private void stairs(Walls w, int storey) {
        int y0 = storey * STOREY;
        int x = w.x1 - 6;
        // Every other flight runs the other way, so one doesn't come up under the next.
        boolean turn = (storey & 1) == 1;
        int from = turn ? w.z1 - 6 : w.z0 + 6;
        int way = turn ? -1 : 1;
        int last = from + way * (STOREY - 1);
        m.box(x, y0 + STOREY - 1, Math.min(from, last), x + 4, y0 + STOREY - 1, Math.max(from, last), AIR);
        for (int k = 0; k < STOREY; k++) {
            m.box(x, y0 + Math.max(0, k - 1), from + way * k, x + 4, y0 + k, from + way * k, TIMBER);
        }
    }

    /**
     * Steps winding up inside a round tower, each a wedge from the post in the middle to the wall, to a floor whose top is at
     * {@code top}. The floor is open over the last of them. Only what is hollow is filled.
     *
     * @param start the direction the lowest step is in
     * @param every cubes up for each time round
     */
    private void winding(float cx, float cz, float radius, float post, int top, double start, int every, VoxelType floor) {
        m.round(cx, cz, post, 0, top - 1, 0, (x, y, z) -> TIMBER);
        int r = (int) Math.ceil(radius);
        for (int z = (int) cz - r; z <= cz + r; z++) {
            for (int x = (int) cx - r; x <= cx + r; x++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d > radius || d <= post) {
                    continue;
                }
                double round = (Math.atan2(z - cz, x - cx) - start) / (2 * Math.PI);
                round -= Math.floor(round);
                int highest = 0;
                for (int n = 0; every * (round + n) < top; n++) {
                    highest = (int) (every * (round + n));
                    for (int y = Math.max(0, highest - 1); y <= highest; y++) {
                        inside(x, y, z, PLANK);
                    }
                }
                boolean open = top - highest <= HEADROOM;
                for (int y = top - 2; y < top && !open; y++) {
                    inside(x, y, z, floor);
                }
            }
        }
    }

    /** Cubes over a stair that nothing is built in: whoever climbs is over seven tall. */
    private static final int HEADROOM = 15;

    private void inside(int x, int y, int z, VoxelType type) {
        if (m.at(x, y, z) == AIR.id()) {
            m.set(x, y, z, type);
        }
    }

    /** A bench to sit on, its seat as high as a knee. */
    private void bench(int x0, int z, int x1) {
        m.box(x0, 1, z, x1, 1, z + 2, PLANK);
        for (int x : new int[]{x0 + 1, x1 - 1}) {
            m.box(x, 0, z, x, 0, z + 2, TIMBER);
        }
    }

    /** Striped cloth out over the front from a wall, on two poles. */
    private void awning(int x0, int x1, int z, int y, VoxelType stripe) {
        for (int k = 0; k < 7; k++) {
            int lower = y - k / 2;
            m.box(x0, lower, z - 1 - k, x1, lower, z - 1 - k, (x, a, c) -> Math.floorMod(x - x0, 6) < 3 ? stripe : CANVAS);
        }
        m.box(x0, 0, z - 7, x0, y - 4, z - 7, TIMBER);
        m.box(x1, 0, z - 7, x1, y - 4, z - 7, TIMBER);
    }

    /** A board hung out over the street on an iron arm. */
    private void sign(int x, int y, int z, VoxelType paint) {
        m.box(x, y, z - 7, x, y, z - 1, IRON);
        m.box(x, y - 6, z - 7, x, y - 1, z - 2, (a, c, d) -> c == y - 1 || c == y - 6 || d == z - 7 || d == z - 2 ? TIMBER : paint);
    }

    private void lampPost(int x, int z) {
        m.box(x, 0, z, x, 11, z, TIMBER);
        m.box(x - 1, 12, z - 1, x + 1, 12, z + 1, IRON);
        m.box(x, 13, z, x, 14, z, LAMP);
        m.box(x - 1, 15, z - 1, x + 1, 15, z + 1, IRON);
    }

    /** Spoked wheel in the plane across x, a rim and four spokes each way. */
    private void wheel(int x0, int x1, float cy, float cz, float radius, VoxelType type) {
        int n = (int) Math.ceil(radius);
        m.box(x0, (int) cy - n, (int) cz - n, x1, (int) cy + n, (int) cz + n, (x, y, z) -> {
            double d = Math.hypot(y - cy, z - cz);
            if (d > radius) {
                return null;
            }
            double turn = Math.atan2(y - cy, z - cz) * 4 / Math.PI;
            boolean spoke = Math.abs(turn - Math.rint(turn)) * d * Math.PI / 4 < 0.8;
            return d > radius - 2 || d < 2 || spoke ? type : null;
        });
    }

    /** A floor on posts under a gable roof, open on every side. */
    private int shed(int x0, int z0, int x1, int z1, int tall, boolean ridgeAlongX, float pitch, Paint skin) {
        m.box(x0, -4, z0, x1, -1, z1, this::stone);
        for (int z = z0; z <= z1; z += Math.max(1, (z1 - z0 - 1) / 2)) {
            for (int x = x0; x <= x1; x += x1 - x0 - 1) {
                m.box(x, 0, z, x + 1, tall, z + 1, TIMBER);
            }
        }
        for (int x : new int[]{x0, x1 - 1}) {
            m.box(x, tall, z0, x + 1, tall, z1, TIMBER);
        }
        for (int z : new int[]{z0, z1 - 1}) {
            m.box(x0, tall, z, x1, tall, z + 1, TIMBER);
        }
        m.hollow = true;
        return m.gable(x0, z0, x1, z1, tall + 1, ridgeAlongX, pitch, 3, skin, this::boards);
    }

    // ------------------------------------------------------------------ homes

    private void home() {
        boolean small = kind == Kind.SMALL_HOUSE;
        int storeys = !small && (age == Age.PLASTER || age == Age.PLANK && salt % 4 == 1) ? 2 : 1;
        // Thatch and slate shed rain at different slopes, and the ridge follows the longer side or faces the street.
        float pitch = age == Age.FIELD_STONE ? 1.1f : age == Age.PLASTER ? 0.95f : 0.7f;
        boolean along = kind == Kind.LONG_HOUSE || salt % 2 == 0;
        Walls w = house(3, 3, r - 3, b - 3 - salt % 3, storeys, along, pitch);
        int back = w.z1 - 2;
        hearth(w, (w.z0 + w.z1) / 2 + 2, w.top + 3);
        // The table under the front window, out of the way.
        int table = kind == Kind.LONG_HOUSE ? 10 : 6;
        table(w.x0 + 3, w.z0 + 3, w.x0 + 3 + table, w.z0 + 6);
        stool(w.x0 + 4, w.z0 + 8);
        stool(w.x0 + 1 + table, w.z0 + 8);
        VoxelType blanket = new VoxelType[]{CLOTH, SLATE, MOSS, OCHRE}[salt % 4];
        if (storeys > 1) {
            stairs(w, 0);
            bed(w.x0 + 7, STOREY, back - 8, blanket);
            shelves(w.x0 + 8, w.x1 - 9, back);
        } else {
            bed(w.x1 - 5, 0, back - 8, blanket);
            shelves(w.x0 + 8, w.x0 + 13, back);
        }
        if (salt % 3 == 0) {
            barrel(w.x0 + 1, 0, w.z0 - 4);
        } else if (salt % 3 == 1) {
            m.box(w.x1 - 6, 0, w.z0 - 2, w.x1 - 1, 1, w.z0 - 1, TIMBER);
            m.box(w.x1 - 6, 2, w.z0 - 2, w.x1 - 1, 2, w.z0 - 1, MOSS);
        }
    }

    private void tent() {
        int x0 = 3;
        int x1 = r - 3;
        int mid = r / 2;
        m.box(x0 + 1, -1, 4, x1 - 1, -1, b - 3, salt % 2 == 0 ? CANVAS : PLANK);
        for (int z = 3; z <= b - 2; z++) {
            for (int x = x0; x <= x1; x++) {
                int top = 13 - Math.round(1.05f * Math.abs(x - mid));
                boolean closed = z >= b - 3;
                for (int y = 0; y <= top; y++) {
                    m.set(x, y, z, y > top - 2 || closed ? (hash(x / 4, y / 4, z / 5) < 90 ? CLOTH : CANVAS) : AIR);
                }
            }
        }
        m.box(mid, 0, 2, mid, 15, 2, TIMBER);
        m.box(mid, 14, 2, mid, 14, b - 2, TIMBER);
        m.box(mid - 8, 0, 11, mid - 5, 1, 19, salt % 3 == 0 ? CLOTH : MOSS);
        crate(mid + 4, 0, 16, 3);
        // A cold ring of stones, or one still burning.
        for (int k = 0; k < 8; k++) {
            m.set(r - 2 + (int) Math.round(2 * Math.cos(k * 0.785)), 0, 1 + (int) Math.round(2 * Math.sin(k * 0.785)), COBBLE);
        }
        m.box(r - 2, 0, 1, r - 2, 0, 1, salt % 2 == 0 ? LAMP : TIMBER);
    }

    private void farm() {
        Walls w = house(3, 3, r - 3, b - 4, 1, true, 1.15f);
        hearth(w, 14, w.top + 3);
        table(w.x1 - 14, w.z0 + 3, w.x1 - 5, w.z0 + 6);
        stool(w.x1 - 12, w.z0 + 8);
        stool(w.x1 - 7, w.z0 + 8);
        bed(w.x1 - 5, 0, b - 15, CLOTH);
        bed(w.x1 - 10, 0, b - 15, MOSS);
        shelves(w.x0 + 8, w.x0 + 14, w.z1 - 2);
        // Hay by the wall, a trough, and a barrel of rain.
        m.round(7, 0, 4.5f, 0, 5, 0, (x, y, z) -> Math.hypot(x - 7, z) < 5 - y * 0.6 ? THATCH : null);
        m.box(r - 14, 0, -1, r - 7, 2, 1, (x, y, z) -> y == 2 && z == 0 && x > r - 14 && x < r - 7 ? AIR : TIMBER);
        barrel(r - 5, 0, -1);
    }

    // ------------------------------------------------------------------ the town's work

    private void inn(int storeys) {
        Walls w = house(3, 4, r - 3, b - 3, storeys, true, 0.8f);
        hearth(w, (w.z0 + w.z1) / 2, w.top + 4);
        // The bar along the back.
        int back = w.z1 - 2;
        m.box(w.x0 + 12, 0, back - 8, w.x1 - 12, 4, back - 6, (x, y, z) -> y == 4 ? PLANK : boards(x, y, z));
        shelves(w.x0 + 12, w.x1 - 12, back);
        barrel(w.x1 - 11, 0, back - 4);
        for (int k = 0; k < (r > 60 ? 3 : 2); k++) {
            int x = w.x0 + 12 + k * 14;
            table(x, w.z0 + 13, x + 5, w.z0 + 17);
            stool(x - 3, w.z0 + 14);
            stool(x + 7, w.z0 + 14);
            m.set(x + 2, 3, w.z0 + 15, LAMP);
        }
        for (int s = 0; s < storeys - 1; s++) {
            stairs(w, s);
            int y = (s + 1) * STOREY;
            int wall = w.x0 + (w.x1 - w.x0) * 2 / 5;
            // Rooms on the left, a landing on the right.
            m.box(wall, y, w.z0 + 1, wall, y + STOREY - 3, w.z1 - 1, (x, c, z) -> c < y + 9 && Math.abs(z - w.z0 - 8) < 3 ? AIR : boards(x, c, z));
            bed(w.x0 + 7, y, back - 9, CLOTH);
            bed(w.x0 + 13, y, back - 9, SLATE);
            bed(wall + 6, y, back - 8, OCHRE);
        }
        sign(w.x1 - 4, 13, w.z0, kind == Kind.INN ? CLOTH : SLATE);
        bench(w.x0 + 3, 1, w.x0 + 11);
        bench(w.x1 - 14, 1, w.x1 - 6);
    }

    private void shop() {
        Walls w = house(3, 5, r - 3, b - 3, 2, false, 0.9f);
        int back = w.z1 - 2;
        m.box(w.x0 + 8, 0, back - 9, w.x1 - 8, 4, back - 7, (x, y, z) -> y == 4 ? PLANK : boards(x, y, z));
        shelves(w.x0 + 4, w.x1 - 8, back);
        stairs(w, 0);
        bed(w.x0 + 4, STOREY, back - 8, MOSS);
        chimney(w.x0 + 2, w.z1 - 6, STOREY, w.top + 2);
        // The wares out front, under cloth.
        int mid = (w.x0 + w.x1) / 2;
        awning(w.x0, mid - 5, w.z0, 11, kind == Kind.CHANDLER ? SLATE : CLOTH);
        crate(w.x0 + 1, 0, w.z0 - 5, 3);
        crate(w.x0 + 6, 0, w.z0 - 5, 2);
        for (int k = 0; k < 3; k++) {
            // Coils of rope on pegs.
            int x = w.x1 - 3 - k * 4;
            m.box(x - 1, 6, w.z0 - 1, x + 1, 9, w.z0 - 1, (a, y, z) -> a == x && y > 6 && y < 9 ? null : THATCH);
        }
        sign(w.x1 - 1, 12, w.z0, kind == Kind.CHANDLER ? CANVAS : GOLD);
    }

    private void assayer() {
        Walls w = house(3, 3, r - 3, b - 3, 2, true, 0.8f);
        // Nobody climbs in: bars on every pane downstairs.
        m.box(w.x0, 5, w.z0, w.x1, 8, w.z1, (x, y, z) -> m.at(x, y, z) == GLASS.id() && (x + z) % 2 == 0 ? IRON : null);
        int back = w.z1 - 2;
        m.box(w.x0 + 6, 0, back - 9, w.x1 - 8, 4, back - 7, (x, y, z) -> y == 4 ? MARBLE : TIMBER);
        int x = r / 2 - 2;
        m.box(x, 5, back - 8, x, 9, back - 8, GOLD);
        m.box(x - 3, 9, back - 8, x + 3, 9, back - 8, GOLD);
        m.box(x - 3, 7, back - 8, x - 3, 7, back - 8, GOLD);
        m.box(x + 3, 6, back - 8, x + 3, 6, back - 8, GOLD);
        shelves(w.x0 + 4, w.x1 - 8, back);
        stairs(w, 0);
        chimney(w.x0 + 2, w.z1 - 6, STOREY, w.top + 2);
        sign(w.x1 - 1, 12, w.z0, GOLD);
    }

    private void mapHouse() {
        Walls w = house(3, 3, r - 3, b - 3, 1, true, 0.8f);
        table(w.x0 + 9, 22, w.x0 + 18, 28);
        m.box(w.x0 + 10, 3, 23, w.x0 + 17, 3, 27, (x, y, z) -> hash(x, 1, z) < 160 ? OCHRE : CANVAS);
        // The tower they watch the sky from, on the back corner.
        float cx = r - 10.5f;
        float cz = b - 10.5f;
        shelves(w.x0 + 3, (int) cx - 13, w.z1 - 2);
        int tall = 40;
        m.round(cx, cz, 10.5f, 0, tall - 1, 2, this::stone);
        m.box((int) cx - 11, 0, (int) cz - 2, (int) cx - 7, 9, (int) cz + 2, AIR);
        m.round(cx, cz, 11.5f, tall - 2, tall, 2.5f, (x, y, z) -> TIMBER);
        winding(cx, cz, 9, 1.2f, tall, Math.PI + 0.35, 30, TIMBER);
        for (int y = 14; y < tall - 6; y += 9) {
            m.box((int) cx + 7, y, (int) cz, (int) cx + 11, y + 3, (int) cz + 1, (a, c, d) -> m.at(a, c, d) == AIR.id() || m.empty(a, c, d) ? null : GLASS);
        }
        m.box((int) cx - 11, tall + 1, (int) cz - 11, (int) cx + 11, tall + 13, (int) cz + 11, (x, y, z) -> {
            double d = Math.sqrt((x - cx) * (x - cx) + (y - tall - 1) * (y - tall - 1) + (z - cz) * (z - cz));
            return d > 10.8 ? null : d < 9.6 ? AIR : (x - (int) cx) % 4 == 0 ? IRON : GLASS;
        });
        m.beam(cx, tall, cz, cx, tall + 7, cz, 0.8f, IRON);
        m.beam(cx - 1, tall + 7, cz + 1, cx + 4, tall + 11, cz - 4, 0.9f, GOLD);
    }

    private void smithy() {
        int top = shed(3, 3, r - 3, b - 3, 13, true, 0.7f, this::slate);
        m.box(3, 0, b - 4, r - 3, 13, b - 3, this::stone);
        m.box(3, 0, 12, 4, 13, b - 3, this::stone);
        // The forge under its hood.
        m.box(8, 0, b - 13, 19, 4, b - 5, this::stone);
        m.box(10, 4, b - 11, 17, 4, b - 7, (x, y, z) -> hash(x, 0, z) < 700 ? LAMP : IRON);
        for (int k = 0; k < 6; k++) {
            m.box(8 + k, 11 + k, b - 13 + k, 19 - k, 11 + k, b - 5, this::stone);
        }
        chimney(12, b - 7, 16, top + 6);
        // The anvil on its block.
        m.box(23, 0, 14, 26, 2, 17, TIMBER);
        m.box(22, 3, 14, 28, 5, 16, (x, y, z) -> y == 4 && (x < 24 || x > 26) ? null : IRON);
        barrel(r - 9, 0, b - 10);
        m.box(r - 5, 6, 14, r - 5, 11, 24, (x, y, z) -> z % 3 == 0 ? IRON : null);
        for (int k = 0; k < 4; k++) {
            m.box(6 + k * 2, 0, 6, 6 + k * 2, 7, 6, IRON);
        }
        lamp(20, 12, 8);
    }

    /** A lamp hung under a beam. */
    private void lamp(int x, int y, int z) {
        m.box(x, y, z, x, y, z, IRON);
        m.box(x, y - 2, z, x, y - 1, z, LAMP);
    }

    /**
     * The timber yard: logs come in at the front and lie in a pile, two people saw them into boards in the shed, one over the log
     * and one under it, and the boards dry in stacks beside it.
     */
    private void sawmill() {
        m.box(0, -4, 0, r, -1, b, (x, y, z) -> hash(x / 3, 1, z / 3) < 420 ? DIRT : hash(x, 2, z) < 160 ? PLANK : RUBBLE);
        shed(30, 14, r - 2, b - 4, 24, true, 0.55f, this::slate);
        // The log on its trestles, over the head of whoever saws from below; half of it is boards already.
        for (int x : new int[]{35, SAW - 5, SAW + 6, r - 8}) {
            m.beam(x, 0, SAW_LINE - 5, x, 8, SAW_LINE - 3, 0.9f, TIMBER);
            m.beam(x, 0, SAW_LINE + 5, x, 8, SAW_LINE + 3, 0.9f, TIMBER);
            m.box(x, 7, SAW_LINE - 4, x + 1, 8, SAW_LINE + 4, TIMBER);
        }
        m.beam(34, 11, SAW_LINE, SAW, 11, SAW_LINE, 2.3f, WOOD);
        m.box(SAW + 1, 9, SAW_LINE - 2, r - 6, 13, SAW_LINE + 2, (x, y, z) -> z == SAW_LINE ? null : PLANK);
        m.box(SAW + 1, 13, SAW_LINE, r - 6, 13, SAW_LINE, PLANK);
        // Steps up to a stage beside it.
        m.box(36, 12, SAW_LINE + 6, r - 6, 13, SAW_LINE + 9, PLANK);
        for (int x : new int[]{37, SAW, r - 7}) {
            m.box(x, 0, SAW_LINE + 9, x, 11, SAW_LINE + 9, TIMBER);
        }
        for (int k = 0; k < 14; k++) {
            m.box(37 + k, Math.max(0, k - 1), SAW_LINE + 10, 37 + k, k, SAW_LINE + 14, TIMBER);
        }
        // Where the clerk counts it all.
        table(34, 17, 41, 20);
        m.box(35, 3, 18, 38, 3, 19, CANVAS);
        lamp(38, 23, 17);
        // Logs as they came, behind pegs.
        for (int k = 0; k < 12; k++) {
            int row = k < 5 ? 0 : k < 9 ? 1 : 2;
            int in = k - (row == 0 ? 0 : row == 1 ? 5 : 9);
            float z = 6 + in * 4.4f + row * 2.2f;
            m.beam(5 + hash(k, 3, 3) % 3, 2 + row * 3.8f, z, 23 + hash(k, 4, 3) % 4, 2 + row * 3.8f, z, 2.1f, WOOD);
        }
        for (int x : new int[]{8, 21}) {
            m.box(x, 0, 3, x, 6, 3, TIMBER);
            m.box(x, 0, 26, x, 6, 26, TIMBER);
        }
        // Boards drying, with sticks between the layers for the air.
        for (int stack = 0; stack < 2; stack++) {
            int z0 = 32 + stack * 11;
            int tall = 4 + hash(stack, 5, 5) % 3;
            for (int k = 0; k < tall; k++) {
                m.box(5, k * 2 + 1, z0, 25, k * 2 + 1, z0 + 7, (x, y, z) -> (z - z0) % 3 == 2 ? null : PLANK);
                for (int x : new int[]{7, 15, 23}) {
                    m.box(x, k * 2, z0, x, k * 2, z0 + 7, TIMBER);
                }
            }
        }
        sign(33, 22, 16, PLANK);
    }

    /** Where the saw cuts: along the front, and back from it. */
    public static final int SAW = 50;
    public static final int SAW_LINE = 30;

    private void washHouse() {
        shed(2, 2, r - 2, b - 2, 12, true, 0.7f, (x, y, z) -> TILE);
        // A stone basin, full to a hand below the rim.
        m.box(4, 0, 8, r - 4, 3, 19, this::stone);
        m.box(8, 0, 12, r - 8, 3, 15, WATER);
        m.box(8, 3, 8, 9, 3, 10, CANVAS);
        m.box(17, 3, 17, 20, 4, 19, CLOTH);
        m.box(4, 9, 5, r - 4, 9, 5, THATCH);
        m.box(6, 4, 5, 11, 8, 5, CANVAS);
        m.box(14, 5, 5, 18, 8, 5, CLOTH);
        m.box(21, 3, 5, 25, 8, 5, CANVAS);
    }

    private void bakery() {
        Walls w = house(3, 3, r - 3, b - 3, 2, true, 0.85f);
        int back = w.z1 - 2;
        // The oven fills a corner.
        m.box(w.x0 + 2, 0, back - 12, w.x0 + 12, 9, back, this::stone);
        m.box(w.x0 + 10, 3, back - 8, w.x0 + 12, 6, back - 4, (x, y, z) -> x == w.x0 + 10 ? LAMP : AIR);
        chimney(w.x0 + 4, back - 5, 9, w.top + 5);
        m.box(w.x0 + 5, 0, w.z0 + 6, w.x0 + 12, 4, w.z0 + 8, (x, y, z) -> y == 4 ? PLANK : boards(x, y, z));
        for (int k = 0; k < 4; k++) {
            m.box(w.x0 + 5 + k * 2, 5, w.z0 + 7, w.x0 + 5 + k * 2, 5, w.z0 + 7, OCHRE);
        }
        stairs(w, 0);
        bed(w.x0 + 9, STOREY, back - 8, CLOTH);
        sign(w.x1 - 1, 12, w.z0, OCHRE);
        m.box(w.x0 + 1, 0, w.z0 - 3, w.x0 + 8, 3, w.z0 - 1, WOOD);
    }

    private void granary() {
        // Off the ground on stones no rat can climb.
        for (int z = 5; z <= b - 5; z += (b - 10) / 3) {
            for (int x = 5; x <= r - 5; x += (r - 11) / 2) {
                m.box(x, -4, z, x + 1, 2, z + 1, COBBLE);
                m.box(x - 1, 3, z - 1, x + 2, 3, z + 2, STONE);
            }
        }
        m.box(3, 4, 3, r - 3, 5, b - 3, TIMBER);
        m.walls(3, 6, 3, r - 3, 21, b - 3, 2, (x, y, z) ->
                (x < 5 || x > r - 5) && (z < 5 || z > b - 5) || (y - 6) % 8 == 0 ? TIMBER : boards(x, y, z));
        m.gable(3, 3, r - 3, b - 3, 22, false, 0.9f, 4, (x, y, z) -> THATCH, this::boards);
        int mid = r / 2;
        m.box(mid - 3, 6, 3, mid + 3, 16, 4, TIMBER);
        m.box(mid - 2, 6, 2, mid + 2, 15, 5, AIR);
        for (int k = 0; k < 6; k++) {
            m.box(mid - 3, 0, k - 2, mid + 3, k, k - 2, PLANK);
        }
        // Grain to the knees, and sacks.
        m.box(5, 6, 16, r - 5, 11, b - 5, (x, y, z) -> y - 6 <= (z - 16) / 3 + (hash(x / 3, 1, z / 3) & 1) ? CROP : null);
        for (int k = 0; k < 4; k++) {
            m.box(6 + k * 4, 6, 7, 8 + k * 4, 9, 9, CANVAS);
        }
    }

    private void hoistHouse() {
        shed(2, 2, r - 2, b - 2, 14, true, 0.8f, this::slate);
        m.box(2, 0, b - 3, r - 2, 14, b - 2, this::boards);
        // The drum, its wheel on the outside, and the arm that swings over the edge.
        m.beam(5, 6, 16, r - 5, 6, 16, 3, PLANK);
        m.box(8, 3, 13, r - 8, 9, 19, (x, y, z) -> x % 2 == 0 && Math.hypot(y - 6, z - 16) < 3.8 ? THATCH : null);
        wheel(-6, -3, 6, 16, 9.5f, PLANK);
        m.beam(-7, 6, 16, 5, 6, 16, 1, IRON);
        m.box(r - 2, 0, 6, r, 26, 8, TIMBER);
        m.beam(r - 1, 24, 7, r - 1, 32, -7, 1.2f, TIMBER);
        m.beam(r - 1, 14, 7, r - 1, 28, 0, 0.8f, TIMBER);
        m.box(r - 1, 8, -7, r - 1, 31, -7, THATCH);
        m.box(r - 3, 6, -8, r + 1, 8, -5, IRON);
        crate(6, 0, 5, 3);
        barrel(12, 0, 5);
        lamp(r / 2, 13, 5);
    }

    private void ropeStation() {
        int top = shed(2, 2, r - 2, b - 2, 24, false, 0.55f, this::slate);
        m.box(2, 0, 2, 3, 12, b - 2, this::boards);
        m.box(r - 3, 0, 2, r - 2, 12, b - 2, this::boards);
        // The great wheel lies flat under the roof, turned by people walking its bars round; Ropeway hangs the rope. Wheel
        // and bars turn, so they are drawn with those who push them (life/Machines).
        float cx = r / 2f;
        float cz = b / 2f;
        m.box((int) cx - 1, 0, (int) cz - 1, (int) cx + 1, top - 4, (int) cz + 1, TIMBER);
        m.box(4, 22, (int) cz - 1, r - 4, 24, (int) cz + 1, TIMBER);
        // What waits: goods along one wall, boards along the other, at both ends and well clear of the crates that go round.
        for (int end = 0; end < 2; end++) {
            for (int k = 0; k < 4; k++) {
                int z = 5 + (k % 3) * 5;
                crate(5, k / 3 * 4, end == 0 ? z : b - 3 - z, 3);
            }
            for (int k = 0; k < 3; k++) {
                int z = 4;
                int y = k * 2;
                m.box(r - 10 + k, y, end == 0 ? z : b - z - 14, r - 5, y, end == 0 ? z + 14 : b - z, (x, c, d) -> (x & 1) == 0 ? PLANK : DEADWOOD);
                m.box(r - 9 + k, y + 1, end == 0 ? z + 3 : b - z - 3, r - 6, y + 1, end == 0 ? z + 3 : b - z - 3, TIMBER);
                m.box(r - 9 + k, y + 1, end == 0 ? z + 11 : b - z - 11, r - 6, y + 1, end == 0 ? z + 11 : b - z - 11, TIMBER);
            }
        }
        lamp(12, 23, 6);
        lamp(r - 12, 23, b - 6);
    }

    private void wallOfNames() {
        // Laid by many hands: its top was never level.
        int z0 = b - 9;
        m.box(1, -4, z0, r - 1, 24, z0 + 4, (x, y, z) -> {
            double top = 21 + 2.5 * Math.sin(x * 0.11 + salt) - Math.abs(x - r / 2.0) * 0.09;
            if (y > top) {
                return null;
            }
            if (y > top - 1) {
                return MOSS;
            }
            // Names cut in rows, darker than the face.
            boolean face = z == z0 && y > 3 && y < 18 && y % 3 != 0 && x % 11 != 0;
            return face && hash(x / 2, y / 3, 9) < 560 ? SHALE : STONE;
        });
        m.box(0, -1, 0, r, -1, z0 - 1, this::stone);
        for (int k = 0; k < 10; k++) {
            int x = 4 + k * 7;
            m.box(x, 0, z0 - 2, x + 1, 0, z0 - 1, STONE);
            m.set(x, 1, z0 - 1, k % 4 == 1 ? IRON : LAMP);
        }
        // Benches well back from it, in two rows, those behind looking between those in front.
        for (int k = 0; k < 5; k++) {
            int x = WALL_BENCHES[k][0];
            bench(x - 6, WALL_BENCHES[k][1], x + 6);
        }
    }

    /** The middle of each bench at the Wall of Names, and how far back from the front it stands. */
    public static final int[][] WALL_BENCHES = {{12, 13}, {36, 13}, {59, 13}, {24, 4}, {48, 4}};

    // ------------------------------------------------------------------ open ground

    private void square() {
        m.box(0, -4, 0, r, -1, b, (x, y, z) -> {
            double d = Math.hypot(x - r / 2.0, z - b / 2.0);
            return d < 12 ? (d > 10 ? MARBLE : STONE) : hash(x / 4, 1, z / 4) < 200 ? STONE : COBBLE;
        });
        // The scale every find is weighed on.
        int cx = r / 2;
        int cz = b / 2;
        m.box(cx - 4, 0, cz - 4, cx + 4, 1, cz + 4, MARBLE);
        m.box(cx - 1, 2, cz - 1, cx + 1, 18, cz + 1, IRON);
        m.box(cx - 14, 17, cz, cx + 14, 18, cz, GOLD);
        for (int s = -1; s <= 1; s += 2) {
            int x = cx + s * 14;
            int y = s < 0 ? 6 : 4;
            m.box(x, y, cz, x, 17, cz, IRON);
            m.round(x, cz, 4.5f, y - 1, y, 0, (a, c, d) -> GOLD);
        }
        VoxelType[] cloth = {CLOTH, SLATE, MOSS, OCHRE};
        for (int k = 0; k < 4; k++) {
            int x = (k & 1) == 0 ? 5 : r - 20;
            int z = k < 2 ? 5 : b - 15;
            stall(x, z, cloth[(k + salt) % 4]);
            lampPost((k & 1) == 0 ? 2 : r - 2, k < 2 ? 2 : b - 2);
        }
    }

    private void stall(int x, int z, VoxelType cloth) {
        m.box(x, 3, z + 3, x + 15, 3, z + 8, PLANK);
        for (int k = 0; k < 4; k++) {
            int px = (k & 1) == 0 ? x : x + 15;
            int pz = k < 2 ? z : z + 10;
            m.box(px, 0, pz, px, k < 2 ? 11 : 13, pz, TIMBER);
        }
        m.box(x, 0, z + 3, x + 15, 2, z + 3, this::boards);
        for (int k = -2; k <= 12; k++) {
            m.box(x - 1, 11 + k / 5, z + k, x + 16, 11 + k / 5, z + k, (a, y, c) -> Math.floorMod(a - x, 6) < 3 ? cloth : CANVAS);
        }
        VoxelType[] goods = {CAP, CROP, MOSS, OCHRE, STEM};
        for (int a = x + 1; a < x + 15; a++) {
            if (hash(a, x, z) < 640) {
                m.box(a, 4, z + 5, a, 4, z + 7, goods[hash(a / 3, x, z) % goods.length]);
            }
        }
    }

    private void yard() {
        m.box(0, -4, 0, r, -1, b, (x, y, z) -> hash(x / 3, 1, z / 3) < 330 ? RUBBLE : COBBLE);
        for (int k = 0; k < 9; k++) {
            crate(5 + (k % 4) * 5, k / 7 * 4, 5 + (k / 4 % 2) * 6, 3 + (hash(k, 1, 1) & 1));
        }
        for (int k = 0; k < 5; k++) {
            barrel(r - 24 + k * 5, 0, 5 + (k & 1) * 2);
        }
        // A cart, tipped on its shafts.
        int x = r - 24;
        int z = b - 18;
        m.box(x, 4, z, x + 14, 7, z + 8, (a, y, c) -> y == 4 || c == z || c == z + 8 || a == x ? PLANK : null);
        for (int side : new int[]{z - 1, z + 9}) {
            int c = side;
            m.box(x + 2, 0, c, x + 11, 8, c, (a, y, d) -> {
                double q = Math.hypot(a - x - 6.5, y - 4);
                return q < 4.4 && (q > 3 || q < 1.2 || a == x + 6 || y == 4) ? TIMBER : null;
            });
        }
        m.beam(x + 14, 4, z + 1, x + 22, 0, z + 1, 0.8f, TIMBER);
        m.beam(x + 14, 4, z + 7, x + 22, 0, z + 7, 0.8f, TIMBER);
        for (int k = 0; k < 6; k++) {
            m.box(6 + (k % 3) * 5, k / 3 * 3, b - 12, 9 + (k % 3) * 5, 2 + k / 3 * 3, b - 6, CANVAS);
        }
        for (int k = 0; k < 4; k++) {
            lampPost((k & 1) == 0 ? 2 : r - 2, k < 2 ? 2 : b - 2);
        }
    }

    // ------------------------------------------------------------------ the port's

    private void warehouse() {
        m.box(3, -4, 3, r - 3, -1, b - 3, this::stone);
        m.walls(3, 0, 3, r - 3, 27, b - 3, 2, (x, y, z) -> {
            boolean front = z < 5 || z > b - 5;
            int along = front ? x - 3 : z - 3;
            return y < 5 ? stone(x, y, z) : along % 10 < 2 || y == 14 || y == 27 ? TIMBER : boards(x, y, z);
        });
        m.box(5, 13, 5, r - 5, 13, b - 5, (x, y, z) -> z < 22 && x > r - 22 ? AIR : boards(x, y, z));
        int ridge = m.gable(3, 3, r - 3, b - 3, 28, false, 0.75f, 3, this::slate, this::boards);
        int mid = r / 2;
        for (int y : new int[]{0, 16}) {
            int tall = y == 0 ? 11 : 8;
            m.box(mid - 6, y, 3, mid + 6, y + tall + 1, 4, TIMBER);
            m.box(mid - 5, y, 2, mid + 5, y + tall, 5, AIR);
        }
        m.box(mid - 9, 0, 1, mid - 6, 11, 2, this::boards);
        m.box(mid + 6, 0, 1, mid + 9, 11, 2, this::boards);
        // The beam and its rope, for the upper door.
        m.box(mid - 1, 29, -7, mid, 30, 6, TIMBER);
        m.box(mid, 10, -6, mid, 28, -6, THATCH);
        m.box(mid - 1, 8, -7, mid + 1, 9, -5, IRON);
        for (int z = 14; z < b - 12; z += 9) {
            window(3, 19, z, false);
            window(r - 4, 19, z, false);
        }
        for (int k = 0; k < 16; k++) {
            int x = 7 + hash(k, 1, 1) % 8 + (k & 1) * (r - 27);
            int z = 10 + k / 2 * 5;
            if (z < b - 9) {
                crate(x, k % 5 == 0 ? 4 : 0, z, 3);
            }
        }
        for (int k = 0; k < 13; k++) {
            m.box(r - 10, Math.max(0, k - 1), 8 + k, r - 6, k, 8 + k, TIMBER);
        }
        lamp(mid, 12, 20);
        if (ridge > 0) {
            crate(mid - 12, 0, -3, 3);
            barrel(mid + 11, 0, -3);
        }
    }

    private void harbourOffice() {
        Walls w = house(3, 3, r - 3, b - 3, 2, true, 0.8f);
        int back = w.z1 - 2;
        table(w.x0 + 7, back - 9, w.x0 + 16, back - 5);
        m.box(w.x0 + 9, 3, back - 8, w.x0 + 13, 3, back - 6, CANVAS);
        shelves(w.x0 + 4, w.x1 - 9, back);
        stairs(w, 0);
        chimney(w.x0 + 2, w.z1 - 6, STOREY, w.top + 2);
        // A bell in a turret, for fog, and a flag.
        int x = r / 2;
        int z = b / 2;
        int y = w.top - 1;
        m.box(x - 4, y, z - 4, x + 4, y + 2, z + 4, TIMBER);
        for (int k = 0; k < 4; k++) {
            int px = (k & 1) == 0 ? x - 4 : x + 4;
            int pz = k < 2 ? z - 4 : z + 4;
            m.box(px, y + 3, pz, px, y + 9, pz, TIMBER);
        }
        m.box(x - 1, y + 5, z - 1, x + 1, y + 8, z + 1, GOLD);
        for (int k = 0; k < 6; k++) {
            m.box(x - 5 + k, y + 10 + k, z - 5 + k, x + 5 - k, y + 10 + k, z + 5 - k, TILE);
        }
        m.box(x, y + 16, z, x, y + 26, z, TIMBER);
        m.box(x + 1, y + 21, z, x + 8, y + 25, z, (a, c, d) -> c == y + 23 ? CANVAS : CLOTH);
    }

    private void boatShed() {
        shed(3, 3, r - 3, b - 3, 16, false, 0.6f, this::boards);
        m.box(3, 0, 20, 4, 16, b - 3, this::boards);
        m.box(r - 4, 0, 20, r - 3, 16, b - 3, this::boards);
        // A hull on the stocks, some of its planking still to come.
        int cx = r / 2;
        for (int z = 14; z <= b - 14; z++) {
            float t = (z - 14f) / (b - 28f);
            float beam = 9f * (float) Math.sqrt(Math.max(0, 1 - Math.pow(2 * t - 1, 4)));
            int keel = 4 + Math.round(5 * (float) Math.pow(Math.abs(2 * t - 1), 3));
            for (int y = keel; y <= 13; y++) {
                float half = beam * (float) Math.sqrt((y - keel + 1f) / (14f - keel));
                for (int x = cx - 10; x <= cx + 10; x++) {
                    float d = Math.abs(x - cx);
                    if (d <= half && (d > half - 1.4f || y == keel)) {
                        boolean rib = z % 5 == 0;
                        if (rib || y < 10 || z < b / 2) {
                            m.set(x, y, z, rib ? TIMBER : PLANK);
                        }
                    }
                }
            }
        }
        for (int z = 20; z < b - 16; z += 12) {
            m.box(cx - 6, 0, z, cx + 6, 3, z + 1, (x, y, c) -> y == 3 || Math.abs(x - cx) > 4 ? TIMBER : null);
        }
        barrel(7, 0, 8);
        crate(r - 11, 0, 8, 3);
    }

    private void fishRacks() {
        for (int row = 0; row < 3; row++) {
            int z = 5 + row * 10;
            for (int x = 4; x <= r - 4; x += (r - 9) / 3) {
                m.beam(x, 0, z - 2, x, 10, z, 0.7f, TIMBER);
                m.beam(x, 0, z + 2, x, 10, z, 0.7f, TIMBER);
            }
            m.box(3, 10, z, r - 3, 10, z, TIMBER);
            for (int x = 6; x < r - 5; x += 2) {
                if (hash(x, row, 4) < 760) {
                    m.box(x, 6 + (hash(x, row, 5) & 1), z, x, 9, z, hash(x, row, 6) < 500 ? STEM : SHALE);
                }
            }
        }
        barrel(r - 5, 0, b - 5);
        m.box(3, 0, b - 5, 10, 1, b - 1, THATCH);
    }

    private void lighthouse() {
        float c = r / 2f;
        m.box(0, -4, 0, r, -1, b, this::stone);
        int tall = 88;
        m.box(0, 0, 0, r, tall, b, (x, y, z) -> {
            double d = Math.hypot(x - c, z - c);
            double out = 18 - y * 0.055;
            return d > out ? null : d < out - 2.5 ? AIR : y / 18 % 2 == 1 ? CLOTH : y < 4 ? stone(x, y, z) : PLASTER;
        });
        doorway((int) c, 0);
        m.box((int) c - 2, 0, 0, (int) c + 2, 9, 5, AIR);
        // The lamp room: a gallery, panes, the light, a cap.
        m.round(c, c, 16.5f, tall, tall + 1, 0, (x, y, z) -> Math.hypot(x - c, z - c) < 10.7 ? AIR : TIMBER);
        winding(c, c, 15.5f, 1.6f, tall + 2, -Math.PI / 2 + 0.3, 32, TIMBER);
        for (int k = 0; k < 4; k++) {
            // A window over every half turn, to see the steps by.
            int y = 16 + k * 18;
            int side = k % 2 == 0 ? 1 : -1;
            m.box((int) c - 1, y, (int) c + side * 12 - 6, (int) c + 1, y + 4, (int) c + side * 12 + 6, (a, d, z) ->
                    m.at(a, d, z) == PLASTER.id() || m.at(a, d, z) == CLOTH.id() ? GLASS : null);
        }
        m.round(c, c, 16.5f, tall + 2, tall + 5, 1, (x, y, z) -> y == tall + 5 || (x + z) % 4 == 0 ? IRON : null);
        m.round(c, c, 11, tall + 2, tall + 14, 1.2f, (x, y, z) -> (x - (int) c) % 5 == 0 && z != (int) c ? IRON : GLASS);
        m.box((int) c + 8, tall + 2, (int) c - 2, (int) c + 12, tall + 11, (int) c + 2, AIR);
        m.round(c, c, 3, tall + 2, tall + 10, 0, (x, y, z) -> y < tall + 4 ? IRON : LAMP);
        for (int k = 0; k < 10; k++) {
            m.round(c, c, 13 - k * 1.3f, tall + 15 + k, tall + 15 + k, 0, (x, y, z) -> TILE);
        }
        m.round(c, c, 1.6f, tall + 25, tall + 27, 0, (x, y, z) -> GOLD);
    }

    // ------------------------------------------------------------------ the town hall

    /**
     * A marble front with gold leaf, one block thick; behind it a plain stone hall; behind that what was
     * added, and patched, each time the leader outgrew it, {@link #rise} cubes up the hill.
     */
    private void townHall() {
        int cx = r / 2;
        int front = 14;
        int hallBack = 100;
        Paint marble = (x, y, z) -> hash(x / 4, y / 3, z / 4) < 60 ? WINDSTONE : MARBLE;
        m.box(4, -4, front, r - 4, -1, hallBack, (x, y, z) -> y < -1 ? COBBLE
                : Math.abs(x - cx) < 5 ? CLOTH : (x / 4 + z / 4) % 2 == 0 ? MARBLE : STONE);
        m.walls(6, 0, front + 3, r - 6, 38, hallBack, 3, this::stone);
        for (int at = front + 14; at < hallBack - 10; at += 14) {
            int z = at;
            for (int side = 0; side < 2; side++) {
                int x = side == 0 ? 6 : r - 8;
                m.box(x, 13, z, x + 2, 27, z + 5, (a, y, c) -> y == 13 || y == 27 || c == z || c == z + 5 ? MARBLE : GLASS);
            }
        }
        m.gable(6, front + 3, r - 6, hallBack, 39, false, 0.42f, 3, this::slate, this::stone);
        for (int z = front + 10; z < hallBack; z += 14) {
            m.box(8, 36, z, r - 8, 37, z + 1, TIMBER);
        }
        // The front.
        m.box(2, 0, front - 2, r - 2, 56, front + 2, (x, y, z) -> {
            if (y < 4) {
                return STONE;
            }
            if (y == 4 || y == 29 || y == 55) {
                return GOLD;
            }
            int bay = Math.floorMod(x - cx + 9, 18);
            boolean pane = bay > 5 && bay < 13 && Math.abs(x - cx) > 10 && (y > 9 && y < 25 || y > 33 && y < 49);
            return pane ? (bay == 9 || y % 8 == 0 ? GOLD : GLASS) : marble.at(x, y, z);
        });
        for (int y = 57; y < 82; y++) {
            int half = Math.round((cx - 2) * (1 - (y - 57) / 26f));
            m.box(cx - half, y, front - 2, cx + half, y, front + 2, (x, c, z) -> Math.abs(Math.abs(x - cx) - half) < 4 ? GOLD : MARBLE);
        }
        // The eye over the door, and the crown on top.
        m.box(cx - 7, 60, front - 4, cx + 7, 74, front - 2, (x, y, z) -> {
            double d = Math.hypot(x - cx, y - 67);
            return d > 7 ? null : z == front - 4 && d < 2 ? CLOTH : z <= front - 3 && Math.hypot((x - cx) / 1.6, y - 67) < 3.2 ? PLASTER : GOLD;
        });
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            m.beam(cx + 4 * (float) Math.cos(a), 82, front + 4 * (float) Math.sin(a),
                    cx + 6 * (float) Math.cos(a), 91, front + 6 * (float) Math.sin(a), 1.1f, GOLD);
        }
        // Columns under a deep cornice, and red cloth between.
        for (int x : new int[]{8, 26, cx - 14, cx + 14, r - 26, r - 8}) {
            m.round(x, 7, 3, 0, 48, 0, (a, y, z) -> y < 3 || y % 15 == 0 || y > 45 ? GOLD : MARBLE);
        }
        m.box(2, 49, 2, r - 2, 54, front - 2, (x, y, z) -> y == 49 || y == 54 ? GOLD : MARBLE);
        for (int x : new int[]{17, r - 17}) {
            m.box(x - 3, 17, front - 3, x + 3, 46, front - 3, (a, y, z) ->
                    y < 21 && Math.abs(a - x) > y - 17 ? null : Math.hypot(a - x, y - 36) < 2.5 ? GOLD : CLOTH);
        }
        // Steps, a runner, the door.
        for (int k = 0; k < 3; k++) {
            m.box(cx - 20 + k * 2, -1, 1 + k, cx + 20 - k * 2, -1, front, MARBLE);
        }
        m.box(cx - 4, -1, 0, cx + 4, -1, front, CLOTH);
        m.box(cx - 8, 0, front - 3, cx + 8, 25, front + 5, (x, y, z) -> {
            double d = Math.hypot(x - cx, Math.max(0, y - 16));
            return d > 8 ? null : d > 6 && z < front + 3 ? GOLD : AIR;
        });
        for (int side = -1; side <= 1; side += 2) {
            int x = cx + side * 7;
            m.box(x, 0, front + 3, x, 15, front + 9, (a, y, z) -> y % 5 == 2 ? GOLD : TIMBER);
            m.box(cx + side * 12, 0, 2, cx + side * 12, 11, 2, IRON);
            m.box(cx + side * 12 - 1, 12, 1, cx + side * 12 + 1, 14, 3, LAMP);
        }
        // Inside: columns, clerks' desks, the seat at the far end under its hangings.
        for (int z = front + 14; z < hallBack - 24; z += 18) {
            for (int side = -1; side <= 1; side += 2) {
                m.round(cx + side * 30, z, 3, 0, 36, 0, (x, y, c) -> y < 2 || y > 33 ? GOLD : MARBLE);
                int x = cx + side * 42;
                m.box(x - 5, 0, z + 6, x + 5, 4, z + 10, (a, y, c) -> y == 4 ? PLANK : boards(a, y, c));
                m.box(x - 3, 5, z + 7, x + 1, 5, z + 9, CANVAS);
                m.set(x + 4, 5, z + 8, LAMP);
                lamp(cx + side * 16, 35, z);
            }
        }
        for (int k = 0; k < 4; k++) {
            m.box(cx - 24 + k * 3, k, hallBack - 22 + k * 3, cx + 24 - k * 3, k, hallBack - 3, k == 3 ? CLOTH : MARBLE);
        }
        m.box(cx - 5, 4, hallBack - 10, cx + 5, 7, hallBack - 4, GOLD);
        m.box(cx - 5, 8, hallBack - 5, cx + 5, 22, hallBack - 4, (x, y, z) -> Math.abs(x - cx) > 3 || y > 19 ? GOLD : CLOTH);
        // Heaps of what was too good to sell.
        for (int k = 0; k < 6; k++) {
            int hx = cx + (k % 2 == 0 ? -1 : 1) * (30 + hash(k, 1, 1) % 16);
            int hz = hallBack - 8 - hash(k, 2, 1) % 14;
            int size = 5 + hash(k, 3, 1) % 4;
            m.box(hx - size, 0, hz - size, hx + size, size, Math.min(hallBack - 3, hz + size), (x, y, z) -> {
                if (Math.hypot(x - hx, z - hz) + y * 1.2 > size) {
                    return null;
                }
                int h = hash(x / 2, y / 2, z / 2);
                return h < 420 ? GOLD : h < 560 ? CRYSTAL : h < 700 ? CLOTH : h < 850 ? IRON : TILE;
            });
        }
        additions(cx, hallBack);
    }

    /** The back of the hall: a swollen brick belly in iron hoops, propped, and scaffolding round the newest part. */
    private void additions(int cx, int z0) {
        int y0 = rise;
        int end = b - 6;
        float middle = z0 + 48;
        m.box(6, y0 - 4, z0 + 1, r - 6, y0 - 1, end, this::stone);
        m.box(4, y0, z0 + 1, r - 4, y0 + 62, end, (x, y, z) -> {
            double dx = (x - cx + 3) / 62.0;
            double dz = (z - middle) / 52.0;
            double dy = (y - y0 - 12) / 44.0;
            double d = Math.pow(Math.abs(dx), 2.4) + Math.pow(Math.abs(dz), 2.4) + (dy < 0 ? 0 : Math.pow(dy, 2.2));
            if (d > 1) {
                return null;
            }
            if (d < 0.88) {
                return AIR;
            }
            if (Math.floorMod(x - cx, 24) < 2) {
                return IRON;
            }
            if (y > y0 + 38) {
                return hash(x / 7, 1, z / 7) < 180 ? CANVAS : slate(x, y, z);
            }
            int patch = hash(x / 9, y / 8, z / 9);
            return patch < 110 ? PLANK : patch < 170 ? PLASTER : hash((x + z) / 6, y / 4, 4) < 700 ? TILE : OCHRE;
        });
        for (int z = z0 + 22; z < end - 10; z += 20) {
            for (int side = -1; side <= 1; side += 2) {
                m.beam(cx + side * 66, y0, z, cx + side * 52, y0 + 32, z, 1.3f, TIMBER);
            }
        }
        // Scaffolding up the back corner.
        for (int x = r - 44; x <= r - 8; x += 12) {
            for (int z : new int[]{end - 14, end}) {
                m.box(x, y0, z, x, y0 + 46, z, TIMBER);
            }
        }
        for (int y = y0 + 11; y <= y0 + 46; y += 12) {
            m.box(r - 46, y, end - 14, r - 6, y, end, (x, c, z) -> hash(x / 5, c, 2) < 130 || !m.empty(x, c, z) ? null : PLANK);
        }
        for (int k = 0; k < 3; k++) {
            m.round(cx - 24 + k * 22, middle - 12 + k * 10, 2.6f, y0 + 44, y0 + 66 + k * 4, 0, (x, y, z) -> y % 8 == 0 ? IRON : TILE);
        }
        // The way through from the hall, up steps if the hill is.
        int wall = z0 - 2;
        m.box(cx + 30, y0, wall - 1, cx + 38, y0 + 11, z0 + 12, AIR);
        for (int k = 0; k <= y0; k++) {
            m.box(cx + 30, 0, wall - 1 - y0 + k, cx + 38, k - 1, wall - 1 - y0 + k, (x, y, z) -> MARBLE);
        }
    }
}
