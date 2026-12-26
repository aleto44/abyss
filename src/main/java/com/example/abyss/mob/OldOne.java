package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.render.ModelRenderer;
import com.example.abyss.render.Planting;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.water.OceaniaSea;
import java.util.List;

/**
 * The Old One: an island two hundred blocks long with a wood on it, that breathes. There is one. It goes round the sea once a year, and where it is follows from the
 * world's age alone ({@link Roams}). It has never noticed anybody. Those who tried to have it for themselves left their boats in its back.
 */
final class OldOne extends Swimmer {

    private static final Anatomy BODY = SeaBodies.oldone(false);
    /** Seconds from one breath to the next, and how far that lifts it. */
    private static final double BREATH = 16;
    private static final double LIFTS = 0.55;

    private final Roams.Round way;
    private long breaths;
    private float foams;
    private float looks;
    /** The logs its side is on. */
    private java.util.Set<com.example.abyss.world.water.Rafts.Log> pushes = new java.util.HashSet<>();
    private com.example.abyss.world.water.Rafts rafts;

    OldOne(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1);
        way = pit.pictured() ? null : pit.dens.roams.of(home.key());
        breaths = (long) Math.floor(pit.age / BREATH);
    }

    @Override
    boolean place() {
        dry = !atSea();
        lives(0);
        wasX = x;
        wasY = y;
        wasZ = z;
        wasYaw = yaw;
        return true;
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        scared(fx, fy, fz, LOOKS); // it doesn't hurry, but it looks what that was
    }

    @Override
    void minds() {
    }

    @Override
    void lives(float dt) {
        double ox = x;
        double oz = z;
        if (way == null) {
            x = home.x();
            z = home.z();
            yaw = home.along();
        } else {
            double[] p = new double[4];
            way.place(way.along(pit.age), p);
            double k = dry ? 1 : Parting.drifts(p[0], p[2], pit.keeper.seconds());
            x = p[0] * k;
            z = p[2] * k;
            yaw = p[3];
        }
        double u = pit.age / BREATH;
        double top = dry ? home.y() + SeaBodies.OLD_SEA * scale : OceaniaSea.LEVEL + OceaniaSea.tide(pit.keeper.seconds());
        y = top - SeaBodies.OLD_SEA * scale + LIFTS * Math.sin(u * 2 * Math.PI);
        vx = dt > 0 ? (float) ((x - ox) / dt) : 0;
        vz = dt > 0 ? (float) ((z - oz) / dt) : 0;
        long n = (long) Math.floor(u + 0.25);
        if (n != breaths) {
            breaths = n;
            if (dt > 0) {
                breathes();
            }
        }
        foams -= dt;
        for (Quarry q : pit.quarries) {
            if (!q.there()) {
                continue;
            }
            double d = Math.hypot(q.x() - x, q.z() - z);
            if (d < 420 && Math.abs(q.y() - top) < 260) {
                q.meets(creature(), d < 90 && q.y() < top + 14);
            }
            if (foams <= 0 && d < 200 && Math.abs(q.y() - top) < 50) {
                foams(top);
                swirls(q, top);
            } else if (foams <= 0 && d < 700 && Math.abs(q.y() - top) < 50) {
                swirls(q, top);
            }
        }
        foams = foams <= 0 ? 0.12f : foams;
        shoves(dt, top);
        looks -= dt;
        if (looks <= 0 && !dry && way != null) {
            looks = 0.5f;
            knocks(top, dt > 0);
        }
    }

    /** Whoever swims where it goes is put aside by it; there is no staying in its way. */
    private void shoves(float dt, double top) {
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        for (Mob m : pit.mobs()) {
            if (m instanceof Swimmer w && !w.dry && m != this || m.dead) {
                drags(m, dt);
            }
            if (m == this || Math.abs(m.x - x) > 130 || Math.abs(m.z - z) > 130) {
                continue;
            }
            double left = s * (m.x - x) - c * (m.z - z);
            double ahead = c * (m.x - x) + s * (m.z - z);
            float back = SeaBodies.old((float) left, (float) ahead);
            if (Float.isNaN(back) || m.y > y + back - 1 || m.y + m.tall() < y - 14) {
                continue; // on it, over it or under it
            }
            double side = left < 0 ? -1 : 1;
            double by = side * Math.min(4 * dt, 40);
            m.x += s * by;
            m.z -= c * by;
        }
    }

    /** What else swims there, or drifts dead, goes with the water. */
    private void drags(Mob m, float dt) {
        float[] by = new float[4];
        if (pit.wash().at(m.x, m.y + m.tall() / 2, m.z, pit.keeper.seconds(), by) && com.example.abyss.world.voxel.VoxelType.isWater(pit.world.getBlock((int) Math.floor(m.x), (int) Math.floor(m.y), (int) Math.floor(m.z)))
                && !pit.blocked(m.x + by[0] * dt, m.y + m.tall() / 2, m.z + by[2] * dt)) {
            m.x += by[0] * dt;
            m.z += by[2] * dt;
        }
    }

    /** A log comes against its side: that is heard a long way over the water. */
    private void knocks(double top, boolean aloud) {
        if (rafts == null) {
            rafts = new com.example.abyss.world.water.Rafts(pit.dens.seed);
        }
        java.util.Set<com.example.abyss.world.water.Rafts.Log> now = new java.util.HashSet<>();
        List<com.example.abyss.world.water.Rafts.Log> near = new java.util.ArrayList<>();
        rafts.near((float) x, (float) z, pit.keeper.seconds(), 260, near);
        for (com.example.abyss.world.water.Rafts.Log log : near) {
            if (!pit.parting().touches(log)) {
                continue;
            }
            now.add(log);
            if (aloud && !pushes.contains(log)) {
                double part = Math.clamp((log.x() - x) * Math.cos(yaw) + (log.z() - z) * Math.sin(yaw), -100, 100);
                double lx = x + Math.cos(yaw) * part;
                double lz = z + Math.sin(yaw) * part;
                pit.keeper.sound(Sound.TIMBER_LANDS, lx, top, lz, 1, 0.45f + 1.2f / log.radius() * 0.3f);
                pit.keeper.sound(Sound.STUMP_CREAK, lx, top, lz, 0.8f, 0.6f);
            }
        }
        pushes = now;
    }

    /** Out of the hole behind its head, in the middle of what looks like a beach. */
    private void breathes() {
        double bx = x + Math.cos(yaw) * 82 * scale;
        double bz = z + Math.sin(yaw) * 82 * scale;
        double by = y + (SeaBodies.OLD_SEA + 1) * scale;
        pit.keeper.sound(Sound.OLD_BREATHES, bx, by, bz, 1, 0.95f + random.nextFloat() * 0.1f);
        for (int i = 0; i < 60; i++) {
            double a = random.nextDouble() * 6.28;
            double r = random.nextDouble() * 1.6;
            double h = 5 + random.nextDouble() * 9;
            pit.bits.draw(bx + Math.cos(a) * r, by, bz + Math.sin(a) * r, bx + Math.cos(a) * r * 3, by + h, bz + Math.sin(a) * r * 3, 1.4f + random.nextFloat(), random.nextInt(3) == 0 ? Inks.FOAM : Inks.STEAMY);
        }
    }

    /** What the sea does along its sides. */
    private void foams(double top) {
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        for (int i = 0; i < 7; i++) {
            float v = 100 - random.nextFloat() * 200;
            float t = (112 - v) / 236;
            double w = waist(t, (top - y) / scale);
            if (w <= 0) {
                continue;
            }
            int side = random.nextBoolean() ? 1 : -1;
            double px = x + (c * v + s * side * (w + 0.6)) * scale;
            double pz = z + (s * v - c * side * (w + 0.6)) * scale;
            float[] go = goes(px, top - 0.5, pz);
            pit.bits.draw(px, top + 0.15, pz, px + go[0] * 1.6 + s * side * 0.8, top + 0.1 + random.nextDouble() * 0.4, pz + go[2] * 1.6 - c * side * 0.8, 1.6f, Inks.FOAM);
        }
    }

    /** How fast the water goes there, its own current and what this one makes of it. */
    private float[] goes(double px, double py, double pz) {
        float[] sea = new float[2];
        OceaniaSea.current((float) px, (float) pz, pit.keeper.seconds(), sea);
        float[] c = new float[4];
        pit.wash().at(px, py, pz, pit.keeper.seconds(), c);
        float[] tide = new float[2];
        OceaniaSea.carries((float) px, (float) pz, pit.keeper.seconds(), tide);
        c[0] += sea[0] * (1 - c[3]) + tide[0] * c[3];
        c[2] += sea[1] * (1 - c[3]) + tide[1] * c[3];
        return c;
    }

    /** Foam and bubbles about somebody who is in the water it stirs: they go where the water goes. */
    private void swirls(Quarry q, double top) {
        if (dry || q.y() > top + 1) {
            return;
        }
        float[] own = new float[4];
        for (int i = 0; i < 5; i++) {
            double px = q.x() + (random.nextDouble() - 0.5) * 22;
            double pz = q.z() + (random.nextDouble() - 0.5) * 22;
            boolean under = i < 3;
            double over = sea(px, pz);
            double py = under ? Math.min(over - 0.6, q.y() + 1 + (random.nextDouble() - 0.5) * 9) : over - 0.2;
            own[0] = own[1] = own[2] = 0;
            pit.wash().at(px, py, pz, pit.keeper.seconds(), own);
            if (random.nextFloat() * 0.9f > Math.sqrt(own[0] * own[0] + own[1] * own[1] + own[2] * own[2]) || pit.blocked(px, py, pz)) {
                continue; // the harder it goes, the more
            }
            float[] go = goes(px, py, pz);
            double y1 = under ? Math.min(over - 0.5, py + (go[1] + 0.25) * 2.4) : sea(px + go[0] * 2.4, pz + go[2] * 2.4) + 0.05;
            pit.bits.draw(px, under ? py : over + 0.05, pz, px + go[0] * 2.4, y1, pz + go[2] * 2.4, 2.4f, Inks.FOAM);
        }
    }

    /** How wide it is at the water, at a place along it. */
    private static double waist(float t, double h) {
        for (double w = 32; w > 0; w -= 0.5) {
            float o = SeaBodies.old((float) w, 112 - t * 236);
            if (!Float.isNaN(o) && o >= h) {
                return w;
            }
        }
        return 0;
    }

    @Override
    double back(double left, double ahead) {
        float turf = Grove.turf(left / scale, ahead / scale);
        return (Float.isNaN(turf) ? SeaBodies.old((float) (left / scale), (float) (ahead / scale)) : turf) * scale;
    }

    @Override
    boolean trunk(double left, double up, double ahead, double halfWidth, double[] out) {
        return Grove.trunk(left, up, ahead, halfWidth, out);
    }

    @Override
    void carries(List<ModelRenderer.Instance> to, double cx, double cy, double cz, float alpha) {
        Grove.show(to, mix(wasX, x, alpha), mix(wasY, y, alpha), mix(wasZ, z, alpha), turned(wasYaw, yaw, alpha), cx, cy, cz);
    }

    @Override
    void tufts(Planting to, double cx, double cy, double cz, float alpha) {
        double px = mix(wasX, x, alpha);
        double py = mix(wasY, y, alpha);
        double pz = mix(wasZ, z, alpha);
        if (Deep.far(px - cx, 0, pz - cz) > 170) {
            return;
        }
        double c = Math.cos(turned(wasYaw, yaw, alpha));
        double s = Math.sin(turned(wasYaw, yaw, alpha));
        for (Grove.Tuft f : Grove.tufts()) {
            to.plant(px + s * f.left() + c * f.ahead(), py + f.y(), pz - c * f.left() + s * f.ahead(), f.kind(), f.dark(), f.seed());
        }
    }

    @Override
    double belly() {
        return -14 * scale;
    }

    /** There is nothing anybody could do to it. */
    @Override
    boolean shaken() {
        return false;
    }

    @Override
    void struck(Quarry by, float harm) {
    }

    @Override
    void pushed(double dx, double dz, float how) {
    }

    @Override
    Creature creature() {
        return Creature.OLD_ONE;
    }

    @Override
    float sight() {
        return 0;
    }

    @Override
    float ears() {
        return 0;
    }

    @Override
    float loud() {
        return 0;
    }

    @Override
    float tough() {
        return 90000;
    }

    @Override
    float weight() {
        return 60000;
    }

    @Override
    float wide() {
        return 22;
    }

    @Override
    float tall() {
        return 40;
    }

    @Override
    float reach() {
        return 165;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.OLD_BREATHES;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.OLD1, Inks.OLD2, Inks.MOSS_B};
    }

    @Override
    String doing() {
        return "SWIMS";
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) turned(wasYaw, yaw, alpha), scale);
        b.move(0, 12, 0);
        rig.joint(SeaBodies.OLD_HEAD).pitch(0.05f * (float) Math.sin(t * 0.13)).turn(0.08f * (float) Math.sin(t * 0.09) + Math.clamp(aside(), -0.35f, 0.35f) * looksRound());
        for (int i = 0; i < SeaBodies.OLD_FINS; i++) {
            for (int k = 0; k < 2; k++) {
                int s = k == 0 ? 1 : -1;
                double w = Tow.beat(pit.age, i, k);
                rig.joint(SeaBodies.OLD_FIN + i * 2 + k).roll(s * (0.26f * (float) Math.sin(w) - 0.05f)).turn(s * 0.14f * (float) Math.cos(w));
            }
        }
        rig.joint(SeaBodies.OLD_TAIL).pitch(0.12f * (float) Math.sin(t * 0.3));
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return HARMLESS;
    }
}
