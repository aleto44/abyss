package com.example.abyss.play;

import com.example.abyss.art.Art;
import com.example.abyss.art.Being;
import com.example.abyss.art.Fan;
import com.example.abyss.art.Field;
import com.example.abyss.art.User;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Device;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Effort;
import com.example.abyss.life.Person;
import com.example.abyss.life.Strewn;
import com.example.abyss.life.Things;
import com.example.abyss.life.Weapon;
import com.example.abyss.mob.Pit;
import com.example.abyss.mob.Wild;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.power.Powers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** The world as artifacts find it ({@link Field}), made of what {@link Play} knows: the player, the town's people and the creatures, by one set of rules. */
final class Ground implements Field {

    private final Play play;
    final Me me;

    Ground(Play play) {
        this.play = play;
        me = new Me();
    }

    /** The player as whoever uses an artifact, and as whoever is hit by one. */
    final class Me implements User, Being {
        @Override
        public Object self() {
            return play;
        }

        @Override
        public double x() {
            return play.player.x;
        }

        @Override
        public double y() {
            return play.player.y;
        }

        @Override
        public double z() {
            return play.player.z;
        }

        @Override
        public double eyes() {
            return play.player.eyes();
        }

        @Override
        public double yaw() {
            return Math.toRadians(play.player.aimYaw());
        }

        @Override
        public double pitch() {
            return Math.toRadians(play.player.aimPitch());
        }

        @Override
        public double[] hand() {
            double[] seen = play.arts.held();
            if (seen != null) {
                return seen;
            }
            double yaw = Math.toRadians(play.player.yaw);
            double side = play.leftly() ? -0.3 : 0.3;
            double c = Math.cos(yaw);
            double s = Math.sin(yaw);
            return new double[]{play.player.x + c * 0.4 - s * side, play.player.y + play.player.height * 0.66, play.player.z + s * 0.4 + c * side};
        }

        @Override
        public double[] cord() {
            double[] seen = play.arts.roped();
            if (seen != null) {
                return seen;
            }
            double yaw = Math.toRadians(play.player.yaw);
            double side = play.leftly() ? 0.3 : -0.3;
            double c = Math.cos(yaw);
            double s = Math.sin(yaw);
            return new double[]{play.player.x + c * 0.3 - s * side, play.player.y + play.player.height * 0.6, play.player.z + s * 0.3 + c * side};
        }

        @Override
        public boolean there() {
            return !play.down();
        }

        @Override
        public void pushed(double vx, double vy, double vz) {
            play.player.vx += (float) vx;
            play.player.vy += (float) vy;
            play.player.vz += (float) vz;
        }

        @Override
        public void drawn(double vx, double vy, double vz) {
            play.player.vx = (float) vx;
            play.player.vy = (float) vy;
            play.player.vz = (float) vz;
        }

        @Override
        public boolean gets(Item i) {
            play.arts.effort.begins(Effort.Does.CAUGHT);
            if (play.own.hand == null) {
                play.own.hand = i;
                play.relay();
                return true;
            }
            if (i.count() + play.own.hand.count() <= i.kind().stack && play.own.hand.joins(i)) {
                play.own.hand = play.own.hand.plus(i, i.count());
                return true;
            }
            if (play.own.room(i) && play.own.take(i)) {
                play.relay();
                return true;
            }
            return false;
        }

        @Override
        public double tall() {
            return play.player.height;
        }

        @Override
        public double wide() {
            return Player.HALF_WIDTH;
        }

        @Override
        public boolean dead() {
            return play.down();
        }

        @Override
        public boolean flies() {
            return false;
        }

        @Override
        public double weight() {
            return play.player.gifts.anchored ? 1e6 : play.player.gifts.stone ? 14 : play.arts.heavy();
        }

        @Override
        public void flings(double vx, double vy, double vz, double dazed) {
            if (!play.player.gifts.anchored) {
                pushed(vx, vy, vz);
            }
        }

        @Override
        public void drags(double vx, double vy, double vz) {
            if (!play.player.gifts.anchored) {
                play.player.vx = (float) vx;
                play.player.vz = (float) vz;
                play.player.vy = vy > 0.5 ? (float) vy : play.player.vy;
            }
        }

        @Override
        public void nails(double[] at) {
        }

        @Override
        public void blinds(double seconds) {
        }

