package com.example.abyss.play;

import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.life.Swing;

/**
 * A blow with The Downstroke that was held back. While it goes up it weighs next to nothing, and they leap after it; over the top it hangs for a moment; and then it is as
 * heavy as it is, comes over, and pulls them down after it. All it does, it does where its head comes down, and not where they stand.
 */
final class Slam {

    /** How fast they leave the ground, in blocks a second, and how fast what they hold pulls them down again at most. */
    private static final float UP = 9.6f;
    private static final float DOWN = 26;
    /** How fast they get so fast, in blocks a second every second. */
    private static final float PULLS = 105;
    /** Seconds it hangs over the top, and seconds it takes to come over from there if nothing is in its way. */
    private static final double HANGS = 0.09;
    private static final double OVER = 0.19;
    /** How far ahead of them its head comes down, and how far they leap at most to get there, in blocks. */
    static final double AHEAD = 1.9;
    private static final double LEAPS = 4;
    /** How far round it is behind them when the leap begins, over the top, and on the ground, in radians from straight ahead. */
    private static final float TOP = -2.1f;
    private static final float GROUND = Swing.LANDS;

    private enum At {UP, OVER, DOWN}

    /** What it does on its way down to whoever is under it, from so far round to so far round. */
    interface Comes {
        void over(float from, float to);
    }

    private final Play play;
    private final Player p;
    private final Swing s;
    private final Comes comes;
    private final double yaw;
    private final double speed;
    private final double from;
    private At at = At.UP;
    private double since;
    private double highest;
    private double feet;
    private float arc = Swing.TRAILS;

    /**
     * @param p    their body: the player's, or another delver's own
     * @param goal how far off what they look at is, in blocks along the ground
     */
    Slam(Play play, Player p, Swing s, Comes comes, double yaw, double goal) {
        this.play = play;
        this.p = p;
        this.s = s;
        this.comes = comes;
        this.yaw = yaw;
        from = highest = feet = p.y;
        boolean stands = p.onGround;
        double far = Math.clamp(goal - AHEAD, 0.25, LEAPS);
        speed = far / (stands ? 0.62 : 0.4);
        if (stands) {
            p.vy = Math.max(p.vy, UP * Math.min(1.25f, p.gifts.leap));
            p.onGround = false;
        } else {
            p.vy = Math.max(p.vy, 3);
        }
        since = 0;
    }

    /** How fast they come down as far as their legs are concerned: what they hold gets there first, and takes the rest of it into the ground. */
    float softens(float landed) {
        return Math.min(landed, (float) Math.sqrt(2 * Body.GRAVITY * Math.max(0.1, highest - p.y)));
    }

    /** From how high up it comes, in blocks. */
    double high() {
        return Math.max(0, highest - feet);
    }

    /** @return whether it is still on its way */
    boolean tick(float dt) {
        since += dt;
        highest = Math.max(highest, p.y);
        p.faceAim(0.3f);
        if (p.submerged > 0.6f || p.flying || p.noclip) {
            s.falls(); // in water nothing comes down like that
            return false;
        }
        p.gifts.thrown = true;
        float was = arc;
        float fly;
        if (at == At.UP) {
            double k = Math.clamp(1 - (p.vy - 1) / (UP - 1), 0.0, 1.0);
            // It goes up behind them of itself, and is quicker there than they are.
            double up = Math.max(k, since / 0.3);
            up = Math.min(1, up);
            arc = (float) (Swing.TRAILS + (TOP - Swing.TRAILS) * (1 - (1 - up) * (1 - up)));
            fly = (float) up;
            if (p.vy <= 1 || since > 0.6 || p.onGround && since > 0.1) {
                at = At.OVER;
                since = 0;
            }
        } else if (at == At.OVER) {
            p.vy = Math.max(p.vy, -0.5f);
            arc = (float) (TOP + 0.25 * since / HANGS);
            fly = 1;
            if (since >= HANGS) {
                at = At.DOWN;
                since = 0;
                play.heard(com.example.abyss.sound.Sound.SWISH, p.x, p.y + 1.5, p.z, 1, 0.55f);
            }
        } else {
            p.vy = Math.max(-DOWN, p.vy - PULLS * dt);
            double k = Math.min(1, since / OVER);
            double under = ground();
            // As far round as there is time left before it is there.
            double near = Math.clamp(1 - (under - 0.1) / 1.9, 0.0, 1.0);
            double on = Math.max(Math.min(0.78, k * k), near * near);
            arc = Math.max(arc, (float) (TOP + 0.25 + (GROUND - TOP - 0.25) * on));
            fly = 1 + (float) Math.max(k * 0.8, near);
        }
        double c = Math.cos(yaw);
        double n = Math.sin(yaw);
        p.vx = (float) (c * speed);
        p.vz = (float) (n * speed);
        s.flies(arc, fly);
        if (at == At.DOWN) {
            comes.over(was, arc);
            if (p.onGround || p.y >= feet - 1e-4 && since > 0.06 && ground() < 0.12) {
                p.vx *= 0.15f;
                p.vz *= 0.15f;
                feet = p.y;
                comes.over(arc, GROUND + 0.35f);
                s.slams();
                return false;
            }
        }
        feet = p.y;
        return true;
    }

    /** How high their feet are over what is under them, up to a few blocks. */
    private double ground() {
        return play.arts.ground.free(p.x, p.y + 0.3, p.z, new float[]{0, -1, 0}, 6) - 0.3;
    }

    double yaw() {
        return yaw;
    }
}
