package com.example.abyss.play;

import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Shots;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;

import java.util.HashSet;
import java.util.Set;

/**
 * What a player shoots and throws. The left button draws a bow and letting go looses the arrow; holding the key that drops things raises what they hold over the
 * shoulder, and letting go throws it. There is no crosshair: things fly in an arc, and arms that are hurt, cold or out of breath don't hold still.
 * What flew is still there afterwards: in the ground, in a wall, or in whoever it met.
 */
public final class Aiming {

    /** Drawn less than this it isn't loosed, only let down again. */
    private static final float LEAST = 0.18f;
    /** How long the key is held before something is thrown, and not dropped. */
    private static final float RAISES = 0.22f;
    /** From when on an arm that holds a bow drawn begins to tremble, in seconds, and how much it does at most, in radians. */
    private static final float TIRES = 3;
    private static final double SWAYS = 0.05;

    private final Play play;
    public final Shots shots = new Shots();
    private boolean down;
    /** How far the bow is drawn, or below 0; and for how long it was held so. */
    private float draw = -1;
    private float held;
    /** They let the string go, and it is still seen to swing back. */
    private float loosed;
    private boolean key;
    private float raised;
    /** It leaves the hand in a moment. */
    private boolean throwsNow;
    private Item stone;
    private double t;

    Aiming(Play play) {
        this.play = play;
    }

    /** How far they have their bow drawn, 0 to 1; below 0 while they don't. */
    public float draw() {
        return draw;
    }

    /** How much their aim shakes, 0 to 1. */
    public float shakes() {
        Injuries i = play.own.injuries;
        float tired = Math.clamp((held - TIRES) / 4, 0, 1);
        return Math.min(1, (1 - i.work()) * 0.9f + (play.body.winded() ? 0.5f : 0) + play.body.chill.shakes() + tired * 0.6f);
    }

    // ------------------------------------------------------------------ a bow

    /** The arrows they have with them, or null. */
    private Item quiver() {
        for (Item i : play.own.all()) {
            if (i.kind() == Kind.ARROW) {
                return i;
            }
        }
        return null;
    }

    /** Whether what they hold is a bow that they could shoot. */
    boolean bow() {
        return play.own.hand != null && play.own.hand.kind() == Kind.BOW && play.own.injuries.arms(Injuries.State.BROKEN) == 0 && quiver() != null;
    }

    /** The left button, while they hold a bow. */
    void press(boolean is) {
        if (is && !down && loosed <= 0 && play.fights()) {
            draw = 0;
            held = 0;
            play.heard(Sound.BOW_DRAW, play.player.x, play.player.y + 1.4, play.player.z, 0.6f, 1);
        } else if (!is && down && draw >= 0) {
            looses();
        }
        down = is;
    }

    /** Draws and looses at once, so far: for who has no mouse. */
    public void shoots(float much) {
        if (bow()) {
            draw = much;
            looses();
        }
    }

    /** They let the string down again. */
    public void lets() {
        draw = -1;
    }

    private void looses() {
        if (draw < LEAST || !bow()) {
            draw = -1;
            return;
        }
        float power = draw;
        draw = -1;
        loosed = 0.35f;
        Item arrow = play.own.part(quiver(), 1);
        if (arrow == null) {
            return;
        }
        play.arts.around.tied.goes(fly(arrow, Shots.BOW * (0.3f + 0.7f * power), Math.max(0.35f, power), 0.55));
        play.heard(Sound.BOW_LOOSE, play.player.x, play.player.y + 1.4, play.player.z, 0.5f + 0.4f * power, 1);
    }

    // ------------------------------------------------------------------ throwing

    /** The key that drops things. A tap drops what they hold, as ever. */
    public void key(boolean is) {
        if (is && !key) {
            raised = 0;
            if (play.spread != null || play.down()) {
                play.drop();
                return;
            }
        } else if (!is && key) {
            if (raised < RAISES || !raises()) {
                play.drop();
            } else if (play.blade.swing().pitches()) {
                play.blade.swing().let(null);
                throwsNow = true;
            }
        }
        key = is;
    }

    /** Whether they could throw what they hold, or a stone. */
    private boolean raises() {
        Item i = play.own.hand;
        return play.fights() && play.powers.carried().isEmpty() && play.own.injuries.arms(Injuries.State.BROKEN) < 2
                && (i == null ? play.player.onGround : i.kind() != Kind.TORCH && com.example.abyss.life.Things.of(i.kind()).grip() != com.example.abyss.life.Things.Grip.ARMS);
    }

