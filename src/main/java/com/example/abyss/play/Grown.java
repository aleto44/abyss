package com.example.abyss.play;

import com.example.abyss.art.Being;
import com.example.abyss.art.Bolt;
import com.example.abyss.art.Echo;
import com.example.abyss.art.Field;
import com.example.abyss.art.Rain;
import com.example.abyss.art.Silk;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Belongings;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Beast;
import com.example.abyss.life.Boulder;
import com.example.abyss.life.Effort;
import com.example.abyss.life.Extras;
import com.example.abyss.life.Husk;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Stance;
import com.example.abyss.life.Swing;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.power.Slice;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the augments do that have grown into the player ({@code docs/game/artifacts.md}). What moves them is done in {@link com.example.abyss.entity.Player} by what is set
 * here in {@link Gifts}. Those that need a key share one: which of them it is goes by what is there to do, and else by which they chose with the wheel while the key was down.
 */
public final class Grown {

    /** Those that wait for the key, in the order the wheel goes through them. */
    private static final Kind[] KEYED = {Kind.SPINNERET, Kind.BOULDER, Kind.BELL_THROAT, Kind.MOULT, Kind.SMALL_WEATHER, Kind.MENDING_HANDS};

    /** How long they have to run before they can go head first into something, and how long that takes them on. */
    private static final float RUN_UP = 0.45f;
    /** Seconds they scrape at the ground first who begin a charge from where they stand. */
    private static final float PAWS = 0.75f;
    /** How long a breath they have to draw for as loud a call as there is, and how soon they can call again. */
    private static final float DRAWS = 0.7f;
    private static final float CALLS_AGAIN = 1.4f;
    /** How long a new skin takes, just grown in and grown in altogether; and how long nothing knows where they are, once they are out of the old one. */
    static final float SKIN_YOUNG = 360;
    static final float SKIN_OLD = 150;
    private static final float SLIPS = 6;
    /** How long a strike of the tail takes, when in it the point is there, and how long until the next. */
    private static final float STRIKES = 0.6f;
    private static final float LANDS = 0.24f;
    private static final float STRIKES_AGAIN = 0.7f;
    /** From which speed in the air on it charges a storm vein, in blocks a second; and how many blocks beyond that charge it altogether. */
    private static final float CHARGES_FROM = 6;
    private static final float CHARGES = 95;
    /** How long the key is held before it rains: let go sooner, it is only mist. */
    private static final float HOLDS_RAIN = 0.25f;
    /** Blocks a second a boulder has to go to hurt whoever is in its way, and to break what it falls on. */
    private static final float RUNS_OVER = 3.2f;
    private static final float BREAKS_ROCK = 24;

    private final Play play;
    private final Extras.Doing doing = new Extras.Doing();
    private final float[] blade = new float[Swing.SIZE];
    private final Affine facing = new Affine();
    private double t;

    // The key.
    private boolean key;
    private boolean turnedWheel;
    /** What the key is doing just now, or null. */
    private Kind does;
    private Kind said;

    private Silk silk;
    /** Their own rain, while they want it; and for how long the key has been down for it. */
    private Rain rain;
    private float clouds;
    private double[] held;
    private float breath = -1;
    private float calls;
    private float closed;
    private float ran;
    private boolean rammed;
    private final Map<Object, Double> met = new IdentityHashMap<>();
    /** Seconds until there is a new skin to step out of, and for how long nothing knows them. */
    private float skin;
    private float slips;
    private Skin last;
    /** How charged they are, 0 to 1. */
    float charge;
    private float crackles;
    private float strikes = -1;
    private float strikesAgain;
    private boolean struck;
    private Being whom;
    private final float[] feels = new float[3];
    private Object nearest;
    private float folds;
    private float bared;
    private float whistles = 6;
    private int ticks;

    Grown(Play play) {
        this.play = play;
    }

    private float grown(Kind k) {
        return play.own.growth(k, play.air.age());
    }

    private Ground ground() {
        return play.arts.ground;
    }

    // ------------------------------------------------------------------ how they are seen

    /** How what has grown into them and moves by itself is just now, for a body that faces so and aims up so far, radians. */
    public Extras.Doing doing(float seconds, float yaw, float pitch, float alpha) {
        doing.seconds = seconds;
        doing.holds[0] = hands() ? play.arts.handy.elsewhere(play.own.spare[0], doing.holds[0]) : null;
        doing.holds[1] = hands() ? play.arts.handy.elsewhere(play.own.spare[1], doing.holds[1]) : null;
        doing.little = driver() ? play.own.little : null;
        doing.clings = clings;
        doing.charge = charge;
        doing.coils = play.player.gifts.coil;
        System.arraycopy(feels, 0, doing.feels, 0, 3);
        blades(yaw, pitch, alpha);
        if (strikes >= 0) {
            doing.sting = Math.min(1, strikes / STRIKES);
        } else {
            doing.sting = -1;
        }
        return doing;
    }

    /** The same for whoever sees them from outside. */
    void shows(Stance stance, float seconds, float alpha) {
        stance.extras = doing(seconds, (float) Math.toRadians(play.player.aimYaw()), (float) Math.toRadians(play.player.aimPitch()), alpha);
        Gifts g = play.player.gifts;
        stance.low = Math.max(stance.low, 0.8f * g.coil);
        if (g.rams > 0) {
            stance.nod = 0.75f;
        }
        if (breath > 0) {
            stance.nod = -0.35f * Math.min(1, breath / DRAWS); // the head goes back for it
        }
    }

    /** A blow of theirs is one with the blades: they are out for that, and point where a sword would. */
    private void blades(float yaw, float pitch, float alpha) {
        Swing s = play.blade.swing();
        boolean fights = s.on() && s.with() == Weapon.MANTIS;
        doing.blades[0] = doing.blades[1] = folds;
        facing.stand(0, 0, 0, yaw, 1).pitch(-pitch);
        for (int k = 0; k < 2; k++) {
            // At rest, once out, they stand up before them, a little apart.
            float left = k == 0 ? 0.25f : -0.25f;
            aims(doing.points[k], left, 0.75f, 0.65f, 0);
        }
        if (fights) {
            s.pose(alpha, blade);
            aims(doing.points[s.leftly() ? 0 : 1], blade[Swing.BLADE], blade[Swing.BLADE + 1], blade[Swing.BLADE + 2], 1 - blade[Swing.SHARE]);
        }
    }

    /** The way (left, up, ahead) of where they face, as the world has it; {@code keeps} so much of what was there. */
    private void aims(float[] out, float left, float up, float on, float keeps) {
        float x = facing.ax * left + facing.bx * up + facing.cx * on;
        float y = facing.ay * left + facing.by * up + facing.cy * on;
        float z = facing.az * left + facing.bz * up + facing.cz * on;
        x += (out[0] - x) * keeps;
        y += (out[1] - y) * keeps;
        z += (out[2] - z) * keeps;
        float n = Math.max(1e-4f, (float) Math.sqrt(x * x + y * y + z * z));
        out[0] = x / n;
        out[1] = y / n;
        out[2] = z / n;
    }

    /** They are a boulder: shows that instead of them, seen from (x, y, z) off their feet. False while there is still somebody to be seen. */
    boolean boulder(Stage stage, float x, float y, float z, boolean outside, float open) {
        if (closed < 0.55f || !Boulder.ready()) {
            return false;
        }
        Player p = play.player;
        double fast = Math.hypot(p.vx, p.vz);
        if (fast > 0.6) {
            rolls = (float) Math.atan2(p.vz, p.vx);
        }
        // Through their own eyes it is what they see of themselves, looking down.
        Boulder.show(stage, x, outside ? y : y - 0.26f, z, rolls, p.gifts.turned, (closed - 0.55f) / 0.45f, open);
        return true;
    }

