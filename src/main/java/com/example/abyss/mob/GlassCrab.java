package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Footing;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;
import java.util.List;

/**
 * A glass crab. It rolls in lava that is just setting, and wears what stays on it, until it has grown and that splits. Whatever comes near makes it fold up into a
 * lump of black glass among all the other lumps of black glass, and it trusts in that so much that it stays one while somebody steps on it.
 */
final class GlassCrab extends Deep {

    enum Does {WALKS, NIBBLES, FOLDS, BATHES, SHEDS}

    private static final Anatomy BODY = BoilerBodies.crab();
    static final Attack CUTS = new Attack("glass", Cut.Way.EDGE, false, BoilerBodies.GLASS_COAT, 0.32f, false, 0, Attack.Stopped.TURNED, false, "It was a lump of glass, until you stepped on it.");

    Does does = Does.WALKS;
    private final Legs legs;
    private float left;
    private float folds;
    private double toX;
    private double toZ;
    /** How long it has worn its coat; NaN for as long as it has none. */
    private float coat;
    private float cuts;
    private Worms at;
    private int ring;
    private double[] lava;
    private float beat;

    GlassCrab(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 23f);
        Legs.Leg[] l = new Legs.Leg[6];
        for (int i = 0; i < 6; i++) {
            int s = i % 2 == 0 ? 1 : -1;
            int k = i / 2;
            // Each leg is one bent piece, so it only swings.
            l[i] = new Legs.Leg(BoilerBodies.CRAB_LEG + i, BoilerBodies.CRAB_LEG + i, s * 27, 1, 7 - k * 10, s, 0, 0, (k + (s > 0 ? 0 : 1)) % 2);
        }
        legs = new Legs(scale, l);
        coat = (float) home.dice(50 + slot) * 500;
        left = random.nextFloat() * 6;
    }

    @Override
    boolean place() {
        for (int i = 0; i < 24; i++) {
            double a = home.dice(60 + slot) * 6.28 + i * 2.4;
            double r = 2 + i * 0.4 + slot;
            double px = home.x() + Math.cos(a) * r;
            double pz = home.z() + Math.sin(a) * r;
            if (settle(px, home.y(), pz, 6, 8) && block(px, y - 0.5, pz) != VoxelType.LAVA.id() && (pit.pictured() || canStep())) {
                toX = x;
                toZ = z;
                return true;
            }
        }
        return super.place();
    }

    @Override
    void minds() {
        super.minds();
        if (does == Does.FOLDS) {
            return;
        }
        Pit.Heard h = pit.din(this, 1, 12);
        boolean loud = h != null && h.at() > pit.age - 0.7 && far(h.x() - x, h.y() - y, h.z() - z) < Math.min(26, h.carries());
        Quarry q = nearest(9);
        boolean near = q != null && (Math.hypot(q.speed(), 0) > 0.6 || away(q) < 4) && away(q) < (q.quiet() ? 4.5 : 8);
        for (Mob m : pit.near(this, 12)) {
            if (!m.dead && Web.eats(m.creature(), creature())) {
                near = true;
            }
        }
        if (loud || near) {
            does = Does.FOLDS;
            left = 6 + random.nextFloat() * 5;
            stand();
            pit.sound(Sound.CRAB_CLINKS, this, 0.7f, 0.9f + random.nextFloat() * 0.3f);
        }
    }

    @Override
    void lives(float dt) {
        left -= dt;
        cuts -= dt;
        coat += dt;
        beat += dt * (float) Math.hypot(vx, vz) * 5;
        folds += ((does == Does.FOLDS ? 1 : 0) - folds) * Math.min(1, dt * (does == Does.FOLDS ? 9 : 1.6f));
        for (Quarry q : pit.quarries) {
            if (!q.there()) {
                continue;
            }
            double d = Math.hypot(q.x() - x, q.z() - z);
            if (d < 10 && Math.abs(q.y() - y) < 5) {
                q.meets(creature(), false);
            }
            if (cuts <= 0 && !bare() && d < 0.75 && q.y() > y - 0.2 && q.y() < y + 1.3) {
                cuts = 1.5f;
                pit.hit(this, q, CUTS);
                q.meets(creature(), true);
            }
        }
        switch (does) {
            case FOLDS -> {
                stand();
                if (left <= 0) {
                    Quarry q = nearest(6);
                    if (q != null && away(q) < 5 || afraid > 0) {
                        left = 3;
                    } else {
                        does = Does.WALKS;
                        left = 2;
                    }
                }
            }
            case WALKS -> {
                go(toX, toZ, 1.1f);
                if (left <= 0 || away(toX, toZ) < 0.7 || stuckFor > 1) {
                    stuckFor = 0;
                    next();
                }
            }
            case NIBBLES -> {
                stand();
                if (at == null || at.dead || !at.out()) {
                    does = Does.WALKS;
                    left = 0;
                } else {
                    face(at.x, at.z, dt, 2);
                    at.bitten[ring] = Math.min(1, at.bitten[ring] + dt * 0.12f);
                    food = Math.min(1, food + dt * 0.03f);
                    if (left <= 0) {
                        does = Does.WALKS;
                    }
                }
            }
            case BATHES -> {
                double d = away(lava[0], lava[1]);
                if (d > 0.5 && left > 6 && stuckFor < 2) {
                    go(lava[0], lava[1], 1.2f);
                } else {
                    stand();
                    face(x + Math.cos(yaw + 1), z + Math.sin(yaw + 1), dt, 3); // over and over
                    if (random.nextFloat() < dt * 8) {
                        pit.bits.burst(x, y + 0.3, z, SPARKS, 2, 1.6f, random);
                    }
                    if (left <= 0) {
                        coat = 0;
                        does = Does.WALKS;
                        toX = home.x();
                        toZ = home.z();
                        left = 14;
                    }
                }
            }
            case SHEDS -> {
                stand();
                if (left <= 0) {
                    pit.keeper.drop(one(Kind.SHED_GLASS), x - Math.cos(yaw) * 0.6, y + 0.4, z - Math.sin(yaw) * 0.6, 0, 1, 0);
                    pit.sound(Sound.CRAB_CLINKS, this, 1, 0.7f);
                    pit.bits.burst(x, y + 0.7, z, GLASS, 14, 1.8f, random);
                    coat = Float.NaN;
                    does = Does.WALKS;
                    left = 0;
                }
            }
        }
        legs.tick(this, dt, 0.42f, 0.12f);
    }

    private static final int[] SPARKS = {Inks.LAVA, Inks.LAMPRED, Inks.OBS2};
    private static final int[] GLASS = {Inks.OBS, Inks.OBS2, Inks.ICEGLASS};

    boolean bare() {
        return Float.isNaN(coat);
    }

    /** Where to now: to the worms if their plumes are out, to the lava if it wants a coat, or only somewhere else. */
    private void next() {
        does = Does.WALKS;
        left = 8;
        if (bare() || coat > 900) {
            lava = lava();
            if (coat > 900) {
                does = Does.SHEDS;
                left = 4;
                return;
            }
            if (lava != null) {
                does = Does.BATHES;
                left = 22;
                stuckFor = 0;
                return;
            }
            coat = 0;
        }
        at = null;
        if (food < FULL && random.nextInt(3) > 0) {
            for (Mob m : pit.near(this, 26)) {
                if (m instanceof Worms w && !w.dead && w.out() && w.until() > 12) {
                    double d = Math.hypot(w.x - x, w.z - z);
                    if (d < 3.6) {
                        does = Does.NIBBLES;
                        ring = random.nextInt(BoilerBodies.RINGS);
                        left = Math.min(9, w.until() - 5); // it knows about as well as they do
                    } else {
                        toX = w.x + (x - w.x) / d * 3.2;
                        toZ = w.z + (z - w.z) / d * 3.2;
                        left = 24;
                    }
                    at = w;
                    return;
                }
            }
        }
        for (int i = 0; i < 6; i++) {
            double a = random.nextDouble() * 6.28;
            double r = 1.5 + random.nextDouble() * 8;
            double px = home.x() + Math.cos(a) * r;
            double pz = home.z() + Math.sin(a) * r;
            if (!Double.isNaN(holds(px, y, pz, 0.3, 3, 3))) {
                toX = px;
                toZ = pz;
                left = 3 + (float) Math.hypot(px - x, pz - z);
                return;
            }
        }
        toX = x;
        toZ = z;
        left = 3 + random.nextFloat() * 5;
    }

    /** Lava near where it lives, or null. */
    private double[] lava() {
        for (int i = 0; i < 260; i++) {
            double a = i * 2.4;
            double r = Math.sqrt(i) * 1.5;
            double px = home.x() + Math.cos(a) * r;
            double pz = home.z() + Math.sin(a) * r;
            double g = Footing.ground(pit.world, px, home.y() + 2, pz, 4, 8);
            if (!Double.isNaN(g) && block(px, g - 0.5, pz) == VoxelType.LAVA.id()) {
                return new double[]{px, pz};
            }
        }
        return null;
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        does = Does.FOLDS;
        left = 14;
    }

    @Override
    List<Item> leaves() {
        return bare() ? List.of() : List.of(one(Kind.SHED_GLASS));
    }

    @Override
    String taking() {
        return "crack off its coat";
    }

    @Override
    Creature creature() {
        return Creature.GLASS_CRAB;
    }

    @Override
    float sight() {
        return 9;
    }

    @Override
    float tough() {
        return 46;
    }

    @Override
    float weight() {
        return 0.6f;
    }

    @Override
    float wide() {
        return 0.6f;
    }

    @Override
    float tall() {
        return 0.8f;
    }

    @Override
    float reach() {
        return 1.6f;
    }

    /** One can step on it. */
    @Override
    double apart() {
        return 0;
    }

    @Override
    Sound voice() {
        return Sound.CRAB_CLINKS;
    }

    @Override
    int[] crumbs() {
        return GLASS;
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = legs.body(this, cx, cy, cz, alpha, 0);
        float f = dead ? 0.35f : folds;
        b.move(0, -7.4f * f, 0);
        if (!dead && does == Does.BATHES && left < 6) {
            b.roll(0.5f * (float) Math.sin(t * 4)).pitch(0.3f * (float) Math.sin(t * 3));
        }
        fallen(b, 6);
        for (int i = 0; i < 6; i++) {
            int s = i % 2 == 0 ? 1 : -1;
            int k = i / 2;
            float w = (float) Math.sin(beat * 2 + ((k + (s > 0 ? 0 : 1)) % 2) * Math.PI);
            float moving = Math.min(1, (float) Math.hypot(vx, vz) * 1.4f);
            rig.joint(BoilerBodies.CRAB_LEG + i).turn(s * 0.34f * w * moving * (1 - f)).roll(s * (0.12f * Math.max(0, (float) Math.cos(beat * 2 + ((k + (s > 0 ? 0 : 1)) % 2) * Math.PI)) * moving - 0.05f) * (1 - f) + s * f * 1.15f).scale(1 - 0.45f * f);
        }
        rig.joint(BoilerBodies.CRAB_EYES).pitch(-1.3f * f).scale(1 - 0.6f * f);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            boolean eats = does == Does.NIBBLES;
            rig.joint(BoilerBodies.CLAW + i).turn(s * (0.1f * (float) Math.sin(t * 1.3 + i) + f * 0.75f)).pitch(eats ? 0.25f * (float) Math.sin(t * 5 + i * 3) : f * 0.3f).scale(1 - 0.4f * f);
        }
        if (bare()) {
            rig.joint(BoilerBodies.GLASS_COAT).hide();
        } else {
            rig.joint(BoilerBodies.GLASS_COAT).move(0, does == Does.SHEDS ? 1.2f * (float) Math.sin(t * 9) * 0.3f : 0, 0);
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(CUTS);
    }
}