    /** Raises what they hold, if it isn't up yet, and throws it: for who has no keys. */
    public void throwing() {
        if (raises() && play.blade.swing().ready()) {
            raise();
        }
        if (play.blade.swing().pitches()) {
            play.blade.swing().let(null);
            throwsNow = true;
        }
    }

    /** Raises it only. */
    public void raise() {
        Item i = play.own.hand;
        if (i == null) {
            stone = com.example.abyss.life.Things.PEBBLE; // there is always one
        }
        play.blade.raises(Weapon.of(i == null ? Kind.STONE : i.kind()));
    }

    /** The small stone they have picked up to throw, while they do. */
    public boolean stone() {
        return stone != null;
    }

    private void leaves() {
        throwsNow = false;
        Item i = stone;
        stone = null;
        if (i == null) {
            if (play.own.hand == null) {
                return;
            }
            if (play.arts.throwsIt(play.own.hand)) {
                play.body.spends(Numbers.HEAVY_BREATH);
                play.heard(Sound.SWISH, play.player.x, play.player.y + 1.5, play.player.z, 0.6f, 1.1f);
                return;
            }
            i = play.arts.leaves(play.own.part(play.own.hand, 1));
        }
        if (i == null) {
            return;
        }
        fly(i, Numbers.thrown(i.kind()), 1, 0.45);
        play.body.spends(Numbers.HEAVY_BREATH);
        play.heard(Sound.SWISH, play.player.x, play.player.y + 1.5, play.player.z, 0.6f, 1.1f);
        play.relay();
    }

    /** Off it goes, the way they look, from beside their eyes. */
    private Shots.Shot fly(Item i, float speed, float force, double ahead) {
        Player p = play.player;
        double sway = SWAYS * shakes();
        double yaw = Math.toRadians(p.aimYaw()) + sway * Math.sin(t * 5.3);
        double pitch = Math.toRadians(p.aimPitch()) + sway * Math.sin(t * 7.1 + 1) + 0.012; // a little up: it falls on its way
        p.faceAim(0.4f);
        double dx = Math.cos(pitch) * Math.cos(yaw);
        double dy = Math.sin(pitch);
        double dz = Math.cos(pitch) * Math.sin(yaw);
        double y = p.y + p.eyes() - 0.08;
        BlockRaycast.Hit h = BlockRaycast.cast(play.world, p.x, y, p.z, (float) dx, (float) dy, (float) dz, (float) ahead);
        double from = h == null ? ahead : 0;
        Shots.Shot s = shots.shoot(i, null, p.x + dx * from, y + dy * from, p.z + dz * from, dx * speed + p.vx * 0.6, dy * speed + Math.max(0, p.vy) * 0.3, dz * speed + p.vz * 0.6);
        s.force = force;
        return s;
    }

    // ------------------------------------------------------------------ time

    void tick(float dt) {
        t += dt;
        loosed -= dt;
        if (key) {
            raised += dt;
            if (raised >= RAISES && !play.blade.swing().pitches() && play.blade.swing().ready() && raises()) {
                raise();
            }
        }
        if (draw >= 0) {
            if (!play.fights() || !bow()) {
                draw = -1;
            } else {
                float slow = play.arms() * play.body.chill.hands() * (play.body.winded() ? Numbers.WINDED : 1);
                draw = Math.min(1, draw + dt / (float) Folk.DRAWS * slow);
                held += dt;
                play.player.faceAim(0.3f);
            }
        }
        if (throwsNow) {
            if (play.blade.swing().cuts() && play.blade.swing().to() > -0.35f) {
                leaves();
            } else if (!play.blade.swing().coming()) {
                throwsNow = false;
                stone = null;
            }
        } else if (stone != null && !play.blade.swing().pitches()) {
            stone = null;
        }
        shots.tick(dt, way);
    }

    /** How far it is along a line to the first wall or door. */
    double free(double x, double y, double z, double dx, double dy, double dz, double far) {
        return way.free(x, y, z, dx, dy, dz, far);
    }

    private final Set<Object> nobody = new HashSet<>();