        /** By somebody else's beam: their own never touches them. */
        @Override
        public void gone(User by, boolean leaves) {
            if (leaves) {
                play.body.die("There was nothing left of you.");
            } else {
                play.body.vanish("There was nothing left of you.");
            }
        }
    }

    /** One of the people. */
    private final class Theirs implements Being {
        final Person p;

        Theirs(Person p) {
            this.p = p;
        }

        @Override
        public Object self() {
            return p;
        }

        @Override
        public double x() {
            return p.x();
        }

        @Override
        public double y() {
            return p.y();
        }

        @Override
        public double z() {
            return p.z();
        }

        @Override
        public double tall() {
            return p.dead() ? 0.5 : p.tall();
        }

        @Override
        public double wide() {
            return p.dead() ? 0.8 : 0.3;
        }

        @Override
        public boolean dead() {
            return p.dead();
        }

        @Override
        public boolean flies() {
            return false;
        }

        @Override
        public double weight() {
            return play.town.folk.weighs(p);
        }

        @Override
        public void flings(double vx, double vy, double vz, double dazed) {
            play.town.folk.flings(play.town, p, (float) vx, (float) vy, (float) vz);
        }

        @Override
        public void drags(double vx, double vy, double vz) {
            if (vy > 1) {
                play.town.folk.flings(play.town, p, (float) vx, (float) vy, (float) vz);
            } else {
                play.town.folk.drags(play.town, p, (float) vx, (float) vz);
            }
        }

        @Override
        public void nails(double[] at) {
            play.town.folk.nails(p, at);
        }

        @Override
        public void blinds(double seconds) {
            play.town.folk.blinds(p, seconds);
        }

        @Override
        public boolean means(User u) {
            return play.town.folk.means(p);
        }

        @Override
        public void gone(User by, boolean leaves) {
            play.town.folk.gone(by == me ? play.town : null, p, leaves);
        }
    }

    /** One of the creatures. */
    private static final class Beastly implements Being {
        final Wild m;

        Beastly(Wild m) {
            this.m = m;
        }

        @Override
        public Object self() {
            return m.self();
        }

        @Override
        public double x() {
            return m.x();
        }

        @Override
        public double y() {
            return m.y();
        }

        @Override
        public double z() {
            return m.z();
        }

        @Override
        public double tall() {
            return m.tall();
        }

        @Override
        public double wide() {
            return m.wide();
        }

        @Override
        public boolean dead() {
            return m.dead();
        }

        @Override
        public boolean flies() {
            return m.flies();
        }

        @Override
        public double weight() {
            return m.weight();
        }

        @Override
        public void flings(double vx, double vy, double vz, double dazed) {
            m.flings((float) vx, (float) vy, (float) vz, (float) dazed);
        }

        @Override
        public void drags(double vx, double vy, double vz) {
            m.drags((float) vx, (float) vy, (float) vz);
        }

        @Override
        public void nails(double[] at) {
            m.nails(at);
        }

        @Override
        public void blinds(double seconds) {
            m.blinds((float) seconds);
        }

        @Override
        public boolean means(User u) {
            return m.means();
        }

        @Override
        public void gone(User by, boolean leaves) {
            m.vanishes(leaves);
        }
    }

    /** One of the people, with an artifact in their hand. */
    private final class Uses implements User {
        private final Person p;

        Uses(Person p) {
            this.p = p;
        }

        @Override
        public Object self() {
            return p;
        }

        @Override
        public double x() {
            return p.x();
        }

        @Override
        public double y() {
            return p.y();
        }

        @Override
        public double z() {
            return p.z();
        }

        @Override
        public double eyes() {
            return p.tall() * 0.92;
        }

        @Override
        public double yaw() {
            return p.yaw();
        }

        /** At the middle of whoever they are at. */
        @Override
        public double pitch() {
            return play.town.folk.looksUp(p);
        }

        @Override
        public double[] hand() {
            double c = Math.cos(p.yaw());
            double s = Math.sin(p.yaw());
            return new double[]{p.x() + c * 0.4 - s * 0.3, p.y() + p.tall() * 0.66, p.z() + s * 0.4 + c * 0.3};
        }

        @Override
        public boolean there() {
            return !p.dead() && !p.out();
        }

        @Override
        public void pushed(double vx, double vy, double vz) {
            play.town.folk.drags(play.town, p, (float) vx, (float) vz);
        }

        @Override
        public void drawn(double vx, double vy, double vz) {
            new Theirs(p).drags(vx, vy, vz);
        }

