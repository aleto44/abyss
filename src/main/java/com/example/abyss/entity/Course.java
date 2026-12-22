package com.example.abyss.entity;

/**
 * Where a moving body will be if it goes on steering as it does. A flying player's velocity follows where they
 * steer with a short delay, so the way ahead is known a little before the velocity shows it. The brake and the chunks
 * loaded for a fast player both follow the course, so they look at the same places.
 */
public final class Course {

    /** Nobody is expected to turn further than this, in radians: past it the way goes straight on. */
    private static final double MOST_TURN = Math.PI * 0.75;

    /** Where it is now, then after each {@link #advance}. */
    public double x;
    public double y;
    public double z;
    private double vx;
    private double vy;
    private double vz;
    /** The velocity it is steering to. */
    private double aimX;
    private double aimY;
    private double aimZ;
    /** How that turns: the axis, as long as the radians per second. */
    private double turnX;
    private double turnY;
    private double turnZ;
    private double turned;

    /** Starts at a body, with its velocity and steering. */
    public Course from(Body body) {
        from(body.x, body.y, body.z, body.vx, body.vy, body.vz);
        if (body.steers) {
            aimX = body.aimX;
            aimY = body.aimY;
            aimZ = body.aimZ;
            turnX = body.turnX;
            turnY = body.turnY;
            turnZ = body.turnZ;
        }
        return this;
    }

    /** Starts at a place and goes straight on, at a velocity in blocks per second. */
    public Course from(double x, double y, double z, double vx, double vy, double vz) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.vx = aimX = vx;
        this.vy = aimY = vy;
        this.vz = aimZ = vz;
        turnX = turnY = turnZ = 0;
        turned = 0;
        return this;
    }

    Course from(Course other) {
        x = other.x;
        y = other.y;
        z = other.z;
        vx = other.vx;
        vy = other.vy;
        vz = other.vz;
        aimX = other.aimX;
        aimY = other.aimY;
        aimZ = other.aimZ;
        turnX = other.turnX;
        turnY = other.turnY;
        turnZ = other.turnZ;
        turned = other.turned;
        return this;
    }

    /** Whether it is turning so fast that where it leads is a guess before long. */
    public boolean isTurning() {
        return turnX * turnX + turnY * turnY + turnZ * turnZ > 0.25;
    }

    /** Its speed at this point, in blocks per second. */
    public double speed() {
        return Math.sqrt(vx * vx + vy * vy + vz * vz);
    }

    /** Goes on for some seconds: few enough to go only some blocks, or the arc becomes a polygon. */
    public void advance(double seconds) {
        x += vx * seconds;
        y += vy * seconds;
        z += vz * seconds;
        double follow = 1 - Math.exp(-seconds * Player.FLY_RESPONSE);
        vx += (aimX - vx) * follow;
        vy += (aimY - vy) * follow;
        vz += (aimZ - vz) * follow;
        double rate = Math.sqrt(turnX * turnX + turnY * turnY + turnZ * turnZ);
        if (rate < 1e-3 || turned >= MOST_TURN) {
            return;
        }
        turned += rate * seconds;
        double before = Math.sqrt(aimX * aimX + aimY * aimY + aimZ * aimZ);
        double nx = aimX + (turnY * aimZ - turnZ * aimY) * seconds;
        double ny = aimY + (turnZ * aimX - turnX * aimZ) * seconds;
        double nz = aimZ + (turnX * aimY - turnY * aimX) * seconds;
        double same = before / Math.max(1e-9, Math.sqrt(nx * nx + ny * ny + nz * nz));
        aimX = nx * same;
        aimY = ny * same;
        aimZ = nz * same;
    }
}
