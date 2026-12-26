package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import java.util.List;

/**
 * A throat kite: three and a half to five blocks from wing to wing, and it hardly ever beats them. By day it goes round and round in the air that rises along one side of the shaft, up as
 * far as that carries it, and then slides off to the next place with air that rises. All families of a stretch of the shaft share one such place, a dozen or two of them turning one over
 * the other, until it moves on; a few always go somewhere by themselves. When it is hungry it folds up and
 * falls through one of the flocks, that part round it, and as often as not it comes out with nothing. It finds whatever is dead, and hangs over whatever is about to be:
 * whoever is fast in a net can look up and see it wait. It does nobody any harm. At night, for a while now and then, and whenever the breath blows hard, it sits on the wall.
 */
final class Kite extends Deep {

    private static final Anatomy BODY = ThroatBodies.kite();
    static final float SIZE = ThroatBodies.SMALL * 1.8f;
    /** Between these hours it is up. */
    private static final double WAKES = 6.2;
    private static final double SLEEPS = 19.1;

    enum Does {PERCHES, SOARS, SLIDES, STOOPS, WAITS, COMES_DOWN, FEEDS, HOMES}

    private Does does = Does.PERCHES;
    private Hold on;
    /** The air it goes round in: its middle, how wide that is and which way round. */
    private double midX;
    private double midZ;
    private double wide = 15;
    private double low;
    private int way = 1;
    private double round;
    private float left;
    private float beats;
    private float flaps;
    private float spread;
    private float folds;
    private float cries;
    private float rests;
    private Sweeps.Stream after;
    private boolean through;
    private int side;