    private float rolls;
    /** How far the spare hands are up at an edge, 0 to 1. */
    private float clings;

    /** How far they have turned to stone, 0 to 1. */
    public float closed() {
        return closed;
    }

    /** How full what they hold a key for is, as {@link Arts#ring}; null for nothing. */
    float[] ring() {
        Gifts g = play.player.gifts;
        if (g.coil > 0.18f) {
            return new float[]{g.coil, -1};
        }
        if (breath > 0.05f) {
            return new float[]{Math.min(1, breath / DRAWS), -1};
        }
        return null;
    }

    // ------------------------------------------------------------------ what others ask

    /** Whether they have hands to spare that are big enough to hold something. */
    boolean hands() {
        return grown(Kind.SPARE_HANDS) >= Belongings.SPARES;
    }

    /** Whether somebody small sits on their shoulder with arms of its own. */
    boolean driver() {
        return hands() && grown(Kind.PASSENGER) >= Belongings.SPARES;
    }

    /** Whether they are stone: nothing hurts them, and they do nothing. */
    boolean stone() {
        return play.player.gifts.stone;
    }

    /** Whether what hunted them has lost them: it is at their skin. */
    boolean slipped() {
        return slips > 0;
    }

    /** Where the skin stands that people take for them, or null: as long as they have lost whoever was in it. */
    double[] stead() {
        return slips > 0 && last != null && last.stands() ? last.at() : null;
    }

    /** Somebody has gone for the skin, and it is empty. */
    void unmasked() {
        if (last != null) {
            last.tears();
        }
        slips = Math.min(slips, 0.6f);
    }

    /** What is left of a fall that they came down from so fast, in blocks a second: stone takes all of it, and springs what they could have leapt from. */
    float lands(float speed) {
        Gifts g = play.player.gifts;
        if (g.stone) {
            crashes(speed);
            return 0;
        }
        if (g.springs > 0 && speed > 5) {
            float safe = (float) Math.sqrt(2 * Body.GRAVITY * (g.springs + 2));
            Player p = play.player;
            if (speed > 13) {
                play.heard(Sound.LAND_HARD, p.x, p.y + 0.2, p.z, Math.min(1, speed / 30), 0.8f);
                play.startles(p.x, p.y, p.z, 14);
                dust(p.x, p.y, p.z, 8, 1.4f);
                play.learn(Kind.SPRING_SHINS);
            }
            return speed <= safe ? 0 : (float) Math.sqrt(speed * speed - safe * safe);
        }
        return speed;
    }

    /** Something came at them that would have hurt: stone rings, and that is all. */
    void rings(double fromX, double fromZ, boolean heavy) {
        Player p = play.player;
        double d = Math.max(0.1, Math.hypot(fromX - p.x, fromZ - p.z));
        double x = p.x + (fromX - p.x) / d * 0.5;
        double z = p.z + (fromZ - p.z) / d * 0.5;
        play.heard(heavy ? Sound.ROCK_SPLITS : Sound.ROCK_HIT, x, p.y + 0.6, z, heavy ? 0.6f : 0.8f, 0.9f);
        play.powers.dusts(x, p.y + 0.7, z, VoxelType.STONE, heavy ? 10 : 4, 1.6f);
        play.learn(Kind.BOULDER);
    }

    // ------------------------------------------------------------------ the key

    /** Those of theirs that wait for the key. */
    private List<Kind> keyed() {
        List<Kind> out = new ArrayList<>();
        for (Kind k : KEYED) {
            if (play.own.wears(k)) {
                out.add(k);
            }
        }
        return out;
    }

    /** The wheel goes to another while the key is down. Whether there is another. */
    public boolean wheel(int step) {
        if (!key) {
            return false;
        }
        List<Kind> all = keyed();
        if (all.size() < 2) {
            return false;
        }
        if (does == Kind.SMALL_WEATHER && rain == null) {
            does = null; // they only wanted the wheel
        }
        lets();
        turnedWheel = true;
        Kind now = chosen(all);
        play.own.gift = all.get(Math.floorMod(all.indexOf(now) + step, all.size()));
        said = play.own.gift;
        play.say(said.name(play.own.knows(said)));
        return true;
    }

    private Kind chosen(List<Kind> all) {
        return all.contains(play.own.gift) ? play.own.gift : all.isEmpty() ? null : all.getFirst();
    }

    /** The key goes down, or up. */
    public void key(boolean down) {
        if (down == key) {
            return;
        }
        key = down;
        if (!down) {
            lets();
            turnedWheel = false;
        }
    }

    boolean keyDown() {
        return key;
    }

    /** What the key would do as things are: what there is to do comes before what they chose. */
    Kind which(double x, double y, double z, float dx, float dy, float dz) {
        Player p = play.player;
        boolean thin = play.own.wears(Kind.SWARM) && ground().free(x, y, z, new float[]{dx, dy, dz}, 2.6) < 2.5;
        if (play.own.wears(Kind.RAM_BROW) && p.onGround && p.running && ran >= RUN_UP) {
            return Kind.RAM_BROW;
        }
        if (thin && play.streams(x, y, z, dx, dy, dz, true)) {
            return Kind.SWARM;
        }
        List<Kind> all = keyed();
        if (all.isEmpty()) {
            return play.own.wears(Kind.RAM_BROW) ? Kind.RAM_BROW : thin || play.own.wears(Kind.SWARM) ? Kind.SWARM : null;
        }
        boolean chose = all.contains(play.own.gift);
        if (!chose && !p.onGround && p.submerged < 0.25f && all.contains(Kind.SPINNERET)) {
            return Kind.SPINNERET;
        }
        if (!chose && p.onGround && all.contains(Kind.MENDING_HANDS) && play.own.injuries.any() && Math.hypot(p.vx, p.vz) < 0.4) {
            return Kind.MENDING_HANDS;
        }
        return chosen(all);
    }

    /** The key went down, and they look along (dx, dy, dz) from their eyes. */
    void press(double x, double y, double z, float dx, float dy, float dz) {
        key = true;
        turnedWheel = false;
        lets();
        Kind k = which(x, y, z, dx, dy, dz);
        if (k == null) {
            return;
        }
        if (k != said && keyed().size() > 1 && k != Kind.SWARM && k != Kind.RAM_BROW) {
            said = k;
            play.say(k.name(play.own.knows(k)));
        }
        does = k;
        Player p = play.player;
        switch (k) {
            case RAM_BROW -> rams();
            case SWARM -> play.streams(x, y, z, dx, dy, dz, false);
            case SPINNERET -> spins(new float[]{dx, dy, dz});
            case BELL_THROAT -> {
                if (calls > 0) {
                    does = null;
                } else {
                    breath = 0;
                    play.heard(Sound.SURFACING, p.x, p.y + 1.5, p.z, 0.5f, 0.6f);
                }
            }
            case BOULDER -> {
                p.gifts.stone = true;
                rolls = (float) Math.toRadians(p.facing(1));
                met.clear();
                play.close();
                play.blade.swing().drop();
                play.heard(Sound.ROCK_SET_DOWN, p.x, p.y + 0.5, p.z, 0.6f, 1.25f);
                dust(p.x, p.y + 0.4, p.z, 6, 0.8f);
            }
            case MOULT -> moults();
            case SMALL_WEATHER -> clouds = 0; // let go at once it is mist, held it is rain
            default -> {
            }
        }
    }