        @Override
        public double weight() {
            return play.town.folk.weighs(p);
        }

        @Override
        public boolean gets(Item i) {
            return play.town.folk.gets(p, i);
        }
    }

    Being person(Person p) {
        return new Theirs(p);
    }

    Being beast(Wild m) {
        return new Beastly(m);
    }

    /** One of the people as whoever uses an artifact: what it does then is what it does for the player. */
    User user(Person p) {
        return new Uses(p);
    }

    Being being(Object met) {
        return met instanceof Town.Met t ? new Theirs(t.who()) : new Beastly(Pit.wild(((Pit.Met) met).what()));
    }

    // ------------------------------------------------------------------ the world

    @Override
    public World world() {
        return play.world;
    }

    @Override
    public Powers powers() {
        return play.powers;
    }

    @Override
    public double age() {
        return play.air.age();
    }

    @Override
    public Strewn strewn() {
        return play.blade.strewn;
    }

    @Override
    public List<Being> near(double x, double y, double z, double within) {
        List<Being> out = new ArrayList<>();
        if (me.distance(x, y, z) < within && me.there()) {
            out.add(me);
        }
        if (play.town != null) {
            for (Person p : play.town.folk.around(x, y, z, within)) {
                out.add(new Theirs(p));
            }
        }
        if (play.prey != null) {
            for (Wild m : play.prey.pit.around(x, y, z, within)) {
                out.add(new Beastly(m));
            }
        }
        out.removeIf(b -> b.distance(x, y, z) > within);
        return out;
    }

    @Override
    public Met touch(double x, double y, double z, float[] ray, double far, Collection<Object> not) {
        Object m = play.blade.who(x, y, z, ray, (float) far, not);
        Met best = m == null ? null : new Met(being(m), Blade.spot(m).far(), Blade.spot(m), m);
        if (!not.contains(play) && me.there()) {
            // Themselves: as wide as they are, and as tall.
            double most = best == null ? far : best.far();
            for (double t = 0; t < most; t += 0.06) {
                double px = x + ray[0] * t;
                double py = y + ray[1] * t;
                double pz = z + ray[2] * t;
                if (Math.hypot(px - me.x(), pz - me.z()) < 0.28 && py > me.y() && py < me.y() + me.tall()) {
                    return new Met(me, t, null, null);
                }
            }
        }
        return best;
    }

    @Override
    public double free(double x, double y, double z, float[] ray, double far) {
        return play.aiming.free(x, y, z, ray[0], ray[1], ray[2], far);
    }

    @Override
    public Met steel(double x, double y, double z, float[] ray, double far, double wide) {
        Town.Clash c = play.town == null ? null : play.town.clash(x, y, z, ray[0], ray[1], ray[2], far, wide, 0);
        return c == null || c.who().dead() ? null : new Met(new Theirs(c.who()), c.far(), null, c);
    }

    @Override
    public Cut lands(User by, Blow b, Met on, double x, double y, double z, float[] ray, float[] moves) {
        Kind with = b.with().kind == null ? b.with().eats() ? Kind.GLUTTON : null : b.with().kind;
        if (on.who() == me) {
            strikesMe(b, with, x + ray[0] * on.far(), y + ray[1] * on.far(), z + ray[2] * on.far(), ray, by);
            return null;
        }
        return play.blade.lands(null, with, b.with(), b.heavy(), b.stab(), b.force(), b.more(), b.flew(), on.in(), x, y, z, ray, moves, ray, by == me);
    }

    /** What an artifact does to the player, their own or somebody else's, by the rules of any other blow. */
    private void strikesMe(Blow b, Kind with, double x, double y, double z, float[] ray, User by) {
        double high = (y - play.player.y) / Math.max(0.5, play.player.height);
        double yaw = Math.toRadians(play.player.yaw);
        double left = (x - play.player.x) * Math.sin(yaw) - (z - play.player.z) * Math.cos(yaw);
        Injuries.Part at = com.example.abyss.life.Folk.part(high, left);
        Cut.Way way = b.with().way(b.stab());
        float much = Numbers.harm(with) * (b.heavy() ? 1.9f : 1) * b.force() * b.more();
        double fromX = x - ray[0] * 2;
        double fromZ = z - ray[2] * 2;
        Person who = by != null && by.self() instanceof Person p ? p : null;
        if (play.town != null) {
            play.town.hurt(new com.example.abyss.life.Hit(with, way, b.heavy(), much, at, fromX, fromZ, who));
        }
        if (way.opens() && way != Cut.Way.BURN) {
            strewn().drips(x, y, z, ray[0], 0.2f, ray[2], b.heavy() ? 10 : 5, 2.4f);
        }
    }

