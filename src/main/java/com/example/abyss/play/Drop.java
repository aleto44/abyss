package com.example.abyss.play;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Life;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Stance;
import com.example.abyss.sound.Sound;

/** The drop of blood somebody gives the town's relic: one hand pricks the other over the stone, it falls, and the stone drinks it. Main thread only. */
final class Drop {

    /** Seconds until it falls, and until nothing of it is left on the stone; and until the hands are down again. */
    private static final float PRICKS = 0.62f, DRUNK = 5.5f, HANDS = 1.5f;
    private static final double PULLS = 20;
    private static final int BITS = 9;
    private static final int RED = 0x8c1616;

    private static Figure bit;

    private final Play play;
    private float t = -1;
    private boolean landed;
    /** Where it leaves the hand, and how high the stone is there. */
    private double x, y, z, stone;
    private float open;
    private final Affine[] one = {new Affine()};

    Drop(Play play) {
        this.play = play;
    }

    void falls() {
        t = 0;
        landed = false;
        play.player.faceAim(HANDS);
    }

    private float lands() {
        return PRICKS + (float) Math.sqrt(2 * Math.max(0.05, y - stone) / PULLS);
    }

    void tick(float dt) {
        if (t < 0) {
            return;
        }
        float was = t;
        t += dt;
        if (was < PRICKS && t >= PRICKS) {
            double yaw = Math.toRadians(play.player.facing(1));
            x = play.player.x + Math.cos(yaw) * 0.52;
            y = play.player.y + 1.08;
            z = play.player.z + Math.sin(yaw) * 0.52;
            double ground = play.town == null ? Double.NaN : play.town.folk.ground(x, play.player.y + 0.4, z);
            stone = Double.isNaN(ground) ? play.player.y : ground;
            open = Life.open(play.world, x, y, z);
        }
        if (t >= PRICKS && !landed && t >= lands()) {
            landed = true;
            play.heard(Sound.DROP, x, stone, z, 1, 1);
            play.say("It has your blood. If you die, it may give you back here.");
            play.opening.bled();
        }
        if (t > DRUNK) {
            t = -1;
        }
    }

    /** Puts their hands to it. */
    void hands(Stance s) {
        s.reach = 0;
        if (t < 0 || t > HANDS) {
            return;
        }
        float up = ease(t / 0.35f) * ease((HANDS - t) / 0.45f);
        s.reach = up;
        // The right one is held out; the left comes to it, and goes.
        s.toRight[0] = -1.5f;
        s.toRight[1] = 36;
        s.toRight[2] = 17;
        float off = ease((t - 0.45f) / 0.35f);
        s.toLeft[0] = 1.2f + 7.4f * off;
        s.toLeft[1] = 37.6f - 11 * off;
        s.toLeft[2] = 16 - 13 * off;
    }

    void show(Stage stage, Vector3 camera) {
        if (t < PRICKS) {
            return;
        }
        if (bit == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            float half = (float) (0.5 / 48 / Puppet.UNIT);
            s.put(Sculpt.box(-half, 0, -half, half, 2 * half, half), RED);
            bit = s.finish(2 * half);
        }
        float since = t - PRICKS;
        double fallen = PULLS * since * since / 2;
        if (!landed) {
            cube(stage, camera, x, y - fallen, z, 1.5f, 0);
            cube(stage, camera, x, y - fallen + 0.03, z, 1, 0.5f);
            return;
        }
        float on = t - lands();
        for (int i = 0; i < BITS; i++) {
            // Small ones jump off to all sides; what is left of them lies there, and sinks into the stone.
            float a = i * 2.4f + Sculpt.hash(i, 3, 1);
            float out = i == 0 ? 0 : 0.05f + 0.13f * Sculpt.hash(i, 7, 2);
            float hop = 0.16f + 0.16f * Sculpt.hash(i, 1, 9);
            float k = Math.min(1, on / hop);
            double up = i == 0 ? 0 : 0.35 * 4 * k * (1 - k) * hop;
            float drinks = Math.clamp((on - 0.9f - 2.2f * Sculpt.hash(i, 5, 5)) / 1.4f, 0, 1);
            if (drinks < 1) {
                cube(stage, camera, x + Math.cos(a) * out * k, stone + up - 0.03 * drinks, z + Math.sin(a) * out * k, (i == 0 ? 2.1f : 0.9f + 0.5f * Sculpt.hash(i, 2, 2)) * (1 - 0.35f * drinks), a);
            }
        }
    }

    private void cube(Stage stage, Vector3 camera, double x, double y, double z, float size, float yaw) {
        float dx = (float) (x - camera.x);
        float dy = (float) (y - camera.y);
        float dz = (float) (z - camera.z);
        one[0].stand(dx, dy, dz, yaw, Puppet.UNIT * size);
        stage.add(bit, bit.colours(), 0, one, open, dx, dy, dz, 0.15f);
    }

    private static float ease(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
    }
}
