package com.example.abyss.play;

import com.example.abyss.art.Being;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Jaws;
import com.example.abyss.life.Swing;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Sound;

/**
 * The Glutton's mouth, while the player has it in their hand. It breathes, smacks its lips, and strains towards whatever is alive near by; it opens as wide as it goes when
 * it is drawn back; and when it gets something between its teeth it hangs on to that, worries it, tears loose, and swallows.
 */
final class Maw {

    /** From how near it smells something, in blocks. */
    private static final double SMELLS = 5;
    /** Seconds it takes to swallow. */
    private static final float SWALLOWS = 0.6f;

    final Jaws jaws = new Jaws();
    private final Play play;
    private double t;
    private double bites = -1;
    private double lasts;
    private boolean soft;
    private boolean snapped = true;
    private Object on;
    private int shakes;
    private double prey = 99;
    private double preyYaw;
    private double looked;

    Maw(Play play) {
        this.play = play;
    }

    /** How long it hangs on after a bite, in seconds. */
    static float hangs(Cut c) {
        return c.killed ? 0.62f : c.heavy ? 0.5f : 0.2f;
    }

    /** It has something between its teeth. */
    void bites(Cut c, Object on) {
        bites = 0;
        shakes = 0;
        lasts = c.bitten ? hangs(c) : c.glanced ? 0.05 : 0.14;
        soft = c.opens() && c.met != null && c.met.alive();
        this.on = on;
        snapped = true;
        jaws.chunk = 0;
        jaws.open = Math.min(jaws.open, c.bitten ? 0.42f : 0.2f);
        float big = 1 - 0.1f * size();
        play.heard(Sound.TEETH, c.x, c.y, c.z, c.bitten ? 1 : 0.7f, big * (c.glanced ? 1.5f : 0.75f));
        if (c.bitten) {
            jaws.chunk = c.chunk;
            play.heard(Sound.HIT_BONE, c.x, c.y, c.z, 0.7f, big);
            play.blade.strewn.drips(c.x, c.y, c.z, 0, 0.6f, 0, Math.round(16 + 70 * c.chunk), 3.2f);
        }
    }

    private int size() {
        Weapon w = play.arts.weapon();
        return w == Weapon.GLUTTON ? 0 : w == Weapon.GLUTTON_FED ? 1 : w == Weapon.GLUTTON_FAT ? 2 : 3;
    }

