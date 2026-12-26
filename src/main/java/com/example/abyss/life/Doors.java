package com.example.abyss.life;

import com.example.abyss.model.FineModel;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

/**
 * The doors of the town and the port. Each is a leaf on hinges, no part of the world's blocks: it swings inwards, and stops whoever walks into it
 * ({@link Decks}), what is shot at it and what looks at it. People push one open as they come to it and leave it behind them the way it usually
 * stands: shut, or open by day where there is a trade. Whoever has hands may open or shut any ({@link Door#push}), and it stays like that until
 * somebody goes through. One that is locked opens only for those who have its key: the leader's servants.
 */
public final class Doors {

    /** The leaf, in quarter blocks: as wide and as high as the opening ({@link TownMap.Door}), hinged at its first edge. */
    private static final int WIDE = TownMap.DOOR_WIDE;
    private static final int HIGH = TownMap.DOOR_HIGH;
    private static final FineModel LEAF = FineModel.builderInCubes("door", WIDE, HIGH, 1)
            .box(0, 0, 0, WIDE, HIGH, 1, VoxelType.TIMBER)
            .box(0, 1, 0, WIDE - 1, 2, 1, VoxelType.IRON)
            .box(0, 8, 0, WIDE - 1, 9, 1, VoxelType.IRON)
            .box(WIDE - 1, 4, 0, WIDE, 5, 1, VoxelType.IRON)
            .build();
    /** One that is locked: boards behind an iron frame and three bands, and a plate with the lock in it. */
    private static final FineModel LOCKED = FineModel.builderInCubes("locked door", WIDE, HIGH, 1)
            .box(0, 0, 0, WIDE, HIGH, 1, VoxelType.IRON)
            .box(1, 1, 0, WIDE - 1, 3, 1, VoxelType.TIMBER)
            .box(1, 4, 0, WIDE - 1, 6, 1, VoxelType.TIMBER)
            .box(1, 7, 0, WIDE - 1, 9, 1, VoxelType.TIMBER)
            .box(WIDE - 2, 4, 0, WIDE - 1, 5, 1, VoxelType.GOLD)
            .build();
    /** Who has the key to those. */
    private static final String KEEPER = "servant";
    /** Seconds it takes to swing right round, opened and shut. */
    private static final float OPENS = 0.4f;
    private static final float SHUTS = 0.55f;
    /** Whoever walks pushes it open from so far off, in blocks: the leaf is out of their way by the time they are there. Who stands so near is in it. */
    private static final double REACH = 2;
    private static final double IN = 0.5;
    /** Seconds until it falls to behind them. */
    private static final float FALLS_TO = 0.9f;
    /** Doors so near to a visitor are looked after; further off they stand as they usually do. */
    private static final double NEAR = 60;
    /** By day a trade's door stands open from the one hour to the other. */
    private static final double OPEN_FROM = 7;
    private static final double OPEN_TO = 19;

    /** One of them. */
    public static final class Door extends Mover {
        private final TownMap.Door at;
        private final double shut;
        private final int inwards;
        /** How far it stands open, 0 to 1, now and a tick ago, and where it is going. */
        private float swing;
        private float was;
        private boolean opens;
        /** Somebody has set it as it is, and nobody has been through since. */
        private boolean set;
        /** Seconds since somebody was in it. */
        private float idle = 99;
        /** It was cut down, whatever becomes of the wall. */
        private boolean felled;
        /** What it hung from is no longer there. */
        private boolean broken;

        private Door(TownMap.Door at, boolean thickAhead) {
            super(at.locked() ? LOCKED : LEAF, 0, 0, thickAhead ? 0 : 1);
            this.at = at;
            shut = Math.atan2(at.alongZ(), at.alongX());
            inwards = Math.IEEEremainder(Math.atan2(-at.outZ(), -at.outX()) - shut, 2 * Math.PI) > 0 ? 1 : -1;
        }

        @Override
        void at(double seconds, Pose out) {
            place(out, swing);
        }

        /** As it is drawn between two ticks. */
        void between(float alpha, Pose out) {
            place(out, was + (swing - was) * alpha);
        }

        private void place(Pose out, float open) {
            out.x = at.x();
            out.y = at.y();
            out.z = at.z();
            // It starts and stops softly.
            out.yaw = shut + inwards * Math.PI / 2 * open * open * (3 - 2 * open);
            out.tilt = 0;
            out.model = at.locked() ? LOCKED : LEAF;
            out.gone = broken;
        }

        public TownMap.Door where() {
            return at;
        }

        /** Whether it stands open, or is about to. */
        public boolean open() {
            return opens;
        }

        /** How far it stands open, 0 to 1. */
        public float swing() {
            return swing;
        }

