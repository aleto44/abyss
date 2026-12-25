package com.example.abyss.art;

import com.example.abyss.life.Flames;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Weapon;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What a hot thing has set alight: small fires that eat what they stand on, a quarter cube at a time, go over to what is dry next to them, and die. There is one of these in a world. */
public final class Fire implements Going {

    /** No more than so many burn at once, and none goes on from where it was lit further than so many steps. */
    private static final int MOST = 48;
    private static final int STEPS = 7;

    private static final class Spot {
        double x;
        double y;
        double z;
        double left;
        double lasts;
        VoxelType of;
        int steps;
        float size;
        int salt;
    }

    private final Field field;
    private final List<Spot> all = new ArrayList<>();
    /** When somebody was burnt last. */
    private final Map<Object, Double> burnt = new HashMap<>();
    private double t;
    private double crackled;

    public Fire(Field field) {
        this.field = field;
    }

    /** How long something burns, in seconds; 0 for what doesn't. Green wood only chars. */
    public static double burns(VoxelType v) {
        return switch (v) {
            case SILK -> 0.5;
            case LEAVES, VINE, CROP -> 1.6;
            case CLOTH, CANVAS, THATCH -> 3;
            case WICKER, LASHING -> 4;
            case DEADWOOD, ROTWOOD -> 5.5;
            case PLANK -> 7;
            case WOOD, BARK, TIMBER -> 6;
            default -> 0;
        };
    }

    /** How easily the fire goes over from it to more of its kind. */
    private static double catches(VoxelType v) {
        return switch (v) {
            case SILK, CROP, THATCH -> 0.8;
            case LEAVES, VINE -> 0.45; // most of it is green
            case CLOTH, CANVAS -> 0.55;
            case DEADWOOD, WICKER, LASHING -> 0.35;
            case PLANK, ROTWOOD -> 0.2;
            default -> 0;
        };
    }

    private VoxelType what(double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int id = field.world().getBlock(bx, by, bz);
        if (id == VoxelType.FINE.id()) {
            id = field.world().getCube(bx, by, bz, FineBlocks.sub((int) ((x - bx) * 4), (int) ((y - by) * 4), (int) ((z - bz) * 4)));
        }
        return id <= 0 ? VoxelType.AIR : VoxelType.byId(id);
    }

    /** Sets light to what is there, if it burns. */
    public boolean lights(double x, double y, double z) {
        return lights(x, y, z, 0);
    }

    private boolean lights(double x, double y, double z, int steps) {
        VoxelType v = what(x, y, z);
        double lasts = burns(v);
        if (lasts <= 0 || VoxelType.isWater(field.world().getBlock((int) Math.floor(x), (int) Math.floor(y + 0.4), (int) Math.floor(z)))) {
            return false;
        }
        for (Spot s : all) {
            if (Math.abs(s.x - x) < 0.3 && Math.abs(s.y - y) < 0.3 && Math.abs(s.z - z) < 0.3) {
                return true;
            }
        }
        if (all.size() >= MOST) {
            return true;
        }
        Spot s = new Spot();
        s.x = x;
        s.y = y;
        s.z = z;
        s.of = v;
        s.lasts = s.left = lasts * (0.7 + 0.6 * Math.random());
        s.steps = steps;
        s.size = (float) (0.6 + 0.5 * Math.random());
        s.salt = (int) (Math.random() * 1000);
        all.add(s);
        if (steps == 0) {
            field.heard(Sound.KINDLE, x, y, z, 0.5f, 1.1f);
        }
        return true;
    }

    /** Water comes down there: what burns within so far, from a little below up to over a head, is out. */
    public void douses(double x, double y, double z, double wide) {
        for (int i = all.size() - 1; i >= 0; i--) {
            Spot s = all.get(i);
            if (Math.hypot(s.x - x, s.z - z) < wide && s.y > y - 3 && s.y < y + 2.6) {
                all.remove(i);
                field.heard(Sound.KINDLE, s.x, s.y, s.z, 0.25f, 1.8f);
            }
        }
    }

