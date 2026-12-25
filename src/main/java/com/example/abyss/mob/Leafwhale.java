package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * A leafwhale, with her young behind the lights along her sides. Leaves fall from the forest that hangs over the sea, the current brings them together, and what
 * lives on them gathers under them: that is what she comes up through, with her mouth open. She sees next to nothing. By night she goes by what is lit, because what
 * is alive down there is, and a lamp on the water looks like supper. A blast sends all of them down at once, with whatever stands on them, and they stay there.
 */
final class Leafwhale extends Swimmer {

    enum Does {SWIMS, WAITS, RISES, GULPS, SINKS, LOOKS, FLEES}

    private static final Anatomy BODY = SeaBodies.leafwhale();
    static final Attack GULP = new Attack("mouth", Cut.Way.BLUNT, false, SeaBodies.LIP, 0.4f, true, 6, Attack.Stopped.SLOWED, true, "You were in among the leaves.");

    Does does = Does.SWIMS;
    private float left;
    private double round;
    private float mouth;
    private float beat;
    /** The drift of leaves: where, how thick by now, and how much of it is there still. */
    private double leafX;
    private double leafZ;
    float leaves;
    private boolean lamp;
    private float rests;
    /** For how long they stay down. The quiet that leaves up here is what the eels go by. */
    float fled;
    private boolean swallowed;

