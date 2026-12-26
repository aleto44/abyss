package com.example.abyss.mob;

import java.util.List;
import com.example.abyss.life.Touch;
import com.example.abyss.life.Hide;
import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.sound.Sound;

/**
 * Lampmoths: by day flat on the bark and the colour of it. At night, any open light that shines as far as them has them round it, more and more, until there is
 * more wing than light; and where the moths are, the cats look. They do nothing to anybody. Cover the lamp, or leave another one burning somewhere else.
 */
final class Moth extends Mob {

    private static final Figure FIGURE = Bodies.moth();
    private final Rig rig = new Rig(FIGURE, Bodies.ON_MOTH);
    private static final int[] SPREAD = FIGURE.colours();
    private static final int[] BARK = FIGURE.dyed(0xf0a24a, 0x6f5d4b, 0xf0c27a, 0x8a7763);

    private final float scale;
    private float asks;
    private float beat;
    private double perchX;
    private double perchY;
    private double perchZ;
    private double outX;
    private double outZ;
    private boolean sits = true;
    /** What it flies round. */
    Quarry at;
    private boolean lamp;
    private double lampX;
    private double lampY;
    private double lampZ;
    private double turn;
    private float left;

    Moth(Pit pit, Home home, int slot) {
        super(pit, home, slot);
        scale = Bodies.UNIT * 0.44f * size;
        turn = random.nextDouble() * 6.28;
        wings = true;
    }

    /** Finds some bark, or a wall. */
    boolean perch() {
        for (int i = 0; i < 24; i++) {
            double a = random.nextDouble() * 6.28;
            double oy = y + 1 + random.nextDouble() * 5;
            double c = Math.cos(a);
            double s = Math.sin(a);
            double d = pit.cast(x, oy, z, c, 0, s, 12);
            if (d < 11.5 && d > 0.6) {
                perchX = x + c * (d - 0.04);
                perchY = oy;
                perchZ = z + s * (d - 0.04);
                // The wall stands square to one of the two.
                boolean along = pit.blocked(perchX + Math.signum(c) * 0.2, perchY, perchZ);
                outX = along ? -Math.signum(c) : 0;
                outZ = along ? 0 : -Math.signum(s);
                sit();
                wasX = x;
                wasY = y;
                wasZ = z;
                return true;
            }
        }
        return false;
    }

    private void sit() {
        sits = true;
        x = perchX;
        y = perchY;
        z = perchZ;
        vx = vy = vz = 0;
        yaw = Math.atan2(outZ, outX);
    }

    @Override
    Creature creature() {
        return Creature.LAMPMOTH;
    }

    @Override
    float tough() {
        return 4;
    }

    @Override
    float weight() {
        return 0.1f;
    }

    @Override
    float wide() {
        return 0.2f;
    }

    @Override
    float tall() {
        return 0.2f;
    }

    @Override
    float reach() {
        return 0.4f;
    }

    @Override
    void live(float dt) {
        asks -= dt;
        left -= dt;
        if (asks <= 0) {
            asks = 0.5f + random.nextFloat() * 0.4f;
            looks();
        }
        if (sits) {
            return;
        }
        double tx;
        double ty;
        double tz;
        float fast = 3.4f;
        scatters -= dt;
        if (scatters > 0) {
            tx = x + Math.cos(off) * 2;
            ty = y + 0.7 * Math.sin(t * 1.3 + slot);
            tz = z + Math.sin(off) * 2;
            fast = 5;
        } else if (lamp) {
            if (at != null) {
                lampX = at.x() + Math.cos(at.yaw()) * 0.5;
                lampY = at.y() + 1.35;
                lampZ = at.z() + Math.sin(at.yaw()) * 0.5;
            }
            turn += dt * (2.6 + slot % 3) * side();
            double r = 0.55 + slot % 4 * 0.28 + 0.3 * Math.sin(t * 1.7 + slot);
            tx = lampX + Math.cos(turn) * r;
            ty = lampY + 0.5 * Math.sin(t * 2.1 + slot * 1.3);
            tz = lampZ + Math.sin(turn) * r;
            fast = 4.6f;
        } else {
            tx = perchX + outX * 0.3;
            ty = perchY;
            tz = perchZ + outZ * 0.3;
            if (Math.abs(tx - x) + Math.abs(ty - y) + Math.abs(tz - z) < 0.5) {
                sit();
                return;
            }
        }
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        double d = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float k = Math.min(1, dt * 5);
        float go = (float) Math.min(fast, d * 5);
        vx += (float) (dx / d * go + Math.sin(t * 7 + slot) * 0.9 - vx) * k;
        vy += (float) (dy / d * go + Math.sin(t * 9 + slot * 2) * 1.1 - vy) * k;
        vz += (float) (dz / d * go + Math.cos(t * 8 + slot) * 0.9 - vz) * k;
        double nx = x + vx * dt;
        double ny = y + vy * dt;
        double nz = z + vz * dt;
        if (!pit.blocked(nx, ny, nz)) {
            x = nx;
            y = ny;
            z = nz;
        } else {
            y += pit.blocked(x, y + 0.1, z) ? 0 : dt * 2;
        }
        yaw += Math.clamp(Math.IEEEremainder(Math.atan2(vz, vx) - yaw, 2 * Math.PI), -dt * 9, dt * 9);
        beat += dt * 30;
        if (at != null && random.nextInt(260) == 0) {
            pit.sound(Sound.MOTH_WINGS, this, 1, 0.8f + random.nextFloat() * 0.5f);
        }
    }

