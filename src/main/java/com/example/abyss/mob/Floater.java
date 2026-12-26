package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.Layer;
import java.util.List;

/**
 * A cloud floater: three bags of gas, and under them threads that light up whatever comes to look, and sting it. It goes where the wind goes, which by day is nowhere
 * much under the clouds. In the evening it lets itself be taken up among the Risers, threads out, and eats what gets caught in them.
 */
final class Floater extends Deep {

    private static final Anatomy BODY = CloudBodies.floater();
    static final Attack STING = new Attack("threads", Cut.Way.POINT, false, CloudBodies.THREAD, 0.16f, false, 0, Attack.Stopped.SLOWED, false, "Its threads were hanging lower than you thought.");

    private float stings;
    private float swell;
    private final double seat;
    private float hisses;
    private float shut;

    Floater(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 13f * (0.7f + 0.6f * new java.util.Random(home.seed() + slot * 41L).nextFloat()));
        wings = true;
        seat = random.nextDouble() * 6.28;
    }

    private boolean visitor() {
        return home.y() > Layer.THE_THROAT.getYEnd();
    }

    @Override
    boolean here() {
        boolean goes = pit.hour > 20 || pit.hour < 5.7;
        return visitor() ? goes && !braces() : !goes || slot == 0;
    }

    @Override
    boolean place() {
        for (int i = 0; i < 70; i++) {
            double a = seat + i * 0.7;
            double r = 2 + random.nextDouble() * 11;
            double px = home.x() + Math.cos(a) * r;
            double pz = home.z() + Math.sin(a) * r;
            double py = home.y() + (visitor() ? random.nextDouble() * 20 - 10 : 4 + random.nextDouble() * (8 + i * 0.4));
            if (fits(px, py, pz)) {
                x = wasX = px;
                y = wasY = py;
                z = wasZ = pz;
                return true;
            }
        }
        return false;
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        // It draws itself together, and that lets some of what holds it up out.
        shut = 5;
        vy -= 2.6f;
        hisses = 14 + random.nextFloat() * 26;
        pit.sound(Sound.FLOATER_HISS, this, 0.9f, 1.3f);
    }

    @Override
    void minds() {
        // It knows nothing. What touches it is food.
    }

    @Override
    void lives(float dt) {
        if (travels(dt, visitor() ? -1 : 1, 2.6)) {
            return;
        }
        stings -= dt;
        hisses -= dt;
        shut = Math.max(0, shut - dt);
        swell += dt * (0.7f + 0.2f * random.nextFloat());
        // Up when a bag is full, down when it lets some out, and never far from the others.
        double tx = home.x() + 13 * Math.cos(seat + t * 0.021);
        double tz = home.z() + 13 * Math.sin(seat * 1.7 + t * 0.017);
        double ty = home.y() + (visitor() ? 0 : 9) + 6 * Math.sin(t * 0.043 + seat);
        glide(tx, ty, tz, 0.7, 0.5f, dt);
        yaw += dt * 0.05;
        food = Math.min(1, food + (float) pit.shoal(x, y, z) * dt * 0.02f);
        if (hisses <= 0) {
            hisses = 14 + random.nextFloat() * 26;
            pit.sound(Sound.FLOATER_HISS, this, 0.4f, 0.8f + random.nextFloat() * 0.4f);
        }
        double hang = 27 * scale;
        for (Quarry q : pit.quarries) {
            if (!q.there() || q.hidden()) {
                continue;
            }
            double d = Math.hypot(q.x() - x, q.z() - z);
            double top = q.y() + q.height();
            if (d < 26) {
                q.meets(creature(), false);
            }
            if (d < 7 * scale + 0.35 && top > y - hang && q.y() < y + 6 * scale && stings <= 0) {
                stings = 1.1f;
                pit.hit(this, q, STING);
                pit.sound(Sound.FLOATER_STING, this, 0.9f, 0.9f + random.nextFloat() * 0.3f);
                q.meets(creature(), true);
                shut = 2;
            }
        }
        for (Mob m : pit.near(this, hang + 1)) {
            if (m.dead || m.creature() == creature() || m.weight() > 3 || stings > 0 || m instanceof Tumbler) { // nothing gets through wool
                continue;
            }
            if (Math.hypot(m.x - x, m.z - z) < 7 * scale + m.wide() && m.y + m.tall() > y - hang && m.y < y + 6 * scale) {
                stings = 0.8f;
                shut = 2;
                if (bites(m, 9)) {
                    m.meat = 0;
                    food = 1;
                }
                pit.sound(Sound.FLOATER_STING, this, 0.6f, 1.2f);
                shows(34);
            }
        }
    }

    /** One of its bags bursts, and it goes down. */
    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        vy -= 1.5f;
        pit.sound(Sound.FLOATER_HISS, this, 1, 1.5f);
        pit.bits.burst(x, y + 8 * scale, z, crumbs(), 12, 2, random);
    }

    @Override
    float rides() {
        return 0.8f;
    }

    @Override
    double room() {
        return 0.8;
    }

    @Override
    Creature creature() {
        return Creature.FLOATER;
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
    float tough() {
        return 18;
    }

    @Override
    float weight() {
        return 0.5f;
    }

    @Override
    float wide() {
        return 10 * scale;
    }

    @Override
    float tall() {
        return 20 * scale;
    }

    @Override
    float reach() {
        return 2.6f;
    }

    @Override
    Sound voice() {
        return Sound.FLOATER_HISS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.SAC, Inks.SACVEIN, Inks.FLOATERBODY};
    }

    @Override
    String doing() {
        return abroad ? "ABROAD" : shut > 0 ? "STINGS" : "DRIFTS";
    }

    @Override
    boolean shuns() {
        return true;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = afloat(cx, cy + 22 * scale, cz, alpha);
        b.move(0, 22, 0).pitch(0.06f * (float) Math.sin(t * 0.4)).roll(0.06f * (float) Math.sin(t * 0.31 + 1)).scale(1 + 0.03f * (float) Math.sin(swell * 1.7));
        float ox = (float) Math.clamp(vx * 0.12, -0.4, 0.4);
        for (int k = 0; k < CloudBodies.THREADS; k++) {
            for (int p = 0; p < 3; p++) {
                float w = (float) Math.sin(t * 0.9 - p * 0.8 + k * 1.3);
                float in = shut > 0 ? 0.5f * Math.min(1, shut) : 0;
                rig.joint(CloudBodies.THREAD + k * 3 + p).pitch(0.13f * w + ox - in * (float) Math.sin(k * 0.9)).roll(0.13f * (float) Math.cos(t * 0.7 - p + k) + in * (float) Math.cos(k * 0.9));
            }
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(STING);
    }
}