    void tick(float dt) {
        t += dt;
        Swing s = play.blade.swing();
        if (play.own.hand == null || play.own.hand.kind() != Kind.GLUTTON) {
            bites = -1;
            jaws.stops();
            return;
        }
        smells();
        double[] h = play.arts.ground.me.hand();
        float[] f = play.arts.ground.me.looks();
        boolean hungry = prey < SMELLS;
        float near = hungry ? (float) (1 - prey / SMELLS) : 0;
        float open;
        float turn = 0;
        float roll = 0;
        float tongue = 0.25f + 0.55f * near;
        float quick = 9;
        if (bites >= 0) {
            bites += dt;
            open = jaws.chunk > 0 ? 0.32f : 0.02f;
            quick = 30;
            tongue = 0;
            if (bites < lasts) {
                // Like a dog with a rat.
                roll = 0.34f * (float) Math.sin(bites * 30) * (float) Math.min(1, bites * 8);
                turn = 0.4f * (float) Math.sin(bites * 30 + 0.7);
                int n = (int) (bites * 30 / Math.PI);
                if (n > shakes) {
                    shakes = n;
                    worries(n % 2 == 0 ? 1 : -1);
                    if (soft) {
                        play.blade.strewn.drips(h[0] + f[0] * 0.8, h[1] + f[1] * 0.8, h[2] + f[2] * 0.8, n % 2 == 0 ? f[2] : -f[2], 0.4f, n % 2 == 0 ? -f[0] : f[0], 6, 2.6f);
                    }
                }
            } else {
                bites = -1;
                if (jaws.chunk > 0) {
                    jaws.gulp = 0;
                }
            }
        } else if (jaws.gulp >= 0) {
            float was = jaws.gulp;
            jaws.gulp += dt / SWALLOWS;
            // It throws its head up, and it goes down in one.
            open = was < 0.25f ? 0.75f : 0.02f;
            quick = 22;
            tongue = was < 0.55f ? 0 : 1;
            if (was < 0.22f && jaws.gulp >= 0.22f) {
                jaws.chunk = 0;
                play.heard(Sound.SNUFFER_GULP, h[0], h[1], h[2], 0.9f, 1.15f - 0.15f * size());
            }
            if (jaws.gulp >= 1) {
                jaws.gulp = -1;
                looked = t;
            }
        } else if (s.holds()) {
            open = 0.95f + 0.07f * (float) Math.sin(t * 41);
            tongue = 0.8f;
            snapped = false;
        } else if (s.coming()) {
            open = 1;
            tongue = 0.3f;
            quick = 16;
            snapped = false;
        } else if (!snapped) {
            // Nothing: its teeth meet.
            snapped = true;
            open = 0;
            jaws.open = 0.05f;
            play.heard(Sound.TEETH, h[0], h[1], h[2], 0.4f, 1.5f - 0.15f * size());
        } else if (s.wards()) {
            open = 0.55f + 0.05f * (float) Math.sin(t * 23); // it bares its teeth
            tongue = 0;
        } else {
            open = 0.12f + 0.06f * (float) Math.sin(t * 2.1) + near * (0.3f + 0.12f * (float) Math.sin(t * 7));
            // Now and then it smacks its lips.
            double beat = t * (hungry ? 0.8 : 0.27);
            double in = (beat - Math.floor(beat)) / (hungry ? 0.8 : 0.27);
            if (in < 0.36) {
                open = in % 0.18 < 0.09 ? 0.4f : 0;
                quick = 24;
            }
            if (t - looked < 1.4) {
                tongue = 1; // that was good
            }
            if (hungry) {
                turn = (float) Math.clamp(preyYaw, -0.75, 0.75) + 0.05f * (float) Math.sin(t * 19) * near;
                if (Math.floor(t * 3) != Math.floor((t - dt) * 3) && near > 0.3f) {
                    play.blade.strewn.drips(h[0] + f[0] * 0.4, h[1] + 0.4, h[2] + f[2] * 0.4, 0, -0.1f, 0, 0, 0.2f);
                }
            }
        }
        float k = 1 - (float) Math.exp(-dt * quick);
        jaws.open += (open - jaws.open) * k;
        float e = 1 - (float) Math.exp(-dt * (bites >= 0 ? 60 : 8));
        jaws.turn += (turn - jaws.turn) * e;
        jaws.roll += (roll - jaws.roll) * e;
        jaws.tongue += (tongue - jaws.tongue) * (1 - (float) Math.exp(-dt * 7));
        jaws.wags = (float) (Math.sin(t * (2.3 + 5 * near)) * (0.4 + 0.6 * near));
    }

    /** What is alive and nearest, and which way that is from where they look. */
    private void smells() {
        if ((int) (t * 8) == (int) ((t - 1 / 60.0) * 8)) {
            return;
        }
        prey = 99;
        var p = play.player;
        for (Being b : play.arts.ground.near(p.x, p.y + 1, p.z, SMELLS)) {
            double far = Math.hypot(b.x() - p.x, b.z() - p.z);
            if (b.self() == play.arts.ground.me.self() || b.dead() || far >= prey) {
                continue;
            }
            prey = far;
            preyYaw = Math.IEEEremainder(Math.toRadians(p.yaw) - Math.atan2(b.z() - p.z, b.x() - p.x), 2 * Math.PI);
        }
    }

    /** Whoever it hangs on is thrown from side to side. */
    private void worries(float left) {
        if (on instanceof Town.Met m) {
            play.town.folk.worried(m.who(), left);
        } else if (on instanceof com.example.abyss.mob.Pit.Met m) {
            play.prey.pit.worried(m, left);
        }
    }
}