    /** For how much longer it flutters off, and which way. */
    private float scatters;
    private double off;

    /** Off the bark, and away from the lamp, each its own way. */
    @Override
    void boom(double fx, double fy, double fz, double d) {
        scatters = 2.5f + random.nextFloat() * 4;
        off = Math.atan2(z - fz, x - fx) + (random.nextDouble() - 0.5) * 2.6;
        sits = false;
        lamp = false;
        at = null;
    }

    private void looks() {
        if (scatters > 0) {
            return;
        }
        at = null;
        lamp = false;
        if (!pit.night) {
            return;
        }
        double best = 0;
        for (Quarry q : pit.quarries) {
            double d = away(q);
            if (q.there() && q.glare() > 0 && d < Math.min(27, q.glare())) {
                double s = q.glare() / (d + 3);
                if (s > best && pit.clear(x + outX * 0.2, y, z + outZ * 0.2, q.x(), q.y() + 0.78 * q.height(), q.z())) {
                    best = s;
                    at = q;
                }
            }
        }
        for (Keeper.Bait b : pit.keeper.burning(x, y, z, 27)) {
            double d = Math.sqrt((b.x() - x) * (b.x() - x) + (b.y() - y) * (b.y() - y) + (b.z() - z) * (b.z() - z));
            double s = b.far() * 2.4 / (d + 3);
            if (d < 27 && s > best && pit.clear(x + outX * 0.2, y, z + outZ * 0.2, b.x(), b.y() + 0.4, b.z())) {
                best = s;
                at = null;
                lampX = b.x();
                lampY = b.y() + 0.5;
                lampZ = b.z();
            }
        }
        if (best > 0) {
            lamp = true;
            sits = false;
            if (at != null && away(at) < 3) {
                at.meets(Creature.LAMPMOTH, true);
            }
        }
    }

    /** Whether it is before somebody's light. */
    boolean about(Quarry q) {
        return at == q && !sits && !dead && away(q) < 3.4;
    }

    @Override
    public void dies(Quarry by) {
        wings = false;
        falls = true;
    }

    @Override
    Sound voice() {
        return Sound.MOTH_WINGS;
    }

    @Override
    int[] crumbs() {
        return Bits.BARK;
    }

    @Override
    String doing() {
        return sits ? "SITS" : "FLIES";
    }

    @Override
    Figure figure() {
        return FIGURE;
    }

    @Override
    int[] coat() {
        return sits ? BARK : SPREAD;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = rig.at[0].stand((float) (mix(wasX, x, alpha) - cx), (float) (mix(wasY, y, alpha) - cy), (float) (mix(wasZ, z, alpha) - cz), (float) turned(wasYaw, yaw, alpha), scale);
        float open;
        if (sits) {
            // Head up, its back to whoever looks at the bark.
            b.pitch(1.5708f).turn(3.14159f + 0.5f * (float) Math.sin(slot * 2.4)).move(0, 1, 0);
            open = 0.03f;
        } else {
            b.move(0, 1, 0).pitch(-0.35f);
            open = dead ? 0.1f : 0.35f + 0.85f * (float) Math.sin(beat);
        }
        rig.joint(1).roll(open);
        rig.joint(2).roll(-open);
        return rig;
    }

    // ------------------------------------------------------------------ being fought: see Hurtable

    @Override
    public Hide hide(Touch.Spot s) {
        return Hide.FEATHERS;
    }

    @Override
    public int part(int joint) {
        return TRUNK;
    }

    /** Any blow is the end of it: there is nothing left to come off. */
    @Override
    public int[] hangs(int joint) {
        return null;
    }

    @Override
    public int holds(int joint) {
        return 0;
    }

    @Override
    public void thrown(int part, float left, float ahead, float how) {
    }

    @Override
    public void reels() {
    }

    @Override
    public float lame() {
        return 1;
    }

    @Override
    public void maimed(Quarry by) {
    }

    @Override
    public boolean knows(Quarry q) {
        return at == q;
    }

    @Override
    public List<Attack> attacks() {
        return List.of();
    }
}
