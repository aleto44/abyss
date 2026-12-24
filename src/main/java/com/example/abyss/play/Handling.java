package com.example.abyss.play;

import com.example.abyss.build.Work;
import com.example.abyss.entity.Gifts;
import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.sound.Matter;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * What a player's things make heard: taken up, put away, let fall, counted out, at work. It only watches what they have and what lies there,
 * tick by tick, and tells what must have made a noise, so nothing that moves a thing about has to say so.
 */
final class Handling {

    /** What comes down slower than this makes no noise, in blocks a second; at the second it is as loud as it gets. */
    private static final float LANDS = 1.2f;
    private static final float LANDS_HARD = 12;
    /** Something laid down by hand, of how loud it is let fall. */
    private static final float LAID = 0.25f;
    /** What carries further than this frightens the animals near by, from a third as far: as with all that a player makes heard. */
    private static final float FRIGHTENS = 20;

    /** How many of each kind they have: anywhere, in the bag, and on the hooks. */
    private static final class Has {
        final int[] all = new int[Kind.values().length];
        final int[] bag = new int[all.length];
        final int[] hooks = new int[all.length];
        int worn;
        Kind hand;
        int coins;
        int grown;
    }

    private final Play play;
    private final Random random = new Random(5);
    private Has was;
    private Spread open;
    private boolean read;
    private int page;
    private boolean quiet;
    private boolean mist;
    private float doored;
    private Gifts.Way way = Gifts.Way.FOOT;
    private List<Device> stood = List.of();
    /** What is in the air, and whether it is under water. */
    private final Map<Loose, Boolean> flying = new IdentityHashMap<>();
    /** What has come to lie there since the last tick without being thrown. */
    private final List<Loose> laid = new ArrayList<>();
    private double clock;
    private double clung = -9;

    Handling(Play play) {
        this.play = play;
    }

    void tick(float dt) {
        clock += dt;
        Has now = has();
        falls();
        if (was != null && !play.down() && !play.body.away()) {
            boolean sets = devices();
            things(now, sets);
            opens();
            gifts(now);
        }
        was = now;
        open = play.spread;
        read = play.reading.open;
        page = play.reading.turned;
        quiet = play.quiet.on;
        mist = play.mist.on;
        doored = play.doored;
        way = play.player.gifts.way;
        if (stood.size() != play.devices.size() || !stood.equals(play.devices)) {
            stood = List.copyOf(play.devices);
        }
    }

    private Has has() {
        Has h = new Has();
        for (Item i : play.own.all()) {
            h.all[i.kind().ordinal()] += i.count();
        }
        for (Item i : play.own.bag.items()) {
            h.bag[i.kind().ordinal()] += i.count();
        }
        for (Item i : play.own.hooks) {
            h.hooks[i.kind().ordinal()] += i.count();
        }
        for (Kind.Part p : Kind.Part.values()) {
            Item i = play.own.clothed(p);
            if (i != null) {
                h.all[i.kind().ordinal()] += i.count();
                h.worn = h.worn * 1000 + i.kind().ordinal() + 1;
            } else {
                h.worn *= 1000;
            }
        }
        h.hand = play.own.hand == null ? null : play.own.hand.kind();
        h.coins = h.all[Kind.COINS.ordinal()];
        h.grown = play.own.worn().size();
        return h;
    }

    // ------------------------------------------------------------------ what they have

    private void things(Has now, boolean sets) {
        boolean shop = open != null && open.of == Spread.Of.SHOP;
        double x = front(0.45, true);
        double y = play.player.y + 1.05;
        double z = front(0.45, false);
        boolean rustles = false;
        boolean hooks = false;
        Kind got = null;
        Kind gone = null;
        for (Kind k : Kind.values()) {
            int i = k.ordinal();
            if (k == Kind.COINS) {
                continue;
            }
            // The biggest of it is heard, when several change hands at once.
            got = now.all[i] > was.all[i] && (got == null || k.slots() > got.slots()) ? k : got;
            gone = now.all[i] < was.all[i] && (gone == null || k.slots() > gone.slots()) ? k : gone;
            rustles |= now.bag[i] != was.bag[i];
            hooks |= now.hooks[i] > was.hooks[i];
        }
        int coins = now.coins - was.coins;
        if (shop) {
            // One sound to a deal: whoever buys ten things hears it ten times.
            if (coins != 0) {
                say(Sound.COINS, front(0.9, true), y, front(0.9, false), 1, 1);
            } else if (gone != null || got != null) {
                Kind k = gone != null ? gone : got;
                say(Matter.of(k).drop, front(0.9, true), y, front(0.9, false), LAID, Matter.pitch(k));
            }
            return;
        }
        if (coins != 0) {
            say(Sound.COINS, x, y, z, 1, 1);
        }
        if (now.worn != was.worn) {
            say(Sound.WEAR, x, y, z, 1, vary());
        } else if (got != null) {
            say(Matter.of(got).take, x, y, z, 1, Matter.pitch(got) * vary());
        } else if (gone == null && now.hand != was.hand && now.hand != null) {
            say(Matter.of(now.hand).take, x, y, z, 0.7f, Matter.pitch(now.hand) * vary());
        }
        Loose down = gone == null ? null : laid(gone);
        if (gone != null && !sets) {
            if (down != null) {
                lays(gone, down.x, down.y, down.z, LAID);
            } else if (play.spread != null && play.spread.of != Spread.Of.OWN) {
                lays(gone, front(0.9, true), y - 0.4, front(0.9, false), LAID); // into what is open
            } else if (gone == Kind.STUMP_FEATHER || gone.sort == Kind.Sort.GOODS && !falls(gone)) {
                say(Sound.BAG_RUSTLES, x, y - 0.6, z, 1, 0.9f); // tied on, or into the pouch
                if (gone.sort == Kind.Sort.GOODS) {
                    say(Matter.of(gone).take, x, y - 0.6, z, 0.6f, Matter.pitch(gone) * vary());
                }
            } else if (gone == Kind.PALE_SKIN) {
                say(Sound.TAKE_SOFT, x, y, z, 1, 0.8f);
            }
        }
        if (hooks) {
            say(Sound.HOOK_ON, x, y - 0.3, z, 1, vary());
        } else if (rustles) {
            say(Sound.BAG_RUSTLES, x, y - 0.1, z, 1, vary());
        }
    }

