package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Cut;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.drain.DrainGenerator;
import com.example.abyss.world.voxel.VoxelType;
import java.util.List;

/**
 * Brine eels. They live where the fresh water lies on the brine, among mussels, breathe above that line and hunt below it. There has never been any light down there,
 * and they don't know what a lamp is: they go by taste, and nothing tastes as much as blood. The whales keep them down. When a blast has driven those off, the quiet
 * tells the eels, and for a few minutes the sea is theirs up to the top; at night, with the whales feeding up there, they come higher above the line to breathe. And
 * some live at the top of the Drain, where all that climbed it for a day comes over the last edge, tired.
 */
final class Eel extends Swimmer {

    enum Does {LIES, BREATHES, HUNTS, BITES, EATS, TURNS}

    private static final Anatomy BODY = SeaBodies.eel();
    static final Attack BITE = new Attack("bite", Cut.Way.POINT, true, SeaBodies.EEL_JAW, 0.5f, false, 0, Attack.Stopped.TURNED, false, "The whales had gone quiet.");
    private static final double LINE = DomeGenerator.HALOCLINE;

    Does does = Does.LIES;
    private final Chain chain;
    private float left;
    private float jaw;
    private float beat;
    private Quarry after;
    private double side;
    private float bored;

    Eel(Pit pit, Home home, int slot) {
        super(pit, home, slot, BODY, 1 / 11f);
        chain = new Chain(SeaBodies.EEL_PIECES + 2, SeaBodies.EEL_PIECE * scale);
        left = random.nextFloat() * 40;
        side = random.nextDouble() * 6.28;
    }

    /** One of those that only come up when the whales have gone. */
    private boolean visitor() {
        return atSea() && home.y() > LINE + 120;
    }

    /** One of those that wait for climbers. */
    private boolean waits() {
        return home.y() < DrainGenerator.TOP + 20 && home.y() > DrainGenerator.TOP - 200;
    }

    @Override
    boolean here() {
        if (!visitor()) {
            return true;
        }
        for (Mob m : pit.mobs()) {
            if (m instanceof Leafwhale w && !w.dead && !w.young() && w.fled > 8 && w.fled < 165 && Math.hypot(w.home.x() - home.x(), w.home.z() - home.z()) < 260) {
                return true;
            }
            if (m instanceof Leafwhale && m.dead && Math.hypot(m.x - home.x(), m.z - home.z()) < 160) {
                return true; // that much blood
            }
        }
        return false;
    }

    @Override
    boolean place() {
        dry = !atSea() && !waits() || pit.pictured() && !VoxelType.isWater(block(home.x(), home.y() + 0.5, home.z())) && block(home.x(), home.y() + 0.5, home.z()) != VoxelType.BRINE.id();
        x = home.x();
        y = home.y() + 1;
        z = home.z();
        if (!dry && !visitor()) {
            for (int i = 0; i < 40; i++) {
                double a = i * 2.4 + slot;
                double px = home.x() + Math.cos(a) * i * 0.12;
                double pz = home.z() + Math.sin(a) * i * 0.12;
                if (fits(px, home.y() + 0.6 + i % 4 * 0.5, pz)) {
                    x = px;
                    y = home.y() + 0.6 + i % 4 * 0.5;
                    z = pz;
                    break;
                }
            }
        }
        wasX = x;
        wasY = y;
        wasZ = z;
        yaw = wasYaw = home.along() + slot * 1.3;
        chain.lay(x, y, z, Math.cos(yaw), 0, Math.sin(yaw));
        return true;
    }

    @Override
    void boom(double fx, double fy, double fz, double d) {
        // It goes through the water like a blow: whatever they were after, they let it go, and come again from another side.
        after = null;
        prey = null;
        does = Does.TURNS;
        side = Math.atan2(z - fz, x - fx);
        left = 5 + random.nextFloat() * 5;
    }

