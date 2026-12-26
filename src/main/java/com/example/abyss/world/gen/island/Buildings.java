package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.Model.Paint;
import com.example.abyss.world.gen.island.TownPlan.Age;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.voxel.VoxelType;

import java.util.List;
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

    /** What of the furniture has something in it, or on it. */
    public enum Store {
        CRATE, BARREL, SHELVES, TABLE, CHEST, HOARD,
        /** Holds nothing: where an eye has opened in what the leader has become. */
        EYE
    }

    /** What gives light, each with hours of its own ({@code life.TownLamps}). */
    public enum Flame {
        /** On a post in a street or a square; beside a door; hung under a beam where people work; on a table. */
        POST, DOOR, HANGING, CANDLE,
        HEARTH, OVEN, FORGE,
        /** Outside a tent. */
        FIRE,
        /** The lighthouse's. */
        BEACON,
        /** What nobody lets go out: for the dead, for the relic, over the ledger. */
        KEPT;

        /** Whether one gets warm by it, and not only sees by it. */
        public boolean warms() {
            return this == HEARTH || this == OVEN || this == FORGE || this == FIRE || this == BEACON;
        }
    }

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
            case MARKET -> market();
            case WELL -> well();
            case MILL -> mill();
            case LODGE -> lodge();
            case BUILDING_SITE -> buildingSite();
            case QUARRY -> quarry();
            case HEADQUARTERS -> headquarters();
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

    /** An opening with its frame, a step and a lamp. The door in it is no part of the house: it moves ({@code life/Doors}). */
    private void doorway(int x, int z) {
        m.box(x - 3, 0, z, x + 3, 10, z + 1, TIMBER);
        m.box(x - 2, 0, z - 2, x + 2, 9, z + 2, AIR);
        m.doors.add(new int[]{x, z, 0, 0});
        m.box(x - 3, -1, z - 1, x + 3, -1, z + 1, COBBLE);
        m.box(x - 5, 9, z - 1, x - 5, 9, z - 1, IRON);
        m.box(x - 5, 7, z - 1, x - 5, 8, z - 1, LAMP);
        m.burn(Flame.DOOR, x - 5, 7, z - 1, x - 5, 8, z - 1);
    }

    /** A hearth against the wall at the left, and its chimney up through the roof. */
    private void hearth(Walls w, int z, int above) {
        int x = w.x0 + 2;
        m.box(x, 0, z - 4, x + 4, 7, z + 4, this::stone);
        m.box(x + 1, 1, z - 2, x + 4, 4, z + 2, AIR);
        m.box(x + 1, 1, z - 1, x + 2, 1, z + 1, LAMP);
        m.box(x + 1, 2, z, x + 1, 2, z, LAMP);
        m.burn(Flame.HEARTH, x + 1, 1, z - 1, x + 2, 2, z + 1);
        // A pot over the fire.
        m.box(x + 3, 2, z - 1, x + 4, 3, z + 1, (a, y, c) -> y == 3 && a == x + 3 && c == z ? OCHRE : IRON);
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
        m.store(Store.TABLE, x0, 0, z0, x1, 2, z1);
    }

    /** At the foot of the wall, for what they own: bound with iron, its lid a little wider. */
    private void chest(int x, int y, int z) {
        m.box(x, y, z, x + 4, y + 1, z + 2, (a, c, d) -> a == x + 1 || a == x + 3 ? IRON : TIMBER);
        m.box(x, y + 2, z, x + 4, y + 2, z + 2, (a, c, d) -> a == x + 2 && d == z ? GOLD : BARK);
        m.store(Store.CHEST, x, y, z, x + 4, y + 2, z + 2);
    }

    private void stool(int x, int z) {
        m.box(x, 0, z, x + 1, 1, z + 1, TIMBER);
        m.seats.add(new float[]{x + 1, z + 1});
    }

    private void bed(int x, int y, int z, VoxelType blanket) {
        m.box(x, y, z, x + 3, y + 1, z + 7, PLANK);
        m.box(x, y + 2, z, x + 3, y + 2, z + 5, blanket);
        m.box(x, y + 2, z + 6, x + 3, y + 2, z + 7, CANVAS);
        m.beds.add(new int[]{x, y + 3, z});
    }

    private void barrel(int x, int y, int z) {
        m.round(x + 1.5f, z + 1.5f, 2f, y, y + 4, 0, (a, c, d) -> c == y + 1 || c == y + 3 ? IRON : PLANK);
        m.store(Store.BARREL, x, y, z, x + 3, y + 4, z + 3);
    }

    private void crate(int x, int y, int z, int size) {
        m.box(x, y, z, x + size, y + size, z + size, (a, c, d) -> {
            int edges = (a == x || a == x + size ? 1 : 0) + (c == y || c == y + size ? 1 : 0) + (d == z || d == z + size ? 1 : 0);
            return edges > 1 ? TIMBER : PLANK;
        });
        m.store(Store.CRATE, x, y, z, x + size, y + size, z + size);
    }

    /** Some crates one on another, from the floor up. */
    private void crates(int x, int z, int many) {
        for (int k = 0; k < many; k++) {
            crate(x, k * 4, z, 3);
        }
    }

    /** Shelves along the back wall, with things on them. */
    private void shelves(int x0, int x1, int z) {
        m.store(Store.SHELVES, x0, 3, z - 1, x1, 11, z);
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

    /** On a table or a chest, for the evening. */
    private void candle(int x, int y, int z) {
        m.set(x, y, z, CANVAS);
        m.set(x, y + 1, z, LAMP);
        m.burn(Flame.CANDLE, x, y + 1, z, x, y + 1, z);
    }

    private void lampPost(int x, int z) {
        m.burn(Flame.POST, x, 13, z, x, 14, z);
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
        candle(w.x0 + 3 + table / 2, 3, w.z0 + 4);
        VoxelType blanket = new VoxelType[]{CLOTH, SLATE, MOSS, OCHRE}[salt % 4];
        if (storeys > 1) {
            stairs(w, 0);
            bed(w.x0 + 7, STOREY, back - 8, blanket);
            chest(w.x0 + 13, STOREY, back - 1);
            candle(w.x0 + 16, STOREY + 3, back);
            shelves(w.x0 + 8, w.x1 - 9, back);
        } else {
            bed(w.x1 - 5, 0, back - 8, blanket);
            chest(w.x1 - 11, 0, back - 1);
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
        m.beds.add(new int[]{mid - 8, 2, 12});
        crate(mid + 4, 0, 16, 3);
        // A cold ring of stones, or one still burning.
        for (int k = 0; k < 8; k++) {
            m.set(r - 2 + (int) Math.round(2 * Math.cos(k * 0.785)), 0, 1 + (int) Math.round(2 * Math.sin(k * 0.785)), COBBLE);
        }
        m.box(r - 2, 0, 1, r - 2, 0, 1, salt % 2 == 0 ? LAMP : TIMBER);
        if (salt % 2 == 0) {
            m.burn(Flame.FIRE, r - 2, 0, 1, r - 2, 0, 1);
        }
    }

    private void farm() {
        Walls w = house(3, 3, r - 3, b - 4, 1, true, 1.15f);
        hearth(w, 14, w.top + 3);
        table(w.x1 - 14, w.z0 + 3, w.x1 - 5, w.z0 + 6);
        candle(w.x1 - 10, 3, w.z0 + 4);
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
            // On one leg in the middle, for the guests to have their knees under it.
            m.box(x, 3, w.z0 + 12, x + 5, 3, w.z0 + 17, PLANK);
            m.box(x + 2, 0, w.z0 + 14, x + 3, 2, w.z0 + 15, TIMBER);
            stool(x - 3, w.z0 + 14);
            stool(x + 7, w.z0 + 14);
            m.set(x + 2, 4, w.z0 + 15, LAMP);
            m.burn(Flame.CANDLE, x + 2, 4, w.z0 + 15, x + 2, 4, w.z0 + 15);
            m.store(Store.TABLE, x, 0, w.z0 + 12, x + 5, 3, w.z0 + 17);
        }
        m.store(Store.TABLE, w.x0 + 12, 0, back - 8, w.x1 - 12, 4, back - 6);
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
        m.store(Store.TABLE, w.x0 + 8, 0, back - 9, w.x1 - 8, 4, back - 7);
        shelves(w.x0 + 4, w.x1 - 8, back);
        stairs(w, 0);
        lamp(r / 2, 13, back - 14);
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
        m.store(Store.TABLE, w.x0 + 6, 0, back - 9, w.x1 - 8, 4, back - 7);
        int x = r / 2 - 2;
        m.box(x, 5, back - 8, x, 9, back - 8, GOLD);
        m.box(x - 3, 9, back - 8, x + 3, 9, back - 8, GOLD);
        m.box(x - 3, 7, back - 8, x - 3, 7, back - 8, GOLD);
        m.box(x + 3, 6, back - 8, x + 3, 6, back - 8, GOLD);
        m.box(x - 3, 8, back - 8, x - 3, 8, back - 8, IRON);
        m.box(x + 3, 7, back - 8, x + 3, 8, back - 8, IRON);
        shelves(w.x0 + 4, w.x1 - 8, back);
        stairs(w, 0);
        lamp(r / 2, 13, back - 14);
        chimney(w.x0 + 2, w.z1 - 6, STOREY, w.top + 2);
        sign(w.x1 - 1, 12, w.z0, GOLD);
    }

    private void mapHouse() {
        Walls w = house(3, 3, r - 3, b - 3, 1, true, 0.8f);
        table(w.x0 + 9, 22, w.x0 + 18, 28);
        lamp(w.x0 + 13, 15, 25);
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
        m.burn(Flame.FORGE, 10, 4, b - 11, 17, 4, b - 7);
        for (int k = 0; k < 6; k++) {
            m.box(8 + k, 11 + k, b - 13 + k, 19 - k, 11 + k, b - 5, this::stone);
        }
        chimney(12, b - 7, 16, top + 6);
        // Its bellows: the upper board of it moves (life.Machines).
        m.box(20, 0, b - 10, 23, 2, b - 8, (x, y, z) -> y == 0 ? x == 20 || x == 23 ? TIMBER : null : y == 1 ? PLANK : x < 23 || z == b - 9 ? BARK : null);
        // The anvil on its block.
        m.box(23, 0, 14, 26, 2, 17, TIMBER);
        m.box(22, 3, 14, 28, 5, 16, (x, y, z) -> y == 4 && (x < 24 || x > 26) ? null : IRON);
        barrel(r - 9, 0, b - 10);
        m.box(r - 5, 6, 14, r - 5, 11, 24, (x, y, z) -> z % 3 == 0 ? IRON : null);
        m.box(r - 5, 12, 4, r - 5, 12, 24, TIMBER);
        for (int k = 0; k < 4; k++) {
            m.box(6 + k * 2, 0, 6, 6 + k * 2, 7, 6, IRON);
        }
        lamp(20, 12, 8);
    }

    /** A lamp hung under a beam. */
    private void lamp(int x, int y, int z) {
        m.box(x, y - 2, z, x, y - 1, z, LAMP);
        m.burn(Flame.HANGING, x, y - 2, z, x, y - 1, z);
        // On as much chain as it takes to whatever is over it.
        for (int k = y; k < y + 40 && (k == y || m.empty(x, k, z)); k++) {
            m.set(x, k, z, IRON);
        }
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
        m.box(4, 9, 3, 4, 9, 4, THATCH);
        m.box(r - 4, 9, 3, r - 4, 9, 4, THATCH);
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
        m.burn(Flame.OVEN, w.x0 + 10, 3, back - 8, w.x0 + 11, 6, back - 4);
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

    /** The middle of the hoist's drum, where its crank is turned from, and where that begins along the front. */
    public static final double[] HOIST_DRUM = {13, 17};
    public static final double[] HOIST_CRANK = {23.5, 15.5};
    public static final int HOIST_CRANK_AT = 21;

    private void hoistHouse() {
        shed(2, 2, r - 2, b - 2, 14, true, 0.8f, this::slate);
        m.box(2, 0, b - 3, r - 2, 14, b - 2, this::boards);
        // What the drum lies on, a board to stand on and wind it, and the arm that swings over the edge. The drum, its crank, the
        // wheel on the outside and the hook move: life.Machines has them.
        for (int x : new int[]{5, 19}) {
            m.box(x, 0, (int) HOIST_DRUM[1] - 1, x + 1, 7, (int) HOIST_DRUM[1], (a, y, z) -> y < 5 || y > 6 ? TIMBER : WOOD);
        }
        m.box(-5, 5, (int) HOIST_DRUM[1] - 1, 4, 6, (int) HOIST_DRUM[1], IRON);
        m.box(21, 0, (int) HOIST_DRUM[1] - 5, 25, 0, (int) HOIST_DRUM[1] - 1, PLANK);
        m.box(r - 2, 0, 6, r, 26, 8, TIMBER);
        m.beam(r - 1, 24, 7, r - 1, 32, -7, 1.2f, TIMBER);
        m.beam(r - 1, 14, 7, r - 1, 28, 0, 0.8f, TIMBER);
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
            if (k % 4 != 1) {
                m.burn(Flame.KEPT, x, 1, z0 - 1, x, 1, z0 - 1);
            }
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
        // What lies on it is brought there and sold: life.Stores has it.
    }

    /** Where the counters under the market's roof have their middles, along the front; there are as many again at the back. */
    public static final int[] COUNTERS = {17, 43, 69};
    /** From the front: the counters, those who sell, and those who buy; and the same of the row behind. */
    public static final int[][] COUNTER_ROWS = {{15, 21, 9}, {48, 42, 54}};

    /** A roof on posts over two rows of counters, back to back, with what was carried in between them: a counter for each kind of thing that comes by ship. */
    private void market() {
        shed(2, 2, r - 2, b - 2, 20, true, 0.5f, (x, y, z) -> TILE);
        m.box(3, -1, 3, r - 3, -1, b - 3, (x, y, z) -> hash(x / 4, 1, z / 4) < 260 ? COBBLE : STONE);
        for (int x : new int[]{29, 57}) {
            for (int z : new int[]{2, 31, b - 3}) {
                m.box(x, 0, z, x + 1, z == 31 ? 32 : 20, z + 1, TIMBER);
            }
            m.box(x, 20, 2, x + 1, 21, b - 2, TIMBER);
        }
        VoxelType[] over = {IRON, CLOTH, SALT, THATCH, GLASS, OCHRE};
        for (int n = 0; n < 6; n++) {
            int k = n;
            VoxelType stripe = over[k] == GLASS ? SLATE : over[k];
            int x = COUNTERS[k % 3];
            int z = COUNTER_ROWS[k / 3][0];
            m.box(x - 9, 0, z - 2, x + 9, 3, z + 2, (a, y, c) -> y == 3 ? PLANK : a == x - 9 || a == x + 9 || c == (z < 30 ? z - 2 : z + 2) ? boards(a, y, c) : null);
            // Its cloth over the buyers' heads, in the colour of what is sold there.
            int edge = k < 3 ? 4 : b - 4;
            m.box(x - 8, 14, edge, x + 8, 19, edge, (a, y, c) -> y == 14 && a % 3 == 0 ? null : Math.floorMod(a - x, 6) < 3 ? CANVAS : stripe);
            m.box(x - 9, 20, edge, x + 9, 20, edge, TIMBER);
            wares(k, x, z);
        }
        lamp(22, 17, 31);
        lamp(65, 17, 31);
    }

    private void wares(int kind, int x, int z) {
        for (int n = 0; n < 3; n++) {
            int k = n;
            int at = x - 8 + k * 3;
            switch (kind) {
                // The other half of it is for what lies there in crates, bales and kegs: that comes and goes.
                case 0 -> m.box(at, 4, z - 1, at + 1, 4 + k % 2, z + 1, (a, y, c) -> k % 3 == 2 && c == z ? WOOD : IRON);
                case 1 -> m.box(at, 4, z - 2, at + 1, 4 + hash(k, 1, 1) % 3, z + 1, (a, y, c) -> new VoxelType[]{CLOTH, SLATE, OCHRE, CANVAS, MOSS}[(k + y) % 5]);
                case 2 -> m.box(at, 4, z - 1, at + 1, 5, z + 1, (a, y, c) -> y == 4 ? CANVAS : new VoxelType[]{SALT, CAP, OCHRE, SALT, STEM, MOSS}[k]);
                case 3 -> m.box(at, 4, z - 1, at + 1, 4 + k % 2, z + 1, (a, y, c) -> k % 3 == 1 ? c == z ? LAMP : IRON : k % 3 == 0 ? THATCH : BASALT);
                case 4 -> m.box(at, 4, z - 1 + k % 2, at + 1, 5 + k % 2, z - 1 + k % 2, (a, y, c) -> new VoxelType[]{GLASS, TILE, PLASTER}[k % 3]);
                default -> m.box(at, 4, z - 1, at + 1, 5 - k % 2, z + 1, (a, y, c) -> k % 3 == 0 ? WOOD : k % 3 == 1 ? PLASTER : CLOTH);
            }
        }
    }

    /** The middle of a well's shaft, and where its crank is turned from. */
    public static final double[] SHAFT = {10, 14};
    public static final double[] CRANK = {20.5, 12.5};
    /** How high the drum of a well turns over the floor, in quarter blocks, and where the crank begins along the front. */
    public static final int DRUM = 6;
    public static final int CRANK_AT = 18;

    /** A shaft with a rim round it, a windlass over that under a little roof, and a trough that is filled from it. */
    private void well() {
        m.box(0, -4, 0, r, -1, b, (x, y, z) -> hash(x / 3, 1, z / 3) < 300 ? STONE : COBBLE);
        m.round(9.5f, 13.5f, 4.6f, 0, 2, 2.05f, (x, y, z) -> y == 2 ? STONE : stone(x, y, z));
        m.round(9.5f, 13.5f, 2.55f, -4, -1, 0, (x, y, z) -> y < -2 ? WATER : AIR);
        for (int x : new int[]{2, 16}) {
            m.box(x, 0, 13, x + 1, 16, 14, TIMBER);
            m.box(x, 13, 9, x + 1, 13, 18, TIMBER);
        }
        // The drum and its crank turn: life.Machines has them. One stands on a board to wind.
        m.box(18, 0, 9, 22, 0, 13, PLANK);
        m.hollow = true;
        m.gable(2, 9, 17, 18, 14, true, 0.8f, 1, this::slate, null);
        m.box(3, 0, 0, 16, 2, 4, (x, y, z) -> y > 0 && x > 3 && x < 16 && z > 0 && z < 4 ? WATER : stone(x, y, z));
    }

    /** The middle of the millstones, across and back. */
    public static final int[] STONES = {52, 23};

    /** Under one roof: a floor of boards that the grain is beaten out on, and the stones that two people turn. */
    private void mill() {
        shed(2, 2, r - 2, b - 2, 20, true, 0.6f, (x, y, z) -> THATCH);
        m.box(2, 0, b - 3, r - 2, 20, b - 2, this::boards);
        m.box(2, 0, 2, 3, 20, b - 2, (x, y, z) -> y < 9 || z % 11 < 2 ? boards(x, y, z) : null);
        for (int z : new int[]{2, b - 5}) {
            m.box(35, 0, z, 36, 21, z + 1, TIMBER);
        }
        m.box(35, 20, 2, 36, 21, b - 2, TIMBER);
        m.box(6, -1, 7, 32, -1, 38, (x, y, z) -> z % 5 == 0 ? DEADWOOD : PLANK);
        // Straw where the flails fall.
        m.box(11, 0, 14, 27, 0, 30, (x, y, z) -> Math.hypot(x - 19, z - 22) < 8 && hash(x, 1, z) < 330 ? hash(x, 2, z) < 500 ? THATCH : CROP : null);
        m.round(STONES[0], STONES[1], 7.4f, 0, 2, 0, (x, y, z) -> y == 2 && Math.hypot(x - STONES[0], z - STONES[1]) > 6.2 ? PLASTER : STONE);
        // Where the flour is bagged.
        m.box(47, 0, b - 7, 58, 4, b - 4, (x, y, z) -> x == 47 || x == 58 || z == b - 7 || y == 0 ? PLANK : y == 4 ? null : PLASTER);
        lamp(20, 17, 12);
        lamp(52, 17, 40);
    }

    /** A hunter's house, and in front of it what is hung up, cut up and stretched. */
    private void lodge() {
        m.box(0, -4, 0, r, -1, 19, (x, y, z) -> hash(x / 3, 1, z / 3) < 500 ? DIRT : RUBBLE);
        Walls w = house(3, 20, r - 3, b - 3, 1, true, 1f);
        hearth(w, w.z0 + 11, w.top + 3);
        bed(w.x1 - 5, 0, w.z1 - 9, OCHRE);
        table(w.x1 - 14, w.z0 + 4, w.x1 - 8, w.z0 + 7);
        stool(w.x1 - 11, w.z0 + 9);
        shelves(w.x0 + 9, w.x0 + 19, w.z1 - 2);
        // Skins on their frames.
        for (int n = 0; n < 2; n++) {
            int k = n;
            int x = 3 + k * 9;
            int z = 11 + k * 4;
            m.box(x, 0, z, x + 6, 9, z, (a, y, c) -> a == x || a == x + 6 || y == 9 || y == 1 ? TIMBER
                    : Math.abs(a - x - 3) + Math.abs(y - 5) / 2 < 3 ? hash(a / 2, y / 2, k) < 500 ? OCHRE : STEM : (a + y) % 2 == 0 ? THATCH : null);
        }
        // What hangs from the pole.
        m.box(26, 0, 14, 26, 9, 14, TIMBER);
        m.box(r - 3, 0, 14, r - 3, 9, 14, TIMBER);
        m.box(25, 10, 14, r - 2, 10, 14, TIMBER);
        for (int n = 0; n < 3; n++) {
            int k = n;
            int x = 29 + k * 4;
            m.box(x, 4 + k % 2, 14, x + 1, 8, 14, k == 1 ? BARK : DEADWOOD);
            m.box(x, 9, 14, x, 9, 14, THATCH);
            m.box(x, 3 + k % 2, 14, x, 3 + k % 2, 14, STEM);
        }
        m.box(29, 0, 5, 33, 2, 8, (x, y, z) -> y == 2 ? PLANK : WOOD);
    }

    /** A house half way up: its stone foot, a frame with some of the boards on it, a floor to stand on above, and rafters still open. */
    private void buildingSite() {
        m.box(0, -4, 0, r, -1, b, (x, y, z) -> z > 17 && z < b - 3 && x > 4 && x < r - 4 ? y == -1 ? PLANK : COBBLE : hash(x / 3, 1, z / 3) < 560 ? DIRT : RUBBLE);
        m.hollow = true;
        int x0 = 5;
        int x1 = r - 5;
        int z0 = 18;
        int z1 = b - 4;
        for (int side = 0; side < 4; side++) {
            boolean across = side < 2;
            int from = across ? x0 : z0;
            int to = across ? x1 : z1;
            int line = side == 0 ? z0 : side == 1 ? z1 - 1 : side == 2 ? x0 : x1 - 1;
            for (int a = from; a <= to; a++) {
                boolean door = side == 0 && a > 27 && a < 35;
                boolean post = (a - from) % 9 < 2 || a > to - 2;
                // The boards are on at one end of it, as far up as they have got.
                int done = side == 2 ? 13 : side == 3 ? 3 : a < 15 ? 13 : a < 24 ? 8 : 3;
                for (int y = 0; y <= 25; y++) {
                    VoxelType t = door && y < 12 ? null : y < 3 ? stone(a, y, line) : post || y == 13 || y == 12 || y == 25 ? TIMBER : y < done ? boards(a, y, line) : null;
                    for (int thick = 0; thick < 2 && t != null; thick++) {
                        m.set(across ? a : line + thick, y, across ? line + thick : a, t);
                    }
                }
            }
        }
        m.box(24, 13, z0 + 2, x1 - 2, 13, z1 - 2, this::boards);
        m.box(x0 + 2, 13, z0 + 2, 23, 13, z0 + 5, this::boards);
        for (int k = 0; k < 14; k++) {
            m.box(10 + k, Math.max(0, k - 1), z1 - 7, 10 + k, k, z1 - 3, TIMBER);
        }
        float mid = (z0 + z1) / 2f;
        for (int x = x0; x <= x1; x += 6) {
            m.beam(x, 26, z0, x, 39, mid, 0.8f, TIMBER);
            m.beam(x, 26, z1, x, 39, mid, 0.8f, TIMBER);
        }
        m.box(x0 - 1, 39, (int) mid, x1 + 1, 40, (int) mid + 1, TIMBER);
        // Shingles, from the eaves up, on the side away from the street.
        m.box(x0 - 1, 25, (int) mid, 30, 35, z1 + 2, (x, y, z) -> Math.abs(z1 + 1 - (y - 26) * (z1 - mid) / 13 - z) < 0.8 && y < 34 - x / 6 ? slate(x, y, z) : null);
        // Poles and planks in front of it.
        for (int x : new int[]{6, 20, 39}) {
            m.box(x, 0, 13, x, 21, 13, WOOD);
            m.box(x, 11, 13, x, 11, 17, WOOD);
        }
        m.box(5, 12, 13, r - 6, 12, 16, PLANK);
        m.beam(6, 1, 13, 20, 11, 13, 0.6f, WOOD);
        // Trestles with a beam on them, and the block the stones are squared on.
        for (int x : new int[]{34, 42}) {
            m.box(x, 0, 4, x, 2, 4, TIMBER);
            m.box(x, 0, 7, x, 2, 7, TIMBER);
            m.box(x, 2, 5, x, 2, 6, TIMBER);
        }
        m.box(31, 3, 5, r - 2, 4, 6, PLANK);
        m.box(14, 0, 4, 17, 1, 7, WOOD);
    }

    /** Rock cut back in steps into the hill, blocks lying as they were split off, and a tripod to lift them with. */
    private void quarry() {
        m.box(0, -4, 0, r, -1, b, (x, y, z) -> hash(x / 3, 1, z / 3) < 420 ? RUBBLE : hash(x / 2, 2, z / 2) < 500 ? COBBLE : STONE);
        for (int z = 12; z <= b; z++) {
            for (int x = 0; x <= r; x++) {
                // Never in a straight line: some of each step has been taken already.
                int rough = hash(x / 6, 3, z / 6) % 4;
                int back = z - 20 - hash(x / 7, 5, 1) % 5;
                int side = Math.min(x, r - x);
                int high = back < 0 ? 0 : back < 7 ? 6 : back < 15 ? 13 : 21;
                high = Math.max(high, side < 3 + hash(z / 5, x > r / 2 ? 1 : 0, 6) % 3 && z > 15 ? z > 28 ? 15 : 8 : 0);
                if (high == 0) {
                    continue;
                }
                high -= rough;
                for (int y = 0; y < high; y++) {
                    boolean joint = Math.floorMod(x + y / 6 * 3, 9) == 0 || y % 6 == 5;
                    m.set(x, y, z, y == high - 1 && hash(x / 3, 7, z / 3) < 330 ? MOSS : y / 4 == 2 ? SHALE : joint && hash(x, y, z) < 520 ? RUBBLE : STONE);
                }
            }
        }
        for (int k = 0; k < 3; k++) {
            double a = k * 2 * Math.PI / 3 + 0.5;
            m.beam(28, 22, 12, 28 + 8 * (float) Math.cos(a), 0, 12 + 7 * (float) Math.sin(a), 0.9f, TIMBER);
        }
        m.box(28, 9, 12, 28, 21, 12, THATCH);
        m.box(26, 5, 11, 30, 8, 13, STONE);
        for (int k = 0; k < 5; k++) {
            int x = 40 + k % 3 * 5;
            int z = 4 + k / 3 * 5;
            m.box(x, 0, z, x + 3, 2 - k % 2, z + 2, k == 3 ? SHALE : STONE);
        }
    }

    private void yard() {
        m.box(0, -4, 0, r, -1, b, (x, y, z) -> hash(x / 3, 1, z / 3) < 330 ? RUBBLE : COBBLE);
        for (int k = 0; k < 7; k++) {
            crates(5 + (k % 4) * 5, 5 + k / 4 * 6, k % 4 == 1 ? 2 : 1);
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
        // Along both walls, each on the floor or on another; the middle is kept clear, and the foot of the stairs.
        for (int z = 10; z < b - 9; z += 5) {
            crates(6 + hash(z, 1, 1) % 2, z, 1 + hash(z, 2, 1) % 2);
            if (hash(z, 3, 1) < 600) {
                crates(11 + hash(z, 4, 1) % 2, z, 1);
            }
            if (z > 24) {
                crates(r - 9 - hash(z, 5, 1) % 2, z, 1 + hash(z, 6, 1) % 2);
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
        lamp(r / 2, 13, back - 14);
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
        m.set(x, y + 9, z, IRON);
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
        // The boards for the planking, on trestles where they are made smooth.
        for (int x : new int[]{cx - 6, cx + 5}) {
            m.box(x, 0, 7, x + 1, 1, 9, TIMBER);
        }
        m.box(cx - 8, 2, 7, cx + 8, 2, 9, (x, y, z) -> z == 8 ? DEADWOOD : PLANK);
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
        m.box((int) c - 5, 9, 0, (int) c - 5, 9, 2, IRON);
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
        m.burn(Flame.BEACON, (int) c - 3, tall + 4, (int) c - 3, (int) c + 3, tall + 10, (int) c + 3);
        for (int k = 0; k < 10; k++) {
            m.round(c, c, 13 - k * 1.3f, tall + 15 + k, tall + 15 + k, 0, (x, y, z) -> TILE);
        }
        m.round(c, c, 1.6f, tall + 25, tall + 27, 0, (x, y, z) -> GOLD);
    }

    // ------------------------------------------------------------------ the delvers' house

    /** Where the great book lies in the delvers' house, and how high; and the relic, and what it stands on: quarter blocks along the front, back and up. */
    public static final float[] LEDGER = {55.5f, 40.5f, 5};
    public static final float[] SHRINE = {55.5f, 85.5f, 3};
    /** Where one wakes who begins: beside the lowest bunk. */
    public static final float[] BUNK = {95.5f, 52};
    /** The boards that notices are pinned to: along the front, back, up, and how wide and high; each faces into the hall. {@code side} is 0 for the front wall, 1 the left one, 2 the right one and 3 the back one. */
    public record Board(int side, int u, int v, int y, int wide, int high) {
    }

    public static final List<Board> BOARDS = List.of(new Board(0, 15, 9, 2, 27, 11), new Board(0, 70, 9, 2, 27, 11), new Board(2, 105, 18, 2, 20, 11), new Board(3, 70, 70, 2, 16, 11), new Board(1, 6, 10, 6, 20, 5));
    /** The top of the sideboard under the last of them, where things stand: from the left wall, and how high. */
    public static final float[] GLOWS = {9.8f, 3};

    /**
     * One high room under one roof, with everything delvers own in common: a hearth and a long table, bunks for those who have no bed in town,
     * gear on the walls, notices, and in the middle of it the ledger they all write in. Behind that, through an arch, a round chamber with a hole
     * in its roof, where the light falls on the relic. Nobody sits in there.
     */
    private void headquarters() {
        int x0 = 5;
        int x1 = r - 5;
        int z0 = 8;
        int z1 = 71;
        int cx = r / 2;
        int eaves = 27;
        Paint panels = (x, y, z) -> hash(x / 3, y / 3, z / 3) < 90 ? CANVAS : PLASTER;
        m.box(x0, -DOWN(), z0, x1, -1, z1, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - LEDGER[1]);
            boolean runner = Math.abs(x - cx) < 5 && y == -1 && (z > z0 + 2 && d > 13 || z > LEDGER[1] && d > 13);
            return y < -1 ? COBBLE : runner ? Math.abs(x - cx) == 4 ? OCHRE : z % 9 == 4 && Math.abs(x - cx) < 3 ? OCHRE : CLOTH : d < 13 ? d > 11.4 || d < 10.6 && Math.abs(Math.sin(4 * Math.atan2(z - LEDGER[1], x - cx))) < 0.9 / Math.max(1, d) * 4 ? SHALE : STONE : boards(x, 0, z);
        });
        m.walls(x0, 0, z0, x1, eaves - 1, z1, 2, (x, y, z) -> {
            if (y < 9) {
                return stone(x, y, z);
            }
            boolean corner = (x < x0 + 2 || x > x1 - 2) && (z < z0 + 2 || z > z1 - 2);
            int along = z < z0 + 2 || z > z1 - 2 ? x - x0 : z - z0;
            return corner || y == 9 || y == 18 || y == eaves - 1 || along % 11 < 2 ? TIMBER : panels.at(x, y, z);
        });
        for (int z : new int[]{z0 + 13, z0 + 24, z0 + 46}) {
            for (int y = 10; y <= 18; y += 9) {
                window(x0, y + 2, z + 4, false);
                window(x1 - 1, y + 2, z + 4, false);
            }
        }
        for (int x : new int[]{x0 + 16, x0 + 27, x1 - 29, x1 - 18}) {
            window(x + 3, 21, z0, true);
        }
        int ridge = m.gable(x0, z0, x1, z1, eaves, false, 0.62f, 4, this::slate, (x, y, z) -> {
            double d = Math.hypot(x - cx, y - eaves - 12);
            boolean front = z < z0 + 2;
            if (front && d < 7) {
                return d > 5.6 || Math.abs(x - cx) < 1 || Math.abs(y - eaves - 12) < 1 ? TIMBER : GLASS;
            }
            return (x - x0) % 11 < 2 || (y - eaves) % 9 == 0 ? TIMBER : panels.at(x, y, z);
        });
        // Beams from wall to wall, and posts on them up into the roof.
        for (int z = z0 + 12; z < z1; z += 16) {
            m.box(x0 + 2, eaves - 2, z, x1 - 2, eaves - 1, z + 1, TIMBER);
            for (int k = -1; k <= 1; k++) {
                int x = cx + k * 24;
                m.box(x, eaves, z, x + 1, eaves + Math.round((50 - Math.abs(k) * 24) * 0.62f) - 1, z + 1, TIMBER);
            }
        }
        entrance(cx, z0);
        shrine(cx, z1);
        ledger(cx, eaves);
        // The hearth, with benches on three sides of it, and what is wet hung up to dry.
        Walls w = new Walls(x0, z0, x1, z1, ridge);
        hearth(w, 40, eaves + 24);
        long_(x0 + 17, 33, 47);
        bench(x0 + 8, 27, x0 + 19);
        bench(x0 + 8, 50, x0 + 19);
        m.box(x0 + 2, 13, 32, x0 + 4, 13, 32, IRON);
        m.box(x0 + 2, 13, 48, x0 + 4, 13, 48, IRON);
        m.box(x0 + 4, 13, 32, x0 + 4, 13, 48, TIMBER);
        for (int k = 0; k < 4; k++) {
            int z = 33 + k * 4;
            VoxelType cloth = new VoxelType[]{CLOTH, MOSS, CANVAS, OCHRE}[(k + salt) % 4];
            m.box(x0 + 4, 9 + k % 2, z, x0 + 4, 12, z + 1, cloth);
        }
        // Where they eat, talk and mend.
        m.box(78, 3, 22, 84, 3, 45, PLANK);
        for (int z : new int[]{24, 42}) {
            m.box(80, 0, z, 82, 2, z + 1, TIMBER);
        }
        m.store(Store.TABLE, 78, 0, 22, 84, 3, 45);
        m.box(80, 4, 33, 82, 4, 33, IRON);
        for (int x = 80; x <= 82; x++) {
            m.box(x, 5, 33, x, 5 + (x & 1), 33, CANVAS);
            m.set(x, 6 + (x & 1), 33, LAMP);
        }
        m.burn(Flame.CANDLE, 80, 6, 33, 82, 7, 33);
        long_(73, 24, 43);
        long_(87, 24, 43);
        // Two bunks one over the other, twice; whoever has nowhere else sleeps here.
        VoxelType[] blankets = {CLOTH, SLATE, OCHRE, MOSS};
        for (int k = 0; k < 2; k++) {
            int z = 47 + k * 12;
            for (int up = 0; up < 2; up++) {
                bed(x1 - 6, up * 8, z, blankets[(k * 2 + up + salt) % 4]);
            }
            for (int c = 0; c < 4; c++) {
                m.box(c % 2 == 0 ? x1 - 7 : x1 - 2, 0, c < 2 ? z : z + 7, c % 2 == 0 ? x1 - 7 : x1 - 2, 12, c < 2 ? z : z + 7, TIMBER);
            }
            chest(x1 - 6, 0, z + 8);
        }
        // Gear, on the back wall and at its foot.
        shelves(x0 + 4, x0 + 18, z1 - 2);
        for (int k = 0; k < 4; k++) {
            int x = x0 + 23 + k * 4;
            m.box(x - 1, 8, z1 - 2, x + 1, 11, z1 - 2, (a, y, z) -> a == x && y > 8 && y < 11 ? null : THATCH);
            m.box(x, 0, z1 - 3, x, 5, z1 - 3, TIMBER);
            m.box(x - 1, 6, z1 - 3, x + 1, 6, z1 - 3, IRON);
        }
        barrel(x0 + 3, 0, z1 - 14);
        crates(x0 + 3, z1 - 20, 2);
        crate(x0 + 8, 0, z1 - 19, 2);
        // What holds the roof up in the middle of the room is hung with whatever has to be somewhere.
        for (int k = 0; k < 4; k++) {
            int x = cx + (k % 2 == 0 ? -24 : 24);
            int z = z0 + 12 + k / 2 * 32;
            m.box(x, 0, z, x + 1, eaves - 3, z + 1, TIMBER);
            m.box(x - 1, 0, z - 1, x + 2, 0, z + 2, STONE);
            int to = k % 2 == 0 ? x + 2 : x - 1;
            VoxelType what = new VoxelType[]{THATCH, CLOTH, MOSS, BARK}[(k + salt) % 4];
            m.box(to, 9, z, to, 9, z + 1, IRON);
            m.box(to, 5, z, to, 8, z + 1, what);
            if (k == 1 || k == 2) {
                m.box(x, 10, z - 1, x + 1, 12, z - 1, CANVAS);
            }
        }
        // Packs that are ready to go, and one that isn't.
        pack(cx - 34, 56, CLOTH);
        pack(cx - 27, 60, BARK);
        pack(cx + 22, 48, MOSS);
        pack(x1 - 13, 55, OCHRE);
        coil(cx - 34, 62);
        coil(cx + 30, z0 + 4);
        crate(cx + 34, 0, z0 + 56, 3);
        for (Board b : BOARDS) {
            pinboard(b);
        }
        sideboard(BOARDS.getLast());
        // Outside: a bench on either side of the door, and what goes down with the next lift.
        bench(x0 + 8, 3, x0 + 22);
        bench(x1 - 22, 3, x1 - 8);
        crates(x1 - 3, 3, 2);
        barrel(x0, 0, 3);
        sign(cx + 24, 17, z0, OCHRE);
    }

    /** Somebody's bag, with a blanket rolled up on it. */
    private void pack(int x, int z, VoxelType roll) {
        m.box(x, 0, z, x + 2, 2, z + 1, (a, y, c) -> y == 1 && a == x + 1 && c == z ? IRON : BARK);
        m.box(x - 1, 3, z, x + 3, 3, z + 1, (a, y, c) -> a == x || a == x + 2 ? TIMBER : roll);
    }

    /** Rope, laid down in rings. */
    private void coil(int x, int z) {
        m.round(x + 1.5f, z + 1.5f, 2.4f, 0, 1, 1.1f, (a, y, c) -> THATCH);
    }

    /** A bench along the way back, its seat as high as a knee. */
    private void long_(int x, int z0, int z1) {
        m.box(x, 1, z0, x + 2, 1, z1, PLANK);
        for (int z : new int[]{z0 + 1, z1 - 1}) {
            m.box(x, 0, z, x + 2, 0, z, TIMBER);
        }
    }

    /** Wide enough for two with packs, under a little roof with a great lamp hanging from it: it can be seen from the lip at night. */
    private void entrance(int cx, int z0) {
        m.box(cx - 6, 0, z0, cx + 6, 15, z0 + 1, TIMBER);
        m.box(cx - 5, 0, z0 - 2, cx + 5, 14, z0 + 2, AIR);
        m.box(cx - 6, -1, 0, cx + 6, -1, z0 + 1, COBBLE);
        for (int side = -1; side <= 1; side += 2) {
            int x = cx + side * 6;
            m.box(x, 0, z0 + 2, x, 14, z0 + 7, (a, y, z) -> y == 2 || y == 12 ? IRON : TIMBER);
            int post = cx + side * 9;
            m.box(post, 0, 1, post, 16, 1, TIMBER);
            m.box(post, 16, 1, post, 16, z0, TIMBER);
        }
        for (int k = 0; k <= 11; k++) {
            int x = k;
            m.box(cx - 11 + x, 17 + k * 2 / 3, -1, cx - 11 + x, 18 + k * 2 / 3, z0, this::slate);
            m.box(cx + 11 - x, 17 + k * 2 / 3, -1, cx + 11 - x, 18 + k * 2 / 3, z0, this::slate);
        }
        m.box(cx, 22, 2, cx, 24, 2, IRON);
        m.box(cx - 1, 21, 1, cx + 1, 21, 3, IRON);
        m.box(cx - 1, 18, 1, cx + 1, 20, 3, LAMP);
        m.burn(Flame.DOOR, cx - 1, 18, 1, cx + 1, 20, 3);
        m.box(cx - 1, 17, 1, cx + 1, 17, 3, IRON);
    }

    /** The great book on its stand: life goes on round it, and a lamp hangs over it day and night. The book itself is no block ({@code play/Hall}). */
    private void ledger(int cx, int eaves) {
        int z = (int) LEDGER[1];
        m.round(cx + 0.5f, z + 0.5f, 5.5f, 0, 0, 0, (x, y, c) -> STONE);
        m.box(cx - 1, 1, z - 1, cx + 1, 3, z + 1, TIMBER);
        m.box(cx - 3, 1, z - 2, cx + 3, 1, z + 2, TIMBER);
        m.box(cx - 4, 4, z - 2, cx + 4, 4, z + 2, (x, y, c) -> Math.abs(x - cx) == 4 ? IRON : PLANK);
        // What props it up behind, and somebody's ink.
        m.box(cx - 2, 5, z + 2, cx + 2, 5, z + 2, TIMBER);
        m.set(cx + 4, 5, z + 2, IRON);
        m.set(cx + 4, 6, z + 2, CANVAS);
        int beam = 36;
        m.box(cx, eaves - 2, beam, cx + 1, eaves - 1, beam + 5, TIMBER);
        m.box(cx, 20, z, cx, eaves - 2, z, IRON);
        m.box(cx - 1, 19, z - 1, cx + 1, 19, z + 1, IRON);
        m.box(cx - 1, 16, z - 1, cx + 1, 18, z + 1, LAMP);
        m.burn(Flame.KEPT, cx - 1, 16, z - 1, cx + 1, 18, z + 1);
        m.box(cx - 1, 15, z - 1, cx + 1, 15, z + 1, IRON);
    }

    /** Where delvers are made again. It was built with care, by people who hoped never to see it from the inside. */
    private void shrine(int cx, int z1) {
        float mx = SHRINE[0];
        float mz = SHRINE[1];
        float wide = 17;
        int tall = 24;
        // Its floor: dark, with a pale ring round where one stands.
        m.round(mx, mz, wide, -DOWN(), -1, 0, (x, y, z) -> {
            double d = Math.hypot(x - mx, z - mz);
            return y < -1 ? COBBLE : d > 12.5 && d < 13.6 ? MARBLE : SHALE;
        });
        m.box((int) mx - 17, 0, z1 - 1, (int) mx + 18, 47, (int) mz + 18, (x, y, z) -> {
            double d = Math.hypot(x - mx, z - mz);
            // A dome over it, open at the top.
            double out = y <= tall ? wide : Math.sqrt(Math.max(0, wide * wide - (y - tall) * (y - tall)));
            if (d > out || y > tall + 16) {
                return null;
            }
            if (d > out - 2.2 || y > tall && Math.hypot(d, y - tall) > wide - 2.2) {
                if (z < z1 + 1 && y < tall) {
                    return null; // the hall's wall is there
                }
                if (d < 4 && y > tall) {
                    return AIR;
                }
                // The names of those who were here, cut in rows all round.
                boolean row = y > 5 && y < 18 && y % 3 != 0;
                return row && d < out - 1.2 && hash((int) (Math.atan2(z - mz, x - mx) * 9), y / 3, 9) < 600 ? SHALE : y <= tall ? stone(x, y, z) : SLATE;
            }
            return AIR;
        });
        // Through the hall's back wall, and nobody has hung a door.
        m.box(cx - 9, 0, z1 - 3, cx + 9, 21, z1 + 3, (x, y, z) -> {
            double d = Math.hypot(x - cx, Math.max(0, y - 11));
            return d <= 6.5 ? AIR : d <= 8.6 && z >= z1 - 2 && z <= z1 + 1 ? SHALE : null;
        });
        // Three steps up to it.
        for (int k = 0; k < 3; k++) {
            int y = k;
            m.round(mx, mz, 11 - 2 * k, k, k, 0, (x, a, z) -> Math.hypot(x - mx, z - mz) > 10 - 2 * y ? MARBLE : SHALE);
        }
        // Ribs up the wall and in over it, like the ones it has itself.
        for (int k = 0; k < 8; k++) {
            double a = Math.PI / 2 + (k - 3.5) * Math.PI / 5.2;
            float[] at = {14.2f, 14.6f, 13.6f, 11, 7.4f};
            int[] up = {0, 9, 18, 26, 32};
            for (int i = 1; i < at.length; i++) {
                m.beam(mx + at[i - 1] * (float) Math.cos(a), up[i - 1], mz + at[i - 1] * (float) Math.sin(a), mx + at[i] * (float) Math.cos(a), up[i], mz + at[i] * (float) Math.sin(a), 1.35f - 0.15f * i, BARK);
            }
        }
        // Candles for those who came back; some have burned down.
        for (int k = 0; k < 40; k++) {
            double a = Math.PI / 2 + (k - 19.5) * 0.121;
            double d = 11.9 + (hash(k, 4, 4) % 10) / 10.0;
            int x = (int) Math.floor(mx + d * Math.cos(a));
            int z = (int) Math.floor(mz + d * Math.sin(a));
            int h = hash(k, 5, 5) % 4;
            if (hash(k, 6, 6) < 700 && m.at(x, 0, z) == AIR.id()) {
                m.box(x, 0, z, x, h, z, CANVAS);
                m.set(x, h + 1, z, hash(k, 7, 7) < 800 ? LAMP : SHALE);
            }
        }
        m.flames.add(new Model.Burning(Flame.KEPT, (int) mx - 13, 0, (int) mz - 13, (int) mx + 13, 5, (int) mz + 13, mx, 9, mz - 3.5f));
        // The boots of those who didn't, along the wall on the way in.
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 1; k++) {
                int x = cx + side * (12 + k * 4) + (side < 0 ? 0 : 1);
                if (side > 0 && k > 0) {
                    continue; // a board hangs there, and there is the arch to get through
                }
                for (int foot = 0; foot < 2; foot++) {
                    m.box(x + foot * 2 - 1, 0, z1 - 4, x + foot * 2 - 1, 0, z1 - 3, k % 2 == 0 ? BARK : IRON);
                    m.box(x + foot * 2 - 1, 1, z1 - 3, x + foot * 2 - 1, 2, z1 - 3, k % 2 == 0 ? BARK : IRON);
                }
            }
            int x = cx + side * 11;
            m.box(x - 1, 8, z1 - 2, x + 1, 22, z1 - 2, (a, y, z) -> y == 22 ? TIMBER : y < 10 && a != x ? null : CLOTH);
        }
    }

    /** Long and low, along the wall under a board, for what is written there to be seen as well. */
    private void sideboard(Board b) {
        int x = x(b);
        int end = b.v + b.wide;
        m.box(x, 0, b.v, x + 2, 1, end, (a, y, z) -> a == x + 2 && (z - b.v) % 5 == 0 || z == b.v || z == end ? TIMBER : y == 0 && a == x + 2 ? null : PLANK);
        m.box(x, 2, b.v, x + 3, 2, end, (a, y, z) -> a == x + 3 || z == b.v || z == end ? TIMBER : PLANK);
    }

    private static int x(Board b) {
        return b.u + 1;
    }

    private void pinboard(Board b) {
        boolean flat = b.side == 0 || b.side == 3;
        int in = b.side == 0 ? 1 : b.side == 1 ? 1 : -1;
        Paint wood = (x, y, z) -> {
            int along = flat ? x - b.u : z - b.v;
            return along == 0 || along == b.wide || y == b.y || y == b.y + b.high ? TIMBER : BARK;
        };
        if (flat) {
            m.box(b.u, b.y, b.v + in, b.u + b.wide, b.y + b.high, b.v + in, wood);
        } else {
            m.box(b.u + in, b.y, b.v, b.u + in, b.y + b.high, b.v + b.wide, wood);
        }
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
            m.burn(Flame.POST, cx + side * 12 - 1, 12, 1, cx + side * 12 + 1, 14, 3);
        }
        // Inside: columns, clerks' desks, the seat at the far end under its hangings.
        for (int z = front + 14; z < hallBack - 24; z += 18) {
            for (int side = -1; side <= 1; side += 2) {
                m.round(cx + side * 30, z, 3, 0, 36, 0, (x, y, c) -> y < 2 || y > 33 ? GOLD : MARBLE);
                int x = cx + side * 42;
                m.box(x - 5, 0, z + 6, x + 5, 4, z + 10, (a, y, c) -> y == 4 ? PLANK : boards(a, y, c));
                m.box(x - 3, 5, z + 7, x + 1, 5, z + 9, CANVAS);
                m.set(x + 4, 5, z + 8, LAMP);
                m.burn(Flame.CANDLE, x + 4, 5, z + 8, x + 4, 5, z + 8);
                m.store(Store.TABLE, x - 5, 0, z + 6, x + 5, 4, z + 10);
                lamp(cx + side * 16, 35, z);
            }
        }
        // Where what is sold is packed.
        m.box(cx + 14, 0, 53, cx + 26, 3, 56, (x, y, z) -> y == 3 ? PLANK : y == 2 || (x - cx - 14) % 11 < 2 && z != 54 && z != 55 ? TIMBER : null);
        for (int k = 0; k < 4; k++) {
            m.box(cx - 24 + k * 3, k, hallBack - 22 + k * 3, cx + 24 - k * 3, k, hallBack - 3, k == 3 ? CLOTH : MARBLE);
        }
        // The seat, with arms to lean on, and a back that is only a frame: he goes on behind it (life/Leader is what sits there).
        m.box(cx - 6, 4, hallBack - 11, cx + 6, SEAT - 1, hallBack - 4, GOLD);
        for (int side = -1; side <= 1; side += 2) {
            m.box(cx + side * 7, 4, hallBack - 11, cx + side * 7, SEAT + 2, hallBack - 4, (x, y, z) -> y == SEAT + 2 || z == hallBack - 11 || z == hallBack - 4 || y < SEAT ? GOLD : null);
            m.box(cx + side * 8, 4, hallBack - 4, cx + side * 8, 27, hallBack - 4, GOLD);
            m.box(cx + side * 8, 28, hallBack - 4, cx + side * 8, 29, hallBack - 4, CRYSTAL);
        }
        m.box(cx - 7, 24, hallBack - 4, cx + 7, 26, hallBack - 4, (x, y, z) -> y == 26 - Math.abs(x - cx) / 4 || y == 25 - Math.abs(x - cx) / 4 ? GOLD : null);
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
            m.store(Store.HOARD, hx - size / 2, 0, hz - size / 2, hx + size / 2, size / 2, hz + size / 2);
        }
        additions(cx, hallBack);
        himself(cx, hallBack);
    }

    /** How high the leader's seat is over the floor of the hall, and how far back its middle, in quarter blocks. */
    public static final int SEAT = 8;
    public static final int THRONE = 92;
    /** How far the middle of the locked door to what is behind the seat is from the middle of the hall, in quarter blocks. */
    public static final int BACK_DOOR = 34;

    /**
     * What there is of the leader behind the curtain: a body that goes through the wall and fills most of what was added for it, and the
     * roots that have come out of it, through the floor and the walls. On the side of the way through there is room left to walk along it.
     */
    private void himself(int cx, int z0) {
        int y0 = rise;
        float[][] lumps = {
                {cx - 14, y0 + 13, z0 + 46, 34, 27, 31}, {cx - 20, y0 + 10, z0 + 80, 27, 22, 22}, {cx - 2, y0 + 24, z0 + 30, 19, 17, 19}, {cx - 30, y0 + 24, z0 + 60, 17, 18, 21},
                {cx + 4, y0 + 8, z0 + 66, 19, 15, 17}, {cx - 26, y0 + 8, z0 + 24, 20, 15, 16}, {cx - 6, y0 + 34, z0 + 52, 13, 12, 13}};
        float toY = y0 + 18;
        // Through the wall behind the seat, as thick as the opening his cloth hangs over.
        int from = z0 - 3;
        Skin skin = (x, y, z) -> {
            float t = Math.clamp((z - from) / 26f, 0, 1);
            float mx = cx - 4 * t;
            float my = 15 + (toY - 15) * t;
            float d = z < from ? 9 : (float) Math.hypot(x - mx, y - my) - (7.5f + 9 * t);
            if (z > from + 26) {
                d = 9;
            }
            for (float[] l : lumps) {
                float a = (x - l[0]) / l[3];
                float b = (y - l[1]) / l[4];
                float c = (z - l[2]) / l[5];
                d = Math.min(d, ((float) Math.sqrt(a * a + b * b + c * c) - 1) * Math.min(l[4], l[5]));
            }
            // Folds, and what he swallowed pushing out from inside.
            return z < z0 + 2 ? d : d + 1.6f * (float) Math.sin(x * 0.21 + Math.sin(z * 0.13) * 2) * (float) Math.sin(y * 0.24 + z * 0.09);
        };
        m.box(8, 0, from, r - 8, y0 + 56, b - 8, (x, y, z) -> {
            if (y < y0 && z > z0 || z > z0 + 8 && m.at(x, y, z) != AIR.id() || skin.at(x, y, z) > 0) {
                return null; // no further than the walls let him
            }
            double vein = Math.sin(x * 0.19 + Math.sin(y * 0.23) * 1.7 + z * 0.07) + Math.sin(z * 0.17 + Math.sin(x * 0.11) * 2.1);
            int h = hash(x / 6, y / 5, z / 6);
            return Math.abs(vein) < 0.14 ? BRUISE : h < 40 ? SHELL : h < 62 && y > y0 + 20 ? BARK : h > 985 ? GOLD : h > 930 ? BRUISE : FLESH;
        });
        // His eyes on that side, and over the way in, each where the skin is.
        float[][] looks = {{cx + 40, y0 + 13, z0 + 40}, {cx + 34, y0 + 22, z0 + 14}, {cx + 44, y0 + 24, z0 + 62}, {cx + 44, y0 + 10, z0 + 74}, {cx + 20, y0 + 44, z0 + 40}, {cx + 30, y0 + 20, z0 + 92}};
        for (int k = 0; k < looks.length; k++) {
            float[] l = lumps[new int[]{0, 2, 0, 4, 6, 1}[k]];
            float d = 1;
            float[] p = looks[k];
            while (d > 0.2f && skin.at(l[0] + (p[0] - l[0]) * d, l[1] + (p[1] - l[1]) * d, l[2] + (p[2] - l[2]) * d) > 0) {
                d -= 0.01f;
            }
            int x = Math.round(l[0] + (p[0] - l[0]) * d);
            int y = Math.round(l[1] + (p[1] - l[1]) * d);
            int z = Math.round(l[2] + (p[2] - l[2]) * d);
            m.store(Store.EYE, x - 1, y - 1, z - 1, x + 1, y + 1, z + 1);
        }
        // The cloth he keeps round him, back through the wall, and the curtain it goes under.
        m.box(cx - 20, 4, z0 - 4, cx + 20, 37, z0 - 3, (x, y, z) -> {
            int fold = Math.floorMod(x - cx, 5);
            boolean front = fold < 2;
            double hole = Math.hypot((x - cx) / 1.05, Math.min(0, 19 - y) + Math.max(0, 9 - y));
            return Math.abs(x - cx) < 8 && y < 24 && hole < 8 ? null : y >= 36 ? GOLD : z == z0 - 4 != front ? null : y < 6 ? GOLD : CLOTH;
        });
        m.box(cx - 9, SEAT, z0 - 5, cx + 9, 26, z0 - 3, (x, y, z) -> {
            double d = Math.hypot(x - cx, y - 15);
            return d < 7.6 || d > 9 || y < SEAT ? null : CLOTH;
        });
        // Roots: over the floor from under him, down through it, and out of the foot of the walls.
        for (int k = 0; k < 11; k++) {
            float a = k * 0.571f + 0.3f;
            float x = cx - 14 + 30 * (float) Math.cos(a);
            float z = z0 + 48 + 36 * (float) Math.sin(a);
            if (z < z0 + 8 || x > cx + 14) {
                continue; // that side is the way along him
            }
            root(x, y0 + 5, z, a, k, y0);
        }
        for (int side = -1; side <= 1; side += 2) {
            int wall = side < 0 ? 5 : r - 5;
            for (int k = 0; k < 4; k++) {
                float z = 30 + k * 17 + hash(k, side, 6) % 7;
                float y = 7 + hash(k, side, 7) % 9;
                float to = z + (hash(k, side, 8) % 2 == 0 ? 9 : -9);
                m.beam(wall + side * -1, y, z, wall + side, y - 2, z, 1.5f, STEM);
                m.beam(wall + side, y - 2, z, wall + side, y * 0.45f, (z + to) / 2 + 1, 1.3f, STEM);
                m.beam(wall + side, y * 0.45f, (z + to) / 2 + 1, wall + side * 2, -3, to, 1.1f, STEM);
            }
        }
    }

    /** How far a point is outside something. */
    private interface Skin {
        float at(float x, float y, float z);
    }

    private void root(float x, float y, float z, float a, int k, int floor) {
        float thick = 2.1f;
        for (int n = 0; n < 4; n++) {
            float turn = a + (hash(k, n, 9) % 100 - 50) * 0.012f;
            float nx = x + 6 * (float) Math.cos(turn);
            float nz = z + 6 * (float) Math.sin(turn);
            float ny = Math.max(floor - (n == 3 ? 2 : 0), y - 2.4f);
            m.beam(x, y, z, nx, ny, nz, thick, STEM);
            x = nx;
            y = ny;
            z = nz;
            thick -= 0.35f;
        }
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
        // The way through from the hall, up steps if the hill is, and shut off: walls all round it as far as the brick, and a locked door.
        for (int k = 0; k < 3; k++) {
            m.box(cx + 47, y0 + 17, z0 + 16 + k * 28, cx + 49, y0 + 19, z0 + 18 + k * 28, LAMP);
            m.burn(Flame.KEPT, cx + 47, y0 + 17, z0 + 16 + k * 28, cx + 49, y0 + 19, z0 + 18 + k * 28);
            m.box(cx + 47, y0 + 20, z0 + 16 + k * 28, cx + 60, y0 + 20, z0 + 17 + k * 28, IRON);
        }
        int wall = z0 - 2;
        m.box(cx + 28, y0, z0 + 1, cx + 40, y0 + 13, z0 + 7, this::stone);
        m.box(cx + 30, y0, z0 + 1, cx + 38, y0 + 11, z0 + 12, AIR);
        m.box(cx + 30, y0, wall - 1, cx + 38, y0 + 11, wall - 1, AIR);
        m.box(cx + BACK_DOOR - 3, y0, wall, cx + BACK_DOOR + 3, y0 + 10, wall, IRON);
        m.box(cx + BACK_DOOR - 2, y0, wall, cx + BACK_DOOR + 2, y0 + 9, z0, AIR);
        m.doors.add(new int[]{cx + BACK_DOOR, wall, y0, 1});
        for (int k = 0; k <= y0; k++) {
            m.box(cx + 30, 0, wall - 1 - y0 + k, cx + 38, k - 1, wall - 1 - y0 + k, (x, y, z) -> MARBLE);
        }
    }
}
