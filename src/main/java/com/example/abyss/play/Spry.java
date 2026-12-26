package com.example.abyss.play;

import com.example.abyss.art.Silk;
import com.example.abyss.art.User;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Stranger;

import java.util.ArrayList;
import java.util.List;

/**
 * How a delver gets about when there is no time to look for a way: a run, a leap, a bound on spring shins, a swing on silk. Before every one of them they see where it would
 * take them, by having a body like theirs do it: the same body the player has, with the same keys down. So they can do what a player could with what has grown into them, and
 * no more; and none of it ends in a hole, in water, or in a fall that breaks a leg. While one goes on they already look for the next.
 */
final class Spry {

    /** What there is to do. The last is a step back out of reach, with their eyes on whoever it is. */
    enum How {RUN, LEAP, BOUND, SWING, HOP}

    /** What they are after: to be somewhere else, or to be there. */
    enum Wants {AWAY, NEAR}

    /**
     * @param yaw   which way, in radians
     * @param press for how long the springs are pressed first, in seconds
     * @param hold  where the silk holds, or null
     */
    private record Move(How how, double yaw, float press, double[] hold) {
    }

    /** One of them, as far as it has got. */
    private static final class Goes {
        final Move m;
        final Player b;
        final PlayerInput in = new PlayerInput();
        int ticks;
        boolean up;
        boolean swung;
        boolean hopped;

        Goes(Move m, Player b) {
            this.m = m;
            this.b = b;
        }
    }

    private static final float TICK = 1 / 60f;
    private static final int RUNS = 32;
    private static final int LONGEST = 150;
    /** How fast silk flies, as {@link Silk} has it. */
    private static final double FLIES = 85;

    private final Play play;
    private final Stranger self;
    private final User eyes;
    private final Player body = new Player(0, 0, 0);
    private final Player tries = new Player(0, 0, 0);
    private final float springs;
    private final float silk;

    private Goes goes;
    private Silk line;
    /** What to do next, how good that is, and what else could be done that nobody has thought through yet. */
    private Move next;
    private double worth;
    private List<Move> open = new ArrayList<>();
    /** Where the one they are at ends, and how fast they are then: x, y, z, vx, vz. */
    private double[] ends;
    private final double[] end = new double[5];
    private double rests;
    private Wants wants;
    private double fromX;
    private double fromY;
    private double fromZ;
    /** What they have done, for whoever asks. */
    final java.util.Set<How> did = java.util.EnumSet.noneOf(How.class);

    Spry(Play play, Stranger self, User eyes) {
        this.play = play;
        this.self = self;
        this.eyes = eyes;
        float shins = self.grown(Kind.SPRING_SHINS);
        springs = shins <= 0 ? 0 : 5 + 10 * shins;
        silk = self.grown(Kind.SPINNERET);
    }

    /** Whether they are in the middle of one. */
    boolean on() {
        return goes != null;
    }

    boolean springs() {
        return springs > 0;
    }

    /** Whether they have more than their legs for this. */
    boolean gifted() {
        return springs > 0 || silk > 0;
    }

    /** They drop whatever they were at: something else has them. */
    void stops() {
        if (goes != null) {
            goes = null;
            self.lands();
        }
        lets();
        next = null;
        open.clear();
        ends = null;
    }

    private void lets() {
        if (line != null) {
            line.lets();
            line = null;
        }
    }

    /**
     * They get away from somewhere, or to it, by whatever does that best.
     *
     * @return false if nothing would
     */
    boolean begins(Wants wants, double x, double y, double z) {
        if (goes != null) {
            return true;
        }
        if (self.lame() < 0.7 || !self.able() && wants == Wants.NEAR) {
            return false;
        }
        aims(wants, x, y, z);
        starts();
        double[] at = {body.x, body.y, body.z, body.vx, body.vz};
        // One quick look now; on the way there is time for more.
        next = null;
        worth = 0;
        open = could(at);
        for (int i = 0; i < 6 && !open.isEmpty(); i++) {
            weighs(open.removeFirst(), at);
        }
        return sets();
    }