    /** The key is down. */
    void holds() {
        if ((does == Kind.MENDING_HANDS || !key) && !turnedWheel) {
            play.mender.hold();
        }
    }

    /** The key is let go, or something else is at it. */
    private void lets() {
        Player p = play.player;
        if (silk != null) {
            silk.lets();
            silk = null;
        }
        p.gifts.line = false;
        held = null;
        if (breath >= 0 && does == Kind.BELL_THROAT && !turnedWheel) {
            calls(Math.min(1, breath / DRAWS));
        }
        breath = -1;
        if (rain != null) {
            rain.stops();
            rain = null;
        } else if (does == Kind.SMALL_WEATHER) {
            play.weather();
        }
        if (p.gifts.stone) {
            p.gifts.stone = false;
            play.heard(Sound.ROCK_CRUMBLES, p.x, p.y + 0.6, p.z, 0.5f, 1.5f);
            dust(p.x, p.y + 0.7, p.z, 9, 1);
        }
        does = null;
    }

    private void dust(double x, double y, double z, int many, float fast) {
        int id = play.world.getBlock((int) Math.floor(x), (int) Math.floor(y - 0.3), (int) Math.floor(z));
        VoxelType of = id > 0 && VoxelType.isSolid(id) && id != VoxelType.FINE.ordinal() ? VoxelType.byId(id) : VoxelType.STONE;
        play.powers.dusts(x, y + 0.1, z, of, many, fast);
    }

    // ------------------------------------------------------------------ a line of silk

    private void spins(float[] ray) {
        Player p = play.player;
        double far = 13 + 19 * grown(Kind.SPINNERET);
        double x = p.x;
        double y = p.y + p.eyes();
        double z = p.z;
        double at = ground().free(x, y, z, ray, far);
        if (at >= far - 0.05) {
            // Just past an edge is meant for it: the nearest thing to where they look, if there is any so close by.
            float[] near = beside(x, y, z, ray, far);
            if (near != null) {
                ray = near;
                at = ground().free(x, y, z, ray, far);
            }
        }
        p.faceAim(0.4f);
        silk = play.arts.art.add(new Silk(ground(), ground().me, ray, at, at < far - 0.05,
                (a, b, c) -> Body.overlapsSolid(play.world, a - 0.2, b - 0.2, c - 0.2, a + 0.2, b + 0.2, c + 0.2)));
        held = null;
    }

    /** The way nearest to that one, no further off it than a hand is wide at arm's length, that meets something so far off; or null. */
    private float[] beside(double x, double y, double z, float[] ray, double far) {
        double level = Math.max(1e-3, Math.hypot(ray[0], ray[2]));
        double[] side = {-ray[2] / level, 0, ray[0] / level};
        double[] up = {-ray[1] * ray[0] / level, level, -ray[1] * ray[2] / level};
        for (double off = 0.035; off < 0.15; off += 0.035) {
            for (int i = 0; i < 8; i++) {
                double c = Math.cos(i * Math.PI / 4) * off;
                double s = Math.sin(i * Math.PI / 4) * off;
                double[] d = {ray[0] + up[0] * c + side[0] * s, ray[1] + up[1] * c, ray[2] + up[2] * c + side[2] * s};
                double n = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
                float[] way = {(float) (d[0] / n), (float) (d[1] / n), (float) (d[2] / n)};
                if (ground().free(x, y, z, way, far) < far - 0.05) {
                    return way;
                }
            }
        }
        return null;
    }

    /** Further than this in no time, and they went through a door that leads elsewhere. */
    static final double ELSEWHERE = 30;

    /** Whether a line of silk is out. */
    boolean spun() {
        return silk != null;
    }

    private void silk() {
        Player p = play.player;
        Gifts g = p.gifts;
        if (silk == null) {
            return;
        }
        if (silk.gone() || !g.line && held != null) {
            silk.lets(); // what it stuck to is gone, or they are over the edge it ended at
            silk = null;
            g.line = false;
            held = null;
            return;
        }
        if (!silk.held()) {
            return;
        }
        double[] at = silk.at();
        double away = Math.sqrt(square(at[0] - p.x) + square(at[1] - p.y - Player.HEIGHT * 0.86) + square(at[2] - p.z));
        if (held != null && away > g.lineLong + ELSEWHERE) {
            silk.lets();
            return;
        }
        if (held == null) {
            g.line = true;
            // In the air it takes them at once; on the ground it hangs loose until they leave it or reel it in.
            g.lineLong = p.onGround ? away + 0.4 : Math.max(0.8, away * 0.97);
            g.lineMost = 13 + 19 * grown(Kind.SPINNERET) + 2;
            g.reels = 3.5f + 4 * grown(Kind.SPINNERET);
            play.learn(Kind.SPINNERET);
        } else if (held != at) {
            // Round a corner it is shorter by what lies beyond, and longer again when it is off it.
            double lay = Math.sqrt(square(at[0] - held[0]) + square(at[1] - held[1]) + square(at[2] - held[2]));
            double was = Math.sqrt(square(held[0] - p.x) + square(held[1] - p.y - Player.HEIGHT * 0.86) + square(held[2] - p.z));
            g.lineLong = away < was ? Math.max(0.6, g.lineLong - lay) : g.lineLong + lay;
        }
        held = at;
        g.lineX = at[0];
        g.lineY = at[1];
        g.lineZ = at[2];
        silk.hangs(g.lineLong);
    }

    private final float[] hauls = new float[3];