    /** Whether one of a kind has just left their hands through the air. */
    private boolean falls(Kind k) {
        return flying.keySet().stream().anyMatch(l -> l.item.kind() == k);
    }

    /** The one of a kind that they have just laid down, not let fall, or null. */
    private Loose laid(Kind k) {
        for (Loose l : laid) {
            if (l.item.kind() == k && Math.hypot(l.x - play.player.x, l.z - play.player.z) < 6) {
                return l;
            }
        }
        return null;
    }

    private void lays(Kind k, double x, double y, double z, float loud) {
        say(Matter.of(k).drop, x, y, z, loud, Matter.pitch(k) * vary());
        if (Matter.heavy(k)) {
            say(Sound.HEAVY_LANDS, x, y, z, loud, Matter.pitch(k));
        }
    }

    // ------------------------------------------------------------------ what lies there

    /** What was let go of comes down, or goes into water. */
    private void falls() {
        laid.clear();
        for (Loose l : play.lying.all()) {
            if (l.rests() && !flying.containsKey(l)) {
                continue;
            }
            Boolean before = flying.get(l);
            if (before == null && l.vx == 0 && l.vz == 0 && l.vy > -LANDS) {
                laid.add(l);
            }
            int in = play.world.getBlock((int) Math.floor(l.x), (int) Math.floor(l.y + 0.05), (int) Math.floor(l.z));
            boolean wet = VoxelType.isWater(in) || in == VoxelType.BRINE.id();
            float fast = Math.max(l.lastImpactSpeed, -l.vy);
            if (before != null && wet && !before && fast > LANDS) {
                say(Sound.PLOP, l.x, l.y, l.z, Math.min(1, 0.3f + fast / LANDS_HARD), Matter.pitch(l.item.kind()));
            }
            // One that skips tells of that itself.
            if (l.onGround && l.lastImpactSpeed > LANDS && !wet && l.item.kind() != Kind.SKIPSTONE) {
                float loud = Math.min(1, l.lastImpactSpeed / LANDS_HARD);
                if (l.item.kind() == Kind.COINS) {
                    say(Sound.COINS, l.x, l.y, l.z, loud, vary());
                } else {
                    lays(l.item.kind(), l.x, l.y, l.z, loud);
                }
            }
            l.lastImpactSpeed = 0;
            flying.put(l, wet);
        }
        if (!flying.isEmpty()) {
            List<Loose> there = play.lying.all();
            flying.keySet().removeIf(l -> l.rests() || there.stream().noneMatch(o -> o == l));
        }
    }

    /** What they have set up. Whether they did just now. */
    private boolean devices() {
        boolean sets = false;
        for (Device d : play.devices) {
            if (stood.stream().anyMatch(o -> o == d)) {
                continue;
            }
            sets = true;
            Kind k = d.kind();
            switch (k) {
                case ENDLESS_ROPE, COIL -> say(Sound.ROPE_RUNS, d.x, d.y, d.z, 1, vary());
                case PEG -> say(Sound.PEG_DRIVEN, d.x, d.y, d.z, 1, vary());
                case NAIL -> say(Sound.NAIL_HOLDS, d.x, d.y, d.z, 1, 1);
                case UPWARD_BUCKET -> say(Sound.BUCKET_POURED, d.x, d.y, d.z, 1, vary());
                case POWDER -> {
                    lays(k, d.x, d.y, d.z, LAID);
                    say(Sound.KINDLE, d.x, d.y + 0.5, d.z, 1, 1.2f);
                }
                default -> lays(k, d.x, d.y, d.z, 0.4f);
            }
        }
        return sets;
    }