    /** Where it is that they want away from, or to, now. */
    void aims(Wants wants, double x, double y, double z) {
        this.wants = wants;
        fromX = x;
        fromY = y;
        fromZ = z;
    }

    /** Whoever it is about is there now. */
    void follows(double x, double y, double z) {
        aims(wants, x, y, z);
    }

    /** A step back out of somebody's reach, or to one side of them where there is no room for that. False if there is none for either. */
    boolean hops(double x, double z) {
        if (goes != null || self.lame() < 0.7) {
            return false;
        }
        aims(Wants.AWAY, x, self.person().y(), z);
        starts();
        double[] at = {body.x, body.y, body.z, body.vx, body.vz};
        double to = Math.atan2(z - body.z, x - body.x);
        next = null;
        worth = 0.9;
        open.clear();
        double side = Math.random() < 0.5 ? 1 : -1;
        for (double off : new double[]{0.35 * side, -0.35 * side, 1.1 * side, -1.1 * side}) {
            weighs(new Move(How.HOP, to + off, 0, null), at);
        }
        return sets();
    }

    private void starts() {
        body.teleport(self.person().x(), self.person().y(), self.person().z());
        body.vx = body.vy = body.vz = 0;
        body.onGround = true;
        gifts(body);
    }

    private void gifts(Player b) {
        b.gifts.springs = springs;
        b.gifts.coil = 0;
        b.gifts.line = false;
        b.gifts.pace = (float) self.lame();
        b.gifts.reels = 3.5f + 4 * silk;
        b.gifts.lineMost = 15 + 19 * silk;
    }

    /** The best there was is what they do. */
    private boolean sets() {
        if (next == null) {
            return false;
        }
        goes = new Goes(next, body);
        self.quick();
        did.add(next.how);
        ends = end.clone();
        next = null;
        worth = 0;
        gifts(body);
        open = goes.m.how == How.HOP ? new ArrayList<>() : could(ends);
        if (goes.m.how == How.SWING) {
            double[] h = goes.m.hold;
            double dx = h[0] - eyes.x();
            double dy = h[1] - eyes.y() - eyes.eyes();
            double dz = h[2] - eyes.z();
            double far = Math.max(0.1, Math.sqrt(dx * dx + dy * dy + dz * dz));
            line = play.arts.art.add(new Silk(play.arts.ground, eyes, new float[]{(float) (dx / far), (float) (dy / far), (float) (dz / far)}, far, true, this::holds));
            rests = play.air.age() + 2.5;
        } else if (goes.m.how != How.RUN) {
            play.heard(com.example.abyss.sound.Sound.SWISH, body.x, body.y + 1, body.z, goes.m.press > 0 ? 0.6f : 0.25f, goes.m.press > 0 ? 0.7f : 1.2f);
        }
        return true;
    }

    private boolean holds(double x, double y, double z) {
        return Body.overlapsSolid(play.world, x - 0.2, y - 0.2, z - 0.2, x + 0.2, y + 0.2, z + 0.2);
    }

    /** A tick of it. @return whether they are still at it */
    boolean tick(float dt) {
        if (goes == null) {
            return false;
        }
        if (self.person().out() || self.person().dead() || !self.steady()) {
            stops();
            return false;
        }
        boolean on = steps(goes, dt);
        if (goes.swung) {
            lets();
        }
        self.led(body);
        if (ends != null && !open.isEmpty()) {
            weighs(open.removeFirst(), ends); // one a tick: nobody notices that they think
        }
        if (on) {
            return true;
        }
        lets();
        boolean there = ends != null && Math.hypot(body.x - ends[0], body.z - ends[2]) < 0.4 && Math.abs(body.y - ends[1]) < 0.4;
        boolean goesOn = there && next != null && !enough();
        goes = null;
        if (goesOn) {
            return sets();
        }
        self.lands();
        return false;
    }

