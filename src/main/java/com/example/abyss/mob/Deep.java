package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Hide;
import com.example.abyss.life.Touch;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.voxel.VoxelType;
import java.util.List;

/**
 * Something that lives below the forest. What all of those have in common is here: they get hungry, hunt, eat and are full; they mind what would eat them, by whatever
 * sense they have; and they fly, swim and float through what they live in, carried by the wind, without going through rock. What each piece of them is made of is said
 * in the drawing ({@link Anatomy}); what each kind does with its day is with the kind.
 */
abstract class Deep extends Mob {

    /** Below this it looks for something to eat, and above that it leaves everything alone. */
    static final float HUNGRY = 0.55f;
    static final float FULL = 0.96f;

    final Anatomy body;
    final Rig rig;
    /** Blocks a unit of its drawing. */
    final float scale;

    /** How much it has eaten: 1 when it is full, 0 when it has had nothing for as long as it can bear. */
    float food;
    /** Seconds it is still afraid for, and where that is. */
    float afraid;
    double fearX;
    double fearY;
    double fearZ;
    /** What it is after of what lives there, and what it eats of just now. */
    Mob prey;
    /** Who came down that it has noticed. */
    Quarry at;
    private float asks;
    private float chews;

    /** The wind where it is, in blocks a second. */
    final float[] wind = new float[4];
    private float feels;
    private double aheadX;
    private double aheadY;
    private double aheadZ;
    private float whither;
    /** How steeply it goes up, and how far it leans into a turn to its left. */
    float climb;
    float bank;

    Deep(Pit pit, Home home, int slot, Anatomy body, float unit) {
        super(pit, home, slot);
        this.body = body;
        rig = body.rig();
        scale = unit * size;
        food = 0.25f + 0.7f * random.nextFloat();
        asks = random.nextFloat() * 0.5f;
    }