    // ------------------------------------------------------------------ what is open, and what they can do

    private void opens() {
        double x = front(0.5, true);
        double y = play.player.y + 0.9;
        double z = front(0.5, false);
        if (play.spread != open) {
            if (open != null && bag(open.of) || play.spread != null && bag(play.spread.of)) {
                say(Sound.BAG_OPENS, x, y, z, 1, play.spread == null ? 1.15f : 0.95f);
            }
            if (open != null && lid(open.of) || play.spread != null && lid(play.spread.of)) {
                say(Sound.LID, front(0.9, true), y - 0.4, front(0.9, false), 1, play.spread == null ? 1.1f : 0.95f);
            }
        }
        if (play.reading.open != read) {
            say(Sound.PAGE, x, y + 0.2, z, 1, read ? 0.75f : 0.8f);
        } else if (read && play.reading.turned != page) {
            say(Sound.PAGE, x, y + 0.2, z, 1, vary());
        }
    }

    private static boolean bag(Spread.Of of) {
        return of == Spread.Of.OWN || of == Spread.Of.FALLEN || of == Spread.Of.PERSON;
    }

    private static boolean lid(Spread.Of of) {
        return of == Spread.Of.HOLDER || of == Spread.Of.CHEST || of == Spread.Of.LEFT;
    }

    private void gifts(Has now) {
        double x = play.player.x;
        double y = play.player.y + 1.1;
        double z = play.player.z;
        if (now.grown > was.grown) {
            say(Sound.GROWS_IN, x, y, z, 1, 1);
        }
        if (play.quiet.on != quiet) {
            say(quiet ? Sound.QUIET_SHUTS : Sound.QUIET_OPENS, x, y, z, 1, 1);
        }
        if (play.mist.on && !mist) {
            say(Sound.MIST_GATHERS, x, y, z, 1, 1);
        }
        if (play.doored > doored && doored == 0 && Math.abs(play.player.prevX - x) + Math.abs(play.player.prevZ - z) < 0.01 && play.doored < 0.9f) {
            say(Sound.DOOR_THROUGH, x, y, z, 1, 1);
        }
        Gifts.Way to = play.player.gifts.way;
        if (to != way) {
            if (to == Gifts.Way.STREAM) {
                say(Sound.SWARMS, x, y, z, 1, 1);
            } else if (to == Gifts.Way.GLIDE) {
                say(Sound.MEMBRANE_FILLS, x, y + 0.5, z, 1, vary());
            } else if (to == Gifts.Way.CLING && play.player.gifts.grip > 0 && clock - clung > 0.4) {
                clung = clock;
                say(Sound.SUCKERS, x, y, z, 1, vary());
            }
        }
    }

    /** A door that was built is opened, or closed. */
    void door(Work w) {
        say(Sound.LID, w.ax, w.ay + 1, w.az, 1, w.open() ? 0.75f : 0.82f);
    }

    /** Something was built, or has come down. */
    void built(Work w, boolean fell) {
        if (fell) {
            say(Sound.TIMBER_LANDS, w.ax, w.ay, w.az, 1, 0.85f);
        } else {
            say(w.sort == Work.Sort.STONES ? Sound.PLACE_STONE : w.sort == Work.Sort.WOVEN ? Sound.PLACE_LEAVES : Sound.PLACE_WOOD, (w.ax + w.bx) / 2, (w.ay + w.by) / 2, (w.az + w.bz) / 2, 1, vary());
        }
    }

    /** What goes on where they set it up: a fuse, water that rises, a crank. */
    void goesOn(Play.GoesOn to) {
        for (int i = 0; i < play.devices.size(); i++) {
            Device d = play.devices.get(i);
            if (d.kind() == Kind.POWDER) {
                to.goes(Sound.FUSE, 9000 + i, d.x, d.y + 0.6, d.z);
            } else if (d.kind() == Kind.UPWARD_BUCKET) {
                to.goes(Sound.WATER_RISES, 9000, d.x, Math.clamp(play.player.y + 1, d.y, Math.max(d.y, d.extent)), d.z);
            }
        }
        for (Work w : play.works.all()) {
            if (w.sort == Work.Sort.LIFT && play.works.moves(w)) {
                to.goes(Sound.WINDLASS, 9000 + w.id(), w.ax, w.by, w.az);
            }
        }
    }

    // ------------------------------------------------------------------ saying so

    /** So far before them, along one of the two level ways. */
    private double front(double far, boolean x) {
        double a = Math.toRadians(play.player.yaw);
        return x ? play.player.x + Math.cos(a) * far : play.player.z + Math.sin(a) * far;
    }

    private float vary() {
        return 0.94f + 0.12f * random.nextFloat();
    }

    private void say(Sound s, double x, double y, double z, float loud, float pitch) {
        play.heard(s, x, y, z, loud, pitch);
        double carries = s.carries(loud);
        if (carries > FRIGHTENS && !play.quiet.on) {
            play.startles(x, y, z, carries * 0.35);
        }
    }
}
