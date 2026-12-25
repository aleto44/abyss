package com.example.abyss.art;

import com.example.abyss.life.Stage;
import com.example.abyss.life.Weapon;
import com.example.abyss.light.Lights;
import com.example.abyss.sound.Sound;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A cut that The Standing Cut left in the air: a red line that hangs there and cuts whoever comes through it, whoever made it as well. */
public final class HangingCut implements Going {

    public static final double LASTS = 5;

    private final Field field;
    private final User by;
    private final Fan cut;
    private double left = LASTS;
    /** Whom it has cut and who is still in it: they are only cut again once they have been out. */
    private final Set<Object> in = new HashSet<>();
    private boolean fresh = true;
    private final double mx;
    private final double my;
    private final double mz;

    public HangingCut(Field field, User by, Fan cut) {
        this.field = field;
        this.by = by;
        this.cut = cut;
        double r = (cut.near() + cut.far()) / 2;
        mx = cut.x() + cut.f()[0] * r;
        my = cut.y() + cut.f()[1] * r;
        mz = cut.z() + cut.f()[2] * r;
        field.heard(Sound.CHISEL, mx, my, mz, 0.3f, 0.6f);
    }

    @Override
    public boolean tick(float dt) {
        left -= dt;
        if (left <= 0) {
            return false;
        }
        List<Being> near = field.near(mx, my, mz, cut.far() + 1.5);
        Set<Object> now = new HashSet<>();
        for (Being b : near) {
            double angle = through(b);
            if (Double.isNaN(angle)) {
                continue;
            }
            // That very blow met them already, or it has cut them; and whoever only touches its rim isn't cut before they come further in.
            if (fresh || in.contains(b.self()) || strikes(b, angle)) {
                now.add(b.self());
            }
        }
        in.clear();
        in.addAll(now);
        fresh = false;
        return true;
    }

    /** How far round it goes through somebody, or not a number. */
    private double through(Being b) {
        double w = b.wide() + 0.06;
        double best = Double.NaN;
        // Their middle line, and one beside it to each side, against the piece of a disc it is.
        for (int i = 0; i < 5; i++) {
            double ox = i == 1 ? w : i == 2 ? -w : 0;
            double oz = i == 3 ? w : i == 4 ? -w : 0;
            double k = cut.crosses(b.x() + ox, b.y(), b.z() + oz, b.x() + ox, b.y() + b.tall(), b.z() + oz);
            if (k >= 0) {
                best = round(b.x() + ox, b.y() + b.tall() * k, b.z() + oz);
                if (i == 0) {
                    break;
                }
            }
        }
        for (int i = 0; i < 4 && Double.isNaN(best); i++) {
            // One that stands on its edge is met by what is level in them.
            double up = b.y() + b.tall() * (0.2 + 0.22 * i);
            double k = cut.crosses(b.x() - w, up, b.z(), b.x() + w, up, b.z());
            if (k >= 0) {
                best = round(b.x() - w + 2 * w * k, up, b.z());
            } else if ((k = cut.crosses(b.x(), up, b.z() - w, b.x(), up, b.z() + w)) >= 0) {
                best = round(b.x(), up, b.z() - w + 2 * w * k);
            }
        }
        return best;
    }

    private double round(double x, double y, double z) {
        x -= cut.x();
        y -= cut.y();
        z -= cut.z();
        return Math.atan2(x * cut.d()[0] + y * cut.d()[1] + z * cut.d()[2], x * cut.f()[0] + y * cut.f()[1] + z * cut.f()[2]);
    }

    private boolean strikes(Being b, double angle) {
        Set<Object> not = new HashSet<>();
        for (Being o : field.near(mx, my, mz, cut.far() + 1.5)) {
            if (o.self() != b.self()) {
                not.add(o.self());
            }
        }
        for (int i = 0; i < 7; i++) {
            double a = Math.clamp(angle + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 0.08, cut.from(), cut.to());
            float[] ray = cut.ray(a);
            Field.Met on = field.touch(cut.x() + ray[0] * cut.near(), cut.y() + ray[1] * cut.near(), cut.z() + ray[2] * cut.near(), ray, cut.far() - cut.near(), not);
            if (on != null) {
                field.lands(by, new Field.Blow(Weapon.STANDING_CUT, false, false, 1, 1, true), on, cut.x() + ray[0] * cut.near(), cut.y() + ray[1] * cut.near(),
                        cut.z() + ray[2] * cut.near(), ray, cut.moves(a));
                left = Math.max(left - 1, 0.3); // it wears on what it cuts
                return true;
            }
        }
        return false;
    }

    private static final Dots LINE = new Dots(0xff3b46, 1);
    private static final Dots HAZE = new Dots(0x8e1420, 0.8f);

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        float k = (float) Math.min(1, left / 1.2);
        double x = cut.x() - cx;
        double y = cut.y() - cy;
        double z = cut.z() - cz;
        LINE.begin(stage);
        double r = cut.far() * 0.93;
        double step = 0.045 / r;
        int i = 0;
        for (double a = cut.from(); a <= cut.to(); a += step, i++) {
            float[] ray = cut.ray(a);
            // Thin at both ends, and never quite still.
            double end = Math.min(1, Math.min(a - cut.from(), cut.to() - a) / 0.35);
            double off = 0.012 * Math.sin(i * 2.7 + time * 3);
            LINE.dot(x + ray[0] * (r + off), y + ray[1] * (r + off), z + ray[2] * (r + off), (float) (0.018 + 0.026 * end) * k, i);
        }
        LINE.end();
        HAZE.begin(stage);
        for (int j = 0; j < 26; j++) {
            double h = com.example.abyss.life.Sculpt.hash(j, 5, 3);
            double a = cut.from() + (cut.to() - cut.from()) * com.example.abyss.life.Sculpt.hash(j, 1, 9);
            float[] ray = cut.ray(a);
            double q = r * (0.55 + 0.42 * h);
            HAZE.dot(x + ray[0] * q, y + ray[1] * q, z + ray[2] * q, 0.02f * k * (0.4f + (float) h), j);
        }
        HAZE.end();
    }

    @Override
    public void lights(Lights to) {
        to.moving(mx, my, mz, 0.75f, 0.12f, 0.12f, 3.5f, this);
    }
}