    /** The way their line goes from somebody whose feet are there, one long; or null. */
    float[] hauls(double x, double y, double z) {
        if (silk == null || silk.gone()) {
            return null;
        }
        double[] at = silk.at();
        double dx = at[0] - x;
        double dy = at[1] - y - Player.HEIGHT * 0.7;
        double dz = at[2] - z;
        double d = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz));
        hauls[0] = (float) (dx / d);
        hauls[1] = (float) (dy / d);
        hauls[2] = (float) (dz / d);
        return hauls;
    }

    /** Where the hand that has the line was drawn, from a camera there. */
    void wrist(double x, double y, double z, float[] hand) {
        if (silk != null && hand[3] > 0) {
            silk.from(x + hand[0], y + hand[1], z + hand[2]);
        }
    }

    private static double square(double d) {
        return d * d;
    }

    // ------------------------------------------------------------------ a call

    private void calls(float how) {
        Player p = play.player;
        float g = grown(Kind.BELL_THROAT);
        calls = CALLS_AGAIN;
        double x = p.x;
        double y = p.y + p.eyes();
        double z = p.z;
        if (p.submerged > 0.95f) {
            play.say("Bubbles.");
            play.heard(Sound.PLOP, x, y, z, 1, 0.7f);
            return;
        }
        if (play.quiet.on) {
            play.say("Your chest shakes with it. Not a sound.");
            return;
        }
        float strong = (0.35f + 0.65f * how) * (0.45f + 0.55f * g);
        play.heard(Sound.TOWN_BELL, x, y, z, 0.35f + 0.65f * strong, 0.86f - 0.24f * g);
        play.heard(Sound.OX_LOW, x, y, z, 0.6f * strong, 1.25f - 0.3f * g);
        play.startles(x, y, z, 20 + 60 * strong);
        play.arts.art.add(new Echo(ground(), ground().me, 7 + 25 * strong));
        // Whoever stands before it, close by, has it in their bones.
        float[] f = ground().me.looks();
        double far = 2.2 + 5 * strong;
        for (Being b : ground().near(x + f[0] * far * 0.5, y + f[1] * far * 0.5 - 0.5, z + f[2] * far * 0.5, far * 0.75)) {
            if (b == ground().me || b.dead() || !b.hears()) {
                continue;
            }
            double ox = b.x() - x;
            double oz = b.z() - z;
            double d = Math.max(0.4, Math.hypot(ox, oz));
            if ((ox * f[0] + oz * f[2]) / d < 0.25 && d > 1.2 || ground().free(x, y, z, way(x, y, z, b), d) < d - b.wide() - 0.3) {
                continue;
            }
            float near = (float) Math.max(0, 1 - d / (far * 1.3)) * strong;
            if (near > 0.06f) {
                boolean over = near > 0.45f;
                double push = (2 + 7 * near) / Math.max(1, b.weight() * 0.7);
                if (over || b.flies()) {
                    b.flings(ox / d * push, 1.5 + 2 * near, oz / d * push, 0.7 + 1.4 * near);
                } else {
                    reels(b, 0.5f + 1.6f * near, ox / d * push, oz / d * push);
                }
            }
        }
        if (play.town != null) {
            ground().wonders(ground().me, x, y, z, 12 + 10 * strong);
        }
        shakes(x, y, z, strong);
        play.learn(Kind.BELL_THROAT);
    }

    /** They stop in whatever they are at, and hold their ears. */
    private void reels(Being b, float seconds, double vx, double vz) {
        b.drags(vx, 0, vz);
        if (b.self() instanceof com.example.abyss.life.Person q) {
            play.town.folk.reels(q, seconds);
        } else {
            b.flings(vx * 0.4, 0, vz * 0.4, seconds);
        }
    }

    private static float[] way(double x, double y, double z, Being b) {
        double dx = b.x() - x;
        double dy = b.y() + b.tall() * 0.6 - y;
        double dz = b.z() - z;
        double d = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
        return new float[]{(float) (dx / d), (float) (dy / d), (float) (dz / d)};
    }

    /** What is loose comes down from whatever is overhead: grit, and a few stones no bigger than a fist. */
    private void shakes(double x, double y, double z, float strong) {
        for (int i = 0; i < 9; i++) {
            double a = i * 2.4 + t;
            double r = (0.6 + i * 0.65) * (0.5 + strong);
            double px = x + Math.cos(a) * r;
            double pz = z + Math.sin(a) * r;
            double up = ground().free(px, y, pz, new float[]{0, 1, 0}, 14);
            if (up < 0.1 || up >= 13.9) {
                continue;
            }
            int id = play.world.getBlock((int) Math.floor(px), (int) Math.floor(y + up + 0.2), (int) Math.floor(pz));
            VoxelType of = id > 0 && VoxelType.isSolid(id) && id != VoxelType.FINE.ordinal() ? VoxelType.byId(id) : VoxelType.STONE;
            play.powers.dusts(px, y + up - 0.1, pz, of, 4 + Math.round(6 * strong), 0.5f);
            if (strong > 0.5f && i % 3 == 0) {
                play.powers.rubble(px, y + up - 0.15, pz, of, 1 + Math.round(3 * strong), 0.4);
                play.heard(Sound.PATTER, px, y, pz, 0.8f, 1);
            }
        }
    }

    // ------------------------------------------------------------------ stone

    /** A boulder has come down on something. */
    private void crashes(float speed) {
        Player p = play.player;
        if (speed < 4) {
            return;
        }
        float how = Math.min(1, speed / 26);
        play.heard(speed > 14 ? Sound.ROCK_LANDS : Sound.HEAVY_LANDS, p.x, p.y, p.z, 0.4f + 0.6f * how, 1.05f - 0.3f * how);
        dust(p.x, p.y, p.z, 4 + Math.round(22 * how), 1 + 2 * how);
        for (Being b : ground().near(p.x, p.y - 0.2, p.z, 0.75)) {
            if (b != ground().me) {
                crushes(b, 0.5f + speed / 9, 0, -1, 0);
            }
        }
        if (speed > BREAKS_ROCK) {
            ground().breaks(ground().me, p.x, p.y - 0.25, p.z, 0.75 + 0.5 * how, new float[]{0.4f, 0.2f});
            play.heard(Sound.ROCK_SPLITS, p.x, p.y, p.z, 1, 0.8f);
        }
        if (speed > 12) {
            play.learn(Kind.BOULDER);
        }
    }

    /** It goes over whoever is there. */
    private void crushes(Being b, float more, double x, double y, double z) {
        if (b.dead() && y < 0 || met.getOrDefault(b.self(), -9.0) > t - 0.8) {
            return;
        }
        met.put(b.self(), t);
        Player p = play.player;
        float[] w = way(p.x, p.y + 0.7, p.z, b);
        // From behind itself: they may stand right against it.
        Field.Met on = ground().touch(p.x - w[0] * 0.8, p.y + 0.7 - w[1] * 0.8, p.z - w[2] * 0.8, w, 3.2, Set.of(play));
        float[] moves = {(float) x, (float) y, (float) z};
        if (on != null && on.who().self() == b.self() && !b.dead()) {
            ground().lands(ground().me, new Field.Blow(Weapon.BROW, true, false, 1, more, true), on, p.x, p.y + 0.7, p.z, w, moves);
        }
        play.heard(Sound.THUD, b.x(), b.y() + 0.5, b.z(), 0.8f, 1);
    }

    private void stone(float dt) {
        Player p = play.player;
        boolean is = p.gifts.stone;
        closed = Math.clamp(closed + (is ? dt : -dt) / 0.22f, 0, 1);
        if (!is) {
            return;
        }
        double fast = Math.hypot(p.vx, p.vz);
        if (fast < RUNS_OVER) {
            return;
        }
        double dx = p.vx / fast;
        double dz = p.vz / fast;
        if (p.onGround && ticks % 8 == 0) {
            play.heard(Sound.ROCK_PLUNGES, p.x, p.y, p.z, (float) Math.min(0.6, fast * 0.035), 1.5f);
            dust(p.x, p.y, p.z, 2, 0.8f);
        }
        for (Being b : ground().near(p.x + dx * 0.35, p.y + 0.6, p.z + dz * 0.35, 0.7)) {
            if (b == ground().me || b.dead()) {
                continue;
            }
            if (met.getOrDefault(b.self(), -9.0) <= t - 0.8) {
                crushes(b, (float) (0.35 + fast / 11), dx, 0, dz);
                double k = 1 / Math.max(0.6, b.weight());
                b.flings(dx * fast * 0.9 * k, 2.5, dz * fast * 0.9 * k, 1.2);
                double loses = Math.min(0.7, 0.08 * b.weight());
                p.vx *= (float) (1 - loses);
                p.vz *= (float) (1 - loses);
                play.learn(Kind.BOULDER);
            }
        }
    }

    // ------------------------------------------------------------------ head first

    private void rams() {
        Player p = play.player;
        lands = !p.onGround;
        if (lands) {
            return;
        }
        if (!p.running || ran < RUN_UP) {
            paws = 0; // from where they stand it takes a moment longer
            play.heard(Sound.OX_SNORT, p.x, p.y + 1.4, p.z, 0.45f, 1.2f);
            return;
        }
        charges((float) Math.atan2(p.vz, p.vx));
    }

    /** The key went down in the air: they go as soon as there is ground under them, if it is still held. */
    private boolean lands;

    /** For how long they have scraped at the ground with a foot, their head down, before they go; or below 0. */
    private float paws = -1;
    private int raked;

    private void paws(float dt) {
        lands &= key && does == Kind.RAM_BROW && !play.down();
        if (lands && play.player.onGround) {
            rams();
        }
        if (paws < 0) {
            return;
        }
        Player p = play.player;
        if (!key || !p.onGround || does != Kind.RAM_BROW || play.down()) {
            lands = key && does == Kind.RAM_BROW && !play.down(); // they jumped meanwhile
            if (!lands && !play.down()) {
                play.say("Hold it until you go, or take a run-up.");
            }
            paws = -1;
            return;
        }
        play.arts.effort.keeps(Effort.Does.PAWS);
        p.faceAim(0.3f);
        paws += dt;
        int n = (int) (paws / 0.34f);
        if (n != raked && paws % 0.34f > 0.08f) {
            raked = n;
            double yaw = Math.toRadians(p.facing(1));
            play.heard(Sound.DIG_LEAVES, p.x, p.y, p.z, 0.7f, 0.7f);
            play.powers.dusts(p.x - Math.cos(yaw) * 0.35, p.y + 0.1, p.z - Math.sin(yaw) * 0.35, play.arts.under(), 7, 1.6f);
        }
        if (paws >= PAWS) {
            paws = -1;
            double yaw = Math.toRadians(p.aimYaw());
            p.vx = (float) Math.cos(yaw) * 5;
            p.vz = (float) Math.sin(yaw) * 5;
            charges((float) yaw);
        }
    }

    private void charges(float way) {
        Player p = play.player;
        Gifts g = p.gifts;
        raked = -1;
        g.rams = 0.5f + 0.4f * grown(Kind.RAM_BROW);
        g.ramX = (float) Math.cos(way);
        g.ramZ = (float) Math.sin(way);
        rammed = false;
        met.clear();
        play.body.spends(0.8f);
        play.heard(Sound.OX_SNORT, p.x, p.y + 1.4, p.z, 0.7f, 1.35f);
    }

    /** What they ran into has thrown them back. */
    private void reels() {
        play.arts.effort.begins(Effort.Does.STUNNED);
        play.arts.kicks(6);
    }

    private void ram() {
        Player p = play.player;
        Gifts g = p.gifts;
        if (g.rams <= 0) {
            return;
        }
        play.arts.effort.keeps(Effort.Does.RAMS);
        float own = grown(Kind.RAM_BROW);
        float[] f = {g.ramX, 0, g.ramZ};
        if (p.onGround && ticks % 4 == 0) {
            play.powers.dusts(p.x, p.y + 0.1, p.z, play.arts.under(), 2, 1);
        }
        if (p.onGround && ticks % 9 == 0) {
            play.heard(Sound.OX_STEP, p.x, p.y, p.z, 0.7f, 1.3f);
        }
        for (Being b : ground().near(p.x + f[0] * 0.6, p.y + 1, p.z + f[2] * 0.6, 0.45)) {
            if (b == ground().me || b.dead() || met.containsKey(b.self())) {
                continue;
            }
            met.put(b.self(), t);
            float[] w = way(p.x, p.y + p.eyes() - 0.37, p.z, b);
            Field.Met on = ground().touch(p.x, p.y + p.eyes() - 0.37, p.z, w, 1.9, Set.of(play));
            if (on != null && on.who().self() == b.self()) {
                ground().lands(ground().me, new Field.Blow(Weapon.BROW, true, false, 1, 0.55f + 0.75f * own, false), on, p.x, p.y + p.eyes() - 0.37, p.z, w, f);
            }
            double k = Math.min(1.4, 1 / Math.max(0.5, b.weight()));
            b.flings(f[0] * (7 + 7 * own) * k, 3 + 1.5 * own, f[2] * (7 + 7 * own) * k, 0.8 + own);
            play.heard(Sound.HEAVY_LANDS, b.x(), b.y() + 1, b.z(), 1, 1.2f);
            play.startles(p.x, p.y, p.z, 18);
            play.learn(Kind.RAM_BROW);
            double stops = Math.min(1, 0.22 * b.weight());
            p.vx *= (float) (1 - stops);
            p.vz *= (float) (1 - stops);
            if (stops > 0.8) {
                g.rams = 0;
                reels();
                p.vx = -f[0] * 2;
                p.vz = -f[2] * 2;
            }
        }
        double free = Math.min(ground().free(p.x, p.y + p.eyes() - 0.17, p.z, f, 1.4), ground().free(p.x, p.y + p.eyes() - 0.52, p.z, f, 1.4));
        if (free < Player.HALF_WIDTH + 0.38 && g.rams > 0) {
            double x = p.x + f[0] * (free + 0.45);
            double z = p.z + f[2] * (free + 0.45);
            boolean through = own > 0.8f && !rammed;
            play.heard(through ? Sound.ROCK_SPLITS : Sound.HEAVY_LANDS, x, p.y + 1.2, z, 1, through ? 0.9f : 1);
            play.startles(x, p.y, z, 26);
            rammed = true;
            int gone = 0;
            if (through) {
                gone = through(p.x, p.y, p.z, f, free);
                play.learn(Kind.RAM_BROW);
            }
            if (gone == 0) {
                // It holds. So does the skull.
                g.rams = 0;
                reels();
                p.vx = -f[0] * 3.2f;
                p.vz = -f[2] * 3.2f;
                p.vy = Math.max(p.vy, 1.6f);
                play.powers.dusts(p.x + f[0] * (free - 0.05), p.y + p.eyes() - 0.27, p.z + f[2] * (free - 0.05), VoxelType.STONE, 8, 1.5f);
            } else {
                p.vx = f[0] * 7;
                p.vz = f[2] * 7;
            }
        }
    }

    /** A hole as wide and as high as they are, ragged round its edge, and a good block deep. How many cubes of it there were. */
    int through(double atX, double atY, double atZ, float[] f, double free) {
        double far = free + 1.35;
        double x = atX + f[0] * (free + 0.6);
        double z = atZ + f[2] * (free + 0.6);
        Slice.Done d = play.powers.slice().cut(x - 1.7, atY, z - 1.7, x + 1.7, atY + 2.3, z + 1.7, (px, py, pz) -> {
            double on = (px - atX) * f[0] + (pz - atZ) * f[2];
            double off = Math.abs((pz - atZ) * f[0] - (px - atX) * f[2]);
            double up = py - atY;
            double rough = 0.32 * Sculpt.hash((int) Math.floor(px * 2.7), (int) Math.floor(py * 2.7), (int) Math.floor(pz * 2.7));
            return on > 0 && on < far + rough && up > 0.02 && up < 1.92 + rough && off < 0.46 + rough - Math.max(0, up - 1.7) * 0.4;
        }, new float[]{f[0], f[2]});
        if (d.any()) {
            play.powers.dusts(x, atY + 1, z, d.of(), Math.min(34, 8 + d.cubes() / 6), 2.4f);
            play.powers.rubble(x + f[0] * 0.9, atY + 0.9, z + f[2] * 0.9, d.of(), Math.min(22, 2 + d.cubes() / 10), 0.7);
            for (int i = 0; i < 4; i++) {
                play.broke((int) Math.floor(x + ((i & 1) - 0.5) * 0.9), (int) Math.floor(atY + (i >> 1) + 0.3), (int) Math.floor(z + ((i & 1) - 0.5) * 0.9));
            }
        }
        return d.cubes();
    }

    // ------------------------------------------------------------------ a skin left behind

    private void moults() {
        does = null;
        Player p = play.player;
        if (skin > 0) {
            float all = SKIN_YOUNG + (SKIN_OLD - SKIN_YOUNG) * grown(Kind.MOULT);
            play.say(skin > all * 0.5f ? "The new skin is thin and sore yet." : "Not long now: the skin begins to itch.");
            return;
        }
        if (last != null) {
            last.tears();
        }
        Map<Kind, Float> all = new EnumMap<>(Kind.class);
        for (Kind k : play.own.worn()) {
            all.put(k, grown(k));
        }
        float yaw = (float) Math.toRadians(p.facing(1));
        last = play.arts.art.add(new Skin(play, new Husk(all, yaw, p.stridePhase, p.strideAmount, p.low(1)), yaw));
        skin = SKIN_YOUNG + (SKIN_OLD - SKIN_YOUNG) * grown(Kind.MOULT);
        slips = SLIPS;
        // They are out of it with a wriggle, backwards or the way they steer.
        double fast = Math.hypot(p.vx, p.vz);
        if (fast < 2) {
            double a = Math.toRadians(p.facing(1)) + Math.PI;
            p.vx += (float) (Math.cos(a) * 4.5);
            p.vz += (float) (Math.sin(a) * 4.5);
        }
        // What was only in the skin goes with it: scratches, burns, what is wet. What is broken stays so.
        for (Injuries.Part q : Injuries.Part.values()) {
            if (play.own.injuries.of(q) == Injuries.State.HURT || play.own.injuries.of(q) == Injuries.State.FINE) {
                play.own.injuries.heal(q, 1);
            }
        }
        play.heard(Sound.WEAR, p.x, p.y + 1, p.z, 1, 0.8f);
        play.heard(Sound.SUCKERS, p.x, p.y + 1, p.z, 1, 0.6f);
        play.learn(Kind.MOULT);
    }

    /** A new skin is there at once: for trials. */
    void sheds() {
        skin = 0;
    }

    Skin left() {
        return last;
    }

    // ------------------------------------------------------------------ lightning

    private void storm(float dt) {
        float own = grown(Kind.STORM_VEIN);
        Player p = play.player;
        if (own <= 0) {
            charge = 0;
            return;
        }
        double fast = Math.sqrt(p.vx * p.vx + p.vy * p.vy + (double) p.vz * p.vz);
        boolean air = !p.onGround && p.submerged < 0.05f && p.gifts.way != Gifts.Way.CLIMB && p.gifts.way != Gifts.Way.CLING && p.gifts.way != Gifts.Way.HANG && !p.flying && !p.noclip && !stone();
        if (air && fast > CHARGES_FROM) {
            float was = charge;
            charge = (float) Math.min(1, charge + (fast - CHARGES_FROM) * dt / CHARGES);
            if (was < 0.99f && charge >= 0.99f) {
                play.heard(Sound.THUNDER_IN, p.x, p.y + 1, p.z, 0.5f, 1.6f);
            }
        } else if (p.onGround) {
            charge = Math.max(0, charge - dt / 75); // it creeps out through their boots
        }
        if (charge <= 0.03f) {
            return;
        }
        crackles -= dt * (0.4f + 2 * charge);
        if (crackles <= 0) {
            crackles = 0.7f + (float) Math.random();
            play.heard(Sound.KINDLE, p.x, p.y + 1.1, p.z, 0.25f + 0.5f * charge, 1.6f);
        }
        if (p.submerged > 0.3f) {
            // Water takes it all at once, and gives it to whoever is in it.
            float how = charge * (0.35f + 0.65f * own);
            charge = 0;
            double[] from = {p.x, p.y + 0.7, p.z};
            for (int i = 0; i < 5; i++) {
                double a = i * 1.26 + t;
                play.arts.art.add(new Bolt(from, new double[]{p.x + Math.cos(a) * (0.8 + 1.6 * how), p.y + 0.5, p.z + Math.sin(a) * (0.8 + 1.6 * how)}, how * 0.6f));
            }
            for (Being b : ground().near(p.x, p.y + 0.6, p.z, 1.5 + 4 * how)) {
                if (b != ground().me && !b.dead() && play.wet(b.x(), b.y() + 0.2, b.z())) {
                    hits(b, how * 0.7f);
                }
            }
            thunder(p.x, p.y + 0.6, p.z, how);
            return;
        }
        if (p.gifts.way == Gifts.Way.CLIMB) {
            touches(null, p.x, p.y + 1.9, p.z);
        }
    }

    /** They touch something, or are touched: it gets all of what they are charged with. {@code who} is null for a thing. */
    void touches(Being who, double x, double y, double z) {
        float own = grown(Kind.STORM_VEIN);
        if (own <= 0 || charge < 0.04f) {
            return;
        }
        float how = charge * (0.35f + 0.65f * own);
        charge = 0;
        play.arts.art.add(new Bolt(ground().me.hand(), new double[]{x, y, z}, how));
        if (who != null) {
            hits(who, how);
        } else {
            play.powers.dusts(x, y, z, VoxelType.STONE, 3 + Math.round(8 * how), 1.5f);
            ground().ignites(x, y, z);
        }
        thunder(x, y, z, how);
        play.learn(Kind.STORM_VEIN);
    }

    void touches(Being who) {
        touches(who, who.x(), who.y() + who.tall() * 0.6, who.z());
    }

    /** They put their hand to something: it gets what they are charged with. */
    void reaches(Aim.What what) {
        if (charge < 0.04f || what == Aim.What.PERSON) {
            return; // they only talk
        }
        double[] hand = ground().me.hand();
        float[] f = ground().me.looks();
        double free = Math.min(1.4, ground().free(play.player.x, play.player.y + play.player.eyes(), play.player.z, f, 1.6));
        double[] to = {play.player.x + f[0] * free, play.player.y + play.player.eyes() + f[1] * free, play.player.z + f[2] * free};
        touches(null, (to[0] + hand[0]) / 2, (to[1] + hand[1]) / 2, (to[2] + hand[2]) / 2);
    }

    /** Something hits them that stands there: it has it too then. */
    void touched(double fromX, double fromZ) {
        if (charge < 0.04f || grown(Kind.STORM_VEIN) <= 0) {
            return;
        }
        Being by = null;
        double least = 2.5;
        for (Being b : ground().near(fromX, play.player.y + 1, fromZ, 2.5)) {
            double d = b.distance(fromX, play.player.y + 1, fromZ);
            if (b != ground().me && !b.dead() && d < least) {
                least = d;
                by = b;
            }
        }
        if (by != null) {
            touches(by);
        }
    }

    private void thunder(double x, double y, double z, float how) {
        play.heard(how > 0.3f ? Sound.THUNDER : Sound.KINDLE, x, y, z, 0.25f + 0.75f * how, 1.7f - 0.8f * how);
        if (how > 0.15f) {
            play.startles(x, y, z, 12 + 60 * how);
        }
    }

    private void hits(Being b, float how) {
        Player p = play.player;
        double y = p.y + p.eyes() - 0.52;
        float[] w = way(p.x, y, p.z, b);
        double d = b.distance(p.x, y, p.z);
        Field.Met on = b.dead() ? null : ground().touch(p.x, y, p.z, w, d + b.wide() * 2 + 1, Set.of(play));
        if (on != null && on.who().self() == b.self()) {
            ground().lands(ground().me, new Field.Blow(Weapon.FISTS, true, false, 1, 0.3f + 7 * how, true), on, p.x, y, p.z, w, w);
        }
        if (how > 0.12f) {
            double k = 1 / Math.max(0.7, b.weight());
            b.flings(w[0] * 8 * how * k, 1.2 + 3 * how, w[2] * 8 * how * k, 0.5 + 2.4 * how);
        }
        if (how > 0.35f) {
            ground().ignites(b.x(), b.y() + b.tall() * 0.6, b.z());
        }
    }

    // ------------------------------------------------------------------ what does it by itself

    /** The tail strikes at whoever means them harm and stands behind them. */
    private void sting(float dt) {
        float own = grown(Kind.STING);
        strikesAgain -= dt;
        if (strikes >= 0) {
            float before = strikes;
            strikes += dt;
            Player p = play.player;
            if (whom != null && !struck && whom.distance(p.x, p.y + 1, p.z) > 4) {
                whom = null; // gone from there: it goes where they were
            }
            if (whom != null && !struck) {
                doing.stung[0] = (float) (whom.x() - p.x);
                doing.stung[1] = (float) (whom.y() + whom.tall() * 0.62 - p.y);
                doing.stung[2] = (float) (whom.z() - p.z);
                float n = (float) Math.hypot(doing.stung[0], doing.stung[2]);
                float skin = Math.max(0.1f, n - (float) whom.wide() * 0.8f) / Math.max(0.1f, n); // to its hide, and no further
                doing.stung[0] *= skin;
                doing.stung[2] *= skin;
            }
            if (before < STRIKES * LANDS && strikes >= STRIKES * LANDS && whom != null) {
                stings(own);
                struck = true;
            }
            if (strikes >= STRIKES) {
                strikes = -1;
                whom = null;
                strikesAgain = STRIKES_AGAIN;
            }
            return;
        }
        if (own < 0.15f || strikesAgain > 0 || stone() || play.down() || play.player.rolling() || ticks % 4 != 0) {
            return;
        }
        Player p = play.player;
        double a = Math.toRadians(p.facing(1));
        double reach = 1.35 + 1.05 * own;
        double least = reach;
        for (Being b : ground().near(p.x, p.y + 1, p.z, reach)) {
            if (b == ground().me || b.dead() || !b.means(ground().me)) {
                continue;
            }
            double ox = b.x() - p.x;
            double oz = b.z() - p.z;
            double n = Math.max(0.05, Math.hypot(ox, oz));
            double d = b.distance(p.x, p.y + 1, p.z);
            if ((ox * Math.cos(a) + oz * Math.sin(a)) / n < -0.2 && d < least && b.y() < p.y + 2.6 && b.y() + b.tall() > p.y - 0.4) {
                least = d;
                whom = b;
            }
        }
        if (whom != null) {
            strikes = 0;
            struck = false;
            play.heard(Sound.SWISH, p.x, p.y + 1.6, p.z, 0.7f, 1.5f);
        }
    }

    private void stings(float own) {
        Player p = play.player;
        // From over their head, the way the tail comes round.
        double a = Math.toRadians(p.facing(1));
        double x = p.x - Math.cos(a) * 0.35;
        double y = p.y + p.eyes() + 0.13;
        double z = p.z - Math.sin(a) * 0.35;
        double dx = whom.x() - x;
        double dy = whom.y() + whom.tall() * 0.62 - y;
        double dz = whom.z() - z;
        double d = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float[] ray = {(float) (dx / d), (float) (dy / d), (float) (dz / d)};
        Field.Met on = ground().touch(x, y, z, ray, 2.2 + 1.2 * own, Set.of(play));
        if (on == null || on.who().dead()) {
            return;
        }
        doing.stung[0] = (float) (x + ray[0] * (on.far() + 0.06) - p.x);
        doing.stung[1] = (float) (y + ray[1] * (on.far() + 0.06) - p.y);
        doing.stung[2] = (float) (z + ray[2] * (on.far() + 0.06) - p.z);
        ground().lands(ground().me, new Field.Blow(Weapon.STING, own > 0.7f, true, 1, 0.45f + 0.75f * own, true), on, x, y, z, ray, ray);
        play.learn(Kind.STING);
    }

    /** They bend to whatever lives nearest, through rock and in the dark. */
    private void feelers(float dt) {
        float own = grown(Kind.FEELERS);
        if (own <= 0) {
            feels[0] = feels[1] = feels[2] = 0;
            return;
        }
        Player p = play.player;
        double far = 9 + 23 * own;
        double y = p.y + p.eyes() + 0.08;
        float[] to = {0, 0, 0};
        double least = far;
        double[] at = null;
        for (Being b : ground().near(p.x, y, p.z, far)) {
            double d = b.distance(p.x, y, p.z);
            if (b != ground().me && !b.dead() && d < least) {
                least = d;
                at = new double[]{b.x(), b.y() + b.tall() * 0.5, b.z()};
            }
        }
        for (Beast b : play.witness.beasts.near(p.x, p.y, p.z, far)) {
            double d = Math.sqrt(square(b.x() - p.x) + square(b.y() - y) + square(b.z() - p.z));
            if (d < least) {
                least = d;
                at = new double[]{b.x(), b.y() + 0.3, b.z()};
            }
        }
        if (at != null) {
            double dx = at[0] - p.x;
            double dy = at[1] - y;
            double dz = at[2] - p.z;
            double d = Math.max(0.2, Math.sqrt(dx * dx + dy * dy + dz * dz));
            double how = 0.35 + 0.65 * (1 - least / far);
            // Never straight down before their eyes: that way they only hang low.
            to = new float[]{(float) (dx / d * how), (float) (Math.max(-0.75, dy / d) * how), (float) (dz / d * how)};
            if (play.lit() < 0.3f && least < 12) {
                play.learn(Kind.FEELERS);
            }
        }
        if (at == null && p.y < STIRS) {
            to = new float[]{0, -0.75f, 0}; // there is nothing alive there; and still
        }
        float k = Math.min(1, dt * 5 * 6);
        for (int i = 0; i < 3; i++) {
            feels[i] += (to[i] - feels[i]) * Math.min(1, k);
        }
    }

    // ------------------------------------------------------------------ time

    /** What moves them of all this, before they move: called with what else they can do. */
    void gifts() {
        Gifts g = play.player.gifts;
        double age = play.air.age();
        float shins = play.own.growth(Kind.SPRING_SHINS, age);
        g.springs = shins <= 0 ? 0 : 5 + 10 * shins;
        float tide = play.own.growth(Kind.TIDAL_BLOOD, age);
        g.weight = tide <= 0 ? 1 : weighs(tide, Breath.flow(play.air.time()));
        g.catches = hands() && (play.own.spare[0] == null || play.own.spare[1] == null) && !play.down();
        if (play.down()) {
            g.stone = g.line = false;
            g.rams = 0;
        }
    }

    /** How many times what they weigh they weigh, by how the breath goes: 1 out, -1 in. */
    static float weighs(float grown, float flow) {
        return flow > 0 ? 1 - 0.72f * grown * (float) Math.sqrt(Math.min(1, flow)) : 1 + 0.9f * grown * Math.min(1, -flow * 1.3f);
    }

    /** Below this whatever has grown into somebody feels what is under it, and seconds from one time they notice until the next. */
    private static final double STIRS = -11300;
    private static final double[] STILL = {70, 200};
    private double stirs = 20;
    private int stirred;

    /** Near the Source it leans down, as grass does with the wind. Nobody says why. */
    private void stirs(float dt) {
        if (play.player.y > STIRS || play.down() || play.own.worn().isEmpty() || (stirs -= dt) > 0) {
            return;
        }
        double deep = Math.clamp((STIRS - play.player.y) / 1300, 0, 1);
        stirs = STILL[1] + (STILL[0] - STILL[1]) * deep + 30 * Math.random();
        List<Kind> all = List.copyOf(play.own.worn());
        String what = all.get(stirred % all.size()).label.toLowerCase(java.util.Locale.ROOT);
        String[] says = {"Your " + what + " stirs. You didn't do that.", "What has grown into you leans, all of it the same way: down.", "Your " + what + " is warm, on the side that faces down.", "Something in you turns over, like a sleeper who has been called."};
        if (play.note().isEmpty()) {
            play.say(says[stirred++ % says.length]);
            play.heard(com.example.abyss.sound.Sound.TUMBLER_HUM, play.player.x, play.player.y - 2, play.player.z, 0.5f, 0.5f);
        }
    }

    void tick(float dt) {
        ticks++;
        t += dt;
        stirs(dt);
        Player p = play.player;
        Gifts g = p.gifts;
        calls = Math.max(0, calls - dt);
        skin = Math.max(0, skin - dt);
        slips = Math.max(0, slips - dt);
        if (key && (play.down() || play.isOpen())) {
            lets();
        }
        ran = p.running && p.onGround && p.gifts.way == Gifts.Way.FOOT ? ran + dt : p.onGround && !p.running ? 0 : ran;
        if (breath >= 0) {
            breath += dt;
        }
        clings = Math.clamp(clings + (g.way == Gifts.Way.HANG ? dt / 0.16f : -dt / 0.3f), 0, 1);
        if (ticks % 60 == 1 && play.own.wears(Kind.BOULDER)) {
            Boulder.ready();
        }
        silk();
        paws(dt);
        ram();
        stone(dt);
        storm(dt);
        sting(dt);
        if (ticks % 6 == 0) {
            feelers(dt);
        }
        if (g.sprang > 0) {
            play.heard(Sound.GOAT_STEP, p.x, p.y, p.z, 1, 0.7f);
            play.heard(Sound.SWISH, p.x, p.y + 0.5, p.z, 0.3f + 0.6f * g.sprang, 0.8f);
            dust(p.x, p.y, p.z, 3 + Math.round(9 * g.sprang), 1 + g.sprang);
            if (g.sprang > 0.5f) {
                play.body.spends(0.5f);
            }
            play.learn(Kind.SPRING_SHINS);
        }
        Swing s = play.blade.swing();
        // Out for a blow, and for as long after it as it isn't over; not at everybody they talk to.
        bared = s.on() && s.with() == Weapon.MANTIS ? 2.5f : bared - dt;
        boolean out = s.with() == Weapon.MANTIS && (s.on() || bared > 0 && play.blade.faces()) && play.own.hand == null;
        folds = Math.clamp(folds + (out ? dt / 0.1f : -dt / 0.5f), 0, 1);
        if (g.weight < 0.6f && !p.onGround && p.vy < -3 || g.weight > 1.5f) {
            play.learn(Kind.TIDAL_BLOOD);
        }
        if (g.way == Gifts.Way.HANG) {
            play.learn(Kind.SPARE_HANDS);
        }
        weather(dt);
        whistles(dt);
        if (ticks % 30 == 0) {
            drops();
        }
    }

    /** Whether it rains on them out of their own cloud. */
    boolean rains() {
        return rain != null && rain.pours();
    }

    /** With the key held down their cloud goes up over their head, and it rains: for as long as there is anything in it. */
    private void weather(float dt) {
        if (does != Kind.SMALL_WEATHER || !key) {
            return;
        }
        clouds += dt;
        if (rain == null) {
            if (clouds > HOLDS_RAIN && clouds - dt <= HOLDS_RAIN) {
                if (play.mist.left < play.mist.most * 0.15f) {
                    play.say("The clouds are still gathering.");
                    does = null;
                    return;
                }
                rain = play.arts.art.add(new Rain(ground(), ground().me));
                play.heard(Sound.MIST_GATHERS, play.player.x, play.player.y + 2, play.player.z, 0.8f, 0.8f);
            }
            return;
        }
        play.mist.left = Math.max(0, play.mist.left - dt);
        if (play.mist.left <= 0) {
            rain.stops();
            rain = null;
            does = null;
            return;
        }
        if (rains()) {
            play.learn(Kind.SMALL_WEATHER);
            play.arts.fire.douses(play.player.x, play.player.y, play.player.z, Rain.WIDE);
            if (play.prey != null) {
                play.prey.unsmelt(play.air.age() + 15 + 45 * grown(Kind.SMALL_WEATHER)); // it washes them
            }
        }
    }

    /** The breath goes through the hole in their chest, and is heard: the harder it blows, the more. Not with somebody living in there. */
    private void whistles(float dt) {
        float hole = grown(Kind.HOLLOW_CHEST);
        if (hole < 0.2f || lodger() || play.quiet.on) {
            return;
        }
        Player p = play.player;
        float blows = Math.max(Math.abs(Breath.flow(play.air.time())), (float) Math.min(1, Math.sqrt(p.vx * p.vx + p.vy * p.vy + (double) p.vz * p.vz) / 14));
        whistles -= dt * (0.15f + blows);
        if (whistles <= 0 && blows > 0.25f && p.submerged < 0.5f) {
            whistles = 5 + 5 * (float) Math.random();
            play.heard(Sound.FOLLOWER_CALL, p.x, p.y + 1.2, p.z, 0.05f + 0.1f * blows * hole, 1.9f + 0.4f * blows);
        }
    }

    /** Whether somebody small lives in the hole in their chest: it keeps the wind out. */
    boolean lodger() {
        return grown(Kind.HOLLOW_CHEST) >= Belongings.SPARES && grown(Kind.PASSENGER) >= Belongings.SPARES;
    }

    /** What is in hands they don't have any more goes into the bag, or falls. */
    private void drops() {
        Item[] in = {hands() ? null : play.own.spare[0], hands() ? null : play.own.spare[1], driver() ? null : play.own.little};
        for (Item i : in) {
            if (i != null && play.own.holds(i, null)) {
                Item left = play.own.pocket(i);
                if (left != null) {
                    play.toss(left, 1);
                }
            }
        }
    }

    // ------------------------------------------------------------------ for pictures and trials

    /** One of them has been in them for so much of the time it takes to grow in, from 0 to 1: for pictures. */
    public void puts(Kind k, float how) {
        play.own.putOn(k, play.air.age() - how * com.example.abyss.item.Numbers.GROWS_DAYS * 1200);
    }

    /** Has them hold the key for something, as if they had for so long. */
    public void shows(Kind k, float seconds) {
        lets();
        does = k;
        switch (k) {
            case BOULDER -> {
                Boulder.now();
                play.player.gifts.stone = true;
                closed = 1;
            }
            case BELL_THROAT -> breath = seconds;
            case STORM_VEIN -> charge = Math.min(1, seconds);
            case SPRING_SHINS -> play.player.gifts.coil = Math.min(1, seconds);
            case MANTIS_ARMS -> folds = 1;
            case MOULT -> skin = 0;
            default -> {
            }
        }
    }

    /** What they do is over. */
    public void rests() {
        breath = -1;
        lets();
        charge = folds = 0;
        closed = clings = 0;
        calls = skin = slips = 0;
        strikes = -1;
        play.player.gifts.coil = 0;
        if (last != null) {
            last.over();
            last = null;
        }
    }

    /** How charged they are, 0 to 1. */
    public float charge() {
        return charge;
    }

    /** Waits until what they left behind is there to be seen. */
    public void settles() {
        if (last != null) {
            last.now();
        }
    }
}
