package com.example.abyss.entity;

/**
 * The height a third-person camera follows: the player's feet, but not their jumps. A camera tied
 * to the feet rises and falls with every hop, and looking down past the player that reads as the
 * view zooming out and back in on each landing. So, as platformers do, the camera keeps the height
 * the player left the ground at while they are in the air, and only goes with them when they drop
 * below it (falling off something follows at once) or climb more than {@value #RISE_ALLOWED}
 * blocks above it (a lift by the eruption, a long climb in the air). On the ground, in water or
 * on a log riding the swell it eases towards the feet, about {@value #FOLLOW} per second, so steps
 * up and landings on higher ground glide instead of jumping; flying it follows exactly.
 * <p>
 * The first-person camera doesn't use it: there the eyes are the player's.
 */
public final class CameraHeight {

    /** How fast the height closes on the feet when they are on something, per second. */
    static final float FOLLOW = 10f;
    /** How far the feet may rise above the held height in the air before the camera goes along. */
    static final double RISE_ALLOWED = 2.5;
    /** A gap past which the height jumps straight to the feet: a teleport, a new view. */
    static final double SNAP = 16;

    private double y = Double.NaN;

    /**
     * The height to follow this frame for feet at {@code feetY}, {@code dt} seconds after the
     * last frame. {@code airborne}: jumping or falling (not standing, swimming or flying);
     * {@code exact}: flying or noclip, followed as is.
     */
    public double update(double feetY, boolean airborne, boolean exact, float dt) {
        if (exact || Double.isNaN(y) || Math.abs(feetY - y) > SNAP) {
            y = feetY;
        } else if (airborne) {
            y = feetY < y ? feetY : Math.max(y, feetY - RISE_ALLOWED);
        } else {
            y += (feetY - y) * (1.0 - Math.exp(-dt * FOLLOW));
        }
        return y;
    }

    /** Starts the next {@link #update} at the feet, as after switching view. */
    public void reset() {
        y = Double.NaN;
    }
}
