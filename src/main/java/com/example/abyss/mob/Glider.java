package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import java.util.List;

/**
 * A throat glider. It can't fly, it can only fall well: so it hangs in a hollow of the wall until the front of the out-breath has gone by, is out while that carries it, and is back in there before it has died down. From up
 * there it takes what the wind brings, sweeps out of their flock and Risers at night, the moths about a lamp, and it comes down on whatever makes a noise on the wall:
 * most of what does that is hurt or about to fall.
 */
final class Glider extends Deep {

    private static final Anatomy BODY = ThroatBodies.glider();
    /** How hard the breath has to blow for it to hold it up. */
    static final float LIFTS = 0.02f;
    /** It leaves the wall once it blows no harder than this. */
    private static final float EASES = 0.62f;

    enum Does {CLINGS, SOARS, SWOOPS, SNATCHES, CLIMBS, HOMES}

    private Does does = Does.CLINGS;
    private Hold on;
    private double round;
    private final double out;
    private final double high;
    private final int way;
    private final float late;
    private float left;
    private float spread;
    private float flaps;
    /** Where it heard something, and how often it has been down for that. */
    private double noiseX;
    private double noiseY;
    private double noiseZ;
    private int tries;
    private float sulks;
    private boolean raked;
    private boolean cried;

    Glider(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, ThroatBodies.SMALL * 1.2f);
        wings = true;
        out = 24 + random.nextDouble() * 18;
        high = (random.nextDouble() - 0.35) * 34;
        way = random.nextInt(5) == 0 ? -1 : 1;
        late = 4 + random.nextFloat() * 11;
        round = home.along();
        food = 0.2f + 0.5f * random.nextFloat();
    }

    /** Whether there is wall behind both its wings, and nothing before them. */
    private boolean spread(Hold h) {
        for (int s = -1; s <= 1; s += 2) {
            double px = h.x() - h.nz() * 0.7 * s;
            double pz = h.z() + h.nx() * 0.7 * s;
            if (!pit.blocked(px - h.nx() * 0.4, h.y(), pz - h.nz() * 0.4) || pit.blocked(px + h.nx() * 0.5, h.y(), pz + h.nz() * 0.5) || pit.blocked(h.x() + h.nx() * 2, h.y(), h.z() + h.nz() * 2)) {
                return false;
            }
        }
        return true;
    }

    @Override
    boolean place() {
        // Each its own hollow, or the shadow of one that is taken.
        for (int i = 0; i < 16 && on == null; i++) {
            double a = home.along() + (slot == 0 && i == 0 ? 0 : (random.nextDouble() - 0.5) * 1.1);
            double py = home.y() + (slot == 0 && i == 0 ? 0 : (random.nextDouble() - 0.5) * 30);
            double r = pit.pictured() ? 0 : ThroatGenerator.wallAt((int) py, (float) a) - 5;
            Hold h = pit.pictured() ? Hold.near(pit, home.x() + slot * 0.8, py + 1.2, home.z(), 8) : Hold.onto(pit, Math.cos(a) * r, py, Math.sin(a) * r, Math.cos(a), 0, Math.sin(a), 13);
            // In deep, out of the wind, before all others.
            if (h != null && (i > 9 || pit.pictured() || Math.hypot(h.x(), h.z()) > r + 6.2) && Math.abs(h.ny()) < 0.8 && (i > 12 || spread(h)) || h != null && pit.pictured()) {
                on = h;
            }
        }
        if (on == null) {
            return false;
        }
        cling();
        wasX = x;
        wasY = y;
        wasZ = z;
        return true;
    }

    private void cling() {
        does = Does.CLINGS;
        x = on.x() + on.nx() * 0.12;
        y = on.y() + on.ny() * 0.12;
        z = on.z() + on.nz() * 0.12;
        vx = vy = vz = 0;
        climb = bank = 0;
        left = late;
    }

    /** Whether it is out just now: on what is left of the out-breath once the worst is over, and in the still air after that. */
    boolean carried() {
        float now = pit.keeper.seconds();
        float flow = Breath.flow(now, tube());
        return Breath.stage(now) == Breath.Stage.LULL || flow > LIFTS && flow < EASES && Breath.flow(now + 2, tube()) <= flow;
    }

    @Override
    float holdsOut() {
        return EASES + 0.03f;
    }

    @Override
    void minds() {
        super.minds();
        sulks -= 0.45f;
        at = nearest(46);
        if (at != null && !sees(at, 40, 0.6f)) {
            at = null;
        }
        if (does != Does.SOARS || sulks > 0 || afraid > 0) {
            return;
        }
        Pit.Heard h = pit.din(this, 1.7f, 12);
        if (h != null && far(h.x() - x, h.y() - y, h.z() - z) < 58 && risks(h.x(), h.y(), h.z())) {
            // It is on its way there; whoever keeps still now may be passed over.
            noiseX = h.x();
            noiseY = h.y();
            noiseZ = h.z();
            does = Does.SWOOPS;
            left = 5;
            raked = cried = false;
        } else if (prey != null && !prey.dead && risks(prey.x, prey.y, prey.z)) {
            does = Does.SNATCHES;
            left = 7;
        }
    }

    /** Whether it goes down there: what moves by a net is in it, or soon will be. Only one that is starving forgets that. */
    private boolean risks(double px, double py, double pz) {
        if (!pit.nets.beside(px, py, pz, 4.5) && !pit.nets.between(x, y, z, px, py, pz, 1.5)) {
            return true;
        }
        if (random.nextFloat() < 0.5f * (0.3f - food)) {
            careless = 5;
            return true;
        }
        return false;
    }

    /** What sits fast under a shell, or hangs in a net already, isn't worth the fall. */
    @Override
    boolean may(Mob m) {
        return !(m instanceof Limpet l && l.isShut()) && (m.tough() < 60);
    }

    @Override
    void lives(float dt) {
        left -= dt;
        boolean air = does != Does.CLINGS;
        spread += ((air ? 1 : 0) - spread) * Math.min(1, dt * 5);
        flaps += dt * (does == Does.CLIMBS || does == Does.HOMES ? 9 : 1.3f);
        double go = Math.cos(round) * out;
        switch (does) {
            case CLINGS -> {
                x = on.x() + on.nx() * 0.12;
                y = on.y() + on.ny() * 0.12;
                z = on.z() + on.nz() * 0.12;
                if (!carried()) {
                    left = late;
                }
                if (carried() && left <= 0 && afraid <= 0 || afraid > 0 && startled()) {
                    does = Does.SOARS;
                    vx = on.nx() * 5;
                    vy = 2;
                    vz = on.nz() * 5;
                    left = 3;
                    shows(50);
                    pit.sound(Sound.GLIDER_CRY, this, 0.6f, 0.9f + random.nextFloat() * 0.25f);
                }
            }
            case SOARS -> {
                round += way * dt * 7.5 / out;
                double py = home.y() + high + Math.sin(t * 0.21 + slot) * 9;
                double tx = go;
                double tz = Math.sin(round) * out;
                if (pit.pictured()) {
                    tx += home.x();
                    tz += home.z();
                    py = home.y() + 5 + slot;
                }
                Quarry lamp = at != null && pit.moths(at) > 0 && food < 0.9f ? at : null;
                if (lamp != null) {
                    // Moths, about somebody's lamp: it goes round and through them, and takes them as they come.
                    tx = lamp.x() + Math.cos(t * 1.1 + slot) * 5;
                    tz = lamp.z() + Math.sin(t * 1.1 + slot) * 5;
                    py = lamp.y() + 2.4 + Math.sin(t * 0.9);
                }
                glide(tx, py, tz, 9, 1.6f, dt);
                feeds(dt);
                if (left < 0 && random.nextFloat() < dt * 0.06f) {
                    pit.sound(Sound.GLIDER_CRY, this, 0.5f, 0.85f + random.nextFloat() * 0.3f);
                }
                if (!carried() || afraid > 0) {
                    does = Does.HOMES;
                }
            }
            case SWOOPS -> {
                Quarry q = null;
                for (Quarry one : pit.quarries) {
                    if (one.there() && !one.hidden() && far(one.x() - noiseX, one.y() - noiseY, one.z() - noiseZ) < 5) {
                        q = one;
                    }
                }
                double tx = q == null ? noiseX : q.x();
                double ty = q == null ? noiseY : q.y() + 1.1;
                double tz = q == null ? noiseZ : q.z();
                double d = far(tx - x, ty - y, tz - z);
                if (!cried && d < 30) {
                    cried = true;
                    pit.sound(Sound.GLIDER_CRY, this, 1, 1.25f); // that is what gives it away
                }
                glide(tx, ty, tz, 9 + 6 * Math.min(1, d / 14), 3.2f, dt);
                Mob m = q == null ? there() : null;
                if (q != null && !raked && gets(q, RAKE, 0.8)) {
                    raked = true;
                    pit.hit(this, q, RAKE);
                    climbs();
                } else if (m != null && far(m) < 1 + m.wide()) {
                    if (bites(m, 16)) {
                        food = Math.min(1, food + 0.3f);
                    }
                    climbs();
                } else if (d < 1.6 || left <= 0) {
                    climbs();
                }
            }
            case SNATCHES -> {
                if (prey == null || left <= 0) {
                    climbs();
                    break;
                }
                glide(prey.x, prey.y + prey.tall() * 0.5, prey.z, 13, 4, dt);
                if (far(prey) < 0.7 + prey.wide()) {
                    if (bites(prey, 20)) {
                        food = Math.min(1, food + Math.min(0.6f, 0.2f + prey.weight() * 0.4f));
                        prey.meat = 0; // it swallows that as it flies
                    }
                    shows(40);
                    climbs();
                }
            }
            case CLIMBS -> {
                glide(x + vx * 2, y + 9, z + vz * 2, 9, 2, dt);
                if (left <= 0) {
                    does = carried() ? Does.SOARS : Does.HOMES;
                    left = 3;
                }
            }
            case HOMES -> {
                double hx = on.x() + on.nx() * 1.2;
                double hy = on.y() + on.ny() * 1.2 + 0.3;
                double hz = on.z() + on.nz() * 1.2;
                double d = far(hx - x, hy - y, hz - z);
                glide(hx, hy, hz, Math.min(10, 2 + d), 3, dt);
                if (d < 0.9 && !gale()) {
                    cling();
                }
            }
        }
    }

    /** Whoever comes right up to it has it off the wall, whatever blows. */
    private boolean startled() {
        for (Quarry q : pit.quarries) {
            if (q.there() && far(q.x() - x, q.y() + 1 - y, q.z() - z) < 4) {
                return true;
            }
        }
        return false;
    }

    private void climbs() {
        does = Does.CLIMBS;
        left = 1.8f;
        vy = Math.max(vy, 3);
        // Twice, and then whatever it is isn't worth it.
        if (++tries >= 2) {
            tries = 0;
            sulks = 14;
        } else {
            sulks = 4;
        }
    }

    /** One of those that live there, near where the noise was. */
    private Mob there() {
        for (Mob m : pit.near(this, 3)) {
            if (!m.dead && !(m instanceof Glider) && m.weight() < 3 && may(m)) {
                return m;
            }
        }
        return null;
    }

    /** It goes through whatever drifts and flies there in its thousands with its mouth open. */
    private void feeds(float dt) {
        float there = pit.shoal(x, y, z);
        if (there > 0.2f && food < 1) {
            food = Math.min(1, food + there * dt * 0.02f);
            if (random.nextFloat() < dt * 0.5f) {
                pit.sound(Sound.TERN_CLACK, this, 0.5f, 1.3f);
                shows(30);
            }
        }
    }

    @Override
    boolean hunts() {
        return !dead && (does == Does.SWOOPS || does == Does.SNATCHES);
    }

    @Override
    float rides() {
        return 0.12f;
    }

    @Override
    boolean shuns() {
        return true;
    }

    @Override
    double span() {
        return 46 * scale;
    }

    @Override
    boolean rests() {
        return does == Does.CLINGS;
    }

    @Override
    void loosed() {
        does = Does.CLIMBS;
        left = 2;
        spread = 1;
        sulks = 40;
    }

    @Override
    boolean lives(double px, double py, double pz) {
        return true;
    }

    @Override
    Creature creature() {
        return Creature.GLIDER;
    }

    @Override
    float sight() {
        return 40;
    }

    @Override
    float dark() {
        return 0.6f;
    }

    @Override
    float ears() {
        return 26;
    }

    @Override
    float tough() {
        return 30;
    }

    @Override
    float weight() {
        return 0.5f;
    }

    @Override
    float wide() {
        return 0.4f;
    }

    @Override
    float tall() {
        return 0.5f;
    }

    @Override
    float reach() {
        return 1.2f;
    }

    @Override
    Sound voice() {
        return Sound.GLIDER_CRY;
    }

    @Override
    int[] crumbs() {
        return Bits.FUR;
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        if (does == Does.CLINGS && !carried()) {
            scared(x, y, z, 6);
        }
        does = Does.CLIMBS;
        left = 2;
        sulks = 20;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        if (snare != null) {
            return snare.pose(cx, cy, cz, alpha);
        }
        Affine a = rig.at[0];
        boolean air = spread > 0.35f && !dead;
        if (air || dead || on == null) {
            a = afloat(cx, cy, cz, alpha);
            a.pitch(-climb * (does == Does.SOARS ? 0.5f : 1)).roll(-bank);
        } else {
            // Head down on the wall, its belly to the rock.
            on.stand(a, cx, cy, cz, on.nx() * 0.2, -1, on.nz() * 0.2, scale).move(0, 1.4f, 0).roll((float) Math.sin(t * 0.9 + slot) * 0.04f);
        }
        rig.joint(ThroatBodies.HEAD).pitch(air ? climb * 0.4f : -0.7f).turn(air ? 0 : 0.7f * (float) (Math.sin(t * 0.6) * Math.sin(t * 0.23 + slot)));
        boolean falls = does == Does.SWOOPS || does == Does.SNATCHES;
        float beat = does == Does.CLIMBS || does == Does.HOMES ? (float) Math.sin(flaps) * 0.6f : (float) Math.sin(flaps) * 0.07f;
        float fold = dead ? 0.8f : 1 - spread;
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            rig.joint(k == 0 ? ThroatBodies.ARM_L : ThroatBodies.ARM_R).turn(s * (fold * 1.15f + (falls ? 0.55f : 0))).roll(s * ((falls ? 0.35f : 0.12f) + beat - fold * 0.5f));
            rig.joint(k == 0 ? ThroatBodies.HAND_L : ThroatBodies.HAND_R).turn(s * ((falls ? 0.5f : 0) - fold * 0.5f)).roll(s * (beat * 0.8f - fold * 0.3f));
        }
        rig.joint(ThroatBodies.RUDDER).turn(bank * 0.7f).pitch(air ? -climb * 0.3f : 0.35f);
        return rig;
    }

    @Override
    float[] eyes(Rig r) {
        float[] l = r.where(ThroatBodies.HEAD, 1.4f, 9.4f, 10.2f);
        float[] q = r.where(ThroatBodies.HEAD, -1.4f, 9.4f, 10.2f);
        return new float[]{l[0], l[1], l[2], q[0], q[1], q[2]};
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    private static final Attack RAKE = new Attack("rake", Cut.Way.POINT, false, ThroatBodies.HEAD, 0.3f, true, 4.5f, Attack.Stopped.TURNED, false, "It came down the wall at your noise, and the wall was the last you had hold of.");

    /** Without a wing it falls, and it is a long way. */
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
        return at == q || does == Does.SWOOPS;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(RAKE);
    }
}