        /** Opens it, or shuts it. */
        public void push() {
            opens = !opens;
            set = true;
        }

        /** Where its leaf stands now: its hinge, the way it goes on from there along x and z, and how wide and tall it is. Null if there is none any more. */
        public double[] leaf() {
            if (broken) {
                return null;
            }
            double yaw = shut + inwards * Math.PI / 2 * swing * swing * (3 - 2 * swing);
            return new double[]{at.x(), at.y(), at.z(), Math.cos(yaw), Math.sin(yaw), WIDE / 4.0, HIGH / 4.0};
        }

        /** Somebody has cut or burnt it down. */
        public void breaks() {
            broken = felled = true;
        }

        /** Whether a spot is on the outer side of it. */
        public boolean outside(double x, double z) {
            return out(x, z) > 0.125;
        }

        /** How far a spot is out from the wall, and how far from the middle of the opening along it. */
        private double out(double x, double z) {
            return (x - at.x()) * at.outX() + (z - at.z()) * at.outZ();
        }

        private double aside(double x, double z) {
            return Math.abs((x - at.x()) * at.alongX() + (z - at.z()) * at.alongZ() - WIDE / 8.0);
        }

        private boolean level(double y) {
            return Math.abs(y - at.y()) < 1.5;
        }

        /** Whether somebody who stands there would be hit by it. */
        private boolean swept(double x, double y, double z) {
            double out = out(x, z);
            return level(y) && aside(x, z) < 1 && out < 0.55 && out > -1.6;
        }

        /** How far along a look its opening is, or 99. */
        private double through(double x, double y, double z, double dx, double dy, double dz) {
            double fast = dx * at.outX() + dz * at.outZ();
            // The middle of the leaf, when it is shut.
            double t = Math.abs(fast) < 1e-6 ? 99 : -(out(x, z) - 0.125) / fast;
            double up = y + dy * t - at.y();
            return t >= 0 && t < 99 && up >= 0 && up <= HIGH / 4.0 && aside(x + dx * t, z + dz * t) <= WIDE / 8.0 ? t : 99;
        }

        /** How far along a look the leaf itself is, however it stands, or 99. */
        public double meets(double x, double y, double z, double dx, double dy, double dz) {
            if (broken) {
                return 99;
            }
            if (swing < 0.02f) {
                return through(x, y, z, dx, dy, dz);
            }
            double yaw = shut + inwards * Math.PI / 2 * swing * swing * (3 - 2 * swing);
            double c = Math.cos(yaw);
            double s = Math.sin(yaw);
            double ox = x - at.x();
            double oz = z - at.z();
            double fast = -dx * s + dz * c;
            double t = Math.abs(fast) < 1e-6 ? 99 : -(-ox * s + oz * c) / fast;
            double along = (ox + dx * t) * c + (oz + dz * t) * s;
            double up = y + dy * t - at.y();
            return t >= 0 && t < 99 && up >= 0 && up <= HIGH / 4.0 && along >= 0 && along <= WIDE / 4.0 ? t : 99;
        }
    }

    /** Told when one is opened or falls to. */
    public interface Ear {
        void heard(Sound sound, double x, double y, double z, float loud);
    }

    private final List<Door> all = new ArrayList<>();
    private final List<Door> near = new ArrayList<>();
    private final List<Door> locked = new ArrayList<>();
    public Ear ear = (s, x, y, z, loud) -> { };
    private int ticks;

    Doors(TownMap map) {
        for (TownMap.Door d : map.doors) {
            // The leaf is as thick as the inner half of the wall, out from the hinge: which side of its line that is depends on which way round the house is.
            all.add(new Door(d, -d.alongZ() * d.outX() + d.alongX() * d.outZ() > 0));
            if (d.locked()) {
                locked.add(all.getLast());
            }
        }
    }

    public List<Door> all() {
        return all;
    }

    /** One tick: whoever comes to one opens it, and it falls to behind them. */
    void tick(World world, List<Person> people, List<Visitor> visitors, double hour, float dt) {
        if (ticks++ % 15 == 0) {
            near.clear();
            for (Door d : all) {
                boolean close = false;
                for (Visitor v : visitors) {
                    close |= Math.hypot(v.x() - d.at.x(), v.z() - d.at.z()) < NEAR && Math.abs(v.y() - d.at.y()) < NEAR;
                }
                if (close) {
                    near.add(d);
                    d.broken = d.felled || !hangs(world, d.at);
                } else {
                    d.set = false;
                    d.opens = usual(d, hour);
                    d.swing = d.was = d.opens ? 1 : 0;
                    d.idle = 99;
                }
            }
        }
        for (Door d : near) {
            boolean used = false;
            for (Person p : people) {
                used |= !p.dead() && (!d.at.locked() || p.role.equals(KEEPER)) && comes(d, p);
            }
            if (used) {
                d.idle = 0;
                d.set = false;
                d.opens = true;
            } else {
                d.idle += dt;
                if (!d.set && d.idle > FALLS_TO) {
                    d.opens = usual(d, hour);
                }
            }
            boolean stopped = false;
            for (Visitor v : visitors) {
                // Nobody has it shut in their face, or on their heels.
                stopped |= !d.opens && !d.set && d.swept(v.x(), v.y(), v.z());
            }
            swing(d, stopped, dt);
        }
    }

