package com.example.abyss.mob;

import com.example.abyss.life.Cut;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Hide;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Footing;
import com.example.abyss.sound.Sound;
import java.util.ArrayList;
import java.util.List;

/**
 * The packwearer: a crab that has outgrown shells and lives in lost luggage. Shut, it is somebody's pack on the ground, but that there are toes under it. A hand
 * on it, and it gets up and leaves, sideways, pinching whoever holds on; each blow shakes something out. When nobody is about it goes and fetches what lies around.
 */
final class Packwearer extends Mob {

    private static final Figure FIGURE = Bodies.packwearer();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_PACKWEARER);
    private static final int[][] COATS = {FIGURE.colours(), FIGURE.dyed(Bodies.PACK_A, 0x4f6660, Bodies.PACK_B, 0x3a4d48), FIGURE.dyed(Bodies.PACK_A, 0x8a6a4a, Bodies.PACK_B, 0x6a4c32)};
    private static final int MOST = 5;

    private enum Does {SHUT, RISES, RUNS, FETCHES}

    private Does does = Does.SHUT;
    private float left;
    private float asks;
    private float up;
    private double toX;
    private double toZ;
    private Loose wants;
    private float snaps;
    private Quarry pinched;
    private float cools;
    final List<Item> has = new ArrayList<>();
    /** What it picked up off the ground since: that is somebody's, and doesn't go away with it. */
    private final List<Item> fetched = new ArrayList<>();
    private boolean filled;
    private final Gait gait;
    private final float scale;
    private final int[] coat;

    Packwearer(Pit pit, Home home, int slot) {
        super(pit, home, slot);
        scale = Bodies.UNIT * size;
        coat = COATS[(int) (home.dice(20) * COATS.length)];
        float[] feet = new float[18];
        for (int k = 0; k < 6; k++) {
            int i = k % 3;
            feet[k * 3] = (k < 3 ? 1 : -1) * Bodies.crabFootX(i) * scale;
            feet[k * 3 + 1] = Bodies.crabFootZ(i) * scale;
            feet[k * 3 + 2] = (i + (k < 3 ? 0 : 1)) % 2;
        }
        gait = new Gait(feet);
    }

    /** What is in the pack: by how deep it was lost. Taken once, it is the crab's own bad luck. */
    void fill() {
        if (filled) {
            return;
        }
        filled = true;
        if (pit.robbed(home)) {
            return;
        }
        Kind[] common = {Kind.TORCH, Kind.DRESSING, Kind.PEG, Kind.CANDLE, Kind.FLARE, Kind.GLOWCAP, Kind.BREAD, Kind.COIL, Kind.HAMMER, Kind.KNIFE, Kind.WARM_SPOON, Kind.LOYAL_COIN, Kind.DRY_SOCK};
        int n = 2 + (int) (home.dice(6) * 3);
        for (int i = 0; i < n; i++) {
            Kind k = common[(int) (home.dice(50 + i) * common.length)];
            has.add(new Item(k).times(k.stack > 1 ? 1 + (int) (home.dice(60 + i) * Math.min(3, k.stack - 1)) : 1));
        }
        has.add(Item.coins(8 + (int) (home.dice(7) * (14 - y / 40))));
    }

    @Override
    Creature creature() {
        return Creature.PACKWEARER;
    }

    @Override
    float tough() {
        return 96;
    }

    @Override
    float weight() {
        return 1.2f;
    }

    @Override
    float wide() {
        return 0.42f;
    }

    @Override
    float tall() {
        return 1.35f;
    }

    @Override
    float reach() {
        return 1.7f;
    }

    @Override
    void live(float dt) {
        left -= dt;
        asks -= dt;
        cools -= dt;
        snaps = Math.max(0, snaps - dt);
        nips();
        up += Math.clamp((does == Does.SHUT ? 0 : 1) - up, -dt * 1.6f, dt * 3.4f);
        Quarry q = nearest(14);
        switch (does) {
            case SHUT -> {
                stand();
                if (q != null && away(q) < 1.25 && q.way() == Quarry.Way.GROUND && left <= 0) {
                    rises(q); // that was a foot
                } else if (q == null && asks <= 0) {
                    asks = 6 + random.nextFloat() * 8;
                    fetches();
                }
            }
            case RISES -> {
                stand();
                if (q != null && away(q) < 1.7 && cools <= 0 && left < 0.25f) {
                    pinches(q);
                }
                if (left <= 0) {
                    does = Does.RUNS;
                    left = 5 + random.nextFloat() * 2;
                    runs(q);
                }
            }
            case RUNS -> {
                go(toX, toZ, 4.1f);
                if (away(toX, toZ) < 1 || stuckFor > 0) {
                    if (q != null && away(q) < 1.8 && cools <= 0) {
                        pinches(q);
                    }
                    if (q != null && away(q) < 8) {
                        runs(q);
                    } else {
                        left = 0;
                    }
                }
                if (left <= 0 && (q == null || away(q) > 7)) {
                    shuts();
                }
            }
            case FETCHES -> {
                if (wants == null || !pit.keeper.lying().contains(wants) || q != null || left <= 0) {
                    shuts();
                } else {
                    go(wants.x, wants.z, 1.8f);
                    if (away(wants.x, wants.z) < 0.9) {
                        if (pit.keeper.take(wants)) {
                            fetched.add(wants.item);
                            pit.sound(Sound.CRAB_CLATTER, this, 0.4f, 1.2f);
                        }
                        shuts();
                    }
                }
            }
        }
    }

    /** Somebody tries to open the pack. */
    void touched(Quarry by) {
        if (does == Does.SHUT || does == Does.FETCHES) {
            rises(by);
            left = 0.3f;
        }
    }

    boolean shut() {
        return does == Does.SHUT && !dead;
    }

    private void shuts() {
        does = Does.SHUT;
        left = 1.5f;
        wants = null;
        stand();
    }

    private void rises(Quarry q) {
        does = Does.RISES;
        left = 0.55f;
        pit.sound(Sound.CRAB_CLATTER, this, 1, 1);
        if (q != null) {
            q.meets(Creature.PACKWEARER, true);
        }
    }

    /** It trusts in looking like a pack, until that is no use. */
    @Override
    void startled(Mob by) {
        if (does == Does.SHUT && Math.hypot(by.x - x, by.z - z) < 5) {
            rises(null);
        }
    }

    /** Down, and a pack: that has always helped so far. */
    @Override
    void boom(double fx, double fy, double fz, double d) {
        if (does != Does.SHUT) {
            pit.sound(Sound.CRAB_CLATTER, this, 0.8f, 0.8f);
        }
        shuts();
        pinched = null;
        left = 6 + random.nextFloat() * 5;
        asks = 20 + random.nextFloat() * 10;
    }

    private void runs(Quarry q) {
        double a = q == null ? random.nextDouble() * 6.28 : Math.atan2(z - q.z(), x - q.x()) + (random.nextDouble() - 0.5) * 1.3;
        toX = x + Math.cos(a) * 9;
        toZ = z + Math.sin(a) * 9;
        stuckFor = 0;
    }

    private void pinches(Quarry q) {
        cools = 2;
        snaps = 0.3f;
        pinched = q;
        pit.sound(Sound.CRAB_PINCH, this, 1, 1);
        pushed(q.x() - x, q.z() - z, (float) (away(q) * 6 * weight())); // it darts at them
    }

    /** Its claw closes on them if it gets there. */
    private void nips() {
        if (pinched == null) {
            return;
        }
        if (snaps <= 0 || !pinched.there()) {
            pinched = null;
        } else if (gets(pinched, PINCH, 0.45)) {
            Quarry q = pinched;
            pinched = null;
            pit.hit(this, q, PINCH);
        }
    }

    private void fetches() {
        if (has.size() + fetched.size() >= MOST) {
            return;
        }
        for (Loose l : pit.keeper.lying()) {
            if (l.rests() && l.item.kind().slots() <= 6 && Math.abs(l.y - y) < 2 && away(l.x, l.z) < 12 && !pit.keeper.kept(l.x, l.y, l.z)) {
                wants = l;
                does = Does.FETCHES;
                left = 20;
                stuckFor = 0;
                return;
            }
        }
    }

    /** It goes sideways, looking at what it runs from. */
    @Override
    double turns() {
        return 6;
    }

    private void drops(int n) {
        for (int i = 0; i < n && has.size() + fetched.size() > 0; i++) {
            double a = random.nextDouble() * 6.28;
            pit.keeper.drop(fetched.isEmpty() ? has.removeLast() : fetched.removeLast(), x, y + 0.9, z, (float) Math.cos(a) * 1.6f, 2.4f, (float) Math.sin(a) * 1.6f);
            pit.rob(home);
        }
    }

    @Override
    public int part(int joint) {
        return joint == Bodies.STALKS ? HEAD : joint >= Bodies.CRAB_LEG && joint < Bodies.STALKS ? LEGS + (joint - Bodies.CRAB_LEG) / 2 : TRUNK;
    }

    @Override
    public int[] hangs(int joint) {
        return part(joint) < LEGS ? null : holds(joint) == 0 ? new int[]{joint, joint + 1} : new int[]{joint};
    }

    @Override
    public int holds(int joint) {
        return part(joint) >= LEGS && (joint - Bodies.CRAB_LEG) % 2 == 1 ? joint - 1 : 0;
    }

    @Override
    void struck(Quarry by, float harm) {
        drops(1);
        if (does == Does.SHUT || does == Does.FETCHES) {
            rises(by);
        }
        left = Math.min(left, 0.3f);
    }

    @Override
    public void dies(Quarry by) {
        drops(2 * MOST);
    }

    @Override
    void follows(float dt) {
        if (falls || dead) {
            gait.hang(x, y, z, yaw + sideways(), 0.05f, dt);
        } else {
            gait.tick(pit.world, x, y, z, yaw + sideways(), vx, vz, dt, 0.9f, 0.14f);
        }
        if (gait.landed() > 0 && does != Does.SHUT) {
            pit.sound(Sound.CRAB_CLATTER, this, 0.3f, 1.3f + random.nextFloat() * 0.3f);
        }
    }

    /** How far its front is turned off the way it goes. */
    private double sideways() {
        return does == Does.RUNS || does == Does.FETCHES ? side() * 1.35 : 0;
    }

    private double shown;
    private float shownT;

    @Override
    Sound voice() {
        return Sound.CRAB_CLATTER;
    }

    @Override
    int[] crumbs() {
        return Bits.SHELL;
    }

    @Override
    List<Item> leaves() {
        return List.of(one(Kind.CATCH));
    }

    @Override
    String taking() {
        return "take the crab out of its pack";
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    List<Item> keeps() {
        return fetched;
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return coat;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        // It turns its side to where it goes in its own time.
        float dt = Math.clamp(t - shownT, 0, 0.1f);
        shownT = t;
        shown += (sideways() - shown) * Math.min(1, dt * 7);
        float e = up * up * (3 - 2 * up);
        double a = turned(wasYaw, yaw, alpha) + shown;
        float bob = (float) (Math.min(1, Math.hypot(vx, vz)) * Math.sin(t * 17) * 0.6);
        Affine b = rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) a, scale);
        fallen(b, 14).move(0, 14 - 13.5f * (1 - e) + bob, 0).pitch(-0.1f * e - flinch * 0.5f);
        rig.joint(Bodies.PACK).pitch(0.12f * e + bob * 0.03f).roll(bob * 0.05f);
        // Its eyes come out last.
        float out = Math.clamp(e * 1.6f - 0.4f, 0f, 1f);
        Affine stalks = rig.joint(Bodies.STALKS).move(0, -4 * (1 - out), -6 * (1 - out)).pitch(-0.12f * (float) Math.sin(t * 1.3)).scale(0.3f + 0.7f * out);
        if (out <= 0) {
            stalks.hide();
        }
        for (int k = 0; k < 2; k++) {
            float s = k == 0 ? 1 : -1;
            float snap = snaps > 0 ? (float) Math.sin(snaps / 0.3f * 3.14f) : 0;
            float wave = e * 0.12f * (float) Math.sin(t * 3 + k * 2);
            rig.joint(Bodies.CLAW + k * 2).turn(-s * (1 - e) * 1.1f).pitch(-0.5f * e + wave + 0.8f * (1 - e));
            rig.joint(Bodies.CLAW + k * 2 + 1).turn(s * (0.35f - 0.6f * snap) - s * 1.5f * (1 - e)).pitch(-0.35f * e + 0.6f * snap);
        }
        for (int k = 0; k < 6; k++) {
            int s = k < 3 ? 1 : -1;
            int i = k % 3;
            float[] sole = {s * Bodies.crabFootX(i), 0.6f, Bodies.crabFootZ(i)};
            double[] f = gait.foot(k, alpha);
            float tx = (float) (f[0] - cx);
            float ty = (float) (f[1] - cy) + 0.6f * scale;
            float tz = (float) (f[2] - cz);
            if (e < 1 || dead || falls) {
                // Drawn in under the pack, all but the toes.
                float[] w = rig.where(0, s * (dead ? 15 : 12.4f), dead ? 22 : 14.4f, dead ? sole[2] * 0.5f : sole[2] * 0.62f);
                float m = dead || falls ? 0 : e;
                tx = w[0] + (tx - w[0]) * m;
                ty = (dead ? w[1] : (float) (mix(wasY, y, alpha) - cy) + 0.02f) + (ty - (dead ? w[1] : (float) (mix(wasY, y, alpha) - cy) + 0.02f)) * m;
                tz = w[2] + (tz - w[2]) * m;
            }
            rig.reach(Bodies.CRAB_LEG + k * 2, Bodies.CRAB_LEG + k * 2 + 1, sole, tx, ty, tz, s * 0.6f, e < 0.3f && !dead ? 0.2f : 1, 0);
        }
        return rig;
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    private static final Attack PINCH = new Attack("pinch", Cut.Way.EDGE, true, Bodies.CLAW + 1, 0.3f, false, 2, Attack.Stopped.TURNED, false, "The pack had claws, and you were hurt already.");

    /** Its body and its claws are shell all round, but for the mouth below in front. What it wears is only a pack. Its legs are thin, and give way to an edge. */
    @Override
    public Hide hide(Touch.Spot s) {
        return s.joint() == Bodies.PACK ? Hide.CLOTH : s.joint() == Bodies.BODY && !(s.z() > 9 && s.y() < 12.8f) || s.joint() >= Bodies.CLAW && s.joint() < Bodies.CRAB_LEG ? Hide.SHELL : Hide.FLESH;
    }

    @Override
    public void thrown(int part, float left, float ahead, float how) {
        rocked(left, ahead, how);
    }

    @Override
    public void reels() {
        rocked((float) Math.sin(t * 6), 0.3f, 0.06f);
    }

    @Override
    public float lame() {
        return limps(6, 0.86f);
    }

    /** One leg of six is hardly missed. It runs all the same. */
    @Override
    public void maimed(Quarry by) {
        struck(by, 0);
    }

    @Override
    public boolean knows(Quarry q) {
        return does != Does.SHUT;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(PINCH);
    }
}