    /** Whether they are as near as they wanted, or so far off that there is time to look for a way. */
    private boolean enough() {
        double d = Math.hypot(body.x - fromX, body.z - fromZ);
        return wants == Wants.NEAR ? d < 3.4 : d > 30 || goes.m.how == How.HOP;
    }

    // ------------------------------------------------------------------ what could be done

    /** All that is worth a thought from there, the likeliest first. */
    private List<Move> could(double[] at) {
        double way = Math.atan2(at[2] - fromZ, at[0] - fromX) + (wants == Wants.NEAR ? Math.PI : 0);
        double d = Math.hypot(at[0] - fromX, at[2] - fromZ);
        List<Move> out = new ArrayList<>();
        double side = Math.random() < 0.5 ? 1 : -1;
        if (silk > 0.3f && play.air.age() > rests && d > (wants == Wants.NEAR ? 9 : 0)) {
            for (double off : new double[]{0, 0.5 * side, -0.5 * side}) {
                for (double up : new double[]{0.6, 0.95}) {
                    double[] h = anchor(at, way + off, up);
                    if (h != null) {
                        out.add(new Move(How.SWING, way + off, 0, h));
                    }
                }
            }
        }
        boolean far = wants == Wants.AWAY || d > 7;
        if (springs > 0 && far) {
            out.add(new Move(How.BOUND, way, 0.45f, null));
            out.add(new Move(How.BOUND, way + 0.6 * side, 0.45f, null));
        }
        out.add(new Move(How.LEAP, way, 0, null));
        out.add(new Move(How.RUN, way, 0, null));
        for (double off : wants == Wants.NEAR ? new double[]{0.4, -0.4} : new double[]{0.5, -0.5, 1, -1, 1.5, -1.5}) {
            out.add(new Move(How.RUN, way + off * side, 0, null));
            out.add(new Move(How.LEAP, way + off * side, 0, null));
        }
        if (springs > 0 && far) {
            out.add(new Move(How.BOUND, way, 0.75f, null));
            out.add(new Move(How.BOUND, way - 0.6 * side, 0.45f, null));
        }
        return out;
    }

    /** What there is that way for silk to hold on to, or null. */
    private double[] anchor(double[] at, double yaw, double up) {
        double most = 13 + 19 * silk;
        float[] ray = {(float) (Math.cos(yaw) * Math.cos(up)), (float) Math.sin(up), (float) (Math.sin(yaw) * Math.cos(up))};
        double y = at[1] + eyes.eyes();
        double far = play.arts.ground.free(at[0], y, at[2], ray, most);
        return far > most - 0.05 || far < 7 ? null : new double[]{at[0] + ray[0] * far, y + ray[1] * far, at[2] + ray[2] * far};
    }

    /** Has a body do it, and keeps it in mind if there is nothing better. */
    private void weighs(Move m, double[] at) {
        Player b = tries;
        b.teleport(at[0], at[1], at[2]);
        b.vx = (float) at[3];
        b.vz = (float) at[4];
        b.vy = 0;
        b.onGround = true;
        gifts(b);
        Goes g = new Goes(m, b);
        float hard = 0;
        double highest = at[1];
        boolean on = true;
        while (on && g.ticks < LONGEST) {
            on = steps(g, TICK);
            hard = Math.max(hard, b.landed);
            highest = Math.max(highest, b.y);
            if (b.submerged > 0.3f) {
                return;
            }
        }
        double safe = springs > 0 ? springs + 2 : Numbers.FALLS[0] - 0.8;
        if (on || !b.onGround || hard > Math.sqrt(2 * Body.GRAVITY * safe)) {
            return;
        }
        if (m.press <= 0 && m.how != How.SWING && highest > at[1] + 1.8) {
            return; // nobody's legs do that
        }
        double was = Math.hypot(at[0] - fromX, at[2] - fromZ);
        double is = Math.hypot(b.x - fromX, b.z - fromZ);
        double w;
        if (wants == Wants.NEAR) {
            w = was - is - Math.max(0, 1.2 - is) * 2 - Math.max(0, Math.abs(b.y - fromY) - Math.abs(at[1] - fromY)) * 1.5;
        } else {
            // What counts is how fast they get away; and to be out of sight, or somewhere nobody follows as quickly.
            w = is - was + Math.min(4, Math.abs(b.y - at[1]) * 0.6);
            if (m.how != How.HOP && was > 4 && !play.town.folk.sees(fromX, fromY + 1.5, fromZ, b.x, b.y + 1.2, b.z)) {
                w += 2;
            }
        }
        if (m.how != How.HOP) {
            w *= 30.0 / Math.max(24, g.ticks);
            if (wants == Wants.AWAY) {
                // Room to go on from there; and no turning back into the arms of whoever comes after.
                w += 0.3 * play.arts.ground.free(b.x, b.y + 1.3, b.z, new float[]{(float) Math.cos(m.yaw), 0, (float) Math.sin(m.yaw)}, 7);
                if (Math.hypot(at[3], at[4]) > 2) {
                    w -= 0.9 * Math.abs(Math.IEEEremainder(m.yaw - Math.atan2(at[4], at[3]), 2 * Math.PI));
                }
            }
        }
        if (w > Math.max(worth, 0.5)) {
            worth = w;
            next = m;
            end[0] = b.x;
            end[1] = b.y;
            end[2] = b.z;
            end[3] = b.vx;
            end[4] = b.vz;
        }
    }