    private void swing(Door d, boolean stopped, float dt) {
        d.was = d.swing;
        if (stopped) {
            return;
        }
        float to = d.opens ? 1 : 0;
        if (d.swing == to) {
            return;
        }
        if (d.opens && d.swing == 0) {
            say(Sound.DOOR_OPENS, d, 0.8f);
        }
        d.swing = Math.clamp(d.swing + (d.opens ? dt / OPENS : -dt / SHUTS), 0f, 1f);
        if (!d.opens && d.swing == 0) {
            say(Sound.DOOR_SHUTS, d, 1);
        }
    }

    private void say(Sound s, Door d, float loud) {
        ear.heard(s, d.at.x() + d.at.alongX() * WIDE / 8, d.at.y() + 1.2, d.at.z() + d.at.alongZ() * WIDE / 8, loud);
    }

    /** Whether somebody is on their way through it, or in it. */
    private static boolean comes(Door d, Person p) {
        if (!d.level(p.y) || d.aside(p.x, p.z) > 1.1) {
            return false;
        }
        return Math.abs(d.out(p.x, p.z)) < (p.off() || p.walking ? REACH : IN);
    }

    /** How a door stands that nobody has touched. */
    private static boolean usual(Door d, double hour) {
        return d.at.trade() && hour >= OPEN_FROM && hour < OPEN_TO;
    }

    /** Whether the post it hangs from still stands. */
    private static boolean hangs(World world, TownMap.Door d) {
        double x = d.x() - d.alongX() * 0.125 + d.outX() * 0.375;
        double z = d.z() - d.alongZ() * 0.125 + d.outZ() * 0.375;
        int id = Folk.cube(world, x, d.y() + 1.1, z);
        return id == World.UNLOADED || VoxelType.isSolid(id);
    }

    /** Whether a quarter cube is in the leaf of a locked door that is shut: a wall to everybody who has no key. */
    boolean bars(int qx, int qy, int qz) {
        return bars((qx + 0.5) / 4, (qy + 0.5) / 4, (qz + 0.5) / 4, 0);
    }

    /** The same for a whole block, or any of it. */
    boolean barsBlock(int x, int y, int z) {
        return bars(x + 0.5, y + 0.5, z + 0.5, 0.5);
    }

    private boolean bars(double x, double y, double z, double more) {
        for (Door d : locked) {
            if (d.broken || d.swing > 0.5f || Math.abs(x - d.at.x()) > 3 || Math.abs(z - d.at.z()) > 3) {
                continue;
            }
            double out = d.out(x, z);
            if (y > d.at.y() - more && y < d.at.y() + HIGH / 4.0 + more && out > -more && out < 0.25 + more && d.aside(x, z) < WIDE / 8.0 + more) {
                return true;
            }
        }
        return false;
    }

    /** A blast takes those near it off their hinges. */
    void blast(double x, double y, double z, double radius) {
        for (Door d : near) {
            double[] l = d.leaf();
            if (l != null && Math.hypot(Math.hypot(l[0] + l[3] * l[5] / 2 - x, l[2] + l[4] * l[5] / 2 - z), l[1] + l[6] / 2 - y) < radius * 0.8) {
                d.breaks();
            }
        }
    }

    /** Whether a door is between two points. */
    boolean between(double x, double y, double z, double toX, double toY, double toZ) {
        for (Door d : near) {
            double t = d.meets(x, y, z, toX - x, toY - y, toZ - z);
            if (t < 1) {
                return true;
            }
        }
        return false;
    }

    /** The door somebody looks at: its leaf, or through its opening while it is open. Null for none within reach. */
    public Door seen(double x, double y, double z, double dx, double dy, double dz, double within, boolean through) {
        Door best = null;
        for (Door d : near) {
            double t = d.broken ? 99 : Math.min(d.meets(x, y, z, dx, dy, dz), through ? d.through(x, y, z, dx, dy, dz) : 99);
            if (t < within) {
                within = t;
                best = d;
            }
        }
        return best;
    }
}
