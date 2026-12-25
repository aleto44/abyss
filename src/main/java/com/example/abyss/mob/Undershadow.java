package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import java.util.List;

/**
 * An undershadow: a ray sixteen blocks across that hangs in the air under the forest and looks up. Whoever stands out against the light there is a shape to it, and
 * nobody carries a better shape than one with a lantern. It makes no sound. But it comes from below, and the light comes from there too: long before it is there its
 * shadow lies on whatever is over one's head, and grows. It gets one thing at a time into its mouth.
 */
final class Undershadow extends Deep {

    enum Does {DRIFTS, RISES, SNAPS, CARRIES, SINKS, SLEEPS}

    private static final Anatomy BODY = CanopyBodies.undershadow();
    static final Attack TAKES = new Attack("mouth", Cut.Way.POINT, false, CanopyBodies.JAW, 0.35f, true, 1, Attack.Stopped.TURNED, true, "The treetops below you had been moving.");
    private static final float UNIT = 1 / 9.5f;

    Does does = Does.DRIFTS;
    private float left;
    private double round;
    private float beat;
    private float mouth;
    private float full;
    private Quarry has;
    private Loose bait;
    private double toX;
    private double toY;
    private double toZ;
    private float sees;

    Undershadow(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, UNIT);
        wings = true;
        round = home.along();
    }

    private double low() {
        return home.y() - (pit.pictured() ? -9 : 46);
    }

    @Override
    boolean place() {
        for (int i = 0; i < 70; i++) {
            double a = round + (i > 20 ? i * 2.4 : 0);
            double px = home.x() + Math.cos(a) * i * (i > 20 ? 0.5 : 1.5);
            double pz = home.z() + Math.sin(a) * i * (i > 20 ? 0.5 : 1.5);
            double py = low() + (random.nextDouble() - 0.5) * i;
            if (fits(px, py, pz)) {
                x = wasX = px;
                y = wasY = py;
                z = wasZ = pz;
                yaw = wasYaw = round + Math.PI / 2;
                return true;
            }
        }
        return false;
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        if (does != Does.CARRIES && does != Does.SNAPS) {
            does = Does.SINKS;
            left = 16 + random.nextFloat() * 10;
            prey = null;
            at = null;
            sees = 0;
        }
    }

    @Override
    void minds() {
        if (food < HUNGRY && prey == null && does == Does.DRIFTS) {
            for (Mob m : pit.mobs()) {
                if (!m.dead && Web.eats(creature(), m.creature()) && m.y > y && far(m) < 60 && pit.clear(x, y + 2, z, m.x, m.y - 0.4, m.z)) {
                    prey = m;
                    rises(m.x, m.y, m.z);
                    return;
                }
            }
        }
        if (does != Does.DRIFTS || full > 0) {
            return;
        }
        // Whoever it can see from below, against the light; and for a while, or it was only a bird.
        boolean any = false;
        for (Quarry q : pit.quarries) {
            if (!q.there() || q.hidden()) {
                continue;
            }
            double d = far(q.x() - x, q.y() - y, q.z() - z);
            float shape = q.glare() > 0 ? 1.5f : pit.day;
            if (d < 88 * shape && q.y() > y + 4 && shape(q) && (q.speed() > 0.7 || q.glare() > 0 || q.way() == Quarry.Way.ROPE || q.way() == Quarry.Way.AIR)) {
                any = true;
                sees += 0.4f;
                if (sees > 2.4f) {
                    at = q;
                    rises(q.x(), q.y(), q.z());
                }
            }
        }
        if (!any) {
            sees = Math.max(0, sees - 0.2f);
        }
    }

    /** Whether any of somebody stands out against the light: a branch narrower than they are doesn't hide them, one they could lie down on does. */
    private boolean shape(Quarry q) {
        for (int i = 0; i < 5; i++) {
            double px = q.x() + (i == 1 ? 0.8 : i == 2 ? -0.8 : 0);
            double pz = q.z() + (i == 3 ? 0.8 : i == 4 ? -0.8 : 0);
            if (pit.clear(x, y + 2, z, px, q.y() + 0.9, pz)) {
                return true;
            }
        }
        return false;
    }

    private void rises(double px, double py, double pz) {
        does = Does.RISES;
        left = 26;
        sees = 0;
        toX = px;
        toY = py;
        toZ = pz;
    }

    @Override
    void lives(float dt) {
        left -= dt;
        full -= dt;
        float opens = does == Does.RISES && far(toX - x, toY - y, toZ - z) < 16 ? 1 : does == Does.SNAPS ? 0 : 0.1f;
        mouth += (opens - mouth) * Math.min(1, dt * (opens > mouth ? 2.4f : 14));
        double before = y;
        switch (does) {
            case DRIFTS -> {
                round += dt * 0.09;
                double ty = low() + 5 * Math.sin(t * 0.07);
                glide(home.x() + Math.cos(round) * 24, ty, home.z() + Math.sin(round) * 24, 2.4, 0.5f, dt);
                if (pit.night && pit.day < 0.3 && !pit.pictured() && left < 0) {
                    does = Does.SLEEPS;
                }
            }
            case SLEEPS -> {
                // No light, and no shapes: it lies in the air further down, and only a lamp straight over it wakes it.
                glide(home.x(), low() - 14, home.z(), 1.2, 0.4f, dt);
                if (!pit.night) {
                    does = Does.DRIFTS;
                }
                for (Quarry q : pit.quarries) {
                    if (q.there() && q.glare() > 0 && Math.hypot(q.x() - x, q.z() - z) < 34 && away(q) < 90 && shape(q)) {
                        does = Does.DRIFTS;
                        left = 20;
                    }
                }
            }
            case RISES -> {
                bait = falling();
                if (bait != null) {
                    toX = bait.x;
                    toY = bait.y;
                    toZ = bait.z;
                } else if (prey != null) {
                    toX = prey.x;
                    toY = prey.y;
                    toZ = prey.z;
                } else if (at != null && at.there()) {
                    // A limb between them, and it sees leaves.
                    if (at.hidden() || !shape(at) && far(at.x() - x, at.y() - y, at.z() - z) > 9) {
                        left -= dt * 6;
                    } else {
                        toX = at.x();
                        toY = at.y();
                        toZ = at.z();
                    }
                } else {
                    left = 0;
                }
                double d = far(toX - x, toY - y, toZ - z);
                double side = Math.hypot(toX - x, toZ - z);
                // Under it first and then straight up, without a sound.
                double ty = side > 9 ? Math.min(toY - 12, y + 6) : toY + 1;
                glide(toX, ty, toZ, d < 14 ? 7.5 : 5, 1.1f, dt);
                if (d < 4.4 && side < 2.6 && y < toY + 1) {
                    does = Does.SNAPS;
                    left = 0.5f;
                    takes();
                } else if (left <= 0) {
                    does = Does.SINKS;
                    left = 12;
                }
            }
            case SNAPS -> {
                glide(x, y + 3, z, 3, 1, dt);
                if (left <= 0) {
                    does = has != null ? Does.CARRIES : Does.SINKS;
                    left = has != null ? 1.9f : 14;
                }
            }
            case CARRIES -> {
                // Off the limb with whoever it is, out into the open, and there it finds that it doesn't like them.
                double out = Math.atan2(z - home.z(), x - home.x());
                glide(x + Math.cos(out) * 10, y - 3, z + Math.sin(out) * 10, 6, 1.4f, dt);
                if (has == null || !has.there() || far(has.x() - x, has.y() - y, has.z() - z) > 7 || left <= 0) {
                    has = null;
                    does = Does.SINKS;
                    left = 14;
                    full = 45;
                } else {
                    has.hauled((float) (vx + (x - has.x()) * 3), (float) (vy + (y + 1.2 - has.y()) * 4), (float) (vz + (z - has.z()) * 3), 1);
                }
            }
            case SINKS -> {
                glide(home.x() + Math.cos(round) * 24, low(), home.z() + Math.sin(round) * 24, 4, 0.6f, dt);
                if (left <= 0) {
                    does = Does.DRIFTS;
                    left = 20;
                    prey = null;
                    at = null;
                }
            }
        }
        beat += dt * (1.1f + 1.8f * (float) Math.clamp((y - before) / dt / 5, 0, 1));
        shades();
    }

    /** Something that was let fall or thrown, over its mouth: that goes in before anything else does. */
    private Loose falling() {
        Loose best = null;
        double least = 20;
        for (Loose l : pit.keeper.lying()) {
            double d = far(l.x - x, l.y - y, l.z - z);
            if (!l.rests() && l.y > y && d < least && l.vy < -1) {
                least = d;
                best = l;
            }
        }
        return best;
    }

    private void takes() {
        pit.sound(Sound.UNDERSHADOW_SNAPS, this, 1, 1);
        shows(60);
        if (bait != null && far(bait.x - x, bait.y - y, bait.z - z) < 6 && pit.keeper.take(bait)) {
            food = Math.min(1, food + 0.1f);
            full = 25; // it takes it for a bite, and sinks with that
            return;
        }
        if (prey != null && far(prey) < 5) {
            if (bites(prey, 90)) {
                food = Math.min(1, food + 0.6f);
                prey.meat = 0;
            }
            prey = null;
            return;
        }
        for (Quarry q : pit.quarries) {
            if (q.there() && far(q.x() - x, q.y() + 0.5 - y, q.z() - z) < 5) {
                // Something long and sharp in its way goes in first: then it has nobody.
                has = pit.hit(this, q, TAKES) ? q : null;
                return;
            }
        }
    }

    /** Its shadow, on what is over it: little cubes of dark that run ahead of it on the underside of everything. */
    private float shade;

    private void shades() {
        shade -= 1 / 60f;
        if (does != Does.RISES || shade > 0) {
            return;
        }
        shade = 0.05f;
        for (Quarry q : pit.quarries) {
            if (!q.there() || away(q) > 60) {
                continue;
            }
            // From where the light comes through its rim: the nearer it is, the larger that gets on what is above.
            double near = Math.clamp(1 - (q.y() - y) / 60, 0.1, 1);
            for (int i = 0; i < 3 + 9 * near; i++) {
                double a = random.nextDouble() * 6.28;
                double r = Math.sqrt(random.nextDouble()) * (1.5 + 8 * near);
                double px = q.x() + Math.cos(a) * r;
                double pz = q.z() + Math.sin(a) * r * 0.7;
                double up = pit.cast(px, q.y() + 1, pz, 0, 1, 0, 26);
                if (up < 26) {
                    pit.bits.draw(px, q.y() + 1 + up - 0.06, pz, px + 0.3, q.y() + 1 + up - 0.06, pz + 0.1, 0.5f, 0x15120e);
                }
            }
        }
    }

    @Override
    void struck(Quarry by, float harm) {
        super.struck(by, harm);
        has = null;
        does = Does.SINKS;
        left = 16;
        full = Math.max(full, 30);
    }

    @Override
    boolean hunts() {
        return !dead && does == Does.RISES;
    }

    @Override
    double room() {
        return 2.6;
    }

    @Override
    float rides() {
        return 0.1f;
    }

    @Override
    Creature creature() {
        return Creature.UNDERSHADOW;
    }

    @Override
    float sight() {
        return 60;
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
        return 240;
    }

    @Override
    float weight() {
        return 30;
    }

    @Override
    float wide() {
        return 1.6f;
    }

    @Override
    float tall() {
        return 1.4f;
    }

    @Override
    float reach() {
        return 11;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.UNDERSHADOW_SNAPS;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.UD1, Inks.UD2, Inks.SUN2};
    }

    @Override
    String doing() {
        return does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine b = afloat(cx, cy, cz, alpha);
        float fold = does == Does.SLEEPS ? 0.5f : 0;
        if (!dead) {
            b.pitch(-climb * 0.35f).roll(-bank * 0.7f);
        }
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            float w = dead ? -0.7f : 0.2f * (float) Math.sin(beat) - fold;
            float o = dead ? -0.5f : 0.3f * (float) Math.sin(beat - 0.9) - fold * 1.2f;
            rig.joint(CanopyBodies.RAY_WING + i * 2).roll(-s * w);
            rig.joint(CanopyBodies.RAY_WING + i * 2 + 1).roll(-s * o);
            rig.joint(CanopyBodies.JAW + i).pitch(s * (0.95f - 1.0f * mouth));
            rig.joint(CanopyBodies.GRAB + i).pitch(0.4f * mouth - 0.2f).roll(s * (mouth > 0.5f ? -0.2f : 0.25f));
        }
        for (int i = 0; i < CanopyBodies.RAY_TAILS; i++) {
            rig.joint(CanopyBodies.RAY_TAIL + i).turn(0.14f * (float) Math.sin(t * 0.8 - i)).pitch(0.06f * (float) Math.sin(t * 0.6 - i * 0.8));
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(TAKES);
    }
}
