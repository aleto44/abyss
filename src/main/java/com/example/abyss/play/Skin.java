package com.example.abyss.play;

import com.example.abyss.art.Being;
import com.example.abyss.art.Going;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Husk;
import com.example.abyss.life.Life;
import com.example.abyss.life.Stage;
import com.example.abyss.mob.Attack;
import com.example.abyss.mob.Quarry;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;

/** A skin somebody stepped out of. It stands there, and for whatever hunts it is still them: until something gets at it, or it falls in on itself. */
final class Skin implements Going, Quarry {

    /** How long it stands by itself, and how long it takes to sink down. */
    private static final float STANDS = 45;
    private static final float SINKS = 0.7f;

    private final Play play;
    private final Husk husk;
    private final double x;
    private double y;
    private final double z;
    private final double yaw;
    private final float lit;
    private float t;
    private float falls = -1;
    private float near;
    private float fast;

    Skin(Play play, Husk husk, double yaw) {
        this.play = play;
        this.husk = husk;
        x = play.player.x;
        y = play.player.y;
        z = play.player.z;
        this.yaw = yaw;
        lit = play.lit();
        if (play.prey != null) {
            play.prey.pit.joins(this);
        }
    }

    /** Waits until it is there to be seen: for pictures. */
    void now() {
        husk.now();
    }

    /** Where its feet are. */
    double[] at() {
        return new double[]{x, y, z};
    }

    /** Whether it still stands. */
    boolean stands() {
        return falls < 0;
    }

    /** It is torn, or falls in. */
    void tears() {
        if (falls >= 0) {
            return;
        }
        falls = 0;
        play.heard(Sound.TAKE_PAPER, x, y + 1, z, 1, 0.7f);
        play.heard(Sound.BAG_RUSTLES, x, y + 1, z, 1, 0.8f);
        play.powers.dusts(x, y + 1.1, z, VoxelType.SAND, 16, 0.9f);
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        if (falls >= 0) {
            falls += dt / SINKS;
            if (falls >= 1) {
                ends();
                return false;
            }
            return true;
        }
        if (!com.example.abyss.entity.Body.overlapsSolid(play.world, x - 0.15, y - 0.06, z - 0.15, x + 0.15, y - 0.01, z + 0.15)) {
            fast = Math.min(6, fast + 12 * dt); // it weighs nothing to speak of
            y -= fast * dt;
        } else {
            fast = 0;
        }
        if (t > STANDS) {
            tears();
        }
        // People who are after them go for it as well, and have it in their hands.
        boolean at = false;
        for (Being b : play.arts.ground.near(x, y + 1, z, 1.5)) {
            at |= b != play.arts.ground.me && !b.dead() && b.means(play.arts.ground.me);
        }
        near = at ? near + dt : 0;
        if (near > 1.6f) {
            play.grown.unmasked();
        }
        return true;
    }

    /** It is gone the next moment. */
    void over() {
        falls = 1;
    }

    @Override
    public void ends() {
        falls = 1;
        if (play.prey != null) {
            play.prey.pit.leaves(this);
        }
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        husk.show(stage, (float) (x - cx), (float) (y - cy), (float) (z - cz), Math.max(0, falls), Life.open(play.world, x, y + 1, z));
    }

    // ------------------------------------------------------------------ as what hunts them has it

    @Override
    public double x() {
        return x;
    }

    @Override
    public double y() {
        return y;
    }

    @Override
    public double z() {
        return z;
    }

    @Override
    public double yaw() {
        return yaw;
    }

    @Override
    public double pitch() {
        return 0;
    }

    @Override
    public double speed() {
        return 0;
    }

    @Override
    public boolean there() {
        return falls < 0;
    }

    @Override
    public boolean hidden() {
        return false;
    }

    @Override
    public boolean quiet() {
        return true;
    }

    @Override
    public float lit() {
        return Math.max(0.35f, lit); // it is as pale as anything
    }

    @Override
    public float glare() {
        return 0;
    }

    @Override
    public boolean covered() {
        return false;
    }

    @Override
    public Way way() {
        return Way.GROUND;
    }

    @Override
    public boolean leavesTrail() {
        return true;
    }

    @Override
    public float struck(Attack a, float how, double fromX, double fromZ, float push) {
        tears();
        return 0;
    }

    @Override
    public Item snuffed() {
        return null;
    }

    @Override
    public void dimmed(int wings) {
    }

    @Override
    public void meets(Creature c, boolean does) {
        play.book.saw(c, does);
        play.learn(Kind.MOULT);
    }

    @Override
    public void notes(String words) {
    }
}
