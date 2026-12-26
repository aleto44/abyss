package com.example.abyss.play;

import com.example.abyss.art.Grapnel;
import com.example.abyss.entity.Gifts;
import com.example.abyss.item.Device;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Effort;
import com.example.abyss.sound.Sound;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The player's grapnel ({@link Grapnel}). The right button swings it for as long as it is held and lets it fly when it is let go; with it out there and the hand empty, the same
 * button hauls on the rope, and the left one has it back, whatever it is caught on. So does taking something else in hand. Once it holds it hangs there like any other rope ({@link Device}), for everybody, and whoever stands by it can pull at it, shake it off, or trust it.
 */
public final class Grapnels {

    /** What is kept in the thing itself while it holds: nobody knows how well, and it doesn't; or it has been tried. */
    private static final int POOR = 2, TRIED = 3;
    /** How long a poor hold bears somebody, at the least, and how much longer the best of them. */
    private static final double BEARS = 1.1, LONGER = 2.2;

    private final Play play;
    private Grapnel out;
    /** The last one that was hung somewhere: for a moment its rope still falls into place. */
    private Grapnel settling;
    private final Map<Device, Double> strains = new WeakHashMap<>();
    private Device tries;
    private double creaked;
    /** What has been said of the hold it has: that it has caught, and that it holds. */
    private boolean caught;
    private boolean proven;
    /** How fast they were before they had hold of a rope. */
    private float cameX;
    private float cameZ;
    private final float[] sling = new float[3];

    Grapnels(Play play) {
        this.play = play;
    }

    /** Whether one of theirs is out there, at the other end of the rope in their hand. */
    public boolean out() {
        return out != null && !out.twirls();
    }

    /** How fast it goes round beside them, 0 to 1. */
    public float charge() {
        return out == null ? 0 : out.charge();
    }

    boolean twirls() {
        return out != null && out.twirls();
    }

    /** Whether the rope of one that hangs there still falls into place, and isn't to be seen hanging yet. */
    boolean settles(Device d) {
        return settling != null && settling.settles(d.x, d.z);
    }

    boolean flies() {
        return out != null && out.flies();
    }

    /** The right button. Whether that was all it did. */
    boolean use(Item i, boolean is, boolean just) {
        if (i != null) {
            if (i.kind() != Kind.GRAPNEL) {
                return false;
            }
            if (just && out == null) {
                if (play.own.injuries.arms(Injuries.State.BROKEN) > 1) {
                    play.say("Not with these arms.");
                } else {
                    out = play.arts.art.add(new Grapnel(play.arts.ground, play.arts.ground.me, i, Play.ropeLong(i)));
                }
            } else if (!is && twirls()) {
                out.lets();
            }
            if (twirls()) {
                play.player.faceAim(0.4f);
            }
            return true;
        }
        if (out != null) {
            out.pulls(is && !out.twirls());
            if (is) {
                play.player.faceAim(0.2f);
            }
            return is;
        }
        tries = is ? by() : null;
        return tries != null;
    }

    /** The left button: it comes back to them, from wherever it is. Whether there was one to come. */
    boolean calls() {
        if (play.own.hand != null) {
            return false;
        }
        if (out()) {
            out.comesBack();
            return true;
        }
        Device d = by();
        if (out != null || d == null || play.blade.faces()) {
            return false;
        }
        shakes(d);
        return true;
    }

    private final float[] line = new float[3];

    /** The way its rope goes, one long, from a hand that has it besides something else in the other; or null. */
    public float[] lines() {
        if (!out() || play.own.hand == null || play.own.injuries.arms(Injuries.State.BROKEN) > 0) {
            return null;
        }
        double[] w = out.way();
        for (int i = 0; i < 3; i++) {
            line[i] = (float) w[i];
        }
        return line;
    }

    /** Whether its claws are in something, and its rope in their hands. */
    public boolean lodged() {
        return out != null && out.lodged();
    }