    // ------------------------------------------------------------------ doing it

    /** The keys for a tick of it, and the tick. @return whether it goes on */
    private boolean steps(Goes g, float dt) {
        Player b = g.b;
        PlayerInput in = g.in;
        Move m = g.m;
        in.clear();
        b.yaw = (float) Math.toDegrees(m.yaw);
        b.pitch = 0;
        double t = g.ticks * TICK;
        in.forward = m.how == How.HOP ? -1 : 1;
        in.sprint = m.how != How.HOP;
        switch (m.how) {
            case RUN -> {
                // Something is in the way: over it, once. Whoever jumps off every ledge of a trunk is up a tree.
                in.jump = !g.hopped && g.ticks > 4 && b.onGround && Math.hypot(b.vx, b.vz) < 2;
                g.hopped |= in.jump;
            }
            case LEAP, HOP -> in.jump = g.ticks == 0;
            case BOUND -> in.jump = t < m.press;
            case SWING -> swings(g, t);
        }
        g.ticks++;
        b.tick(play.world, in, dt);
        g.up |= !b.onGround;
        return switch (m.how) {
            case RUN -> g.ticks < RUNS || !b.onGround;
            case LEAP, HOP -> !(g.up && b.onGround) && (g.up || g.ticks < 12);
            case BOUND -> !(g.up && b.onGround && t > m.press) && (g.up || t < m.press + 0.2);
            case SWING -> !(g.swung && b.onGround) && t < 2.4;
        } && b.y > -1e6;
    }

    /** Off the ground, in along the line, and off it again before it ends at the wall. */
    private void swings(Goes g, double t) {
        Player b = g.b;
        double[] h = g.m.hold;
        double dx = h[0] - b.x;
        double dy = h[1] - b.y - Player.HEIGHT * 0.86;
        double dz = h[2] - b.z;
        double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double on = dx * Math.cos(g.m.yaw) + dz * Math.sin(g.m.yaw);
        if (g.swung) {
            return;
        }
        if (!b.gifts.line) {
            g.in.jump = g.ticks < 2;
            if (t < far / FLIES + 0.05) {
                return;
            }
            b.gifts.line = true;
            b.gifts.lineLong = Math.max(0.8, far * 0.97);
            b.gifts.lineX = h[0];
            b.gifts.lineY = h[1];
            b.gifts.lineZ = h[2];
        }
        g.in.jump = true;
        if (on < 2.2 || far < 3 || t > 1.5) {
            g.swung = true;
            b.gifts.line = false;
            g.in.jump = false;
        }
    }

    @Override
    public String toString() {
        return goes == null ? "" : goes.m.how + " " + goes.ticks;
    }
}