    @Override
    public void parried(User by, Met on, float[] moves, boolean heavy) {
        Person p = ((Theirs) on.who()).p;
        double n = Math.max(1e-3, Math.hypot(moves[0], moves[2]));
        play.town.parried(p, (float) (moves[0] / n), (float) (moves[2] / n), heavy);
    }

    @Override
    public void parts(User by, Being whose, double x, double y, double z) {
        if (!(whose instanceof Theirs t)) {
            return;
        }
        Kind k = play.town.folk.parts(t.p);
        if (k != null) {
            halves(new Item(k), x, y, z, (float) t.p.yaw());
            heard(Sound.CHISEL, x, y, z, 0.5f, 1.9f);
            play.town.folk.strike(by == me ? play.town : null, t.p, 0, 0, 0);
        }
    }

    /** A thing falls down in two halves, and is no use to anybody any more. */
    void halves(Item i, double x, double y, double z, float yaw) {
        Things.Thing[] two = Things.halves(i);
        for (int k = 0; k < 2; k++) {
            Things.Thing h = two[k];
            Affine[] at = {new Affine()};
            Affine a = h.lie(at[0], 0, 0, 0, yaw, 1);
            // Which way it is long as it lies there, away from the cut.
            float[][] ways = {{a.ax, a.ay, a.az}, {a.bx, a.by, a.bz}, {a.cx, a.cy, a.cz}};
            boolean up = h.y1() - h.y0() > h.z1() - h.z0();
            float[] way = ways[up ? 1 : 2];
            float n = (float) Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]) * (k == 0 ? 1 : -1);
            float[] out = {way[0] / n, way[1] / n, way[2] / n};
            float off = 5 * Math.abs(n); // it turns about its middle, and that is where the cut is not
            float long_ = (up ? h.y1() - h.y0() : h.z1() - h.z0()) * Math.abs(n) * 0.5f;
            strewn().falls(h.figure(), h.figure().colours(), at, new int[]{0}, x + out[0] * long_, y + out[1] * long_, z + out[2] * long_, new float[]{-out[0] * off, -out[1] * off, -out[2] * off}, out,
                    0.01f, 0, out[0] * 1.3f, 1.6f, out[2] * 1.3f);
        }
    }

    /**
     * Something without any thickness goes through everything there but who is alive: rock and trees, whatever was built, ropes, doors, lamps, and what lies about.
     *
     * @param push what it gives to whatever comes loose, along x and z
     */
    com.example.abyss.world.power.Slice.Done severs(Fan c, float[] push) {
        var done = opens(c);
        return new com.example.abyss.world.power.Slice.Done(done.cubes(), done.of(), done.x(), done.y(), done.z(), play.powers.slice().loosens(push));
    }

    /** The same as far as an edge has got by now: what it frees comes loose once it is through. */
    com.example.abyss.world.power.Slice.Done opens(Fan c) {
        for (Device d : List.copyOf(play.devices)) {
            switch (d.kind()) {
                case ENDLESS_ROPE, COIL, GRAPNEL -> {
                    double k = c.crosses(d.x, d.y, d.z, d.x, d.extent, d.z);
                    if (k >= 0) {
                        play.cutRope(d, d.y + (d.extent - d.y) * k);
                    }
                }
                case UPWARD_BUCKET -> { // that is water
                }
                default -> {
                    double tall = d.kind() == Kind.HALF_DOOR ? 1.5 : Math.max(0.25, Things.of(d.item).reach() * 1.6);
                    if (c.crosses(d.x, d.y, d.z, d.x, d.y + tall, d.z) >= 0 || c.crosses(d.x - 0.2, d.y + 0.1, d.z - 0.2, d.x + 0.2, d.y + 0.1, d.z + 0.2) >= 0) {
                        play.devices.remove(d);
                        halves(d.item, d.x, d.y + tall / 2, d.z, d.yaw);
                        heard(Sound.CHISEL, d.x, d.y, d.z, 0.5f, 1.9f);
                    }
                }
            }
        }
        play.cutWorks(c);
        for (Loose l : List.copyOf(play.lying.all())) {
            double w = l.halfWidth;
            if (l.item.kind() != Kind.THIN_EDGE && l.item.kind() != Kind.COINS && (c.crosses(l.x, l.y - 0.02, l.z, l.x, l.y + l.height, l.z) >= 0
                    || c.crosses(l.x - w, l.y + l.height / 2, l.z - w, l.x + w, l.y + l.height / 2, l.z + w) >= 0) && play.lying.take(l)) {
                halves(l.item.times(1), l.x, l.y + 0.1, l.z, l.yaw);
                if (l.item.count() > 1) {
                    play.lying.drop(l.item.times(l.item.count() - 1), l.x, l.y, l.z, l.yaw, 0, 0.5f, 0, age()); // one of them lay uppermost
                }
            }
        }
        if (play.town != null) {
            for (com.example.abyss.life.Doors.Door d : play.town.folk.doors.all()) {
                double[] l = d.leaf();
                if (l == null || Math.hypot(l[0] - c.x(), l[2] - c.z()) > c.far() + 2) {
                    continue;
                }
                boolean met = false;
                for (int k = 0; k < 5 && !met; k++) {
                    double x = l[0] + l[3] * l[5] * (k + 0.5) / 5;
                    double z = l[2] + l[4] * l[5] * (k + 0.5) / 5;
                    double up = l[1] + l[6] * (k + 0.5) / 5;
                    met = c.crosses(x, l[1], z, x, l[1] + l[6], z) >= 0 || c.crosses(l[0], up, l[2], l[0] + l[3] * l[5], up, l[2] + l[4] * l[5]) >= 0;
                }
                if (met) {
                    d.breaks();
                    double x = l[0] + l[3] * l[5] / 2;
                    double z = l[2] + l[4] * l[5] / 2;
                    heard(Sound.WOOD_BREAKS, x, l[1] + 1, z, 0.8f, 1.2f);
                    play.powers.rubble(x, l[1] + l[6] / 2, z, com.example.abyss.world.voxel.VoxelType.PLANK, 34, 0.8);
                }
            }
        }
        return play.powers.slice().opens(c.x(), c.y(), c.z(), c.f(), c.d(), c.from(), c.to(), c.near(), c.far());
    }

    @Override
    public int breaks(User by, double x, double y, double z, double r, float[] push) {
        long salt = Double.doubleToLongBits(x * 31 + z);
        double n = Math.max(1e-3, Math.hypot(push[0], push[1]));
        com.example.abyss.world.power.Slice.Done d = play.powers.slice().cut(x - r - 0.3, y - r - 0.3, z - r - 0.3, x + r + 0.3, y + r + 0.3, z + r + 0.3, (px, py, pz) -> {
            // Round, but ragged at its edge, by lumps of about half a block.
            double off = com.example.abyss.life.Sculpt.hash((int) Math.floor(px * 2.4), (int) Math.floor(py * 2.4), (int) (Math.floor(pz * 2.4) * 31 + salt % 1000)) - 0.5;
            return Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z)) < r * (0.92 + 0.42 * off);
        }, new float[]{(float) (push[0] / n), (float) (push[1] / n)});
        if (d.any()) {
            play.powers.dusts(x, y, z, d.of(), Math.min(40, 6 + d.cubes() / 5), 1.6f + (float) r);
            play.powers.rubble(x, y, z, d.of(), Math.min(26, 2 + d.cubes() / 9), r * 0.7);
            for (int i = 0; i < 8; i++) {
                play.broke((int) Math.floor(x + ((i & 1) - 0.5) * r), (int) Math.floor(y + ((i >> 1 & 1) - 0.5) * r), (int) Math.floor(z + ((i >> 2) - 0.5) * r));
            }
        }
        return d.cubes();
    }

    @Override
    public void unmakes(double x, double y, double z, float[] ray, double from, double to, double r) {
        double ax = x + ray[0] * from;
        double ay = y + ray[1] * from;
        double az = z + ray[2] * from;
        double bx = x + ray[0] * to;
        double by = y + ray[1] * to;
        double bz = z + ray[2] * to;
        for (Loose l : List.copyOf(play.lying.all())) {
            if (off(x, y, z, ray, from, to, l.x, l.y + 0.1, l.z) < r) {
                play.lying.take(l);
            }
        }
        for (Device d : List.copyOf(play.devices)) {
            if (d.rope()) {
                for (double up = d.y; up > d.extent; up -= 0.5) {
                    if (off(x, y, z, ray, from, to, d.x, up, d.z) < r) {
                        play.cutRope(d, up);
                        break;
                    }
                }
            } else if (off(x, y, z, ray, from, to, d.x, d.y + 0.3, d.z) < r) {
                play.devices.remove(d);
            }
        }
        play.unbuilt((px, py, pz) -> off(x, y, z, ray, from, to, px, py, pz) < r);
        if (play.town != null) {
            for (com.example.abyss.life.Doors.Door d : play.town.folk.doors.all()) {
                double[] l = d.leaf();
                if (l != null && off(x, y, z, ray, from, to, l[0] + l[3] * l[5] / 2, l[1] + l[6] / 2, l[2] + l[4] * l[5] / 2) < r) {
                    d.breaks();
                }
            }
        }
        play.powers.slice().unmakes(Math.min(ax, bx) - r, Math.min(ay, by) - r, Math.min(az, bz) - r, Math.max(ax, bx) + r, Math.max(ay, by) + r, Math.max(az, bz) + r,
                (px, py, pz) -> off(x, y, z, ray, from - 1, to + 1, px, py, pz) < r);
    }

    /** How far a place is from a piece of a line; far away if it is before or behind that. */
    private static double off(double x, double y, double z, float[] ray, double from, double to, double px, double py, double pz) {
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        double a = dx * ray[0] + dy * ray[1] + dz * ray[2];
        return a < from || a > to ? 1e9 : Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - a * a));
    }

    @Override
    public void gusts(double x, double y, double z, float[] ray, double front, double full) {
        for (Loose l : play.lying.all()) {
            double k = blows(x, y, z, ray, front, l.x, l.y, l.z);
            if (k > 0 && !l.sticks) {
                l.wakes();
                l.vx += (float) (ray[0] * k * 9 * full - l.vx * 0.2);
                l.vy = Math.max(l.vy, (float) (1.5 + ray[1] * 6) * (float) (k * full));
                l.vz += (float) (ray[2] * k * 9 * full - l.vz * 0.2);
            }
        }
        play.aiming.shots.blown((px, py, pz) -> blows(x, y, z, ray, front, px, py, pz), ray, (float) (26 * full));
        if (play.town != null) {
            play.town.folk.shots.blown((px, py, pz) -> blows(x, y, z, ray, front, px, py, pz), ray, (float) (26 * full));
        }
    }

    /** How hard a wind let out there blows at a place, 0 to 1. */
    private static double blows(double x, double y, double z, float[] ray, double front, double px, double py, double pz) {
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        double a = dx * ray[0] + dy * ray[1] + dz * ray[2];
        if (a < 0 || a > front) {
            return 0;
        }
        return Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - a * a)) > 0.9 + a * 0.35 ? 0 : 1 - 0.5 * a / Math.max(1, front);
    }

    @Override
    public boolean ignites(double x, double y, double z) {
        return play.arts.fire.lights(x, y, z);
    }

    @Override
    public Loose lying(double x, double y, double z, double within) {
        Loose best = null;
        double least = within;
        for (Loose l : play.lying.all()) {
            double d = Math.sqrt((l.x - x) * (l.x - x) + (l.y + 0.1 - y) * (l.y + 0.1 - y) + (l.z - z) * (l.z - z));
            if (d < least) {
                least = d;
                best = l;
            }
        }
        return best;
    }

    @Override
    public boolean takes(Loose l) {
        return play.lying.take(l);
    }

    @Override
    public void ends(Item i, double x, double y, double z, double vx, double vy, double vz) {
        play.aiming.lands(i, false, 1, vx, vy, vz, x, y, z);
    }

    @Override
    public void blown(double x, double y, double z, double radius) {
        play.blown(x, y, z, radius);
    }

    @Override
    public void drop(Item i, double x, double y, double z, double vx, double vy, double vz) {
        play.lying.drop(i, x, y, z, (float) Math.atan2(vz, vx), (float) vx, (float) vy, (float) vz, age());
    }

    @Override
    public void heard(Sound s, double x, double y, double z, float loud, float pitch) {
        play.heard(s, x, y, z, loud, pitch);
    }

    @Override
    public void startles(double x, double y, double z, double within) {
        play.startles(x, y, z, within);
    }

    @Override
    public void wonders(User by, double x, double y, double z, double within) {
        if (play.town == null) {
            return;
        }
        for (Person p : play.town.folk.around(x, y, z, within)) {
            play.town.folk.stares(p, play.town, 6);
        }
    }
}