    Kite(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, SIZE * (slot == 0 ? 1.42f : 1 + 0.25f * (float) home.dice(40 + slot)));
        wings = true;
        food = 0.35f + 0.6f * random.nextFloat();
        side = (int) (home.dice(3) * 5) + slot / 2; // they go up in twos
        rests = 40 + 160 * random.nextFloat();
    }

    @Override
    boolean place() {
        for (int i = 0; i < 24 && on == null; i++) {
            double a = home.along() + (random.nextDouble() - 0.5) * 0.9;
            double py = home.y() + (random.nextDouble() - 0.5) * 24;
            double r = pit.pictured() ? 0 : ThroatGenerator.wallAt((int) py, (float) Math.IEEEremainder(a, 2 * Math.PI)) - 7;
            Hold h = pit.pictured() ? Hold.near(pit, home.x() + slot * 1.6, py + 1.2, home.z(), 9) : Hold.onto(pit, Math.cos(a) * r, py, Math.sin(a) * r, Math.cos(a), 0, Math.sin(a), 16);
            // With room for its wings before it.
            if (h != null && (pit.pictured() || i > 18 || Math.abs(h.ny()) < 0.75 && !pit.blocked(h.x() + h.nx() * 2.6, h.y(), h.z() + h.nz() * 2.6))) {
                on = h;
            }
        }
        if (on == null) {
            return false;
        }
        perch();
        if (up() && !pit.pictured() && !braces()) {
            // It has been at it for a while when somebody comes by.
            finds();
            round = random.nextDouble() * 6.28;
            double px = midX + Math.cos(round) * wide;
            double pz = midZ + Math.sin(round) * wide;
            double py = home.y() + (random.nextDouble() - 0.5) * 34;
            if (fits(px, py, pz)) {
                x = px;
                y = py;
                z = pz;
                does = Does.SOARS;
                spread = 1;
                yaw = round + way * Math.PI / 2;
                left = 15 + random.nextFloat() * 40;
            }
        }
        wasX = x;
        wasY = y;
        wasZ = z;
        return true;
    }

    private boolean up() {
        return pit.hour > WAKES + 0.1 * slot && pit.hour < SLEEPS + 0.12 * slot;
    }

    private void perch() {
        does = Does.PERCHES;
        hangs();
        vx = vy = vz = 0;
        climb = bank = 0;
        left = 14 + random.nextFloat() * 30;
    }

    private void hangs() {
        x = on.x() + on.nx() * 0.25;
        y = on.y() + on.ny() * 0.25;
        z = on.z() + on.nz() * 0.25;
    }

    /** So high is a stretch of the shaft in which the air goes up in one place, and so many seconds it does. */
    private static final double STRETCH = 156;
    private static final double LASTS = 115;

    /** The next place where the air goes up: where the others are, but for a few. Whether it is another one than before. */
    private boolean finds() {
        if (random.nextFloat() < 0.18f) {
            finds(false);
            return true;
        }
        long stretch = (long) Math.floor(home.y() / STRETCH);
        long turn = (long) Math.floor((pit.age + stretch * 41) / LASTS);
        Home all = new Home(0, Home.Kind.KITES, 0, 0, 0, 0, stretch * 7919 + turn * 104729);
        double a = all.dice(1) * 2 * Math.PI;
        double wall = ThroatGenerator.wallAt((int) home.y(), (float) Math.IEEEremainder(a, 2 * Math.PI));
        double r = Math.max(0, Math.min(wall * 0.55, wall - 26));
        double wasX = midX;
        double wasZ = midZ;
        midX = Math.cos(a) * r;
        midZ = Math.sin(a) * r;
        wide = 8 + 8 * home.dice(20 + slot);
        way = all.dice(2) < 0.5 ? 1 : -1; // whoever shares it goes the same way round
        low = y;
        return Math.hypot(midX - wasX, midZ - wasZ) > 3;
    }

    /** One that is only for two of them: always near one side or another, never in the middle. */
    private void finds(boolean first) {
        side += first ? 0 : 1 + random.nextInt(3);
        double a = home.along() + side * 2.4 + home.dice(4 + side % 7);
        double wall = ThroatGenerator.wallAt((int) home.y(), (float) Math.IEEEremainder(a, 2 * Math.PI));
        wide = 11 + 7 * home.dice(20 + side % 5) + slot % 2 * 2.5;
        double r = Math.max(0, Math.min(wall * 0.62, wall - wide - 9));
        midX = Math.cos(a) * r;
        midZ = Math.sin(a) * r;
        way = home.dice(30 + side % 5) < 0.5 ? 1 : -1; // whoever shares it goes the same way round
        low = y;
    }

    @Override
    void minds() {
        super.minds();
        at = nearest(60);
        if (does != Does.SOARS && does != Does.SLIDES || afraid > 0 || braces()) {
            return;
        }
        // Whoever hangs in silk, or whatever lies there.
        for (Quarry q : pit.quarries) {
            if (q.there() && q.swathed() > 0.5f && Math.abs(q.y() - home.y()) < 70 && away(q) < 90) {
                does = Does.WAITS;
                left = 30;
                return;
            }
        }
        if (prey != null && prey.dead) {
            does = Does.WAITS;
            left = 6 + 6 * random.nextFloat();
            return;
        }
        if (food < 0.75f && random.nextFloat() < 0.012f + 0.05f * (0.75f - food)) {
            double[] p = new double[4];
            for (Sweeps.Stream s : pit.flocks()) {
                double u = s.at(0.5);
                if (s.seed < Wheels.COMING && !s.round && !Double.isNaN(u) && !s.sits()) {
                    s.place(u, p);
                    if (far(p[0] - x, p[1] - y, p[2] - z) < 95 && y > p[1] + 3) {
                        if (pit.nets.between(x, y, z, p[0] + (p[0] - x) * 0.2, p[1] - 9, p[2] + (p[2] - z) * 0.2, 5)) {
                            // There is a net before them, or right behind. It lets them be; or it is so hungry that it doesn't.
                            if (random.nextFloat() > 0.3f * (0.5f - food)) {
                                continue;
                            }
                            careless = 5;
                        }
                        after = s;
                        through = false;
                        does = Does.STOOPS;
                        left = 9;
                        pit.sound(Sound.KITE_CRY, this, 0.8f, 1.15f);
                        shows(90);
                        return;
                    }
                }
            }
        }
    }

    @Override
    boolean may(Mob m) {
        return false; // it is after nothing that can stand up to it; what is dead is another matter
    }

    @Override
    void lives(float dt) {
        left -= dt;
        rests -= dt;
        cries -= dt;
        boolean air = does != Does.PERCHES && does != Does.FEEDS;
        spread += ((air ? 1 : 0) - spread) * Math.min(1, dt * 4);
        folds += ((does == Does.STOOPS && !through ? 1 : 0) - folds) * Math.min(1, dt * 3.5f);
        boolean works = does == Does.HOMES || does == Does.COMES_DOWN || afraid > 0 || climb > 0.45f;
        // A few beats, and then nothing for a long time.
        if (air && beats < -5 - 6 * home.dice(slot + 50) - 3 * Math.sin(t)) {
            beats = 0.9f;
        }
        beats = works ? 0.5f : beats - dt;
        flaps += dt * 8.5f;
        if (air && cries < 0 && (at != null || random.nextFloat() < 0.2f)) {
            cries = 14 + random.nextFloat() * 40;
            pit.sound(Sound.KITE_CRY, this, 0.55f, 0.92f + random.nextFloat() * 0.16f);
            shows(70);
        }
        if (braces() && (does == Does.SOARS || does == Does.SLIDES || does == Does.WAITS || does == Does.COMES_DOWN || does == Does.FEEDS)) {
            does = Does.HOMES;
            left = 0;
        }
        switch (does) {
            case PERCHES -> {
                hangs();
                if (up() && left <= 0 && !braces() || afraid > 0) { // whoever frightens it off when it had better stay has it blown away
                    vx = on.nx() * 4;
                    vy = 0.5f;
                    vz = on.nz() * 4;
                    x += on.nx() * 1.5;
                    z += on.nz() * 1.5;
                    finds();
                    does = Does.SLIDES;
                    beats = 1.6f;
                    rests = 90 + random.nextFloat() * 200;
                }
            }
            case SOARS -> {
                round += way * dt * 8.5 / wide;
                // Up in it, turn by turn; those below catch up with those above, and at the top they hang.
                double top = pit.pictured() ? home.y() + 6 : home.y() + 24 + 3 * Math.sin(t * 0.17 + slot) - slot * 3.5;
                low = Math.min(top, low + dt * 1.1);
                double cx = pit.pictured() ? home.x() : midX;
                double cz = pit.pictured() ? home.z() : midZ;
                double drift = 3 * Math.sin(t * 0.09 + slot);
                glide(cx + drift + Math.cos(round) * wide, low, cz + Math.sin(round) * wide, 9, 1.5f, dt);
                double off = Math.hypot(cx + drift - x, cz - z);
                if (off > wide * 2) {
                    round = Math.atan2(z - cz, x - cx) + way * 0.5;
                }
                if (!up() || rests < 0) {
                    does = Does.HOMES;
                } else if (left <= 0) {
                    if (finds()) {
                        does = Does.SLIDES;
                    } else {
                        // It still carries: out of the top of it, and in again further down.
                        low = Math.max(home.y() - 20, y - 8 - 12 * random.nextFloat());
                        left = 20 + random.nextFloat() * 30;
                    }
                }
            }
            case SLIDES -> {
                // Straight across, and down a little all the way.
                double d = Math.hypot(midX - x, midZ - z);
                low = Math.max(home.y() - 24, y - 3.2);
                glide(midX, low, midZ, 11.5, 1.6f, dt);
                if (d < wide + 2 || left < -25) {
                    round = Math.atan2(z - midZ, x - midX) + way * 0.6;
                    low = y;
                    left = 25 + random.nextFloat() * 45;
                    does = Does.SOARS;
                }
            }
            case STOOPS -> stoops(dt);
            case WAITS -> {
                Quarry fast = null;
                for (Quarry q : pit.quarries) {
                    fast = q.there() && q.swathed() > 0.4f && away(q) < 120 ? q : fast;
                }
                if (fast == null && (prey == null || !prey.dead)) {
                    soarsHere();
                    break;
                }
                double px = fast != null ? fast.x() : prey.x;
                double py = fast != null ? fast.y() : prey.y;
                double pz = fast != null ? fast.z() : prey.z;
                round += way * dt * 8 / 10;
                glide(px + Math.cos(round) * 10, py + 11 + slot * 2.5, pz + Math.sin(round) * 10, 8.5, 1.7f, dt);
                if (fast == null && left <= 0) {
                    // Never where somebody stands beside it.
                    if (nobody(px, py, pz)) {
                        does = Does.COMES_DOWN;
                        left = 14;
                    } else {
                        left = 5;
                    }
                }
            }
            case COMES_DOWN -> {
                if (prey == null || !prey.dead || left <= 0 || !nobody(prey.x, prey.y, prey.z)) {
                    soarsHere();
                    break;
                }
                double d = far(prey);
                glide(prey.x, prey.y + 0.5 + prey.tall() * 0.4, prey.z, Math.min(9, 1.5 + d), 2.6f, dt);
                if (d < 1.3 + prey.wide()) {
                    does = Does.FEEDS;
                    left = 25;
                    vx = vy = vz = 0;
                }
            }
            case FEEDS -> {
                vx = vy = vz = 0;
                climb *= 0.9f;
                bank *= 0.9f;
                if (prey == null || left <= 0 || afraid > 0 || !nobody(prey.x, prey.y, prey.z) || eats(prey, dt)) {
                    prey = null;
                    vy = 3;
                    soarsHere();
                }
            }
            case HOMES -> {
                double hx = on.x() + on.nx() * 1.7;
                double hy = on.y() + 0.4;
                double hz = on.z() + on.nz() * 1.7;
                double d = far(hx - x, hy - y, hz - z);
                glide(hx, hy + Math.min(4, d * 0.15), hz, Math.min(10, 1.8 + d), 2.8f, dt);
                if (d < 1.1 && !gale()) { // in that wind there is no getting hold of anything
                    perch();
                } else if (left < -90) {
                    soarsHere(); // it can't get there
                    rests = 120;
                }
            }
        }
        if (afraid > 0 && air && does != Does.STOOPS && does != Does.SLIDES && !braces()) {
            finds(false);
            low = y + 6;
            does = Does.SLIDES;
            left = 0;
        }
    }

    /** Where something is that it has seen, and nothing else: for films and tests. */
    private double[] dives;

    void dives(double px, double py, double pz) {
        dives = new double[]{px, py, pz};
        does = Does.STOOPS;
        through = false;
        careless = left = 9;
        spread = 1;
    }

    private void soarsHere() {
        does = Does.SOARS;
        low = y;
        left = 12 + random.nextFloat() * 20;
        round = Math.atan2(z - midZ, x - midX);
        after = null;
    }

    private boolean nobody(double px, double py, double pz) {
        for (Quarry q : pit.quarries) {
            if (q.there() && far(q.x() - px, q.y() - py, q.z() - pz) < 9) {
                return false;
            }
        }
        return true;
    }

    /** Down on them with its wings half shut, right through the middle, and up again on the far side by nothing but its speed. */
    private void stoops(float dt) {
        if (dives != null) {
            glide(dives[0], dives[1], dives[2], 13 + 8 * Math.min(1, (9 - left) / 1.5), 3, dt);
            if (left <= 0 || y < dives[1] + 2) {
                dives = null;
                soarsHere();
            }
            return;
        }
        double[] p = new double[4];
        Sweeps.Stream now = null;
        for (Sweeps.Stream s : pit.flocks()) {
            now = after != null && s.seed == after.seed && s.party == after.party ? s : now;
        }
        double u = now == null ? Double.NaN : now.at(0.5);
        if (Double.isNaN(u) || left <= 0) {
            soarsHere();
            return;
        }
        now.place(u, p);
        double d = far(p[0] - x, p[1] - y, p[2] - z);
        if (!through) {
            glide(p[0], p[1], p[2], 13 + 10 * Math.min(1, (9 - left) / 1.5), 3, dt);
            if (d < 16) {
                pit.stooped(now.seed, vx, vy, vz);
            }
            if (d < 3 + p[3] * 0.5) {
                through = true;
                left = 2.4f;
                pit.keeper.sound(Sound.SWEEPS_PASS, x, y, z, 1, 1.1f);
                if (random.nextFloat() < 0.4f) {
                    food = Math.min(1, food + 0.35f);
                    pit.bits.burst(x, y, z, new int[]{0x57575c, 0x3a3a40}, 9, 1.6f, random);
                }
            }
        } else {
            glide(x + vx, y + 7, z + vz, 12, 1.4f, dt);
        }
    }

    /** Whether its wings are still. */
    boolean glides() {
        return beats <= 0;
    }

    @Override
    boolean hunts() {
        return !dead && does == Does.STOOPS;
    }

    @Override
    float rides() {
        return 0.1f;
    }

    @Override
    boolean lives(double px, double py, double pz) {
        return true;
    }

    @Override
    boolean shuns() {
        return true;
    }

    @Override
    double span() {
        return 58 * scale;
    }

    @Override
    boolean rests() {
        return does == Does.PERCHES || does == Does.FEEDS;
    }

    @Override
    void loosed() {
        soarsHere();
        spread = 1;
    }

    @Override
    double room() {
        return 0.9;
    }

    @Override
    Creature creature() {
        return Creature.KITE;
    }

    @Override
    float sight() {
        return 90;
    }

    @Override
    float dark() {
        return 0.15f;
    }

    @Override
    float ranges() {
        return 80;
    }

    @Override
    float lasts() {
        return 420;
    }

    @Override
    float tough() {
        return 26;
    }

    @Override
    float weight() {
        return 0.25f;
    }

    @Override
    float wide() {
        return 0.45f;
    }

    @Override
    float tall() {
        return 0.6f;
    }

    @Override
    float reach() {
        return 1.8f;
    }

    @Override
    Sound voice() {
        return Sound.KITE_CRY;
    }

    @Override
    int[] crumbs() {
        return new int[]{ThroatBodies.KITE, ThroatBodies.KITE_DARK, 0xd9cdb4};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        scared(by == null ? x : by.x(), by == null ? y : by.y(), by == null ? z : by.z(), 14);
        for (Mob m : pit.of(home)) {
            if (m != this && m instanceof Kite k) {
                k.scared(x, y, z, 8);
            }
        }
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        if (snare != null) {
            return snare.pose(cx, cy, cz, alpha);
        }
        Affine a = rig.at[0];
        boolean air = spread > 0.4f && !dead;
        if (air || dead || on == null || does == Does.FEEDS) {
            a = afloat(cx, cy, cz, alpha);
            a.pitch(-climb * (does == Does.STOOPS ? 1 : 0.55f)).roll(-bank * 1.15f);
        } else {
            // On the wall, head up, held by its claws and its tail.
            on.stand(a, cx, cy, cz, on.nx() * 0.55, 1, on.nz() * 0.55, scale).roll((float) Math.sin(t * 0.7 + slot) * 0.03f);
        }
        float looks = (float) (Math.sin(t * 0.7 + slot) * Math.sin(t * 0.31 + slot * 2));
        float eats = does == Does.FEEDS ? 0.5f + 0.5f * (float) Math.sin(t * 6) : 0;
        rig.joint(ThroatBodies.HEAD).pitch(air ? 0.12f + climb * 0.4f : eats).turn(0.55f * looks);
        // Still wings, held a little up, their tips feeling the air; then a few slow beats.
        float beat = beats > 0 ? (float) Math.sin(flaps) * 0.5f * Math.min(1, beats * 3) : (float) Math.sin(t * 1.7 + slot) * 0.035f;
        float fold = dead ? 0.7f : Math.max(1 - spread, 0);
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            float feels = 0.05f * (float) Math.sin(t * 3.1 + k * 2);
            rig.joint(k == 0 ? ThroatBodies.ARM_L : ThroatBodies.ARM_R).turn(s * (fold * 1.25f + folds * 0.75f)).roll(s * (0.13f + beat - fold * 0.35f));
            rig.joint(k == 0 ? ThroatBodies.HAND_L : ThroatBodies.HAND_R).turn(s * (fold * 0.25f + folds * 0.55f)).roll(s * (0.06f + feels + beat * 0.7f));
        }
        // It steers with its tail, all the time.
        rig.joint(ThroatBodies.RUDDER).roll(air ? 0.5f * bank + 0.12f * (float) Math.sin(t * 2.3 + slot) : 0).turn(air ? bank * 0.4f : 0).pitch(air ? -0.05f : 0.12f);
        return rig;
    }

    @Override
    float[] eyes(Rig r) {
        float[] l = r.where(ThroatBodies.HEAD, 1.5f, 9.6f, 10.8f);
        float[] q = r.where(ThroatBodies.HEAD, -1.5f, 9.6f, 10.8f);
        return new float[]{l[0], l[1], l[2], q[0], q[1], q[2]};
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    /** Without a wing it falls. */
    @Override
    public void maimed(Quarry by) {
        if (flesh != null && (flesh.level(WINGS) > 2 || flesh.level(WINGS + 1) > 2)) {
            wings = false;
            falls = true;
        }
    }

    @Override
    public float lame() {
        return flesh != null && (flesh.level(WINGS) > 1 || flesh.level(WINGS + 1) > 1) ? 0.6f : 1;
    }

    @Override
    public boolean knows(Quarry q) {
        return at == q;
    }

    @Override
    public List<Attack> attacks() {
        return HARMLESS;
    }
}
