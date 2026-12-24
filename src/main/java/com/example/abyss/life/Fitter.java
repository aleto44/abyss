package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;

/**
 * Whoever in the delvers' house gives people their helmets, while they are at it: where they go, whom they look at and what their hands do is told
 * them ({@code play/Opening}); how they walk there and hold themselves is worked out here. Hit them, and they are as anybody of the town is.
 */
public final class Fitter implements Soul.Errand {

    public static final String ROLE = "fitter";
    /** Where whoever gets a helmet sits, in the house's quarter blocks: over the front edge of the bench at the long table, their back to it. */
    public static final double SEAT = 73, ALONG = 37.5;

    /** What their hands are at. */
    public enum Hands {
        /** Nothing much. */
        REST,
        /** They talk with them. */
        TALK,
        /** They rub a helmet clean, which they hold before them. */
        WIPE,
        /** They hold something at two places in the world: {@link #hold}. */
        HOLD,
        /** They point somewhere: {@link #point}. */
        POINT,
        /** They tap their own brow, where a helmet would be. */
        TAP,
        /** They hang. */
        DROOP
    }

    /** Where a helmet that is being wiped is, as their feet see it, in units. */
    private static final float[] WIPED = {0.6f, 30.5f, 11.6f};

    private final Folk folk;
    public final Person person;
    private Hands hands = Hands.REST;
    private float reach;
    private float leans;
    private boolean released;
    private boolean goes;
    private boolean faced;
    private boolean straight;
    private double toX;
    private double toY;
    private double toZ;
    private double speed;
    private double lookX;
    private double lookY;
    private double lookZ;
    private final double[] left = new double[3];
    private final double[] right = new double[3];

    private Fitter(Folk folk, Person person) {
        this.folk = folk;
        this.person = person;
    }

    /** Whoever does it now, or null if nobody does or can: they are dead, or have other things on their mind. */
    public static Person who(Folk folk) {
        return folk.who(ROLE);
    }

    /** Takes them out of their day. Null if they can't be. */
    public static Fitter call(Folk folk) {
        Person p = who(folk);
        if (p == null || p.busy() || p.yields()) {
            return null;
        }
        Fitter f = new Fitter(folk, p);
        folk.send(p, f);
        return f;
    }

    /** Whether they are still at it. */
    public boolean at() {
        return !released && person.soul != null && person.soul.mode == Soul.Mode.WORK && person.soul.errand == this;
    }

    /** Back to their day. */
    public void release() {
        released = true;
    }

    /** Somewhere else at once: before anybody looks. */
    public void put(double x, double y, double z, double yaw) {
        person.soul.put(x, y, z, yaw);
        person.x = x;
        person.y = y;
        person.z = z;
        person.yaw = yaw;
        goes = false;
    }

    public double x(float alpha) {
        return person.soul.wasX + (person.soul.x - person.soul.wasX) * alpha;
    }

    public double y(float alpha) {
        return person.soul.wasY + (person.soul.y - person.soul.wasY) * alpha;
    }

    public double z(float alpha) {
        return person.soul.wasZ + (person.soul.z - person.soul.wasZ) * alpha;
    }

    public double yaw(float alpha) {
        return person.soul.wasYaw + Math.IEEEremainder(person.soul.yaw - person.soul.wasYaw, 2 * Math.PI) * alpha;
    }

    /** Blocks a unit of theirs is. */
    public float unit() {
        return Look.UNIT * person.look.tall;
    }

    /** Sends them somewhere on foot, looking where they go. */
    public void go(double x, double y, double z, double speed) {
        goes = true;
        faced = false;
        straight = free(x, z);
        toX = x;
        toY = y;
        toZ = z;
        this.speed = speed;
    }

    /** Whether there is nothing between them and there: then nobody has to look for a way, which takes a while when many do. */
    private boolean free(double x, double z) {
        Soul s = person.soul;
        double dx = x - s.x;
        double dz = z - s.z;
        double d = Math.hypot(dx, dz);
        if (d > 16) {
            return false;
        }
        double y = s.y;
        for (double on = 0.3; on < d; on += 0.3) {
            for (int side = -1; side <= 1; side++) {
                double f = folk.foot(s.x + dx / d * on - dz / d * 0.24 * side, y, s.z + dz / d * on + dx / d * 0.24 * side);
                if (Double.isNaN(f) || Math.abs(f - y) > 0.6) {
                    return false;
                }
                if (side == 1) {
                    y = f;
                }
            }
        }
        return true;
    }

    /** A step or two, looking where they look: up to somebody, or back from them. */
    public void step(double x, double y, double z, double speed) {
        go(x, y, z, speed);
        faced = true;
    }

    /** Whether they are where they were sent. */
    public boolean there() {
        return !goes;
    }

    public void stay() {
        goes = false;
    }

    public void look(double x, double y, double z) {
        lookX = x;
        lookY = y;
        lookZ = z;
    }

    /** How far they bend forward, 0 to 1. */
    public void leans(float far) {
        leans = far;
    }

    public void hands(Hands h) {
        hands = h;
    }

    public Hands hands() {
        return hands;
    }

    /** Has them hold something: where their left hand is on it, and their right one, in the world. */
    public void hold(double lx, double ly, double lz, double rx, double ry, double rz) {
        hands = Hands.HOLD;
        left[0] = lx;
        left[1] = ly;
        left[2] = lz;
        right[0] = rx;
        right[1] = ry;
        right[2] = rz;
    }

