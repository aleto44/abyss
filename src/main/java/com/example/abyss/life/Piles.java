package com.example.abyss.life;

import com.example.abyss.life.Look.Held;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * What the town's piles really hold once somebody has upset them. As long as everybody does what their day says, how much lies in a
 * {@link Stock} is a matter of the time and nothing is kept here. When something is taken that nobody was to take, or whoever should
 * bring it doesn't come, the piles concerned are counted by hand from then on: every time somebody would put something down or pick
 * something up it is looked at whether they are there and have it. Who finds nothing goes on with empty hands, so what is missing
 * goes missing further on too. Whatever comes out as it should be again is let go.
 */
final class Piles {

    /**
     * Something somebody does with their hands, over and over.
     *
     * @param phase when they do it, in seconds, and {@code every} how many seconds again
     * @param at    the piles it is done at
     */
    record Act(int who, double phase, double every, Stock.Hand hand, List<Stock> at) {

        Act(int who, double phase, double every, Stock.Hand hand) {
            this(who, phase, every, hand, new ArrayList<>(1));
        }

        /** The first time after another. */
        double after(double t) {
            return phase + (Math.floor((t - phase) / every) + 1) * every;
        }
    }

    private record Next(Act act, double time) {
    }

    /** Seconds until one more has been sent for from somewhere where a pile is short, or one too many has been taken off. */
    private static final double SENT_FOR = 90;
    /** Longer than this isn't followed step by step. */
    private static final double LONG = 7200;

    private final List<Person> people;
    private final List<Act> acts;
    private final List<Stock> stocks = new ArrayList<>();
    /** What is due when; null while nothing is upset. */
    private PriorityQueue<Next> next;
    private double now = Double.NaN;
    private double sent;

    Piles(List<Person> people, List<Act> acts, List<Mover> movers) {
        this.people = people;
        this.acts = acts;
        for (Mover m : movers) {
            if (m instanceof Stock s) {
                stocks.add(s);
            }
        }
    }

    List<Stock> all() {
        return stocks;
    }

    boolean upset() {
        return next != null;
    }

    /** From now on what everybody does is looked at. */
    void upset(double t) {
        if (next == null) {
            next = new PriorityQueue<>(Math.max(1, acts.size()), (a, b) -> Double.compare(a.time, b.time));
            for (Act a : acts) {
                next.add(new Next(a, a.after(t)));
            }
            now = t;
            sent = t + SENT_FOR;
        }
    }

    /** A time as it is in the town's day. */
    static double hour(double t) {
        double h = t % Clock.DAY;
        return h < 0 ? h + Clock.DAY : h;
    }

    /** Takes so many parts of one from a pile, whoever does it. False if there aren't as many. */
    boolean take(Stock s, int parts, double t) {
        int n = s.live >= 0 ? s.live : s.planned(hour(t));
        if (n < parts) {
            return false;
        }
        upset(t);
        s.live = n - parts;
        return true;
    }

    /** Puts one there. False if there is no room. */
    boolean put(Stock s, double t) {
        int n = s.live >= 0 ? s.live : s.planned(hour(t));
        if (n + s.parts() > s.most * s.parts()) {
            return false;
        }
        upset(t);
        s.live = n + s.parts();
        return true;
    }

    void tick(double t) {
        if (next == null) {
            return;
        }
        if (Double.isNaN(now) || t - now > LONG || t < now - 1) {
            now = t;
            next = null;
            upset(t);
        }
        now = t;
        while (next.peek() != null && next.peek().time <= t) {
            Next n = next.poll();
            act(n.act, n.time);
            next.add(new Next(n.act, n.act.after(n.time + 1e-6)));
        }
        if (t >= sent) {
            sent = t + SENT_FOR;
            boolean still = false;
            for (Stock s : stocks) {
                if (s.live >= 0) {
                    int plan = s.planned(hour(t));
                    s.live = s.live < plan ? Math.min(plan, s.live + s.parts()) : Math.max(plan, s.live - s.parts());
                    s.live = s.live == plan ? -1 : s.live;
                    still |= s.live >= 0;
                }
            }
            for (Person p : people) {
                still |= p.lacks != null || p.off();
            }
            if (!still) {
                next = null;
            }
        }
    }

    /** Whether something is made into another, or carried and used up: tools stay in the hand whatever happens. */
    static boolean goods(Held h) {
        return h != null && switch (h) {
            case CRATE, CHEST, CASE, SACK, FLOUR, KEG, BOARDS, LOG, STONE, BARS, CLOTH, HIDE, SHEAF, GAME, BASKET, LOAF, CATCH, MEAT, TRAY, PACK, COIL, FISH, FIND -> true;
            default -> false;
        };
    }

    private void act(Act a, double t) {
        Person p = people.get(a.who);
        Stock.Hand h = a.hand;
        if (p.off()) {
            for (Stock s : a.at) {
                other(s, -s.change(h), t); // nobody came
            }
            return;
        }
        boolean empty = h.from() != null && h.from() == p.lacks;
        p.lacks = null;
        boolean took = false;
        for (Stock s : a.at) {
            int change = s.change(h);
            if (change > 0) {
                if (empty) {
                    other(s, -change, t);
                } else if (s.live >= 0) {
                    s.live = Math.min(s.most * s.parts(), s.live + change);
                }
            } else {
                took = true;
                if (s.live >= 0) {
                    if (s.live + change < 0) {
                        p.lacks = h.to();
                    } else {
                        s.live += change;
                    }
                }
            }
            if (s.live >= 0 && s.live == s.planned(hour(t + 1e-4))) {
                s.live = -1;
            }
        }
        if (!took && goods(h.to()) && (empty || p.idle && h.from() != null)) {
            p.lacks = h.to(); // made out of what they haven't got
        }
        p.idle = empty && !goods(h.to()) || p.idle && !goods(h.from()) && !goods(h.to());
    }

    /** It comes out so many parts other than planned. */
    private void other(Stock s, int by, double t) {
        int n = s.live >= 0 ? s.live : s.planned(hour(t + 1e-4)) + by;
        s.live = Math.clamp(n, 0, s.most * s.parts());
    }

    // ------------------------------------------------------------------ keeping

    void write(DataOutput out) throws IOException {
        out.writeDouble(next == null ? Double.NaN : now);
        List<Stock> live = stocks.stream().filter(s -> s.live >= 0).toList();
        out.writeInt(live.size());
        for (Stock s : live) {
            out.writeLong(s.key());
            out.writeInt(s.live);
        }
    }

    void read(DataInput in) throws IOException {
        double t = in.readDouble();
        Map<Long, Integer> live = new HashMap<>();
        for (int n = in.readInt(); n > 0; n--) {
            live.put(in.readLong(), in.readInt());
        }
        if (Double.isNaN(t)) {
            return;
        }
        upset(t);
        for (Stock s : stocks) {
            s.live = live.getOrDefault(s.key(), -1);
        }
    }
}
