package com.example.abyss.delve;

import com.example.abyss.delve.Route.Step;
import com.example.abyss.delve.Route.Way;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Device;
import com.example.abyss.item.Kind;

/**
 * Takes somebody along a {@link Route}. Their body is the player's own ({@link Player}) and this has no more to steer it with than a player has: where they look, and which
 * keys are down. So whatever the body can't do, they can't. What takes hands, a rope to hang or water to pour, is asked of {@link Hands}.
 */
final class Feet {

    /** What they do with things on the way. */
    interface Hands {
        /** They hang a rope of theirs down over an edge into a column of blocks. Null if it can't be. */
        Device hang(Kind rope, double x, double y, double z, double fromX, double fromZ);

        /** They take back what they hung there. */
        void takes(Device d);

        /** They pour water that falls up, at their feet. */
        Device pours(double x, double y, double z);

        /** They go to pieces, that way, for so many blocks. */
        boolean streams(float dx, float dy, float dz, double far);
    }

    enum How {
        /** On the way, there, or where it doesn't go on: then another way has to be looked for from here. */
        GOING, THERE, LOST
    }

    private final Player body;
    private final PlayerInput in;
    private final Hands hands;

    private Route route;
    private int at;
    /** How long they have been at this step, and since when they haven't got nearer. */
    private float spent;
    private float still;
    /** How long they have been out of water. */
    private float dry = 99;
    private double nearest;
    /** Where the step began. */
    private double fromX;
    private double fromY;
    private double fromZ;
    private boolean off;
    private boolean left;
    private Device hung;
    private float hanging;
    /** Whether they run, and whether they go softly. */
    boolean hurries;
    boolean softly;

    Feet(Player body, PlayerInput in, Hands hands) {
        this.body = body;
        this.in = in;
        this.hands = hands;
    }

    void take(Route r) {
        route = r;
        at = -1;
        next();
    }

    void stop() {
        route = null;
    }

    boolean going() {
        return route != null;
    }

    Route route() {
        return route;
    }

    /** The step they are at, or null. */
    Step step() {
        return route == null || at >= route.steps().size() ? null : route.steps().get(at);
    }

    /** Whether they are in the middle of something that can't be left: over a drop, on a wall. */
    boolean committed() {
        Step s = step();
        return s != null && (!body.onGround && body.submerged < 0.3f || hung != null && left);
    }

    private void next() {
        at++;
        spent = 0;
        still = 0;
        nearest = Double.MAX_VALUE;
        fromX = body.x;
        fromY = body.y;
        fromZ = body.z;
        off = false;
        left = false;
        hung = null;
        hanging = 0;
    }

    /** Sets the keys for the next tick of the body. */
    How tick(float dt) {
        in.clear();
        if (route == null) {
            return How.THERE;
        }
        Step s = step();
        if (s == null) {
            return How.THERE;
        }
        spent += dt;
        dry = body.submerged > 0.2f ? 0 : dry + dt;
        double far = Math.sqrt(sq(s.x() - body.x) + sq(s.z() - body.z) + sq(s.y() - body.y));
        if (far < nearest - 0.15) {
            nearest = far;
            still = 0;
        } else {
            still += dt;
        }
        if (slips(s)) {
            return How.LOST;
        }
        boolean done = switch (s.way()) {
            case WALK -> walks(s);
            case LEAP -> leaps(s);
            case DROP, FLOAT, LET_GO -> drops(s);
            case GLIDE -> glides(s);
            case CLING -> clings(s);
            case MOUNT -> mounts(s);
            case SWIM -> swims(s);
            case ROPE -> rides(s, 0);
            case OWN_ROPE, TIE -> lets(s, dt);
            case COLUMN -> rises(s, dt);
            case SWARM -> streams(s);
        };
        if (done) {
            next();
            return step() == null ? How.THERE : How.GOING;
        }
        boolean gone = body.onGround && off && s.way() != Way.WALK && Math.abs(body.y - s.y()) > 2.5;
        if (gone || still > patience(s) || body.y < Math.min(fromY, s.y()) - 3 && body.onGround) {
            return How.LOST;
        }
        return How.GOING;
    }

