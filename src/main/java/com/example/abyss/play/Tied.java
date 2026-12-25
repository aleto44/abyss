package com.example.abyss.play;

import com.example.abyss.item.Device;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Shots;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

/**
 * What an arrow takes along: with a bow in the hand the right button ties something light to it, of what they have with them. A torch burns where it lands, and sets light
 * to what burns; a rope hangs from where the arrow stuck; Quickthorn grows there. It flies slower for it, and falls sooner.
 */
public final class Tied {

    /** What can be tied to one, and how much heavier it is for it, and what of its speed is left. */
    private static final List<Kind> CAN = List.of(Kind.TORCH, Kind.COIL, Kind.QUICKTHORN);

    private final Play play;
    private Kind on;

    Tied(Play play) {
        this.play = play;
    }

    static float speed(Kind k) {
        return k == Kind.QUICKTHORN ? 0.85f : 0.68f;
    }

    static float heavy(Kind k) {
        return k == Kind.QUICKTHORN ? 0.3f : 0.75f;
    }

    /** What is on the arrow that is on the string, or null. */
    public Kind on() {
        return on != null && play.own.hand != null && play.own.hand.kind() == Kind.BOW ? on : null;
    }

    /** Nothing is tied to it any more. */
    public void off() {
        on = null;
    }

    /** The right button, with a bow in the hand: the next thing of theirs that can be tied on, and after the last nothing. False if they have nothing to tie. */
    boolean turns() {
        List<Kind> have = new ArrayList<>();
        for (Kind k : CAN) {
            if (has(k) != null) {
                have.add(k);
            }
        }
        if (!play.aiming.bow() || have.isEmpty()) {
            return false;
        }
        int next = on == null ? 0 : have.indexOf(on) + 1;
        on = next < have.size() ? have.get(next) : null;
        play.heard(on == Kind.TORCH ? Sound.KINDLE : Sound.DIG_LEAVES, play.player.x, play.player.y + 1.3, play.player.z, 0.4f, 1.5f);
        play.say(on == null ? "Taken off the arrow again." : switch (on) {
            case TORCH -> "The torch is tied to the arrow.";
            case COIL -> "The rope's end is tied to the arrow.";
            default -> "The thorn is tied to the arrow.";
        });
        return true;
    }

    private Item has(Kind k) {
        for (Item i : play.own.all()) {
            if (i.kind() == k) {
                return i;
            }
        }
        return null;
    }

    /** The string is let go: it goes along, and isn't theirs any more. */
    void goes(Shots.Shot s) {
        Kind k = on();
        Item i = k == null ? null : has(k);
        on = null;
        if (i == null) {
            return;
        }
        s.tied = play.own.part(i, 1);
        s.heavy = heavy(k);
        s.vx *= speed(k);
        s.vy *= speed(k);
        s.vz *= speed(k);
        if (k == Kind.TORCH) {
            burnt = play.glow.burnt();
            play.glow.torch = Numbers.TORCH_BURNS;
        }
        play.relay();
    }

    /** When the torch that flies would have been lit. */
    private double burnt;

    /** The arrow is where it stays, there, and {@code sticks} in something, or in somebody. */
    void lands(Shots.Shot s, double x, double y, double z, boolean sticks) {
        Item i = s.tied;
        if (i == null) {
            return;
        }
        s.tied = null;
        double v = Math.max(1e-6, s.speed());
        double dx = s.vx / v;
        double dy = s.vy / v;
        double dz = s.vz / v;
        float yaw = (float) Math.atan2(dz, dx);
        double age = play.air.age();
        switch (i.kind()) {
            case TORCH -> {
                Loose l = play.lying.drop(i, x - dx * 0.12, y - dy * 0.12, z - dz * 0.12, yaw, 0, 0, 0, burnt);
                if (sticks) {
                    l.stick(yaw, (float) (-Math.atan2(dy, Math.hypot(dx, dz)) + Math.PI)); // its head where the arrow's is
                }
                for (double in = 0.05; in < 0.6; in += 0.15) {
                    if (play.arts.fire.lights(x + dx * in, y + dy * in, z + dz * in)) {
                        break;
                    }
                }
                play.heard(Sound.KINDLE, x, y, z, 0.6f, 0.9f);
            }
            case COIL -> {
                // Down from where it stuck, on the side it came from.
                for (double back = 0.1; sticks && back < 1.3; back += 0.2) {
                    int bx = (int) Math.floor(x - dx * back);
                    int bz = (int) Math.floor(z - dz * back);
                    int by = (int) Math.floor(y - Math.max(0, dy) * back - 0.05);
                    if (open(bx, by, bz) && open(bx, by - 1, bz) && open(bx, by - 2, bz)) {
                        play.devices.add(new Device(i, bx + 0.5, y, bz + 0.5, (float) Math.atan2(bz + 0.5 - z, bx + 0.5 - x), Math.hypot(bx + 0.5 - x, bz + 0.5 - z), by - 2));
                        play.heard(Sound.DIG_LEAVES, x, y, z, 0.6f, 0.8f);
                        return;
                    }
                }
                play.lying.drop(i, x - dx * 0.3, y - dy * 0.3, z - dz * 0.3, yaw, 0, 0, 0, age);
            }
            default -> {
                Loose l = play.lying.drop(i, x - dx * 0.25, y - dy * 0.25, z - dz * 0.25, yaw, 0, 0, 0, age);
                if (play.prey != null) {
                    play.prey.pit.thrown(l, play.prey);
                }
            }
        }
    }

    private boolean open(int x, int y, int z) {
        int id = play.world.getBlock(x, y, z);
        return id != com.example.abyss.world.World.UNLOADED && id != VoxelType.FINE.ordinal() && !VoxelType.isSolid(id);
    }

    void tick(float dt) {
        if (on == null) {
            return;
        }
        if (on() == null || has(on) == null) {
            on = null;
            return;
        }
        if (on == Kind.TORCH) {
            play.glow.torch -= dt;
            boolean wet = play.player.submerged > 0.62f;
            if (wet || play.glow.torch <= 0) {
                play.say(wet ? "The torch hisses and goes out." : "The torch has burnt down.");
                play.own.part(has(on), 1);
                play.glow.torch = Numbers.TORCH_BURNS;
                on = null;
            }
        }
    }

    /** A torch shines on the string, and on its way. */
    void lights(Lights to) {
        float[] rgb = Numbers.shines(Kind.TORCH);
        float far = Numbers.lights(Kind.TORCH);
        if (on() == Kind.TORCH) {
            double yaw = Math.toRadians(play.player.aimYaw());
            to.moving(play.player.x + Math.cos(yaw) * 0.8, play.player.y + 1.4, play.player.z + Math.sin(yaw) * 0.8, rgb[0], rgb[1], rgb[2], far, play.player);
        }
        for (Shots.Shot s : play.aiming.shots.all()) {
            if (s.tied != null && s.tied.kind() == Kind.TORCH) {
                to.moving(s.x, s.y, s.z, rgb[0], rgb[1], rgb[2], far, s);
            }
        }
    }
}