    /** Puts the figure of a kind together, which takes a while: not for the main thread. */
    static void shape(Home.Kind k) {
        Class<?> c = switch (k) {
            case LIMPETS -> Limpet.class;
            case GLIDERS -> Glider.class;
            case KITES -> Kite.class;
            case NETSPINNER -> Spinner.class;
            case ISLEHOPPERS -> Hopper.class;
            case TUMBLERS -> Tumbler.class;
            case KNOCKER -> Knocker.class;
            case LISTENER -> Listener.class;
            case HEELERS -> Heeler.class;
            case TRUNDLERS -> Trundler.class;
            case FLOATERS -> Floater.class;
            case STILTWALKER -> Stilt.class;
            case SEAMSNAKE -> Seamsnake.class;
            case FALSESHELF -> FalseShelf.class;
            case BORERS -> Borer.class;
            case UNDERSWINGERS -> Swinger.class;
            case PODFALL -> Podfall.class;
            case UNDERSHADOW -> Undershadow.class;
            case LOGBACK -> Logback.class;
            case LEAFWHALE -> Leafwhale.class;
            case EELS -> Eel.class;
            case OLDONE -> OldOne.class;
            case HOLDFASTS -> Lily.class;
            case CLIMBERS -> Climber.class;
            case VENTWORMS -> Worms.class;
            case GLASSCRABS -> GlassCrab.class;
            case KETTLEBACK -> Kettleback.class;
            default -> null;
        };
        if (c != null) {
            try {
                Class.forName(c.getName(), true, c.getClassLoader()); // each keeps its figure
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** One of a kind, not yet anywhere. */
    static Deep of(Pit pit, Home h, int i) {
        return switch (h.kind()) {
            case LIMPETS -> new Limpet(pit, h, i);
            case GLIDERS -> new Glider(pit, h, i);
            case KITES -> new Kite(pit, h, i);
            case NETSPINNER -> new Spinner(pit, h, i);
            case ISLEHOPPERS -> new Hopper(pit, h, i);
            case TUMBLERS -> new Tumbler(pit, h, i);
            case KNOCKER -> new Knocker(pit, h, i);
            case LISTENER -> new Listener(pit, h, i);
            case HEELERS -> new Heeler(pit, h, i);
            case TRUNDLERS -> new Trundler(pit, h, i);
            case FLOATERS -> new Floater(pit, h, i);
            case STILTWALKER -> new Stilt(pit, h, i);
            case SEAMSNAKE -> new Seamsnake(pit, h, i);
            case FALSESHELF -> new FalseShelf(pit, h, i);
            case BORERS -> new Borer(pit, h, i);
            case UNDERSWINGERS -> new Swinger(pit, h, i);
            case PODFALL -> new Podfall(pit, h, i);
            case UNDERSHADOW -> new Undershadow(pit, h, i);
            case LOGBACK -> new Logback(pit, h, i);
            case LEAFWHALE -> new Leafwhale(pit, h, i);
            case EELS -> new Eel(pit, h, i);
            case OLDONE -> new OldOne(pit, h, i);
            case HOLDFASTS -> new Lily(pit, h, i);
            case CLIMBERS -> new Climber(pit, h, i);
            case VENTWORMS -> new Worms(pit, h, i);
            case GLASSCRABS -> new GlassCrab(pit, h, i);
            case KETTLEBACK -> new Kettleback(pit, h, i);
            default -> throw new IllegalArgumentException("not down there: " + h.kind());
        };
    }

    /** Finds its own place at home; false if there is none for it. Where it was put for a picture or a trial it makes do with what is there. */
    boolean place() {
        return settle(home.x(), home.y(), home.z(), 3, 5);
    }

    // ------------------------------------------------------------------ being hungry, and being afraid

    /** In how many seconds it goes from full to starving. */
    float lasts() {
        return 900;
    }

    /** How far it makes something out by day, and what share of that in the dark; 0 for what has no eyes. */
    abstract float sight();

    float dark() {
        return 0.35f;
    }

    /** From how far off it hears something that makes as much noise as a goat at a run. */
    float ears() {
        return 14;
    }

    /** How far off something that eats it is reason enough to go. */
    float wary() {
        return 18;
    }

    /** How far it goes for a meal. */
    float ranges() {
        return 40;
    }

    /** How much of a noise it makes just now: 1 for a goat at a run. */
    float loud() {
        return gone() || dead ? 0 : (float) Math.min(2, Math.sqrt(vx * vx + vy * vy + vz * vz) / 5 * Math.sqrt(weight()));
    }

    /** Whether it knows of another of those that live there. */
    boolean notices(Mob m) {
        if (m.gone()) {
            return false;
        }
        double dx = m.x - x;
        double dy = m.y - y;
        double dz = m.z - z;
        double d2 = dx * dx + dy * dy + dz * dz;
        float loud = m instanceof Deep d ? d.loud() : m.dead ? 0 : (float) Math.hypot(m.vx, m.vz) / 5;
        double hears = ears() * loud;
        if (d2 < hears * hears) {
            return true;
        }
        double sees = sight();
        if (d2 > sees * sees) {
            return false;
        }
        sees *= com.example.abyss.life.Senses.seen(pit.keeper.lit(m.x, m.y, m.z), dark());
        return d2 < sees * sees && pit.clear(x, y + tall() * 0.7, z, m.x, m.y + m.tall() * 0.6, m.z);
    }

    @Override
    final void live(float dt) {
        food = Math.max(0, food - dt / lasts());
        careless -= dt;
        brushed -= dt;
        if (snare != null) {
            prey = null;
            snare.tick(dt);
            return;
        }
        afraid = Math.max(0, afraid - dt);
        asks -= dt;
        if (asks <= 0) {
            asks = 0.35f + random.nextFloat() * 0.2f;
            minds();
            Pit.Heard h = pit.heard(this, 1, 230);
            if (h != null && h.at() > boomed && !gone()) {
                boomed = h.at();
                double d = far(h.x() - x, h.y() - y, h.z() - z);
                if (h.at() > pit.age - 2 && d < Math.max(75, 3 * wide())) {
                    boom(h.x(), h.y(), h.z(), d);
                }
            }
        }
        if (prey != null && (prey.gone() || prey.meat <= 0 || !pit.mobs().contains(prey))) {
            prey = null;
        }
        lives(dt);
    }

    /** What has hold of it, if it has flown into a net. */
    Snare snare;
    /** For how much longer it doesn't mind a net before it, and how long ago it got out of one. */
    float careless;
    float brushed;
    /** It flew against something solid just now: out over a net that is one of its strands. */
    boolean struck;
    private final double[] clear = new double[3];

    /** Whether it knows what a net is, and flies round it. */
    boolean shuns() {
        return false;
    }

    /** How wide it is from the tip of one wing to that of the other, for one that a net can hold; 0 for any that fits through. */
    double span() {
        return 0;
    }

    /** Whether it sits somewhere just now. */
    boolean rests() {
        return false;
    }

    /** It has got out of a net. */
    void loosed() {
    }

    @Override
    void show(com.example.abyss.life.Stage stage, double cx, double cy, double cz, float alpha, boolean shines) {
        super.show(stage, cx, cy, cz, alpha, shines);
        if (snare != null && !gone()) {
            snare.show(stage, cx, cy, cz, alpha);
        }
    }

    /** When it last felt a blast. */
    private double boomed = -1;

    /** Powder has gone off, or the rock has come down, near enough to feel it all through, ears or none. */
    void boom(double fx, double fy, double fz, double d) {
        scared(fx, fy, fz, 5 + random.nextFloat() * 4);
    }

    /** How far a head that is this slow has turned to where that was: 0 at first, 1 while it looks there, and back. */
    final float looksRound() {
        double s = afraid <= 0 ? 0 : Math.min(1, Math.min((LOOKS - afraid) / 3, afraid / 4));
        return (float) (s * s * (3 - 2 * s));
    }

    /** What nothing can frighten looks round after a blast, for so long. */
    static final float LOOKS = 16;

    /** Which way that was from straight ahead. */
    final float aside() {
        return (float) Math.IEEEremainder(Math.atan2(fearZ - z, fearX - x) - yaw, 2 * Math.PI);
    }

    /** What it does in a moment. */
    abstract void lives(float dt);

    /** Looks about: who is after it, and what there is to eat. Now and then, not in every moment. */
    void minds() {
        Mob worst = null;
        double least = wary();
        for (Mob m : pit.mobs()) {
            if (m == this || m.dead) {
                continue;
            }
            double d = far(m);
            // Whatever has eaten, or sleeps, may come nearer.
            double minds = m.hunts() ? d : d * 2.2;
            if (minds < least && Web.fears(this, m) && notices(m)) {
                least = minds;
                worst = m;
            }
        }
        if (worst != null) {
            scared(worst.x, worst.y, worst.z, 3 + random.nextFloat() * 2);
        }
        if (prey != null && !prey.dead && far(prey) > ranges() * 1.4) {
            prey = null;
        }
        if (food < HUNGRY && prey == null && afraid <= 0) {
            prey = meal();
        }
    }

    /** Something frightened it. */
    void scared(double fx, double fy, double fz, float seconds) {
        if (afraid <= 0 && shuns() && careless <= 0 && random.nextFloat() < 0.15f) {
            careless = 1.3f; // it only gets away, and doesn't look where to
        }
        fearX = fx;
        fearY = fy;
        fearZ = fz;
        afraid = Math.max(afraid, seconds);
        prey = prey != null && prey.dead ? prey : null;
    }

    /** The one that is easiest to have: near, hurt, small of its kind; and what is dead already before all others. */
    Mob meal() {
        Mob best = null;
        double least = ranges();
        for (Mob m : pit.mobs()) {
            if (m == this || m instanceof Deep d && d.snare != null || !(m.dead ? Web.scavenges(creature()) && m.meat > 0.05f : Web.eats(creature(), m.creature()) && may(m))) {
                continue;
            }
            double d = far(m) * (m.dead ? 0.6 : 1 - 0.45 * Math.min(1, m.hurt / m.tough())) * (0.5 + 0.5 * m.size);
            if (d < least && notices(m)) {
                least = d;
                best = m;
            }
        }
        return best;
    }

    /** Whether it would try that one. */
    boolean may(Mob m) {
        return true;
    }

    /** Eats of what lies there; true once it has had enough, or nothing is left. */
    boolean eats(Mob m, float dt) {
        chews -= dt;
        if (chews <= 0) {
            chews = 0.7f + random.nextFloat() * 0.5f;
            food = Math.min(1, food + 0.09f);
            m.meat -= (float) Math.min(0.5, 0.12 * Math.sqrt(weight()) / m.weight());
            pit.bits.burst(m.x, m.y + 0.2, m.z, m.crumbs(), 4, 1.2f, random);
            pit.sound(Sound.FOLLOWER_EATS, this, 0.4f, 1.1f + random.nextFloat() * 0.3f);
        }
        return food >= FULL || m.meat <= 0;
    }

    /** It is after something of those that live there, or after somebody. */
    @Override
    boolean hunts() {
        return !dead && (prey != null && !prey.dead);
    }

    /** One of them bites another; whether that was the end of it. */
    boolean bites(Mob m, float harm) {
        m.hurt(harm, m.x - x, m.z - z, null);
        if (m instanceof Deep d) {
            d.scared(x, y, z, 6);
        }
        return m.dead;
    }

    final double far(Mob m) {
        double dx = m.x - x;
        double dy = m.y - y;
        double dz = m.z - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    static double far(double dx, double dy, double dz) {
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Everybody near enough to have seen what it does knows it from now on. */
    void shows(double within) {
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < within) {
                q.meets(creature(), true);
            }
        }
    }

    // ------------------------------------------------------------------ up the shaft at dusk, and down again

    /** Whether it is somewhere else for the night, or for the day. */
    boolean abroad;
    private boolean asked;
    private float gone;

    /** How long before the wind gets up in the Throat whoever flies there sees to it that they are out of it, in seconds. */
    static final float BRACES = 26;

    /** How far up the Throat it is, 0 to 1. */
    final float tube() {
        return Math.clamp((float) (y - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM), 0, 1);
    }

    /** Whether in the Throat the breath blows too hard to fly in, or is about to. */
    final boolean braces() {
        return !pit.pictured() && y < ThroatGenerator.TOP && y > ThroatGenerator.BOTTOM && Breath.gale(pit.keeper.seconds(), tube(), BRACES);
    }

    /** Whether it is one that goes up the shaft after the Risers. */
    boolean here() {
        return true;
    }

    /**
     * Goes, if it belongs somewhere else at this hour, and comes back from there: through the air, up or down until nobody sees it any more.
     *
     * @param up which way that is: 1 up, -1 down
     */
    boolean travels(float dt, int up, double speed) {
        boolean here = pit.pictured() || here();
        if (!asked) {
            asked = true;
            abroad = !here;
        }
        if (abroad) {
            vx = vy = vz = 0;
            if (here && random.nextFloat() < dt * 0.12f) { // not all at once
                double py = home.y() + up * 58;
                for (int i = 0; i < 8 && abroad; i++) {
                    double a = random.nextDouble() * 6.28;
                    double r = random.nextDouble() * 14;
                    if (fits(home.x() + Math.cos(a) * r, py, home.z() + Math.sin(a) * r)) {
                        x = wasX = home.x() + Math.cos(a) * r;
                        y = wasY = py;
                        z = wasZ = home.z() + Math.sin(a) * r;
                        abroad = false;
                    }
                }
            }
            return true;
        }
        if (here) {
            gone = 0;
            return false;
        }
        gone += dt;
        glide(x + Math.sin(t * 0.3 + slot) * 6, y + up * 20, z + Math.cos(t * 0.3 + slot) * 6, speed, 1.4f, dt);
        if (Math.abs(y - home.y()) > 62 || gone > 40 || gone > 6 && nearest(70) == null) {
            abroad = true;
        }
        return true;
    }

    @Override
    boolean gone() {
        return abroad;
    }

    /** The nearest of those of its own home that live, or null. */
    final Mob mate(double within) {
        Mob best = null;
        double least = within;
        for (Mob m : pit.of(home)) {
            if (m != this && !m.dead && far(m) < least) {
                least = far(m);
                best = m;
            }
        }
        return best;
    }

    /** The first of its home that lives: where that goes the others go. */
    final Mob first() {
        for (Mob m : pit.of(home)) {
            if (!m.dead) {
                return m;
            }
        }
        return this;
    }

    /** Whether the Old One is coming over where this is, or will soon: everything else in the sea is under it by then. */
    final boolean giant() {
        for (Mob m : pit.mobs()) {
            if (m instanceof OldOne && !m.dead) {
                double c = Math.cos(m.yaw);
                double k = Math.sin(m.yaw);
                double on = (x - m.x) * c + (z - m.z) * k;
                double off = Math.abs((z - m.z) * c - (x - m.x) * k);
                if (off < m.wide() + 24 && on > -130 && on < 230) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether there is a light at a place that would shine into a hole there. */
    final boolean lamp(double px, double py, double pz) {
        for (Quarry q : pit.quarries) {
            if (q.there() && q.glare() > 0 && Math.sqrt((q.x() - px) * (q.x() - px) + (q.y() - py) * (q.y() - py) + (q.z() - pz) * (q.z() - pz)) < Math.min(9, q.glare() * 0.55)) {
                return true;
            }
        }
        for (Keeper.Bait b : pit.keeper.burning(px, py, pz, 9)) {
            if (far(b.x() - px, b.y() - py, b.z() - pz) < Math.min(8, b.far() * 0.5)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ in one leap

    private double leapX;
    private double leapY;
    private double leapZ;
    double landX;
    double landY;
    double landZ;
    private float leapt = -1;
    private float leapLasts;
    private float leapHigh;

    /** Leaps in an arc to a place, if nothing is in the way of that. @param high how far over the line between the two */
    boolean leaps(double tx, double ty, double tz, float seconds, float high) {
        double w = Math.max(0.3, wide());
        for (int i = 1; i < 12; i++) {
            double s = i / 12.0;
            double px = x + (tx - x) * s;
            double py = y + (ty - y) * s + 4 * high * s * (1 - s) + 0.4;
            double pz = z + (tz - z) * s;
            if (pit.blocked(px, py, pz) || i > 1 && i < 11 && (pit.blocked(px, py + tall() * 0.8, pz) || pit.blocked(px + w, py + 0.5, pz) || pit.blocked(px - w, py + 0.5, pz) || pit.blocked(px, py + 0.5, pz + w) || pit.blocked(px, py + 0.5, pz - w))) {
                return false;
            }
        }
        leapX = x;
        leapY = y;
        leapZ = z;
        landX = tx;
        landY = ty;
        landZ = tz;
        leapt = 0;
        leapLasts = seconds;
        leapHigh = high;
        wings = true;
        return true;
    }

    /** Goes on with its leap; false once it is down, or was never off. */
    boolean leaping(float dt) {
        if (leapt < 0) {
            return false;
        }
        leapt = Math.min(1, leapt + dt / leapLasts);
        double s = leapt;
        double ox = x;
        double oy = y;
        double oz = z;
        x = leapX + (landX - leapX) * s;
        z = leapZ + (landZ - leapZ) * s;
        y = leapY + (landY - leapY) * s + 4 * leapHigh * s * (1 - s);
        climb = (float) Math.atan2(y - oy, Math.max(1e-3, Math.hypot(x - ox, z - oz)));
        if (leapt >= 1) {
            leapt = -1;
            wings = false;
            climb = 0;
            vx = vy = vz = 0;
            if (Double.isNaN(com.example.abyss.life.Footing.ground(pit.world, x, y, z, 1, 2))) {
                falls = true; // what it leapt to isn't there any more
                vx = (float) ((x - ox) / dt);
                vz = (float) ((z - oz) / dt);
            }
        }
        return true;
    }

    /** Whether it is in the middle of one. */
    boolean leapt() {
        return leapt >= 0;
    }

    /** Whether there is ground at a place for all four feet of something so wide, and rock under that: something that holds. */
    double holds(double px, double py, double pz, double wide, int up, int down) {
        double g = com.example.abyss.life.Footing.ground(pit.world, px, py, pz, up, down);
        if (Double.isNaN(g)) {
            return g;
        }
        for (int i = 0; i < 4; i++) {
            double ax = px + (i < 2 ? wide : -wide);
            double az = pz + (i % 2 == 0 ? wide : -wide);
            double a = com.example.abyss.life.Footing.ground(pit.world, ax, g, az, 1, 2);
            if (Double.isNaN(a) || !pit.blocked(ax, a - 1.5, az)) {
                return Double.NaN;
            }
        }
        for (int k = 1; k < 4; k++) {
            if (!pit.blocked(px, g - k + 0.4, pz)) {
                return Double.NaN;
            }
        }
        for (double h = 0.6; h < tall(); h += 0.7) {
            if (pit.blocked(px, g + h, pz)) {
                return Double.NaN;
            }
        }
        return g;
    }

    // ------------------------------------------------------------------ through air and water

    /** Whether it can be at a place at all, whatever is solid there or not: fish stay in the water. */
    boolean lives(double px, double py, double pz) {
        return !VoxelType.isWater(pit.world.getBlock((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz)));
    }

    /** How much of the wind takes it along: 1 for what drifts. */
    float rides() {
        return 0.6f;
    }

    boolean wall(double px, double py, double pz) {
        return pit.missing(px, py, pz) || pit.blocked(px, py, pz) || !lives(px, py, pz);
    }

    /** How much room it needs to all sides when it goes through the air. */
    double room() {
        return wide();
    }

    /** Whether there is room for it with its middle at a place. */
    boolean fits(double px, double py, double pz) {
        if (wall(px, py, pz)) {
            return false;
        }
        double w = room();
        if (w < 0.3) {
            return true;
        }
        for (double r = Math.min(w, 1.4); ; r = Math.min(w, r + 1.4)) {
            if (wall(px + r, py, pz) || wall(px - r, py, pz) || wall(px, py + r, pz) || wall(px, py - r, pz) || wall(px, py, pz + r) || wall(px, py, pz - r)) {
                return false;
            }
            if (r >= w) {
                return true;
            }
        }
    }

    private boolean open(double dx, double dy, double dz, double far) {
        double step = Math.max(0.5, room() * 0.8);
        for (double s = step; s < far + step; s += step) {
            double d = Math.min(s, far);
            if (!fits(x + dx * d, y + dy * d, z + dz * d)) {
                return false;
            }
        }
        return true;
    }

    /** The way to go that is free and nearest to the one it wants, into {@link #aheadX} and the others. */
    private void looks(double dx, double dy, double dz, double far) {
        if (open(dx, dy, dz, far)) {
            aheadX = dx;
            aheadY = dy;
            aheadZ = dz;
            return;
        }
        // Two directions square to it.
        double h = Math.hypot(dx, dz);
        double ux = h < 0.1 ? 1 : -dz / h;
        double uz = h < 0.1 ? 0 : dx / h;
        double vx = -uz * dy;
        double vy = uz * dx - ux * dz;
        double vz = ux * dy;
        for (int ring = 1; ring < 5; ring++) {
            double a = ring * 0.62;
            for (int i = 0; i < 8; i++) {
                double b = whither + (i % 2 == 0 ? i / 2 : -(i + 1) / 2) * Math.PI / 4;
                double c = Math.cos(b) * Math.sin(a);
                double s = Math.sin(b) * Math.sin(a);
                double wx = dx * Math.cos(a) + ux * c + vx * s;
                double wy = dy * Math.cos(a) + vy * s;
                double wz = dz * Math.cos(a) + uz * c + vz * s;
                if (open(wx, wy, wz, far * (ring > 2 ? 0.5 : 0.8))) {
                    whither = (float) b; // it keeps to that side of what is in the way
                    aheadX = wx;
                    aheadY = wy;
                    aheadZ = wz;
                    return;
                }
            }
        }
        aheadX = -dx;
        aheadY = -dy;
        aheadZ = -dz;
    }

    /**
     * Goes through the air or the water towards a place, round what is in the way and carried by what blows there.
     *
     * @param quick how fast it comes to go another way: 1 for something heavy, 5 for something small
     */
    void glide(double tx, double ty, double tz, double speed, float quick, float dt) {
        if (careless <= 0 && shuns() && !pit.pictured() && pit.nets.round(this, tx, ty, tz, speed, clear)) {
            tx = clear[0];
            ty = clear[1];
            tz = clear[2];
        }
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        double d = Math.max(0.02, Math.sqrt(dx * dx + dy * dy + dz * dz));
        feels -= dt;
        if (feels <= 0) {
            feels = 0.13f;
            looks(dx / d, dy / d, dz / d, Math.min(d, 1 + speed * 0.5 + room()));
            wind[0] = wind[1] = wind[2] = 0;
            tossed = wings && !pit.pictured() && gale();
            if (rides() > 0 || tossed) {
                pit.keeper.wind(x, y, z, wind);
                if (!tossed) {
                    wind[1] /= 1 + Math.abs(wind[1]) / SPILLS; // it lives with that wind, and lets by what it doesn't want of it
                }
            }
        }
        double go = speed * lame() * Math.min(1, 0.25 + d);
        float k = Math.min(1, dt * quick);
        toss += ((tossed ? 1 : 0) - toss) * Math.min(1, dt * (tossed ? 5 : 1.5f));
        if (tossed) {
            // Its wings are of little use to it: over and over, and across from one side to the other.
            k *= 0.5f;
            tumbled += dt * (2.2f + 0.06f * (float) far(wind[0], wind[1], wind[2]));
            vx += (float) Math.sin(t * 1.9 + slot * 2) * 16 * dt;
            vz += (float) Math.cos(t * 1.6 + slot * 3) * 16 * dt;
            // Out from the wall, to where it blows hardest.
            double r = Math.max(1, Math.hypot(x, z));
            double in = Math.clamp((r / ThroatGenerator.wallAt((int) y, (float) Math.atan2(z, x)) - 0.55) * 2.6, 0, 1) * 34 * dt;
            vx -= (float) (x / r * in);
            vz -= (float) (z / r * in);
        }
        vx += (float) (aheadX * go - vx) * k;
        vy += (float) (aheadY * go - vy) * k;
        vz += (float) (aheadZ * go - vz) * k;
        drives(dt);
        heads(vx, vy, vz, quick, dt);
    }

    /** Whether the breath has it, in the air; how far that shows; and how far over it has gone with that. */
    private boolean tossed;
    private float toss;
    private float tumbled;
    /** Seconds until it can be hurt again by what it is thrown against. */
    private float dashed;

    /** How hard it can blow in the Throat, −1 to 1, before it can't hold its own any more. */
    float holdsOut() {
        return 0.42f;
    }

    final boolean gale() {
        return y < ThroatGenerator.TOP && y > ThroatGenerator.BOTTOM && Math.abs(Breath.flow(pit.keeper.seconds(), tube())) > holdsOut();
    }

    /** What of the wind it goes along with now. */
    private float borne() {
        return tossed ? 0.85f : rides();
    }

    /** It is thrown against something, that fast: half as fast again as it could fly there, and it is dead. */
    private void dashes(double hard) {
        if (hard < 9 || pit.age < dashed || dead) {
            return;
        }
        dashed = (float) pit.age + 0.5f;
        pit.keeper.sound(Sound.THUD, x, y, z, 0.9f, 1);
        hurt((float) (hard - 7) / 14 * tough(), -wind[0], -wind[2], null);
    }

    /** Dead, the breath takes it along as it does anything loose. Whether it does. */
    private boolean blown(float dt) {
        if (!dead || snare != null || pit.pictured() || y > ThroatGenerator.TOP || y < ThroatGenerator.BOTTOM || Math.abs(Breath.flow(pit.keeper.seconds(), tube())) < 0.3f || weight() > 2 || !feathered) {
            return false;
        }
        pit.keeper.wind(x, y, z, wind);
        float k = Math.min(1, dt * 1.2f);
        vx += (wind[0] * 0.8f - vx) * k;
        vy += (wind[1] * 0.8f - vy) * k - 14 * dt;
        vz += (wind[2] * 0.8f - vz) * k;
        wind[0] = wind[1] = wind[2] = 0;
        tossed = false;
        toss = 1;
        tumbled += dt * 5;
        falls = true;
        drives(dt);
        return true;
    }

    /** It had wings while it lived. */
    private boolean feathered;

    /** From this wind on, blocks a second up or down, they spill half of it: folded, furled, or edge on. */
    private static final float SPILLS = 25;

    /** Only drifts, and slows down. */
    void drift(float quick, float dt) {
        glide(x, y, z, 0, quick, dt);
    }

    /** Goes on by as much as it is fast and the wind takes it, and stops at what is solid. */
    private void drives(float dt) {
        float rides = borne();
        double nx = x + (vx + wind[0] * rides) * dt;
        double ny = y + (vy + wind[1] * rides) * dt;
        double nz = z + (vz + wind[2] * rides) * dt;
        if (!fits(x, y, z)) {
            frees(dt);
            return;
        }
        if (!fits(nx, ny, nz)) {
            struck = true;
            if (tossed) {
                boolean up = !fits(x, ny, z);
                dashes(up ? Math.abs(vy + wind[1] * rides) : Math.hypot(vx + wind[0] * rides, vz + wind[2] * rides));
            }
            if (fits(nx, ny, z)) {
                nz = z;
                vz *= -0.2f;
            } else if (fits(x, ny, nz)) {
                nx = x;
                vx *= -0.2f;
            } else if (fits(nx, y, nz)) {
                ny = y;
                vy *= -0.2f;
            } else if (fits(x, ny, z)) {
                nx = x;
                nz = z;
                vx *= -0.2f;
                vz *= -0.2f;
            } else {
                vx *= -0.4f;
                vy *= -0.4f;
                vz *= -0.4f;
                return;
            }
            feels = 0;
        }
        x = nx;
        y = ny;
        z = nz;
    }

    /** It is too near to something, or something has come down on it: it gets away from there, whatever it wanted. */
    private void frees(float dt) {
        double bx = 0;
        double by = 0;
        double bz = 0;
        double w = Math.max(0.6, room());
        for (int i = 0; i < 14; i++) {
            double a = i * 2.4;
            double h = 1 - 2 * (i + 0.5) / 14;
            double r = Math.sqrt(1 - h * h);
            double dx = Math.cos(a) * r;
            double dz = Math.sin(a) * r;
            int s = wall(x + dx * w, y + h * w, z + dz * w) ? -1 : 1;
            bx += dx * s;
            by += h * s;
            bz += dz * s;
        }
        double d = Math.max(1e-3, far(bx, by, bz));
        double go = 2.5 * dt;
        if (!wall(x + bx / d * go, y + by / d * go, z + bz / d * go) || wall(x, y, z)) {
            x += bx / d * go;
            y += by / d * go;
            z += bz / d * go;
        }
        vx *= 0.9f;
        vy *= 0.9f;
        vz *= 0.9f;
        feels = 0;
    }

    /** Its body turns to where it goes, and leans into that. */
    void heads(double dx, double dy, double dz, float quick, float dt) {
        double level = Math.hypot(dx, dz);
        double by = 0;
        if (level > 0.15) {
            by = Math.IEEEremainder(Math.atan2(dz, dx) - yaw, 2 * Math.PI);
            yaw += Math.clamp(by, -dt * quick * 1.6, dt * quick * 1.6);
        }
        bank += ((float) Math.clamp(by * 1.4, -0.9, 0.9) - bank) * Math.min(1, dt * quick);
        climb += ((float) Math.atan2(dy, Math.max(0.6, level)) - climb) * Math.min(1, dt * quick);
    }

    /** What it is in just there. */
    final int block(double px, double py, double pz) {
        return pit.world.getBlock((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz));
    }

    /** Dead, it does as anything does in water: it goes down, slowly, and stays where it comes to rest. Elsewhere it falls. */
    @Override
    boolean drifts(float dt) {
        if (blown(dt)) {
            return true;
        }
        if (snare != null && !snare.loose) {
            if (dead) {
                snare.tick(dt);
            }
            return true;
        }
        if (!dead || !VoxelType.isWater(block(x, y + 0.2, z))) {
            return false;
        }
        falls = false;
        vx *= 1 - Math.min(1, dt);
        vz *= 1 - Math.min(1, dt);
        vy += (-0.7f - vy) * Math.min(1, dt);
        if (!pit.blocked(x, y - 0.15, z) && !pit.missing(x, y - 0.3, z)) {
            y += vy * dt;
        }
        if (!pit.blocked(x + vx * dt, y + 0.2, z + vz * dt)) {
            x += vx * dt;
            z += vz * dt;
        }
        return true;
    }

    // ------------------------------------------------------------------ being drawn

    @Override
    Figure figure() {
        return body.figure();
    }

    @Override
    int[] coat() {
        return body.figure().colours();
    }

    /** Stands the first joint at its middle, in the air or in the water. */
    Affine afloat(double cx, double cy, double cz, float alpha) {
        Affine a = fallen(rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) turned(wasYaw, yaw, alpha), scale), 4);
        if (toss > 0.01f && (wings || falls)) {
            float over = (float) Math.IEEEremainder(tumbled, 2 * Math.PI) * toss;
            a.pitch(over).roll(0.8f * toss * (float) Math.sin(tumbled * 0.7));
        }
        return a;
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    @Override
    public Hide hide(Touch.Spot s) {
        return body.hides()[s.joint()];
    }

    @Override
    public int part(int joint) {
        return body.parts()[joint];
    }

    @Override
    public int[] hangs(int joint) {
        return body.hangs(joint);
    }

    @Override
    public int holds(int joint) {
        int on = body.on()[joint];
        return on < 0 || body.parts()[on] == TRUNK && body.parts()[joint] != TRUNK ? 0 : on;
    }

    @Override
    public void thrown(int part, float left, float ahead, float how) {
        rocked(left, ahead, how);
        bank += left * how * 0.3f;
    }

    @Override
    public void reels() {
        rocked((float) Math.sin(t * 7) * 0.6f, (float) Math.cos(t * 5) * 0.4f, 0.1f);
    }

    @Override
    public float lame() {
        return Math.max(0.15f, limps(body.legs(), 0.62f));
    }

    /** It gets away from whoever did that, if it can. */
    @Override
    public void maimed(Quarry by) {
        if (by != null) {
            scared(by.x(), by.y(), by.z(), 12);
        }
    }

    @Override
    public void dies(Quarry by) {
        prey = null;
        at = null;
        if (wings) {
            wings = false;
            feathered = true;
            falls = true;
        }
    }

    @Override
    public boolean knows(Quarry q) {
        return at == q || away(q) < 2.5;
    }

    @Override
    void struck(Quarry by, float harm) {
        if (by != null) {
            by.meets(creature(), true);
        }
    }

    /** Its kind's name in its own words, for checks. */
    @Override
    abstract Creature creature();

    /** What it is of its kind when nothing else is said. */
    static final List<Attack> HARMLESS = List.of();
}