    /** Whether they fall where they never meant to; then hands and wings do what they can. */
    private boolean slips(Step s) {
        boolean air = switch (s.way()) {
            case DROP, FLOAT, LET_GO, GLIDE, COLUMN, OWN_ROPE, TIE, ROPE -> true;
            default -> false;
        };
        if (air || body.onGround || body.vy > -8 || body.submerged > 0.2f || body.y > Math.min(fromY, s.y()) - 1.5) {
            return false;
        }
        in.jump = true;
        in.forward = body.gifts.grip > 0 || body.gifts.roots > 0 ? 0 : 1;
        return body.gifts.way == Gifts.Way.CLING || body.gifts.membrane > 0 && body.vy < -12 || body.y < Math.min(fromY, s.y()) - 40;
    }

    private float patience(Step s) {
        return switch (s.way()) {
            case WALK, SWIM -> 2.5f;
            case GLIDE -> 9;
            case FLOAT -> 6;
            case OWN_ROPE, TIE, COLUMN, ROPE -> 10;
            default -> 4;
        };
    }

    // ------------------------------------------------------------------ on foot

    private double flat(Step s) {
        return Math.hypot(s.x() - body.x, s.z() - body.z);
    }

    private void towards(double x, double z) {
        if (Math.hypot(x - body.x, z - body.z) > 0.05) {
            body.yaw = (float) Math.toDegrees(Math.atan2(z - body.z, x - body.x));
        }
        body.pitch = 0;
    }

    private boolean walks(Step s) {
        double d = flat(s);
        towards(s.x(), s.z());
        in.forward = d < 0.5 && last() ? 0.5f : 1;
        in.sprint = hurries && d > 2;
        in.descend = softly && body.onGround;
        Step then = at + 1 < route.steps().size() ? route.steps().get(at + 1) : null;
        if (body.onGround && aside(s) > 0.9) {
            still = 99; // pushed off the way: whether there is ground on this one nobody has looked
        }
        boolean exact = then != null && then.way() != Way.WALK && then.way() != Way.SWIM;
        if (body.submerged > 0.3f) {
            in.descend = false;
            in.jump = body.y < s.y() + 0.2;
        } else if (!body.onGround && body.y < s.y() - 0.05 && dry < 0.8f) {
            in.jump = true; // out of the water, onto the bank
        } else if (still > 0.7f && body.onGround) {
            in.jump = true; // something small in the way
        }
        return d < (exact ? 0.22 : 0.42) && Math.abs(body.y - s.y()) < 1.3 && (body.onGround || body.submerged > 0.3f);
    }

    /** How far they are from the straight line of this step. */
    private double aside(Step s) {
        double dx = s.x() - fromX;
        double dz = s.z() - fromZ;
        double d = Math.hypot(dx, dz);
        return d < 0.5 ? 0 : Math.abs((body.x - fromX) * dz - (body.z - fromZ) * dx) / d;
    }

    private boolean last() {
        return at == route.steps().size() - 1;
    }

    private void leaning(double x, double z, double speed) {
        // In the air the body only leans: towards where it should come down, no faster than it gets there.
        double dx = x - body.x;
        double dz = z - body.z;
        double d = Math.hypot(dx, dz);
        if (d > 0.05) {
            body.yaw = (float) Math.toDegrees(Math.atan2(dz, dx));
        }
        in.forward = (float) Math.min(1, speed / 4.6);
        in.sprint = speed > 4.8;
    }

