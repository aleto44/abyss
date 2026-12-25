package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;

/**
 * Rock-sight Lanterns that burn near a player: theirs, in the hand or on a hook, and any that was set down. Rock within their light is glass for whoever looks at it
 * ({@code render/GlassRock}). A covered one lets no light out, and does nothing.
 */
final class Rocksight {

    /** How far its light goes through rock, in blocks. */
    static final float FAR = 10;
    /** How far off one that lies somewhere still matters. */
    private static final double NEAR = 96;
    /** Seconds until the light has gone all the way, once it is uncovered. */
    private static final float OPENS = 0.5f;
    /** Seconds with one until they have seen what it does. */
    private static final float SHOWS = 1.5f;

    private final Play play;
    private float open;
    private float seen;

    Rocksight(Play play) {
        this.play = play;
    }

    /** Whether they carry one that burns, and nothing covers it. */
    boolean burns() {
        return !play.glow.covered && !play.glow.dark && play.glow.has(Kind.ROCKSIGHT_LANTERN);
    }

    void tick(float dt) {
        boolean burns = burns();
        open = Math.clamp(open + (burns ? dt : -dt) / OPENS, 0, 1);
        seen = burns ? seen + dt : 0;
        if (seen > SHOWS && !play.own.knows(Kind.ROCKSIGHT_LANTERN)) {
            play.knows(Kind.ROCKSIGHT_LANTERN);
        }
    }

    /** All of its light at once, or none: for a picture. */
    void settle() {
        open = burns() ? 1 : 0;
    }

    /** Says where they are and how far each reaches, four numbers a lantern, their own first; and how many there are. */
    int lanterns(float[] out, float alpha) {
        int n = 0;
        Player p = play.player;
        if (open > 0) {
            double yaw = Math.toRadians(p.yaw);
            double c = Math.cos(yaw);
            double s = Math.sin(yaw);
            boolean hand = play.own.hand != null && play.own.hand.kind() == Kind.ROCKSIGHT_LANTERN;
            // Where the light it gives is, too (Glow.lights).
            double ahead = hand ? 0.42 : 0.28;
            double aside = hand ? 0.24 : -0.3;
            n = put(out, n, p.lerpX(alpha) + c * ahead - s * aside, p.lerpY(alpha) + (hand ? 1.2 : 0.95), p.lerpZ(alpha) + s * ahead + c * aside, FAR * open * (2 - open));
        }
        for (Loose l : play.lying.all()) {
            if (l.item.kind() == Kind.ROCKSIGHT_LANTERN && Math.abs(l.x - p.x) + Math.abs(l.y - p.y) + Math.abs(l.z - p.z) < NEAR) {
                n = put(out, n, l.lerpX(alpha), l.lerpY(alpha) + 0.35, l.lerpZ(alpha), FAR);
            }
        }
        return n;
    }

    private static int put(float[] out, int n, double x, double y, double z, float far) {
        if (n * 4 >= out.length) {
            return n;
        }
        out[n * 4] = (float) x;
        out[n * 4 + 1] = (float) y;
        out[n * 4 + 2] = (float) z;
        out[n * 4 + 3] = far;
        return n + 1;
    }
}