    public boolean burns() {
        return !all.isEmpty();
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        for (int i = all.size() - 1; i >= 0; i--) {
            Spot s = all.get(i);
            s.left -= dt;
            if (what(s.x, s.y, s.z) != s.of) {
                all.remove(i); // somebody took it away from under it
                continue;
            }
            if (s.left <= 0) {
                all.remove(i);
                eats(s);
            }
        }
        if (!all.isEmpty() && (crackled -= dt) < 0) {
            crackled = 0.8 + Math.random();
            Spot s = all.get((int) (Math.random() * all.size()));
            field.heard(Sound.KINDLE, s.x, s.y, s.z, 0.3f, 0.7f + (float) Math.random() * 0.3f);
        }
        if (!all.isEmpty()) {
            hurts();
        }
        return true;
    }

    /** What stood there is gone, but for green wood, which only loses a little; and it may have gone over to what is beside it. */
    private void eats(Spot s) {
        boolean green = s.of == VoxelType.WOOD || s.of == VoxelType.BARK || s.of == VoxelType.TIMBER;
        double r = green ? 0.2 : 0.42;
        field.powers().slice().cut(s.x - r, s.y - r, s.z - r, s.x + r, s.y + r, s.z + r, (x, y, z) -> (x - s.x) * (x - s.x) + (y - s.y) * (y - s.y) + (z - s.z) * (z - s.z) < r * r && what(x, y, z) == s.of,
                new float[]{0, 0});
        field.powers().dusts(s.x, s.y, s.z, VoxelType.BASALT, 2, 0.5f); // soot
        double p = catches(s.of);
        if (s.steps >= STEPS) {
            return;
        }
        for (int k = 0; k < 5; k++) {
            if (Math.random() < p) {
                double a = Math.random() * 2 * Math.PI;
                double q = 0.4 + 0.35 * Math.random();
                lights(s.x + Math.cos(a) * q, s.y + (Math.random() * 1.3 - 0.35) * 0.6, s.z + Math.sin(a) * q, s.steps + 1); // sooner up than down
            }
        }
    }

    /** Whoever stands in it is burnt, once a second at most. */
    private void hurts() {
        for (Spot s : all) {
            for (Being b : field.near(s.x, s.y + 0.3, s.z, 0.45)) {
                if (b.dead() || t - burnt.getOrDefault(b.self(), -9.0) < 1) {
                    continue;
                }
                burnt.put(b.self(), t);
                double dx = b.x() - s.x;
                double dy = Math.clamp(s.y + 0.4, b.y() + 0.1, b.y() + b.tall() * 0.8) - s.y - 0.2;
                double dz = b.z() - s.z;
                double n = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz));
                float[] ray = {(float) (dx / n), (float) (dy / n), (float) (dz / n)};
                double x = b.x() - ray[0] * 1.4;
                double y = Math.max(b.y() + 0.1, s.y + 0.2) ;
                double z = b.z() - ray[2] * 1.4;
                Field.Met on = field.touch(x, y, z, new float[]{(float) (dx / Math.max(0.05, Math.hypot(dx, dz))), 0, (float) (dz / Math.max(0.05, Math.hypot(dx, dz)))}, 2, Set.of());
                if (on != null && on.who().self() == b.self()) {
                    field.lands(null, new Field.Blow(Weapon.FIRST_LIGHT, false, false, 0.3f, 0.5f, true), on, x, y, z, ray, ray);
                }
            }
        }
        if (burnt.size() > 40) {
            burnt.values().removeIf(v -> t - v > 2);
        }
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        Flames.at(time);
        for (Spot s : all) {
            float k = (float) Math.min(1, Math.min((s.lasts - s.left) / 0.4, s.left / 0.5));
            if (k > 0.05f) {
                Flames.fire(stage, (float) (s.x - cx), (float) (s.y + 0.08 - cy), (float) (s.z - cz), s.size * k * 1.5f, s.salt);
            }
        }
    }

    @Override
    public void lights(Lights to) {
        for (int i = 0; i < all.size(); i += Math.max(1, all.size() / 5)) {
            Spot s = all.get(i);
            float f = (float) (0.85 + 0.15 * Math.sin(t * 11 + s.salt));
            to.moving(s.x, s.y + 0.5, s.z, f, 0.5f * f, 0.2f * f, 7, s);
        }
    }

    @Override
    public void ends() {
        all.clear();
    }
}