    private boolean leaps(Step s) {
        double gap = Math.hypot(s.x() - fromX, s.z() - fromZ);
        double ux = (s.x() - fromX) / gap;
        double uz = (s.z() - fromZ) / gap;
        double along = (body.x - fromX) * ux + (body.z - fromZ) * uz;
        body.pitch = 0;
        if (!off) {
            body.yaw = (float) Math.toDegrees(Math.atan2(uz, ux));
            in.forward = 1;
            in.sprint = gap > 2.5;
            if (along > 0.58) {
                in.jump = true;
                off = !body.onGround;
            } else if (!body.onGround && spent > 0.3) {
                off = true;
            }
            return false;
        }
        double fall = body.y - s.y();
        double t = (body.vy + Math.sqrt(Math.max(0, (double) body.vy * body.vy + 60 * fall))) / 30;
        double d = flat(s);
        double wants = d / Math.max(0.08, t);
        leaning(s.x(), s.z(), wants > 7.2 ? 7.2 : wants);
        if (body.onGround) {
            in.sprint = false;
            in.forward = d > 0.3 ? 0.6f : 0;
        }
        return body.onGround && d < 0.45 && Math.abs(fall) < 1.3;
    }

    private boolean drops(Step s) {
        double d = flat(s);
        off |= !body.onGround && body.y < fromY - 0.6;
        if (off && !body.onGround) {
            leaning(s.x(), s.z(), Math.min(4.4, d * 5));
        } else {
            towards(s.x(), s.z());
            in.forward = body.onGround && off ? 0.6f : 0.7f;
            in.jump = !off && spent > 1.2; // over something small at the edge
        }
        body.pitch = 0;
        if (body.submerged > 0.4f) {
            return d < 1.5;
        }
        return body.onGround && d < 0.45 && Math.abs(body.y - s.y()) < 1;
    }

    // ------------------------------------------------------------------ through the air

    /** From this many blocks down for each on it is too steep to glide; and whether they have their wings folded just now. */
    private static final double SINKS_DOWN = 1.4;
    private boolean folds;

    private boolean glides(Step s) {
        double d = flat(s);
        double down = body.y - s.y();
        towards(s.x(), s.z());
        in.forward = 1;
        if (body.onGround) {
            if (off && spent > 1) {
                in.forward = d > 0.5 ? 1 : 0;
                in.sprint = false;
                // Down, if not to the inch: from here it has to be looked at again.
                if (d < 6 && Math.abs(down) < 3 && last()) {
                    return true;
                }
                if (d > 0.8 && spent > 1.5) {
                    still = 99;
                }
                return d < 0.8 && Math.abs(down) < 1.6;
            }
            in.sprint = true;
            double gone = Math.hypot(body.x - fromX, body.z - fromZ);
            in.jump = gone > 0.45;
            return false;
        }
        off = true;
        if (d < 5 && down < 4 && down > -0.5) {
            // Upright in it, and down on their feet.
            in.jump = body.vy < -5;
            leaning(s.x(), s.z(), Math.min(7.2, d * 2.2));
            body.pitch = 80;
            return false;
        }
        // Down the straight line that ends a little above where they come down: gliding, and folded for a moment whenever that is too flat for it. What is steeper yet they sink down upright.
        double slope = (down - 1.6) / Math.max(1, d);
        in.sprint = true;
        if (slope > SINKS_DOWN) {
            body.pitch = 80;
            in.jump = true;
            return false;
        }
        double wants = -slope * Math.max(6, Math.hypot(body.vx, body.vz));
        folds = body.vy > wants + (folds ? -1 : 2) && down > 1;
        in.jump = !folds;
        return false;
    }

    // ------------------------------------------------------------------ on a wall