    /** The way up its rope, one long, from somebody who hangs on it; or null. */
    public float[] sling() {
        Gifts g = play.player.gifts;
        if (!lodged() || g.way != Gifts.Way.SWING || !g.tied) {
            return null;
        }
        double dx = g.lineX - play.player.x;
        double dy = g.lineY - play.player.y - 1.55;
        double dz = g.lineZ - play.player.z;
        double n = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz));
        sling[0] = (float) (dx / n);
        sling[1] = (float) (dy / n);
        sling[2] = (float) (dz / n);
        return sling;
    }

    /** What its rope does to them, from the next moment on. */
    private void swings(float dt) {
        Gifts g = play.player.gifts;
        boolean mine = lodged() && !play.grown.spun() && play.own.hand == null;
        if (!mine) {
            if (g.tied) {
                g.tied = g.line = false;
            }
            return;
        }
        if (g.tied && g.line) {
            out.hangs(g.lineLong, dt);
            if (!out.lodged()) {
                g.tied = g.line = false;
                return;
            }
        } else {
            out.stands();
        }
        double[] from = out.from();
        g.tied = true;
        g.lineX = from[0];
        g.lineY = from[1];
        g.lineZ = from[2];
        g.lineMost = out.most();
        if (!g.line) {
            g.lineLong = out.free();
        } else if (out.changed()) {
            g.lineLong = out.free(); // it goes round something, or no longer does
        }
        Grapnel.Hold h = out.hold();
        double n = Math.max(0.01, Math.hypot(h.x() - h.downX(), h.z() - h.downZ()));
        g.tiedX = (float) ((h.x() - h.downX()) / n);
        g.tiedZ = (float) ((h.z() - h.downZ()) / n);
    }

    /** They have got hold of one that hangs there free of any wall: they are on it as if they had thrown it, and swing. */
    private void grabs() {
        var p = play.player;
        if (p.gifts.way != Gifts.Way.CLIMB) {
            cameX = p.vx;
            cameZ = p.vz;
            return;
        }
        if (out != null || play.grown.spun() || play.own.injuries.arms(Injuries.State.BROKEN) > 0) {
            return;
        }
        for (Device d : play.devices) {
            if (d.kind() == Kind.GRAPNEL && Math.abs(p.x - d.x) < 0.9 && Math.abs(p.z - d.z) < 0.9 && p.y > d.extent - 1.5 && p.y < d.y - 2.2
                    && !com.example.abyss.entity.Body.overlapsSolid(play.world, p.x - 0.8, p.y + 0.1, p.z - 0.8, p.x + 0.8, p.y + 1.8, p.z + 0.8)) {
                if (play.own.hand != null && !play.own.hold(null)) {
                    return;
                }
                play.devices.remove(d);
                double[] c = claws(d);
                out = play.arts.art.add(Grapnel.hung(play.arts.ground, play.arts.ground.me, plain(d.item), Play.ropeLong(d.item), c[0], d.y, c[2], d.x, d.z, d.item.marks() != POOR, d.item.marks() == TRIED));
                caught = true;
                proven = d.item.marks() == TRIED;
                double[] from = out.from();
                Gifts g = p.gifts;
                g.tied = g.line = true;
                g.lineX = from[0];
                g.lineY = from[1];
                g.lineZ = from[2];
                g.lineLong = Math.sqrt((from[0] - p.x) * (from[0] - p.x) + (from[1] - p.y - 1.55) * (from[1] - p.y - 1.55) + (from[2] - p.z) * (from[2] - p.z));
                p.vx = cameX;
                p.vz = cameZ;
                play.relay();
                return;
            }
        }
    }

    /** They let go of the rope. Whether they had one. */
    boolean drops() {
        if (play.own.hand != null || !out()) {
            return false;
        }
        if (out.lodged()) {
            hangs(out.hold(), out.proven()); // it is there for whoever comes by
            return true;
        }
        out.letGo();
        out = null;
        play.say("You let the rope go.");
        return true;
    }

    /** One that hangs within their reach, and they are under it. */
    private Device by() {
        var p = play.player;
        for (Device d : play.devices) {
            if (d.kind() == Kind.GRAPNEL && Math.hypot(d.x - p.x, d.z - p.z) < 1.5 && p.y < d.y - 1.5 && p.y + 2 > d.extent && p.gifts.way != Gifts.Way.CLIMB) {
                return d;
            }
        }
        return null;
    }

    /** Where the claws of one that hangs somewhere are. */
    public static double[] claws(Device d) {
        return new double[]{d.x - Math.cos(d.yaw) * d.since, d.y, d.z - Math.sin(d.yaw) * d.since};
    }

    /** Whether what its claws are in is still there. */
    boolean holds(Device d) {
        double[] c = claws(d);
        for (int k = 0; k < 27; k++) {
            if (play.bears(c[0] + (k % 3 - 1) * 0.22, c[1] - 0.05 - k / 9 * 0.12, c[2] + (k / 3 % 3 - 1) * 0.22)) {
                return true;
            }
        }
        return false;
    }

    /** From below they send a wave up the rope, and it comes off and down to them. */
    void shakes(Device d) {
        if (play.own.hand != null && !play.own.hold(null) || out != null) {
            play.say("You need your hands free.");
            return;
        }
        play.devices.remove(d);
        double[] c = claws(d);
        out = play.arts.art.add(Grapnel.loose(play.arts.ground, play.arts.ground.me, plain(d.item), Play.ropeLong(d.item), d.x, c[1], d.z, Math.cos(d.yaw) * 0.7, Math.sin(d.yaw) * 0.7));
        play.arts.effort.begins(Effort.Does.LOBS);
        play.heard(Sound.CLANK, c[0], c[1], c[2], 0.6f, 1.2f);
        play.heard(Sound.SWISH, play.player.x, play.player.y + 1.4, play.player.z, 0.4f, 1.2f);
        play.relay();
    }

    static Item plain(Item i) {
        return i.keeping(0);
    }

    void tick(float dt) {
        if (out != null) {
            if (play.down() || play.isOpen()) {
                out.pulls(false);
            }
            if (out.threw()) {
                play.own.hand = null;
                play.body.spends(Numbers.HEAVY_BREATH);
                play.arts.effort.begins(Effort.Does.LOBS);
                play.relay();
            } else if (out.twirls() && (play.own.hand == null || play.own.hand.kind() != Kind.GRAPNEL || play.isOpen())) {
                out.letGo();
                out = null;
            }
        }
        if (out() && play.own.hand != null) {
            out.comesBack(); // nobody hauls on a rope with something else in hand
        }
        if (out != null) {
            if (out.slipped()) {
                play.say("It tears loose.");
            }
            if (!out.lodged()) {
                caught = proven = false;
            } else if (out.proven() && !proven) {
                caught = proven = true;
                play.say("It holds.");
            } else if (!caught && out.holds() != null) {
                caught = true;
                play.say("It has caught on something.");
            }
            if (out.home() || !play.arts.art.all().contains(out)) {
                out = null;
            }
        }
        grabs();
        swings(dt);
        tests(dt);
        weighs(dt);
    }

    /** They leave it where it holds, or seems to: from now on it hangs there by itself. */
    private void hangs(Grapnel.Hold h, boolean proven) {
        double back = Math.hypot(h.downX() - h.x(), h.downZ() - h.z());
        Item i = out.out().getFirst().keeping(proven ? TRIED : h.firm() ? 0 : POOR);
        // The end they held falls from there.
        double end = Math.min(h.y() - 2, Math.max(Math.floor(play.player.y + 1), Math.ceil(h.y() - Play.ropeLong(i) + back)));
        play.devices.add(new Device(i, h.downX(), h.y(), h.downZ(), (float) Math.atan2(h.downZ() - h.z(), h.downX() - h.x()), back, end));
        out.done();
        settling = out;
        out = null;
        play.player.gifts.tied = play.player.gifts.line = false;
        play.say("You let the rope go, and it hangs there.");
        play.relay();
    }

    /** They pull at one that hangs there, with all they weigh. */
    private void tests(float dt) {
        if (tries == null) {
            return;
        }
        Device d = tries;
        if (!play.devices.contains(d) || by() != d || play.own.hand != null || play.down() || play.isOpen()) {
            tries = null;
            return;
        }
        double[] hand = play.arts.ground.me.hand();
        double dx = d.x - hand[0];
        double dy = Math.max(2, d.y - hand[1]);
        double dz = d.z - hand[2];
        double n = Math.sqrt(dx * dx + dy * dy + dz * dz);
        play.arts.effort.hauls(dx / n, dy / n, dz / n, 0.25 * dt, false, false);
        if (d.item.marks() == TRIED) {
            return;
        }
        double s = strains.merge(d, dt * 3.0, Double::sum);
        creaks(d, dt, 0.35);
        if (d.item.marks() == POOR) {
            if (s > BEARS) {
                gives(d);
            }
        } else if (s > 2.2) {
            d.item = d.item.keeping(TRIED);
            play.say("It holds.");
        }
    }

    /** Somebody hangs on one that nobody has tried. */
    private void weighs(float dt) {
        var p = play.player;
        if (p.gifts.way != Gifts.Way.CLIMB) {
            return;
        }
        for (Device d : List.copyOf(play.devices)) {
            if (d.kind() == Kind.GRAPNEL && d.item.marks() == POOR && Math.abs(p.x - d.x) < 0.9 && Math.abs(p.z - d.z) < 0.9 && p.y > d.extent - 1 && p.y < d.y + 1) {
                double s = strains.merge(d, (double) dt, Double::sum);
                creaks(d, dt, 0.4);
                double[] c = claws(d);
                if (s > BEARS + LONGER * Math.abs(Math.sin(c[0] * 12.9 + c[2] * 78.2))) {
                    gives(d);
                }
            }
        }
    }

    /** Iron on rock, and a few crumbs come down past them: whoever listens lets go in time. */
    private void creaks(Device d, float dt, double every) {
        if ((creaked += dt) < every) {
            return;
        }
        creaked = 0;
        double[] c = claws(d);
        boolean poor = d.item.marks() == POOR;
        play.heard(poor ? Sound.TOWN_SCRAPE : Sound.BOW_DRAW, c[0], c[1], c[2], poor ? 1 : 0.6f, poor ? 1.7f : 0.7f);
        if (poor) {
            play.powers.rubble(d.x, c[1] - 0.2, d.z, com.example.abyss.world.voxel.VoxelType.STONE, 2, 0.15);
        }
    }

    private void gives(Device d) {
        play.devices.remove(d);
        double[] c = claws(d);
        Grapnel.slips(play.arts.ground, c[0], c[1], c[2]);
        play.lying.drop(plain(d.item), d.x, d.y - 0.2, d.z, d.yaw, (float) Math.cos(d.yaw) * 0.8f, 0.4f, (float) Math.sin(d.yaw) * 0.8f, play.air.age());
        play.say("It tears loose.");
    }

    /** What all of them is at while they swing it, throw it and haul on it. */
    void strains(Effort e, float dt) {
        if (out == null) {
            return;
        }
        if (out.twirls()) {
            e.twirls(out.angle(), out.charge());
        } else if (out.reels() != 0 && play.own.hand == null && sling() == null) {
            double[] w = out.way();
            e.spools(w[0], w[1], w[2], out.stroke(), out.load());
        }
    }
}