    Leafwhale(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 8f * (slot == 0 ? 1.12f : 0.4f + 0.05f * slot));
        round = home.along() + slot * 0.4;
        left = 14 + random.nextFloat() * 20;
    }

    private Leafwhale mother() {
        return (Leafwhale) first();
    }

    boolean young() {
        return first() != this;
    }

    @Override
    boolean place() {
        dry = !atSea();
        x = wasX = home.x() + Math.cos(round) * (dry ? slot * 6 : 16);
        z = wasZ = home.z() + Math.sin(round) * (dry ? slot * 6 : 16);
        y = wasY = dry ? home.y() + 3 : home.y() - 18;
        yaw = wasYaw = round + Math.PI / 2;
        return true;
    }

    /** What burns on the water, or just over it. */
    private double[] light(double within) {
        double[] best = null;
        double least = within;
        for (Quarry q : pit.quarries) {
            double d = Math.hypot(q.x() - x, q.z() - z);
            if (q.there() && q.glare() > 0 && d < least && Math.abs(q.y() - sea(q.x(), q.z())) < 7) {
                least = d;
                best = new double[]{q.x(), q.z()};
            }
        }
        for (Keeper.Bait b : pit.keeper.burning(x, sea(x, z), z, 30)) {
            double d = Math.hypot(b.x() - x, b.z() - z);
            if (d < least && Math.abs(b.y() - sea(b.x(), b.z())) < 6) {
                least = d;
                best = new double[]{b.x(), b.z()};
            }
        }
        return best;
    }

    /** While the Old One is above it. */
    private boolean under;

    @Override
    void minds() {
        Pit.Heard h = blast(380);
        if (h != null && h.at() > pit.age - 1 && does != Does.FLEES) {
            flees(h.x(), h.z());
            return;
        }
        if (does == Does.FLEES || dry) {
            return;
        }
        under = giant();
        if (under) {
            if (does == Does.WAITS) {
                does = Does.SWIMS;
                left = 30;
            }
            return;
        }
        Mob worst = null;
        if (young()) {
            for (Mob m : pit.near(this, 26)) {
                if (!m.dead && Web.eats(m.creature(), creature())) {
                    worst = m;
                }
            }
            if (worst != null) {
                afraid = 6; // to her, on the side away from it
            }
        }
        rests -= 0.4f;
        double[] l = rests > 0 ? null : light(pit.night ? 74 : 46);
        if (l == null) {
            lamp = false;
            return;
        }
        if (young()) {
            does = Does.LOOKS;
            left = 5;
            leafX = l[0];
            leafZ = l[1];
        } else if (pit.night && pit.day < 0.4f && food < FULL && (does == Does.SWIMS || does == Does.WAITS)) {
            lamp = true;
            leafX = l[0];
            leafZ = l[1];
            if (does == Does.SWIMS) {
                does = Does.WAITS;
                left = 16; // from underneath, and nobody who looks down can say they weren't told
            }
        } else if (does == Does.SWIMS && someYoung()) {
            does = Does.LOOKS;
            left = 26;
            leafX = l[0];
            leafZ = l[1];
        }
    }

    private boolean someYoung() {
        for (Mob m : pit.of(home)) {
            if (m != this && !m.dead && m instanceof Leafwhale w && w.does == Does.LOOKS) {
                return true;
            }
        }
        return false;
    }

    private void flees(double fx, double fz) {
        does = Does.FLEES;
        left = 14;
        fled = 170 + random.nextFloat() * 50;
        fearX = fx;
        fearZ = fz;
        lamp = false;
        if (!young()) {
            pit.sound(Sound.WHALE_SINGS, this, 1, 1.35f);
        }
    }

    @Override
    void lives(float dt) {
        left -= dt;
        fled -= dt;
        float open = does == Does.RISES ? 1 : 0.06f;
        mouth += (open - mouth) * Math.min(1, dt * (open > mouth ? 0.9f : 3.2f));
        beat += dt * (does == Does.FLEES ? 3.4f : does == Does.RISES ? 2.6f : 1.05f);
        boolean fed = does != Does.WAITS && does != Does.RISES || lamp;
        leaves = Math.clamp(leaves + (fed ? -dt * (does == Does.GULPS ? 0.9f : 0.1f) : dt * 0.05f), 0, 1);
        double top = sea(x, z);
        Leafwhale m = mother();
        if (young() && does != Does.FLEES && does != Does.LOOKS) {
            behind(m, dt);
            return;
        }
        switch (does) {
            case SWIMS -> {
                round += dt * 0.045;
                swims(home.x() + Math.cos(round) * 34, top - (under ? 74 : 17) - 5 * Math.sin(t * 0.05), home.z() + Math.sin(round) * 34, 2.1, 0.5f, dt);
                if (left <= 0) {
                    pit.sound(Sound.WHALE_SINGS, this, 0.7f, 0.85f + random.nextFloat() * 0.3f);
                    if (pit.day > 0.3f || dry || random.nextInt(3) == 0) {
                        // Where the leaves are coming together.
                        does = Does.WAITS;
                        left = 24;
                        lamp = false;
                        double a = round + 0.9 + random.nextDouble();
                        double r = 12 + random.nextDouble() * 26;
                        leafX = home.x() + Math.cos(a) * r;
                        leafZ = home.z() + Math.sin(a) * r;
                    } else {
                        left = 40;
                    }
                }
            }
            case WAITS -> {
                // Round under them, deeper and deeper, and then straight up.
                double a = t * 0.24;
                double r = left > 7 ? 11 : 2;
                swims(leafX + Math.cos(a) * r, top - 25, leafZ + Math.sin(a) * r, left > 7 ? 2.6 : 3.4, 0.9f, dt);
                if (left < 7 && random.nextFloat() < dt * (9 - left) * 1.6f) {
                    double b = random.nextDouble() * 6.28;
                    double q = random.nextDouble() * 4;
                    pit.bits.burst(leafX + Math.cos(b) * q, sea(leafX, leafZ) + 0.1, leafZ + Math.sin(b) * q, FOAM, 2, 0.8f, random); // bubbles
                }
                if (left <= 0) {
                    does = Does.RISES;
                    left = 9;
                    swallowed = false;
                }
            }
            case RISES -> {
                double d = Math.hypot(leafX - x, leafZ - z);
                swims(leafX, top + 9, leafZ, y > top - 9 ? 7 : 5, 1.6f, dt);
                double[] at = lips();
                if (at[1] > sea(at[0], at[2]) - 1.2) {
                    takes(at);
                }
                if (at[1] > sea(at[0], at[2]) + 2.6 || left <= 0 || d > 30) {
                    does = Does.GULPS;
                    left = 2.4f;
                    rests = 25;
                    pit.sound(Sound.WHALE_BREACHES, this, 1, 0.9f + random.nextFloat() * 0.2f);
                    pit.cry(this, 90);
                    shows(80);
                    for (int i = 0; i < 9; i++) {
                        double a = i * 0.7;
                        splash(at[0] + Math.cos(a) * 3, at[2] + Math.sin(a) * 3, 12, 5);
                    }
                    food = Math.min(1, food + 0.35f);
                }
            }
            case GULPS -> {
                swims(x + Math.cos(yaw) * 9, top - 3, z + Math.sin(yaw) * 9, 3, 1.1f, dt);
                if (left <= 0) {
                    does = Does.SINKS;
                    left = 16;
                    splash(x, z, 46, 5);
                }
            }
            case SINKS -> {
                swims(x + Math.cos(yaw) * 20, top - 24, z + Math.sin(yaw) * 20, 2.6, 0.7f, dt);
                if (left <= 0) {
                    does = Does.SWIMS;
                    left = 40 + random.nextFloat() * 50;
                    round = Math.atan2(z - home.z(), x - home.x());
                }
            }
            case LOOKS -> {
                // The young all round it, just under the water; and then her, from far below, to see what they have there.
                double a = t * (young() ? 0.5 : 0.18) + slot * 2.1;
                double r = young() ? 5 + slot : left > 9 ? 13 : 3;
                swims(leafX + Math.cos(a) * r, top - (young() ? 1.7 : left > 9 ? 13 : 4.6), leafZ + Math.sin(a) * r, young() ? 3.2 : 2, 1, dt);
                if (left <= 0) {
                    does = Does.SWIMS;
                    left = 30;
                    rests = young() ? 6 : 60;
                }
            }
            case FLEES -> {
                double a = Math.atan2(z - fearZ, x - fearX);
                boolean away = fled < 12;
                swims(x + Math.cos(a) * (left > 0 ? 20 : 4), away ? top - 20 : top - 120, z + Math.sin(a) * (left > 0 ? 20 : 4), away ? 2.5 : left > 0 ? 7 : 2, 1.2f, dt);
                if (left > 0) {
                    takesAlong();
                }
                if (fled <= 0) {
                    does = Does.SWIMS;
                    left = 20;
                }
            }
        }
        for (Quarry q : pit.quarries) {
            if (q.there() && away(q) < 45) {
                q.meets(creature(), false);
            }
        }
    }

    /** Through the water or, at the top of a rise, a little way out of it. */
    private void swims(double tx, double ty, double tz, double speed, float quick, float dt) {
        glide(tx, dry ? Math.max(ty, home.y() + 2) : ty, tz, speed, quick, dt);
    }

    private void behind(Leafwhale m, float dt) {
        // Beside her tail, one on each side, where her lights are; and close in under her fin when something is after it.
        double s = slot % 2 == 0 ? 1 : -1;
        double c = Math.cos(m.yaw);
        double n = Math.sin(m.yaw);
        double back = afraid > 0 ? -1 : 5 + slot * 2.5;
        double side = (afraid > 0 ? 2.5 : 4.5) * s;
        boolean up = m.does == Does.RISES || m.does == Does.GULPS || m.does == Does.WAITS;
        double ty = Math.min(m.y - (afraid > 0 ? 1.5 : 0), sea(x, z) - (up ? 14 : 2));
        double d = far(m.x - x, m.y - y, m.z - z);
        swims(m.x - c * back - n * side, ty, m.z - n * back + c * side, d > 20 ? 5 : afraid > 0 ? 4.4 : 2.5, 1.3f, dt);
        does = m.does == Does.FLEES ? Does.FLEES : Does.SWIMS;
        if (does == Does.FLEES) {
            fled = m.fled;
            left = m.left;
            fearX = m.fearX;
            fearZ = m.fearZ;
        }
        if (random.nextFloat() < dt * 0.03f) {
            pit.sound(Sound.WHALE_SINGS, this, 0.4f, 1.9f);
        }
    }

    /** Where its mouth is. */
    private double[] lips() {
        double c = Math.cos(climb);
        double far = 50 * scale;
        return new double[]{x + Math.cos(yaw) * c * far, y + Math.sin(climb) * far, z + Math.sin(yaw) * c * far};
    }

    private void takes(double[] at) {
        for (Quarry q : pit.quarries) {
            if (q.there() && far(q.x() - at[0], q.y() - at[1], q.z() - at[2]) < 3.4) {
                q.hauled((float) (q.x() - at[0]) * 2, 8, (float) (q.z() - at[2]) * 2, 1);
                if (!swallowed) {
                    swallowed = true;
                    pit.hit(this, q, GULP); // and out again: that wasn't leaves
                    q.meets(creature(), true);
                }
            }
        }
    }

    /** Whoever stands on it goes down with it for a while. */
    private void takesAlong() {
        for (Quarry q : pit.quarries) {
            if (q.there() && far(q.x() - x, q.y() - y - girthUp(), q.z() - z) < 6 * size && vy < -1) {
                q.hauled(vx, vy, vz, 0.6f);
            }
        }
    }

    private double girthUp() {
        return 18 * scale;
    }

    @Override
    boolean lives(double px, double py, double pz) {
        return dry || py > sea(px, pz) - 6 && py < sea(px, pz) + 5 || super.lives(px, py, pz);
    }

    @Override
    double back(double left, double ahead) {
        double u = left / scale;
        double v = ahead / scale + 10;
        if (v < -50 || v > 60 || dead || Math.abs(climb) > 0.9) {
            return Double.NaN;
        }
        double r = v > 26 ? 18 * Math.sqrt(Math.max(0, 1 - Math.pow((v - 46) / 27, 2) * (v > 46 ? 1 : 0))) : 18 * Math.pow(Math.max(0, 1 - Math.clamp((42 - v) / 108, 0, 1) + 0.04), 0.8);
        double e = 1 - u * u / Math.max(0.1, r * r);
        return e < 0.1 ? Double.NaN : (r * Math.sqrt(e) + (v - 10) * Math.tan(climb)) * scale;
    }

    @Override
    boolean carries() {
        return !dead && slot == 0;
    }

    @Override
    double belly() {
        return -18 * scale;
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        flees(by == null ? x + 1 : by.x(), by == null ? z : by.z());
        if (young() && !mother().dead && by != null) {
            mother().does = Does.LOOKS; // she comes to see who that was
            mother().left = 14;
            mother().leafX = by.x();
            mother().leafZ = by.z();
        }
    }

    @Override
    double room() {
        return 17 * scale;
    }

    @Override
    Creature creature() {
        return Creature.LEAFWHALE;
    }

    @Override
    float sight() {
        return 12;
    }

    @Override
    float tough() {
        return young() ? 90 : 700;
    }

    @Override
    float weight() {
        return slot == 0 ? 220 : 12;
    }

    @Override
    float wide() {
        return 17 * scale;
    }

    @Override
    float tall() {
        return 17 * scale;
    }

    @Override
    float reach() {
        return 90 * scale;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.WHALE_SINGS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.WHALE, Inks.WHALE2, Inks.MOSS_B};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = afloat(cx, cy, cz, alpha);
        if (!dead) {
            b.pitch(-climb).roll(-bank * 0.5f);
        }
        rig.joint(SeaBodies.LIP).pitch(0.16f * mouth - (1 - mouth) * 0.3f);
        rig.joint(SeaBodies.LIP + 1).pitch(-0.2f * mouth + (1 - mouth) * 0.26f);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            rig.joint(SeaBodies.WHALE_FIN + i).roll(s * (0.18f * (float) Math.sin(beat * 0.5 + 0.6) - 0.1f)).turn(-s * 0.15f - s * bank * 0.3f);
        }
        for (int i = 0; i < SeaBodies.WHALE_TAILS; i++) {
            rig.joint(SeaBodies.WHALE_TAIL + i).pitch((0.07f + 0.07f * i) * (float) Math.sin(beat - 0.7 - i * 0.7) * (dead ? 0 : 1)).turn(bank * 0.12f);
        }
        Affine l = rig.at[SeaBodies.DRIFT];
        if (leaves < 0.02f || slot != 0) {
            l.hide();
        } else {
            double top = sea(leafX, leafZ);
            l.stand((float) (leafX - cx), (float) (top + 0.12 - cy), (float) (leafZ - cz), (float) (t * 0.05), 1 / 8f * (0.35f + 0.75f * leaves));
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(GULP);
    }
}
