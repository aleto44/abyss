package com.example.abyss.item;

import com.example.abyss.entity.Body;
import com.example.abyss.entity.Riding;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;

/** A thing lying about, or falling: whoever left it there, it stays until somebody picks it up. */
public final class Loose extends Body {

    public final Item item;
    /** Radians. */
    public float yaw;
    /** It lies still: nothing is spent on it until something near it changes. */
    boolean rests;
    /** Whether it was seen to be clear of the ground since something near it changed. */
    boolean checked;
    /** It flew there and sticks, its point in what it met: how steeply down it points, in radians. */
    public boolean sticks;
    public float pitch;
    /** The world's age when it was put there. */
    public final double since;

    private Riding riding;
    /** What it lies on, if that goes somewhere: the piece, its name, and where on it that is and how the thing is turned there. */
    private Object on;
    long name;
    double a;
    double b;
    float turned;
    /** Seconds that piece has been away. */
    private double missed;
    private static final double[] AT = new double[4];

    public Loose(Item item, double x, double y, double z, float yaw, double wide, double tall, double since) {
        super(Math.clamp(wide / 2, 0.05, 0.45), Math.clamp(tall, 0.08, 1.2), x, y, z);
        this.item = item;
        this.yaw = yaw;
        this.since = since;
    }

    /** Whether it has come to lie still. */
    public boolean rests() {
        return rests;
    }

    /** Something moves it: it falls and flies again as anything does. */
    public void wakes() {
        leaves();
        sticks = false;
    }

    /** Whether it lies on something that goes somewhere. */
    public boolean rides() {
        return name != 0;
    }

    /** A tick of one that falls or slides, over ground that may be moving. */
    void tick(World world, float dt, MovingGround ground, float seconds) {
        if (ground == null) {
            tick(world, dt);
            return;
        }
        if (riding == null) {
            riding = new Riding();
        }
        double wasX = x;
        double wasY = y;
        double wasZ = z;
        boolean stood = onGround;
        riding.carry(world, this, ground, seconds, dt);
        double byX = x - wasX;
        double byZ = z - wasZ;
        tick(world, dt);
        if (waitingForChunks) {
            return;
        }
        riding.settle(world, this, ground, seconds, dt, stood);
        prevX = wasX;
        prevY = wasY;
        prevZ = wasZ;
        if (riding.riding() && Math.hypot(x - wasX - byX, z - wasZ - byZ) < 0.05 * dt && ground.spot(riding.piece(), x, z, seconds, AT)) {
            on = riding.piece();
            name = ground.name(on);
            a = AT[0];
            b = AT[1];
            turned = (float) (yaw - AT[2]);
            missed = 0;
            rests = name != 0;
        }
    }

    /** It lies on something that goes somewhere, and goes with it. @param near whether somebody is there to see it fall */
    void ride(MovingGround ground, float seconds, float dt, boolean near) {
        prevX = x;
        prevY = y;
        prevZ = z;
        if (on == null || missed > 0) {
            boolean looks = missed == 0 || (int) (missed * 2) != (int) ((missed + dt) * 2); // twice a second
            missed += dt;
            if (looks) {
                on = ground.named(name, x, z);
            }
            if (on == null) {
                if (near && missed > 4) {
                    leaves(); // it isn't coming back
                }
                return;
            }
        }
        if (ground.place(on, a, b, halfWidth, seconds, AT)) {
            boolean jumps = missed > 0 || Math.abs(AT[0] - x) + Math.abs(AT[2] - z) > 3;
            x = AT[0];
            y = AT[1];
            z = AT[2];
            yaw = (float) AT[3] + turned;
            missed = 0;
            if (jumps) {
                prevX = x;
                prevY = y;
                prevZ = z;
            }
        } else if (ground.named(name, x, z) == null) {
            missed = dt; // it is gone, for now or for good
            on = null;
        } else {
            leaves(); // it turned over, or folded up what this lay on
        }
    }

    private void leaves() {
        on = null;
        name = 0;
        rests = false;
        checked = false;
    }

    /** It stays where it is, as it flew. */
    public void stick(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        sticks = rests = checked = true;
        vx = vy = vz = 0;
    }

    /** Something came up under it: it lies on that now. */
    public void lift(double to) {
        y = Math.max(y, to);
        prevY = y;
        vy = 0;
        leaves();
    }
}
