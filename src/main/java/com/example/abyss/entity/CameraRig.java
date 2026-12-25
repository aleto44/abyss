package com.example.abyss.entity;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.world.World;

/**
 * The third-person camera. Three parts, each hanging from the one before:
 * <ol>
 *   <li>The <b>pivot</b> follows the player, {@value #ABOVE_EYES} blocks over their eyes so that their head is under the
 *       middle of the screen and not on it. It trails a little behind when they move, and keeps its height through their
 *       jumps ({@link CameraHeight}). Under a low ceiling it stays as far up as there is room.</li>
 *   <li>The <b>boom</b> ({@link CameraBoom}) goes {@value #LENGTH} blocks back from it, or as far as they have it ({@link #zoom}), the way the player looks
 *       ({@link Player#yaw}, {@link Player#pitch}), or as far as there is no rock.</li>
 *   <li>The <b>camera</b> stands at its end and looks along it.</li>
 * </ol>
 * The view widens with speed ({@link #fov}), and the player fades when the camera is right behind them ({@link #fade}).
 * What the player does with their hands goes by what is under the middle of the screen ({@link #aim}).
 */
public final class CameraRig {

    /** How far behind the pivot the camera stands until they change it, and the nearest and furthest they can have it, in blocks. */
    public static final double LENGTH = 6;
    public static final double NEAREST = 2;
    public static final double FURTHEST = 12;
    /** One notch of the wheel takes it this many times as far. */
    private static final double NOTCH = 1.2;
    /** How fast it gets there, per second. */
    private static final double ZOOMS = 12;
    /** How fast the pivot goes down with somebody who crouches or rolls, per second: slower than they do, so a roll doesn't jolt the view. */
    private static final double LOWERS = 6;
    /** How far the pivot is over the eyes. */
    static final double ABOVE_EYES = 0.48;
    /** How fast the pivot closes on the player, per second: at a sprint it is 0.4 blocks behind. */
    static final double FOLLOW = 18;
    /** The furthest it ever trails, in blocks, however fast they go. */
    static final double TRAILS_MOST = 0.6;
    /** The view's height in degrees, at a walk and at full speed. */
    public static final float FOV = 60;
    public static final float FOV_FAST = 70;
    /** How fast it widens and narrows, per second. */
    private static final float FOV_EASE = 5;
    /** Falling or thrown up this fast the view starts to widen, and is as wide as it gets; a jump is slower than either. */
    private static final float FALL_FROM = 12;
    private static final float FALL_FULL = 32;
    /** The same for flying: from its first speed to a sprint at that. */
    private static final float FLY_FULL = 60;
    /** Nearer to the player than this they fade, and nearer than the other they can't be seen at all. */
    static final double FADE_FROM = 1.5;
    static final double FADE_FULL = 0.6;

    /** Where the camera stands. */
    public double x;
    public double y;
    public double z;
    /** How high the view is, in degrees. */
    public float fov = FOV;
    /** How far the player has faded: 0 not at all, 1 out of sight. */
    public float fade;

    private final CameraBoom boom = new CameraBoom();
    private final CameraHeight height = new CameraHeight();
    private boolean placed;
    /** How far back it is to be, and how far it is by now. */
    private double wanted = LENGTH;
    private double length = LENGTH;
    /** How far down the pivot has gone with the player. */
    private double low;
    private double lastX;
    private double lastZ;
    /** Nobody gets this far in a frame by any speed of their own, in blocks. */
    private static final double ELSEWHERE = 500;
    /** From the player to where the pivot is, level. */
    private double trailX;
    private double trailZ;

    /** How near it comes when they aim at something far off, how much of the view's height is left then, and how far to their right it stands, in blocks. */
    private static final double AIMS = 2.7;
    private static final float AIMS_FOV = 0.8f;
    private static final double ASIDE = 0.55;
    private static final double AIMS_EASE = 9;
    private boolean aims;
    private double aimed;

    /** Whether they aim at something far off: it comes in close behind them then, over their right shoulder, and stays there until they are done. */
    public void aims(boolean aims) {
        this.aims = aims;
    }

    /** How far it has come in for that, 0 to 1. */
    public float aimed() {
        return (float) aimed;
    }

    /** Starts the next {@link #update} right behind the player, as after switching view. */
    public void reset() {
        placed = false;
    }

    /**
     * Has the camera so many notches further back, or nearer for less than 0, within what is allowed.
     *
     * @return false if it was as near as it gets and should be nearer still: that is their own eyes
     */
    public boolean zoom(int notches) {
        if (notches < 0 && wanted <= NEAREST) {
            return false;
        }
        wanted = Math.clamp(wanted * Math.pow(NOTCH, notches), NEAREST, FURTHEST);
        return true;
    }

    /** Has it as near as it gets: out of their own eyes. */
    public void near() {
        wanted = length = NEAREST;
    }

