package com.example.abyss.life;

import com.example.abyss.build.Cubes;
import com.example.abyss.build.Overgrowth;
import com.example.abyss.build.Work;
import com.example.abyss.build.Works;
import com.example.abyss.sound.Sound;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The doors players have built, as people of the town use them: whoever is on their way through one opens it, and it falls to behind them if it was
 * shut before. One that is grown over, or that somebody stands against, keeps them out. Hatches and shutters are nothing to walk through.
 * The town's own are {@link Doors}.
 */
public final class Gates {

    /** How far ahead on their way they reach for one, in blocks, and how near they come to one that doesn't open. */
    static final double REACH = 2;
    private static final double STOPS = 0.45;
    /** Seconds until it falls to behind them, and until they try again when it is shut on them. */
    private static final float FALLS_TO = 0.9f;
    private static final float AGAIN = 0.8f;

    /** One that somebody of the town opened. */
    private static final class Used {
        double x;
        double z;
        /** How far from its middle one is still in its way. */
        double wide;
        float idle;
        /** It was shut on them: seconds before they try again. */
        float wait;
        boolean shutOnThem;
    }

    private final Works works;
    private final Overgrowth growth;
    private final Doors.Ear ear;
    private final Map<Work, Used> used = new LinkedHashMap<>();

    public Gates(Works works, Overgrowth growth, Doors.Ear ear) {
        this.works = works;
        this.growth = growth;
        this.ear = ear;
    }

    /** Whether there are any about a place. */
    boolean near(double x, double z) {
        for (Work w : works.doors()) {
            if (Math.abs(w.ax - x) < 16 && Math.abs(w.az - z) < 16) {
                return true;
            }
        }
        return false;
    }

    /** Whether a quarter cube is nothing in anybody's way, for it is part of a door they can open; {@code shut} for only while it isn't open. */
    boolean gives(int qx, int qy, int qz, boolean shut) {
        if (works.doors().isEmpty()) {
            return false;
        }
        Work w = works.of(Cubes.key(qx, qy, qz));
        if (w != null && w.sort == Work.Sort.GROWTH) {
            w = works.byId(w.in());
        }
        return w != null && w.sort == Work.Sort.DOOR && w.upright() && !(shut && w.ajar() == 1) && !growth.holds(w);
    }

    private Work at(double x, double y, double z) {
        Work w = works.doorway(x, y + 1, z);
        return w == null || growth.holds(w) ? null : w;
    }

    /**
     * Somebody who stands at (x, y, z) is about to be at another place, so far on: a door there is opened.
     *
     * @return whether it is right before them and not open yet
     */
    boolean ahead(double x, double y, double z, double toX, double toY, double toZ, double far) {
        Work w = at(toX, toY, toZ);
        if (w == null) {
            return false;
        }
        Used u = used.get(w);
        if (!w.open() && (u == null || !u.shutOnThem)) {
            if (u == null) {
                used.put(w, u = middle(w));
            }
            turn(w);
        }
        if (u != null) {
            u.idle = 0;
        }
        return far < STOPS && w.ajar() < 0.7f && at(x, y, z) != w;
    }

    private void turn(Work w) {
        ear.heard(w.open() ? Sound.DOOR_SHUTS : Sound.DOOR_OPENS, w.ax, w.ay, w.az, 1);
        works.swing(w);
    }

    private static Used middle(Work w) {
        Used u = new Used();
        Cubes c = w.hole();
        double most = 0;
        for (int i = 0; i < c.size(); i++) {
            double x = (Cubes.x(c.at(i)) + 0.5) / 4;
            double z = (Cubes.z(c.at(i)) + 0.5) / 4;
            u.x += x / c.size();
            u.z += z / c.size();
        }
        for (int i = 0; i < c.size(); i++) {
            most = Math.max(most, Math.hypot((Cubes.x(c.at(i)) + 0.5) / 4 - u.x, (Cubes.z(c.at(i)) + 0.5) / 4 - u.z));
        }
        u.wide = most + 0.45;
        return u;
    }

    /** One tick: those they opened fall to behind them. */
    void tick(List<Person> people, List<Visitor> visitors, float dt) {
        for (Iterator<Map.Entry<Work, Used>> i = used.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<Work, Used> e = i.next();
            Work w = e.getKey();
            Used u = e.getValue();
            if (works.byId(w.id()) != w) {
                i.remove(); // it is gone
            } else if (u.shutOnThem) {
                u.wait -= dt;
                if (w.open() || u.wait <= 0) {
                    i.remove(); // whoever has it open now didn't get it so from them
                }
            } else if (!w.open()) {
                u.shutOnThem = true;
                u.wait = AGAIN;
            } else {
                u.idle += dt;
                boolean clear = u.idle > FALLS_TO;
                for (int k = 0; k < people.size() && clear; k++) {
                    Person p = people.get(k);
                    clear = Math.abs(p.y - w.ay) > 4 || Math.hypot(p.x - u.x, p.z - u.z) > u.wide;
                }
                for (int k = 0; k < visitors.size() && clear; k++) {
                    Visitor v = visitors.get(k);
                    clear = Math.abs(v.y() - w.ay) > 4 || Math.hypot(v.x() - u.x, v.z() - u.z) > u.wide;
                }
                if (clear) {
                    turn(w);
                    i.remove();
                }
            }
        }
    }
}