    public void point(double x, double y, double z) {
        hands = Hands.POINT;
        right[0] = x;
        right[1] = y;
        right[2] = z;
    }

    public void say(String what, float seconds) {
        folk.say(person, what, seconds);
        folk.speaks(person, seconds * 0.8f);
    }

    public boolean speaks() {
        return person.speaks > folk.age();
    }

    /** Where a helmet is that they wipe: to their left, up and ahead of their feet, in units. */
    public static float[] wiped() {
        return WIPED;
    }

    @Override
    public boolean go(Person p, Soul s, float dt, double t) {
        if (released) {
            return false;
        }
        boolean walks = goes;
        if (goes) {
            double d = Math.hypot(toX - s.x, toZ - s.z);
            boolean close = d < 1.4 && Math.abs(toY - s.y) < 1.2;
            if (faced || close || straight) {
                double go = Math.min(d, speed * dt);
                double x = d < 1e-6 ? s.x : s.x + (toX - s.x) / d * go;
                double z = d < 1e-6 ? s.z : s.z + (toZ - s.z) / d * go;
                double y = folk.foot(x, s.y, z);
                if (!Double.isNaN(y)) {
                    s.x = x;
                    s.y = y;
                    s.z = z;
                    if (!faced && d > 0.1) {
                        s.turn(Math.atan2(toZ - s.z, toX - s.x), dt * 8);
                    }
                }
                goes = d > 0.02 && !Double.isNaN(y);
                walks &= !faced;
            } else if (folk.travel(s, toX, toY, toZ, speed, dt) || s.nowhere) {
                goes = false;
            }
        }
        double dx = lookX - s.x;
        double dz = lookZ - s.z;
        double yaw = Math.atan2(dz, dx);
        if (!walks) {
            // What they point at they turn half towards, and look at whom they talk to.
            double to = hands == Hands.POINT ? yaw + Math.clamp(Math.IEEEremainder(Math.atan2(right[2] - s.z, right[0] - s.x) - yaw, 2 * Math.PI), -1.1, 1.1) : yaw;
            if (dx * dx + dz * dz > 0.01) {
                s.turn(to, dt * 5);
            }
        }
        double off = Math.IEEEremainder(yaw - s.yaw, 2 * Math.PI);
        boolean busy = hands == Hands.WIPE && !speaks();
        s.stance.head = Math.abs(off) > 1.9 || busy ? 0 : (float) -Math.clamp(off, -1.05, 1.05);
        s.stance.nod = busy ? 0.55f : hands == Hands.DROOP ? 0.6f : (float) Math.clamp(-Math.atan2(lookY - (s.y + 1.62 * p.look.tall), Math.hypot(dx, dz)), -0.4, 0.7);
        s.stance.bent = hands == Hands.DROOP ? 0.8f : leans;
        s.stance.doing = walks ? null : hands == Hands.TALK && speaks() ? Doing.TALK : Doing.STAND;
        hands(s, dt, (float) (t % 1000));
        return true;
    }

    /** Lets them reach for what they are at, without a jump from one thing to the next. */
    private void hands(Soul s, float dt, float t) {
        float[] l = s.stance.toLeft;
        float[] r = s.stance.toRight;
        float[] a = new float[3];
        float[] b = new float[3];
        boolean on = true;
        switch (hands) {
            case WIPE -> {
                a = new float[]{WIPED[0] + 5.2f, WIPED[1] + 3.4f, WIPED[2] - 1};
                float w = speaks() ? 0.25f : 1;
                b = new float[]{WIPED[0] - 2.4f + 2.6f * w * Pose.sin(t * 5.2f), WIPED[1] + 9 + 1.8f * w * Pose.cos(t * 5.2f), WIPED[2] + 3.4f};
            }
            case HOLD -> {
                a = seen(s, left);
                b = seen(s, right);
            }
            case POINT -> {
                float[] at = seen(s, right);
                float n = (float) Math.sqrt((at[0] + 6.8f) * (at[0] + 6.8f) + (at[1] - 43) * (at[1] - 43) + at[2] * at[2]);
                b = new float[]{-6.8f + (at[0] + 6.8f) / n * 16.5f, 43 + (at[1] - 43) / n * 16.5f, at[2] / n * 16.5f};
                a = new float[]{8.6f, 26, 2};
            }
            case TAP -> {
                b = new float[]{-4.6f, 52.5f, 5.4f + 0.9f * Pose.sin(t * 11)};
                a = new float[]{8.6f, 26, 2};
            }
            default -> on = false;
        }
        float k = Math.min(1, dt * (hands == Hands.HOLD ? 14 : 7));
        if (on) {
            boolean fresh = reach < 0.02f;
            for (int i = 0; i < 3; i++) {
                l[i] = fresh ? a[i] : l[i] + (a[i] - l[i]) * k;
                r[i] = fresh ? b[i] : r[i] + (b[i] - r[i]) * k;
            }
        }
        reach += ((on ? 1 : 0) - reach) * Math.min(1, dt * 7);
        s.stance.reach = reach < 0.02f ? 0 : reach;
    }

    /** Where something in the world is as their feet see it, in units. */
    private float[] seen(Soul s, double[] at) {
        double c = Math.cos(s.yaw);
        double n = Math.sin(s.yaw);
        double dx = at[0] - s.x;
        double dz = at[2] - s.z;
        double u = unit();
        return new float[]{(float) ((dx * n - dz * c) / u), (float) ((at[1] - s.y) / u), (float) ((dx * c + dz * n) / u)};
    }
}