    /** Puts the camera where it is this frame, {@code alpha} between the player's last tick and this one, {@code dt} seconds after the last frame. */
    public void update(World world, Player player, float alpha, float dt) {
        double px = player.lerpX(alpha);
        double py = player.lerpY(alpha);
        double pz = player.lerpZ(alpha);
        boolean exact = player.flying || player.noclip;
        if (Math.abs(px - lastX) + Math.abs(pz - lastZ) > ELSEWHERE) {
            placed = false; // they went through a door that leads somewhere else: it doesn't come after them all that way
        }
        aimed += ((aims ? 1 : 0) - aimed) * (placed ? 1 - Math.exp(-dt * AIMS_EASE) : 1);
        float wide = MathUtils.lerp(FOV, FOV_FAST, speed(player)) * (1 - (1 - AIMS_FOV) * (float) aimed);
        double wanted = this.wanted + (Math.min(this.wanted, AIMS) - this.wanted) * aimed;
        if (placed) {
            trail(px - lastX, pz - lastZ, exact, dt);
            fov += (wide - fov) * (1 - (float) Math.exp(-dt * FOV_EASE));
            length += (wanted - length) * (1 - Math.exp(-dt * ZOOMS));
            low += (player.low(alpha) - low) * (1 - Math.exp(-dt * LOWERS));
        } else {
            boom.reset();
            height.reset();
            trailX = trailZ = 0;
            fov = wide;
            length = wanted;
            low = player.low(alpha);
            placed = true;
        }
        lastX = px;
        lastZ = pz;
        boolean airborne = !player.onGround && player.submerged < 0.25f;
        double feet = height.update(py, airborne, exact, dt);

        // From the eyes, where there is never rock, to where the pivot should be, as far as there is none.
        double eyeY = py + player.eyes(alpha);
        double upY = feet + Player.EYE_HEIGHT - low * (Player.EYE_HEIGHT - Player.LOW_EYES) + ABOVE_EYES - eyeY;
        double turned = Math.toRadians(player.yaw);
        double asideX = trailX - Math.sin(turned) * ASIDE * aimed;
        double asideZ = trailZ + Math.cos(turned) * ASIDE * aimed;
        double up = CameraBoom.clear(world, px, eyeY, pz, asideX, upY, asideZ);
        double fromX = px + asideX * up;
        double fromY = eyeY + upY * up;
        double fromZ = pz + asideZ * up;

        // The camera's own place hangs from where the pivot should be: a lintel over the player's head doesn't jolt it.
        double yaw = Math.toRadians(player.yaw);
        double pitch = Math.toRadians(player.pitch);
        double toX = px + asideX - Math.cos(pitch) * Math.cos(yaw) * length - fromX;
        double toY = eyeY + upY - Math.sin(pitch) * length - fromY;
        double toZ = pz + asideZ - Math.cos(pitch) * Math.sin(yaw) * length - fromZ;
        double out = boom.update(world, fromX, fromY, fromZ, toX, toY, toZ, dt);
        x = fromX + toX * out;
        y = fromY + toY * out;
        z = fromZ + toZ * out;

        double off = y - Math.clamp(y, py, py + player.height);
        double away = Math.sqrt((x - px) * (x - px) + off * off + (z - pz) * (z - pz));
        fade = (float) Math.clamp((FADE_FROM - away) / (FADE_FROM - FADE_FULL), 0.0, 1.0);
    }

    /** Lets the pivot trail behind a move, the same at any frame rate. Flying, what is left of it only eases out. */
    private void trail(double dx, double dz, boolean exact, float dt) {
        if (dt <= 0) {
            return;
        }
        double left = Math.exp(-dt * FOLLOW);
        double add = exact ? 0 : (1 - left) / (FOLLOW * dt);
        trailX = trailX * left - dx * add;
        trailZ = trailZ * left - dz * add;
        double n = Math.sqrt(trailX * trailX + trailZ * trailZ);
        if (n > TRAILS_MOST) {
            trailX *= TRAILS_MOST / n;
            trailZ *= TRAILS_MOST / n;
        }
    }

    /** How fast they go, for the view: 0 up to a walk, 1 from a sprint or a long fall on. */
    static float speed(Player p) {
        float level = (float) Math.sqrt(p.vx * p.vx + p.vz * p.vz);
        if (p.flying || p.noclip) {
            return ramp((float) Math.sqrt(level * level + p.vy * p.vy), Player.FLY_SPEED, FLY_FULL);
        }
        return Math.max(ramp(level, Player.WALK_SPEED, Player.SPRINT_SPEED), ramp(Math.abs(p.vy), FALL_FROM, FALL_FULL));
    }

    private static float ramp(float v, float from, float to) {
        return MathUtils.clamp((v - from) / (to - from), 0, 1);
    }

    /**
     * What the player aims at: whatever is under the middle of the screen. The camera isn't at their eyes, so the way
     * from there to it is not quite the way the camera looks.
     *
     * @param dir  the way the camera looks, of length 1
     * @param from set to where looking at things starts: beside the eyes on the line through the middle of the screen, so
     *             nothing between the camera and the player gets in the way; the eyes themselves where that is in rock
     * @param look set to the way from the eyes to what that line meets
     */
    public void aim(World world, Vector3 eye, Vector3 dir, float reach, Vector3 from, Vector3 look) {
        double along = Math.max(0, (eye.x - x) * dir.x + (eye.y - y) * dir.y + (eye.z - z) * dir.z);
        double ox = x + dir.x * along;
        double oy = y + dir.y * along;
        double oz = z + dir.z * along;
        from.set(eye);
        look.set(dir);
        if (Body.overlapsSolid(world, ox - 0.01, oy - 0.01, oz - 0.01, ox + 0.01, oy + 0.01, oz + 0.01)) {
            return;
        }
        from.set((float) ox, (float) oy, (float) oz);
        double t = BlockRaycast.distance(world, ox, oy, oz, dir.x, dir.y, dir.z, reach);
        float tx = (float) (ox + dir.x * t - eye.x);
        float ty = (float) (oy + dir.y * t - eye.y);
        float tz = (float) (oz + dir.z * t - eye.z);
        float n = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
        // Right before their face there is no telling: they look the way the camera does.
        if (n > 0.5f && (tx * dir.x + ty * dir.y + tz * dir.z) / n > 0.5f) {
            look.set(tx / n, ty / n, tz / n);
        }
    }
}