    private boolean clings(Step s) {
        body.pitch = 0;
        double dx = s.x() - body.x;
        double dz = s.z() - body.z;
        double up = s.y() - body.y;
        if (body.onGround && spent > 0.2 && at > 0 && route.steps().get(at - 1).way() == Way.CLING) {
            still = 99; // they have found something to stand on: from here it may go on better
            return false;
        }
        if (body.onGround) {
            // Up to the wall, and off the ground.
            if (up < -0.5) {
                towards(s.x(), s.z()); // out over the edge first
                in.forward = 0.5f;
                return false;
            }
            face(s);
            in.forward = 1;
            in.jump = spent > 0.25;
            double side = -s.wz() * dx + s.wx() * dz;
            in.strafe = (float) Math.max(-0.6, Math.min(0.6, side * 3));
            return false;
        }
        boolean holds = body.gifts.way == Gifts.Way.CLING;
        if (!holds) {
            face(s);
            if (up < -0.4) {
                // Out over the column, and down past the edge before the hands take hold.
                if (Math.abs(dx * s.wx() + dz * s.wz()) > 0.35) {
                    towards(s.x(), s.z());
                    in.forward = 0.6f;
                }
                in.jump = body.y < fromY - 0.6;
                return false;
            }
            in.forward = body.vy < 0 ? 1 : 0.4f;
            in.jump = true;
            return false;
        }
        face(s);
        in.jump = true;
        // Along it, to their right as they face it.
        double side = -s.wz() * dx + s.wx() * dz;
        if (up > 0.02) {
            in.forward = Math.abs(side) < 0.35 ? 1 : 0.5f;
        } else if (up < -0.18) {
            in.descend = true;
        }
        if (Math.abs(side) > 0.14 && still > 0.3 && up > -0.18 && up <= 0.02) {
            in.forward = 1; // the edge of something beside them is in the way, by a finger's breadth: over it
        }
        if (Math.abs(side) > 0.14 && (up < 0.1 && up > -0.25 || Math.abs(side) < 0.35)) {
            in.strafe = (float) Math.max(-1, Math.min(1, side * 4));
        }
        return Math.abs(side) < 0.3 && Math.abs(up) < 0.4;
    }

    private void face(Step s) {
        body.yaw = (float) Math.toDegrees(Math.atan2(s.wz(), s.wx()));
    }

    private boolean mounts(Step s) {
        Step before = at > 0 ? route.steps().get(at - 1) : null;
        if (before != null && before.way() == Way.CLING && body.y < s.y()) {
            // Square to the edge, so that nothing beside it is in the way.
            face(before);
            body.pitch = 0;
            double side = -before.wz() * (s.x() - body.x) + before.wx() * (s.z() - body.z);
            in.strafe = Math.abs(side) > 0.1 ? (float) Math.max(-1, Math.min(1, side * 5)) : 0;
            in.forward = Math.abs(side) > 0.18 && body.y > s.y() - 0.7 && body.gifts.way == Gifts.Way.CLING ? 0 : 1;
            in.jump = true;
            return false;
        }
        towards(s.x(), s.z());
        in.forward = 1;
        if (body.onGround && Math.abs(body.y - s.y()) < 0.7) {
            return flat(s) < 0.45;
        }
        in.jump = body.y < s.y() + 0.03;
        return false;
    }

    // ------------------------------------------------------------------ in water

    private boolean swims(Step s) {
        double d = flat(s);
        double up = s.y() - body.y;
        towards(s.x(), s.z());
        in.forward = d > 0.15 ? 1 : 0;
        in.sprint = hurries;
        Step then = at + 1 < route.steps().size() ? route.steps().get(at + 1) : null;
        if (then != null && then.way() == Way.SWIM && then.y() < s.y() - 0.5 || up < -1.2) {
            in.descend = body.submerged > 0.3f;
        } else if (up > -0.9 && body.submerged > 0.85f || then != null && then.way() == Way.WALK) {
            in.jump = true;
        }
        return d < 0.6 && Math.abs(up) < 1.4;
    }

    // ------------------------------------------------------------------ with things