    @Override
    void minds() {
        super.minds();
        if (abroad || does == Does.BITES || does == Does.EATS || does == Does.TURNS) {
            return;
        }
        after = null;
        double least = visitor() ? 90 : waits() ? 11 : 42;
        for (Quarry q : pit.quarries) {
            if (!q.there() || !swims(q) && !waits() && !dry) {
                continue;
            }
            double d = away(q);
            // Over the line it only comes for blood, unless there is nobody left to be afraid of.
            boolean up = !visitor() && !waits() && !dry && q.y() > LINE + (pit.night ? 34 : 3);
            if (d < least && (!up || q.leavesTrail()) && (d < 6 || pit.clear(x, y, z, q.x(), q.y() + 0.5, q.z()))) {
                least = d;
                after = q;
            }
        }
        if (after != null && food < FULL) {
            does = Does.HUNTS;
            left = 20;
        } else if (prey != null && does != Does.HUNTS) {
            does = Does.HUNTS;
            left = 16;
        }
    }

    /** They take the small, and the dead; and climbers when they are done climbing. */
    @Override
    boolean may(Mob m) {
        return m instanceof Climber || m instanceof Leafwhale w && w.young() && w.first() instanceof Leafwhale mother && (mother.dead || far(mother.x - w.x, mother.y - w.y, mother.z - w.z) > 14);
    }

    @Override
    float ranges() {
        return visitor() ? 80 : waits() ? 12 : 40;
    }

    @Override
    void lives(float dt) {
        if (travels(dt, -1, 4.5)) {
            chain.pull(x, y, z);
            return;
        }
        left -= dt;
        bored -= dt;
        jaw += ((does == Does.HUNTS && close() < 4 ? 1 : does == Does.EATS ? 0.5f + 0.5f * (float) Math.sin(t * 8) : 0.12f) - jaw) * Math.min(1, dt * 7);
        beat += dt * (does == Does.HUNTS ? 9 : 3.2f);
        switch (does) {
            case LIES -> {
                // Most of it lies among the mussels, and its head stands over them and sways.
                double a = side + t * 0.13;
                double r = visitor() ? 9 : waits() ? 1.4 : 1.6 + slot * 0.7;
                double up = visitor() ? 6 * Math.sin(t * 0.2 + slot) : 0.9 + 0.5 * Math.sin(t * 0.7 + slot);
                glide(home.x() + Math.cos(a) * r, home.y() + up, home.z() + Math.sin(a) * r, visitor() ? 3 : 0.8, 1.6f, dt);
                if (left <= 0 && !dry && !waits()) {
                    does = Does.BREATHES;
                    left = 26;
                }
            }
            case BREATHES -> {
                double high = visitor() ? home.y() + 4 : Math.max(home.y(), LINE) + (pit.night ? 16 : 5) + slot * 1.7;
                glide(home.x() + Math.cos(side + t * 0.3) * 3, high, home.z() + Math.sin(side + t * 0.3) * 3, 2, 1.8f, dt);
                if (Math.abs(y - high) < 1 || left <= 0) {
                    if (left > 1.6f) {
                        left = 1.6f;
                        pit.sound(Sound.EEL_GULPS, this, 0.5f, 0.9f + random.nextFloat() * 0.3f);
                        pit.bits.burst(x, y + 0.2, z, new int[]{Inks.FOAM, Inks.GLASSY}, 5, 0.7f, random);
                    }
                    if (left <= 0) {
                        does = Does.LIES;
                        left = 40 + random.nextFloat() * 45;
                    }
                }
            }
            case HUNTS -> hunts(dt);
            case BITES -> {
                glide(x + Math.cos(yaw) * 5, y - 1, z + Math.sin(yaw) * 5, 4.5, 2, dt);
                if (left <= 0) {
                    does = Does.TURNS;
                    left = 2.2f + random.nextFloat() * 2.4f;
                    side = random.nextDouble() * 6.28;
                }
            }
            case TURNS -> {
                // Off into the dark, and back from another side: one after the other, not all at once.
                double cx = after != null ? after.x() : home.x();
                double cz = after != null ? after.z() : home.z();
                double cy = after != null ? after.y() : home.y();
                glide(cx + Math.cos(side) * 9, cy - 3, cz + Math.sin(side) * 9, 4, 2, dt);
                if (left <= 0) {
                    does = after != null && after.there() && away(after) < 40 ? Does.HUNTS : Does.LIES;
                    left = 16;
                }
            }
            case EATS -> {
                if (prey == null || eats(prey, dt)) {
                    if (prey != null && prey.meat <= 0.05f) {
                        prey = null;
                    }
                    does = Does.LIES;
                    left = 30;
                } else {
                    double d = far(prey);
                    glide(prey.x + Math.cos(side) * 0.6, prey.y + 0.3, prey.z + Math.sin(side) * 0.6, d > 2 ? 4 : 1, 2, dt);
                }
            }
        }
        chain.pull(x, y, z);
    }

