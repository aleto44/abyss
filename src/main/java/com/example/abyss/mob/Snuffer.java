package com.example.abyss.mob;

import com.example.abyss.life.Touch;
import com.example.abyss.life.Hide;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Sculpt;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * The snuffer: sleeps the day in a hollow with its mouth shut, and at night comes to the brightest light it can see, waddling, wet and in no hurry. It wants the
 * lamp, not whoever holds it: it gapes, long enough for anybody to take a step back, and swallows it. The lamp goes on burning in its throat while it
 * carries it home, where the others are that it swallowed before. Covered, a lamp is nothing to it; struck, it coughs one up.
 */
final class Snuffer extends Beast {

    private static final Figure FIGURE = Bodies.snuffer();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_SNUFFER);
    private static final float[][] SOLES = {{25, 1.6f, 13}, {-25, 1.6f, 13}, {27, 1.6f, -13}, {-27, 1.6f, -13}};
    private static final int[] DULL = FIGURE.colours();
    private static final int[] LIT = FIGURE.dyed(Bodies.THROAT_A, Sculpt.glow(0xfff2c4, 1), Bodies.THROAT_B, Sculpt.glow(0xffb04a, 0.7f), Bodies.THROAT_C, Sculpt.glow(0x8a4a26, 0.35f));
    private static final double SEES = 44;

    private enum Does {SLEEPS, SITS, COMES, GAPES, GULPS, HOME, OFF}

    private Does does = Does.SLEEPS;
    private float left;
    private float asks;
    private float gape;
    private double toX;
    private double toZ;
    private double lightX;
    private double lightY;
    private double lightZ;
    private Quarry holder;
    private Keeper.Bait bait;
    /** What it has in its throat. */
    private Item swallowed;
    private float hiccup;
    private boolean laid;

    Snuffer(Pit pit, Home home, int slot) {
        super(pit, home, slot, Bodies.UNIT * 0.92f, 25, 13, 0, -25, 13, 1, 27, -13, 1, -27, -13, 0);
    }

    @Override
    Creature creature() {
        return Creature.SNUFFER;
    }

    @Override
    float tough() {
        return 130;
    }

    @Override
    float weight() {
        return 2.6f;
    }

    @Override
    float wide() {
        return 0.5f;
    }

    @Override
    int firstLeg() {
        return Bodies.SNUFF_LEG;
    }

    @Override
    public int part(int joint) {
        return joint > Bodies.SNUFF_TAIL && joint < Bodies.SNUFF_LEG ? HEAD : super.part(joint);
    }

    @Override
    public int[] hangs(int joint) {
        return part(joint) == HEAD ? null : super.hangs(joint); // its head is all of its front
    }

    @Override
    double apart() {
        return 1.2;
    }

    @Override
    float tall() {
        return 1.05f;
    }

    @Override
    float reach() {
        return 2.2f;
    }

    @Override
    float stride(double speed) {
        return 1;
    }

    @Override
    float lift() {
        return 0.16f;
    }

    @Override
    float[][] soles() {
        return SOLES;
    }

    @Override
    float sinks() {
        return 0.35f;
    }

    @Override
    double turns() {
        return 1.9;
    }

    @Override
    boolean busy() {
        return swallowed != null;
    }

    /** What it swallowed in all those years lies about where it sleeps. */
    void hoard() {
        if (laid) {
            return;
        }
        laid = true;
        if (pit.robbed(home)) {
            return;
        }
        pit.rob(home);
        int n = 1 + (int) (home.dice(5) * 3);
        for (int i = 0; i < n; i++) {
            double r = home.dice(30 + i);
            Kind k = r < 0.4 ? Kind.GLOWCAP : r < 0.66 ? Kind.CANDLE : r < 0.84 ? Kind.LAMP : r < 0.93 ? Kind.CAP_LAMP : r < 0.975 ? Kind.BOTTLED_NOON : Kind.DARK_LANTERN;
            double a = home.dice(35 + i) * 6.28;
            pit.keeper.drop(new Item(k), home.x() + Math.cos(a) * 1.5, y + 0.4, home.z() + Math.sin(a) * 1.5, 0, 0, 0);
        }
    }

    @Override
    void lives(float dt) {
        left -= dt;
        asks -= dt;
        gape += ((does == Does.GAPES ? 1 : 0) - gape) * Math.min(1, dt * (does == Does.GAPES ? 3 : 14));
        wantsLies = does == Does.SLEEPS ? 1 : 0;
        switch (does) {
            case SLEEPS -> {
                stand();
                if (pit.night) {
                    does = Does.SITS;
                    left = 2;
                } else if (asks <= 0 && t % 9 < 0.2f) {
                    asks = 1;
                    pit.sound(Sound.SNUFFER_GURGLE, this, 0.25f, 0.7f);
                }
            }
            case SITS -> {
                stand();
                if (!pit.night) {
                    home(2);
                } else if (asks <= 0) {
                    asks = 0.4f;
                    looks();
                    if (does == Does.SITS && left <= 0) {
                        left = 6 + random.nextFloat() * 9;
                        if (away(home.x(), home.z()) > 12) {
                            home(1.3f);
                        } else {
                            wantsLooks = (random.nextFloat() - 0.5f) * 1.6f;
                        }
                    }
                }
            }
            case COMES -> {
                if (asks <= 0) {
                    asks = 0.3f;
                    if (!looks()) {
                        // No light, nothing to come for.
                        does = Does.SITS;
                        left = 5;
                        break;
                    }
                }
                go(lightX, lightZ, 1.75f);
                if (away(lightX, lightZ) < 1.75) {
                    does = Does.GAPES;
                    left = 1.15f;
                    pit.sound(Sound.SNUFFER_GURGLE, this, 1, 1);
                } else if (stuckFor > 1) {
                    does = Does.SITS;
                    left = 6;
                    stuckFor = 0;
                }
            }
            case GAPES -> {
                stand();
                wantsRears = 0.12f;
                face(lightX, lightZ, dt, 2.4);
                if (left <= 0) {
                    wantsRears = 0;
                    does = Does.GULPS;
                    left = 0.5f;
                    pushed(lightX - x, lightZ - z, 9);
                }
            }
            case GULPS -> {
                if (swallowed == null) {
                    gulps();
                }
                if (left <= 0) {
                    if (swallowed != null) {
                        home(2.1f);
                    } else {
                        does = Does.SITS;
                        left = 1.2f;
                    }
                }
            }
            case HOME -> {
                go(toX, toZ, swallowed == null ? 1.6f : 2.1f);
                if (swallowed != null && (swallowed.kind() == Kind.FLARE || swallowed.kind() == Kind.TORCH)) {
                    // That was a mistake, and it is finding out.
                    hiccup += dt;
                    if ((int) (hiccup * 1.6f) != (int) ((hiccup - dt) * 1.6f)) {
                        pit.bits.burst(x + Math.cos(yaw) * 1.1, y + 0.8, z + Math.sin(yaw) * 1.1, Bits.SPARK, 5, 1.6f, random);
                        pit.sound(Sound.SNUFFER_COUGH, this, 0.7f, 1.2f);
                    }
                    if (hiccup > 3.2f) {
                        coughs(null);
                        flees(x + Math.cos(yaw), z + Math.sin(yaw));
                        break;
                    }
                }
                if (away(toX, toZ) < 1.4 || stuckFor > 2) {
                    if (swallowed != null) {
                        pit.keeper.drop(swallowed, x + Math.cos(yaw) * 1.1, y + 0.4, z + Math.sin(yaw) * 1.1, 0, 0.5f, 0);
                        swallowed = null;
                        asks = 25; // it lies there to be looked at
                    }
                    does = pit.night ? Does.SITS : Does.SLEEPS;
                    left = 20;
                    stuckFor = 0;
                }
            }
            case OFF -> {
                go(toX, toZ, 3.1f);
                if (left <= 0 || away(toX, toZ) < 1 || stuckFor > 1) {
                    home(1.8f);
                }
            }
        }
    }

    private void home(float speed) {
        does = Does.HOME;
        toX = home.x();
        toZ = home.z();
        stuckFor = 0;
    }

    /** Finds the brightest light it can see. */
    private boolean looks() {
        double best = 0;
        holder = null;
        bait = null;
        for (Quarry q : pit.quarries) {
            if (q.there() && q.glare() > 0 && !q.hidden()) {
                double d = away(q);
                double s = Math.min(q.glare(), SEES) / (d + 4);
                if (d < Math.min(q.glare(), SEES) && s > best && pit.clear(x, y + 0.9, z, q.x(), q.y() + 1.2, q.z())) {
                    best = s;
                    holder = q;
                    lightX = q.x();
                    lightY = q.y() + 1;
                    lightZ = q.z();
                }
            }
        }
        for (Keeper.Bait b : pit.keeper.burning(x, y, z, SEES)) {
            double d = Math.sqrt((b.x() - x) * (b.x() - x) + (b.y() - y) * (b.y() - y) + (b.z() - z) * (b.z() - z));
            double s = Math.min(b.far() * 2.4, SEES) / (d + 4);
            if (b.take() != null && Math.hypot(b.x() - home.x(), b.z() - home.z()) > 4 && Math.abs(b.y() - y) < 5 && s > best && d < b.far() * 2.4 && pit.clear(x, y + 0.9, z, b.x(), b.y() + 0.3, b.z())) {
                best = s;
                holder = null;
                bait = b;
                lightX = b.x();
                lightY = b.y();
                lightZ = b.z();
            }
        }
        if (best <= 0 || Math.hypot(lightX - home.x(), lightZ - home.z()) > 75) {
            return false;
        }
        if (does == Does.SITS) {
            does = Does.COMES;
            stuckFor = 0;
            pit.sound(Sound.SNUFFER_GURGLE, this, 0.6f, 1.15f);
        }
        return true;
    }

    private void gulps() {
        double d = Math.hypot(lightX - x, lightZ - z);
        if (holder != null) {
            if (holder.there() && holder.glare() > 0 && away(holder) < 1.9) {
                swallowed = holder.snuffed();
                if (swallowed != null) {
                    holder.notes("It has swallowed your light.");
                }
            }
        } else if (bait != null && d < 1.9) {
            swallowed = bait.take().get();
        }
        if (swallowed != null) {
            hiccup = 0;
            shows(Creature.SNUFFER);
            pit.sound(Sound.SNUFFER_GULP, this, 1, 1);
        }
    }

    private void coughs(Quarry by) {
        if (swallowed == null) {
            return;
        }
        float vx = (float) Math.cos(yaw) * 3;
        float vz = (float) Math.sin(yaw) * 3;
        pit.keeper.drop(swallowed, x + Math.cos(yaw) * 1.2, y + 0.7, z + Math.sin(yaw) * 1.2, vx, 2.2f, vz);
        swallowed = null;
        gape = 1;
        pit.sound(Sound.SNUFFER_COUGH, this, 1, 0.9f);
        pit.bits.burst(x + Math.cos(yaw) * 1.1, y + 0.7, z + Math.sin(yaw) * 1.1, Bits.SLIME, 9, 1.8f, random);
    }

    /** It lets go what it has in its mouth, and wants to be home. */
    @Override
    void boom(double fx, double fy, double fz, double d) {
        if (does == Does.SLEEPS && d > 45) {
            return; // it only turns over
        }
        coughs(null);
        asks = 20;
        if (d < 40) {
            flees(fx, fz);
        } else {
            home(2.1f);
        }
    }

    @Override
    void startled(Mob by) {
        if (does != Does.OFF && does != Does.GAPES) {
            flees(by.x, by.z);
        }
    }

    private void flees(double fx, double fz) {
        does = Does.OFF;
        left = 5;
        stuckFor = 0;
        double a = Math.atan2(z - fz, x - fx);
        toX = x + Math.cos(a) * 14;
        toZ = z + Math.sin(a) * 14;
    }

    @Override
    boolean covets() {
        return true;
    }

    @Override
    boolean shaken() {
        coughs(null);
        does = Does.SITS;
        left = 4;
        return true;
    }

    @Override
    void struck(Quarry by, float harm) {
        coughs(by);
        flees(by == null ? x + Math.cos(yaw) : by.x(), by == null ? z + Math.sin(yaw) : by.z());
    }

    @Override
    public void dies(Quarry by) {
        coughs(by);
    }

    @Override
    void steps(int feet, double speed) {
        pit.sound(Sound.SNUFFER_STEP, this, 0.6f, 0.85f + random.nextFloat() * 0.3f);
    }

    @Override
    Sound voice() {
        return Sound.SNUFFER_COUGH;
    }

    @Override
    int[] crumbs() {
        return Bits.SLIME;
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    List<Item> keeps() {
        return swallowed == null ? List.of() : List.of(swallowed);
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return swallowed == null ? DULL : LIT;
    }

    @Override
    void lights(Lights to) {
        if (swallowed != null) {
            float[] rgb = Numbers.shines(swallowed.kind());
            float f = 0.75f + 0.1f * (float) Math.sin(t * 2.3);
            to.moving(x + Math.cos(yaw) * 0.6, y + 0.5, z + Math.sin(yaw) * 0.6, rgb[0] * f, rgb[1] * f * 0.8f, rgb[2] * f * 0.6f, 13, this);
        }
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        double px = mix(wasX, x, alpha) - cx;
        double py = mix(wasY, y, alpha) - cy;
        double pz = mix(wasZ, z, alpha) - cz;
        double speed = Math.hypot(vx, vz);
        float waddle = (float) (Math.min(1, speed) * Math.sin(t * 6.4));
        Affine b = rig.at[0].stand((float) px, (float) py, (float) pz, (float) turned(wasYaw, yaw, alpha), scale);
        float breath = 0.4f * (float) Math.sin(t * 1.1);
        fallen(b, 14).move(0, 17 - lies * 6 + breath + (float) Math.abs(waddle), -10).roll(waddle * 0.09f).turn(waddle * 0.07f).pitch(-rears + flinch * 0.6f);
        rig.joint(Bodies.JAW).pitch(gape * 0.62f + 0.03f * (float) Math.sin(t * 1.1));
        Affine throat = rig.joint(Bodies.THROAT);
        if (swallowed != null) {
            throat.scale(1.12f + 0.05f * (float) Math.sin(t * 2.3));
        } else if (gape > 0.2f) {
            throat.hide();
        }
        rig.joint(Bodies.SNUFF_TAIL).turn(-waddle * 0.35f + 0.1f * (float) Math.sin(t * 0.8));
        for (int k = 0; k < 2; k++) {
            float blink = t % 5.3f < 0.16f || does == Does.SLEEPS ? 1 : 0;
            rig.joint(Bodies.LID + k).move(0, does == Does.SLEEPS ? -4 : -gape * 3.4f, 0).pitch(blink * 0.7f).turn(wantsLooks * 0.3f);
        }
        for (int i = 0; i < 4; i++) {
            double[] f = gait.foot(i, alpha);
            float tx = (float) (f[0] - cx);
            float ty = (float) (f[1] - cy) + 1.6f * scale;
            float tz = (float) (f[2] - cz);
            if (dead || falls) {
                float[] w = rig.where(0, SOLES[i][0], 6, SOLES[i][2]);
                tx = w[0];
                ty = w[1];
                tz = w[2];
            }
            rig.reach(Bodies.SNUFF_LEG + i * 2, Bodies.SNUFF_LEG + i * 2 + 1, SOLES[i], tx, ty, tz, i % 2 == 0 ? 0.9f : -0.9f, 0.9f, 0);
        }
        return rig;
    }

    @Override
    float[] eyes(Rig r) {
        if (does == Does.SLEEPS) {
            return null;
        }
        float[] a = r.where(Bodies.LID, 12.6f, 32.4f, 19);
        float[] b = r.where(Bodies.LID + 1, -12.6f, 32.4f, 19);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2]};
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    @Override
    public Hide hide(Touch.Spot s) {
        return part(s.joint()) == TRUNK ? Hide.THICK : Hide.FLESH;
    }

    @Override
    public void maimed(Quarry by) {
        struck(by, 0);
    }

    @Override
    public boolean knows(Quarry q) {
        return does != Does.SLEEPS && does != Does.SITS;
    }

    /** It wants the light, and nobody's flesh. */
    @Override
    public List<Attack> attacks() {
        return List.of();
    }
}