    /** Along a rope that is there: up it, or down. */
    private boolean rides(Step s, double x) {
        double up = s.y() - body.y;
        double[] rope = body.gifts.climbs != null && body.gifts.climbs.at(body.x, body.y + 0.9, body.z, look) ? look : null;
        if (rope == null && !off) {
            // To where it hangs.
            Wayfinder.Line l = line;
            if (l == null) {
                return false;
            }
            towards(l.x(), l.z());
            in.forward = 0.8f;
            return false;
        }
        if (rope != null) {
            off = true;
            if (up > 0.3) {
                in.jump = true;
                if (body.y > s.y() - 0.4 || body.y + 0.9 > rope[2] - 0.3) {
                    towards(s.x(), s.z());
                    in.forward = 1;
                }
            } else if (up < -0.6) {
                in.descend = true;
            } else {
                towards(s.x(), s.z());
                in.forward = 1;
            }
            return body.onGround && Math.abs(up) < 0.8 && flat(s) < 0.6;
        }
        towards(s.x(), s.z());
        in.forward = 1;
        return body.onGround && Math.abs(up) < 1.2 && flat(s) < 0.6;
    }

    private final double[] look = new double[8];
    /** The rope nearest to where a step along one begins. */
    Wayfinder.Line line;

    /** They hang a rope of theirs there and go down it; their own they pull in from below. */
    private boolean lets(Step s, float dt) {
        if (hung == null) {
            towards(s.x(), s.z());
            hanging += dt;
            if (hanging < (s.way() == Way.TIE ? 2.4f : 0.9f)) {
                return false;
            }
            hung = hands.hang(s.way() == Way.TIE ? Kind.COIL : Kind.ENDLESS_ROPE, s.x(), fromY, s.z(), body.x, body.z);
            if (hung == null) {
                still = 99;
                return false;
            }
            hanging = 0;
            return false;
        }
        hanging += dt;
        double up = s.y() - body.y;
        if (!left && hanging < 0.5f) {
            return false;
        }
        left = true;
        if (body.onGround && up < -1.5) {
            towards(s.x(), s.z());
            in.forward = 0.7f;
            in.descend = flat(s) < 0.75;
            return false;
        }
        in.descend = !body.onGround;
        if (body.onGround) {
            if (s.way() == Way.OWN_ROPE) {
                hands.takes(hung);
            }
            return true;
        }
        return false;
    }

    /** They pour water that falls up, stand in it, and get off where the ledge is. */
    private boolean rises(Step s, float dt) {
        hanging += dt;
        if (hung == null) {
            if (hanging > 1) {
                hung = hands.pours(body.x, body.y, body.z);
                if (hung == null) {
                    still = 99;
                }
                hanging = 0;
            }
            return false;
        }
        double up = s.y() - body.y;
        if (up > 1.8 && !off) {
            // It carries them; they only stay in the middle of it.
            towards(hung.x, hung.z);
            in.forward = Math.hypot(hung.x - body.x, hung.z - body.z) > 0.3 ? 0.4f : 0;
            in.jump = body.onGround;
            return false;
        }
        off = true;
        towards(s.x(), s.z());
        if (!body.onGround && body.gifts.way == Gifts.Way.CLIMB) {
            // Out of it takes all they have.
            body.yaw -= 45;
            in.strafe = 1;
        }
        in.forward = 1;
        return body.onGround && Math.abs(up) < 1.5 && flat(s) < 1.2;
    }

    private boolean streams(Step s) {
        double gap = Math.hypot(s.x() - fromX, s.z() - fromZ);
        if (!off) {
            towards(s.x(), s.z());
            in.forward = 0.5f;
            if (spent > 0.6f) {
                off = hands.streams((float) ((s.x() - body.x) / gap), 0, (float) ((s.z() - body.z) / gap), gap);
                if (!off) {
                    still = 99;
                }
            }
            return false;
        }
        if (body.gifts.streaming) {
            return false;
        }
        towards(s.x(), s.z());
        in.forward = 0.6f;
        return body.onGround && flat(s) < 0.7;
    }

    private static double sq(double d) {
        return d * d;
    }
}