    private final Shots.Way way = new Shots.Way() {
        @Override
        public double free(double x, double y, double z, double dx, double dy, double dz, double far) {
            BlockRaycast.Hit h = BlockRaycast.cast(play.world, x, y, z, (float) dx, (float) dy, (float) dz, (float) far);
            boolean cubes = h != null && h.blockId() == VoxelType.FINE.id();
            double to = cubes ? BlockRaycast.distance(play.world, x, y, z, (float) dx, (float) dy, (float) dz, (float) far)
                    : h == null || !VoxelType.isSolid(h.blockId()) ? far : Math.min(far, Play.meets(h, x, y, z, (float) dx, (float) dy, (float) dz));
            return play.town == null ? to : play.town.free(x, y, z, dx, dy, dz, to);
        }

        @Override
        public boolean meets(Shots.Shot s, float dx, float dy, float dz, double far) {
            nobody.clear();
            if (s.met != null) {
                nobody.add(s.met);
            }
            return play.blade.flies(s, nobody, new float[]{dx, dy, dz}, (float) far);
        }

        @Override
        public boolean wet(double x, double y, double z) {
            return VoxelType.isWater(play.world.getBlock((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
        }

        @Override
        public void lands(Shots.Shot s, double x, double y, double z) {
            Aiming.this.lands(s, x, y, z);
        }
    };

    /** Something that flew has come to a wall or the ground: a point stays in what is soft enough, and the rest falls down there. */
    void lands(Shots.Shot s, double x, double y, double z) {
        play.arts.around.tied.lands(s, x, y, z, lands(s.item, s.straight(), s.force, s.vx, s.vy, s.vz, x, y, z));
    }

    /** Whether it stays in what it met. */
    boolean lands(Item item, boolean straight, double force, double vx, double vy, double vz, double x, double y, double z) {
        double v = Math.max(1e-6, Math.sqrt(vx * vx + vy * vy + vz * vz));
        int id = play.world.getBlock((int) Math.floor(x + vx / v * 0.1), (int) Math.floor(y + vy / v * 0.1), (int) Math.floor(z + vz / v * 0.1));
        VoxelType type = id > 0 ? VoxelType.byId(id) : null;
        Weapon w = Weapon.of(item);
        boolean point = straight || w == Weapon.KNIFE || w == Weapon.AXE || w == Weapon.SWORD || w == Weapon.PICK || w == Weapon.KNUCKLE_PICK || w == Weapon.GLASS_BLADE || w == Weapon.CRESCENT || w.eats() || w == Weapon.STANDING_CUT
                || w == Weapon.BACKBONE;
        if (item == com.example.abyss.life.Things.PEBBLE) {
            play.heard(Sound.ROCK_HIT, x, y, z, 0.6f, 1.6f);
            play.powers.spark((int) Math.floor(x + vx / v * 0.1), (int) Math.floor(y + vy / v * 0.1), (int) Math.floor(z + vz / v * 0.1), (float) x, (float) y, (float) z);
            return false; // one of many again
        }
        double back = 0.06;
        x -= vx / v * back;
        y -= vy / v * back;
        z -= vz / v * back;
        float yaw = (float) Math.atan2(vz, vx);
        if (point && v > 9 && force > 0 && soft(type)) {
            Loose l = play.lying.drop(item, x, y, z, yaw, 0, 0, 0, play.air.age());
            l.stick(yaw, (float) -Math.atan2(vy, Math.hypot(vx, vz)));
            play.heard(Sound.ARROW_STICKS, x, y, z, 0.7f, w == Weapon.ARROW ? 1.1f : 0.8f);
            return true;
        } else {
            play.lying.drop(item, x, y, z, yaw, (float) (-vx * 0.12), (float) Math.max(0.8, Math.abs(vy) * 0.15), (float) (-vz * 0.12), play.air.age());
            play.heard(Sound.ARROW_CLATTERS, x, y, z, 0.6f, 1);
            return false;
        }
    }

    /** What a point goes into. */
    private static boolean soft(VoxelType t) {
        return t != null && switch (t) {
            case STONE, SANDSTONE, OCHRE, WINDSTONE, BASALT, OBSIDIAN, SHALE, RUBBLE, COBBLE, SLATE, MARBLE, SALT, SHELL, TILE, CORAL, IRON, GOLD, CORE -> false;
            default -> true;
        };
    }

    void heard(Folk.Heard.What what, double x, double y, double z) {
        switch (what) {
            case LOOSE -> play.heard(Sound.BOW_LOOSE, x, y, z, 0.8f, 0.95f);
            case STICKS -> play.heard(Sound.ARROW_STICKS, x, y, z, 0.7f, 1);
            case CLATTERS -> play.heard(Sound.ARROW_CLATTERS, x, y, z, 0.6f, 1);
            case ROLLS -> play.heard(Sound.SWISH, x, y + 0.6, z, 0.5f, 0.6f);
        }
    }
}