    private double close() {
        return after != null ? away(after) : prey != null ? far(prey) - prey.wide() : 99;
    }

    private void hunts(float dt) {
        double tx;
        double ty;
        double tz;
        if (after != null) {
            tx = after.x();
            ty = after.y() + 0.6;
            tz = after.z();
        } else if (prey != null) {
            tx = prey.x;
            ty = prey.y + prey.tall() * 0.3;
            tz = prey.z;
        } else {
            does = Does.LIES;
            left = 20;
            return;
        }
        double d = close();
        // In a curve, so that it is seen from the side before it is there.
        double bend = d > 7 ? Math.sin(t * 1.3 + slot * 2) * 5 : 0;
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        glide(tx + s * bend, ty, tz - c * bend, d < 5 ? 7.5 : 5.2, d < 5 ? 3.4f : 2.2f, dt);
        if (after != null ? gets(after, BITE, 0.75) : d < 1.1) {
            pit.sound(Sound.EEL_BITES, this, 0.9f, 0.9f + random.nextFloat() * 0.3f);
            if (after != null) {
                pit.hit(this, after, BITE);
                shows(20);
                after.hauled(0, -3.5f, 0, 0.8f); // down, under the line
                does = Does.BITES;
                left = 1.1f;
            } else if (prey.dead) {
                does = Does.EATS;
            } else {
                if (bites(prey, 16)) {
                    does = Does.EATS;
                } else {
                    does = Does.BITES;
                    left = 1.2f;
                }
            }
        } else if (left <= 0) {
            does = Does.LIES;
            left = 25;
            after = null;
        }
    }

    @Override
    boolean lives(double px, double py, double pz) {
        // In the stream over the last edge of the Drain, and in what falls from it.
        return super.lives(px, py, pz) && (dry || py < sea(px, pz) - 0.4 || waits());
    }

    @Override
    double room() {
        return 0.28;
    }

    @Override
    boolean hunts() {
        return !dead && (does == Does.HUNTS || does == Does.BITES || does == Does.TURNS);
    }

    @Override
    Creature creature() {
        return Creature.SECOND_SHORE;
    }

    /** By taste, and that doesn't need any light. */
    @Override
    float sight() {
        return 40;
    }

    @Override
    float dark() {
        return 1;
    }

    @Override
    float tough() {
        return 34;
    }

    @Override
    float weight() {
        return 1.4f;
    }

    @Override
    float wide() {
        return 0.35f;
    }

    @Override
    float tall() {
        return 0.5f;
    }

    @Override
    float reach() {
        return 8;
    }

    @Override
    boolean solid() {
        return false;
    }

    @Override
    Sound voice() {
        return Sound.EEL_BITES;
    }

    @Override
    int[] crumbs() {
        return new int[]{Inks.ROSE, Inks.BLIND2, Inks.BLIND};
    }

    @Override
    String doing() {
        return abroad ? "ABROAD" : does.name();
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        Affine h = afloat(cx, cy, cz, alpha);
        if (!dead) {
            h.pitch(-climb).turn(0.18f * (float) Math.sin(beat));
        }
        rig.joint(SeaBodies.EEL_JAW).pitch(-0.75f * jaw);
        for (int i = 0; i < SeaBodies.EEL_PIECES; i++) {
            chain.stand(rig.at[SeaBodies.EEL + i], i + 1, cx, cy, cz, 0, 1, 0, scale, alpha).move((float) Math.sin(beat - i * 0.8) * (dead ? 0 : 1.1f + i * 0.12f), 0, SeaBodies.EEL_PIECE * 0.5f - 4);
        }
        Affine c = rig.at[SeaBodies.CLUMP];
        if (visitor() || waits() || slot > 2) {
            c.hide();
        } else {
            double a = home.along() + Math.PI / 2;
            double off = (slot - 1) * 6.4;
            c.stand((float) (home.x() + Math.cos(a) * off - cx), (float) (home.y() - cy), (float) (home.z() + Math.sin(a) * off - cz), (float) home.along(), 1 / 16f);
        }
        return rig;
    }

    @Override
    public List<Attack> attacks() {
        return List.of(BITE);
    }
}
