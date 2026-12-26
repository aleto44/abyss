package com.example.abyss.sound;

import com.example.abyss.life.Din;
import com.example.abyss.world.gen.island.TownMap;

import java.util.Random;

/** The town, the port, the ropeway and the lifts, as {@link Din} tells of them. */
final class TownSounds implements Din.Ear {

    /** People within so many blocks of the ears make the murmur, and so many are a crowd. */
    private static final double CROWD_WITHIN = 45;
    private static final float CROWD = 25;

    private final Random random = new Random(2);
    private final Mixer mixer;
    private final PlayerSounds.Heard heard;
    private double x;
    private double y;
    private double z;
    /** Those near, and where the middle of them is. */
    private float people;
    private double midX;
    private double midY;
    private double midZ;
    /** Which lift cars were on their way. */
    private final boolean[] ran = new boolean[512];
    private double[] quay;

    TownSounds(Mixer mixer, PlayerSounds.Heard heard) {
        this.mixer = mixer;
        this.heard = heard;
    }

    void setMap(TownMap map) {
        quay = new double[]{map.site.quay().x(), 1, map.site.quay().z()};
    }

    /** Before anyone is told of: where the ears are. */
    void begin(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        people = 0;
        midX = midY = midZ = 0;
    }

    /** Once everyone was told of. */
    void end() {
        if (people > 0.5f) {
            mixer.hold(Sound.TOWN_MURMUR, 0, midX / people, midY / people, midZ / people, (float) Math.sqrt(Math.min(1, people / CROWD)), 1);
        }
        if (quay != null) {
            mixer.hold(Sound.HARBOUR, 0, quay[0], quay[1], quay[2], 1, 1);
        }
    }

    @Override
    public void person(double px, double py, double pz) {
        double away = Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z));
        if (away < CROWD_WITHIN) {
            // Less and less towards the edge, so nobody comes in or goes out all at once.
            double much = 1 - away / CROWD_WITHIN;
            people += (float) much;
            midX += px * much;
            midY += py * much;
            midZ += pz * much;
        }
    }

    @Override
    public void burns(int which, double px, double py, double pz, float big) {
        mixer.hold(Sound.FIRE, which, px, py, pz, big, 0.9f + 0.03f * (which & 7));
    }

    @Override
    public void bell(double px, double py, double pz) {
        heard.once(Sound.TOWN_BELL, px, py, pz, 1, 1);
    }

    @Override
    public void calls(Din.Call call, double px, double py, double pz, float size) {
        Sound s = switch (call) {
            case GOAT -> Sound.GOAT_BLEAT;
            case SHEEP -> Sound.SHEEP_BLEATS;
            case HEN -> Sound.HEN_CLUCKS;
            case HEN_SCARED -> Sound.HEN_SQUAWKS;
            case DOG -> Sound.DOG_BARKS;
            case CAT -> Sound.CAT_MEOWS;
            case CAT_SCARED -> Sound.CAT_HISSES;
            case GULL -> Sound.GULL_CRIES;
            case SWALLOW -> Sound.SWALLOW_TWITTERS;
            case BONEDROPPER -> Sound.BONEDROPPER_CALLS;
            case WINGS -> Sound.WINGS_CLAP;
        };
        if ((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z) < s.far * s.far) {
            // The bigger it is, the lower.
            heard.once(s, px, py, pz, 0.7f + 0.3f * random.nextFloat(), Math.clamp(2 - size, 0.8f, 1.2f) * (0.93f + 0.14f * random.nextFloat()));
        }
    }

    @Override
    public void did(Din.Work work, double px, double py, double pz) {
        Sound s = switch (work) {
            case STEP -> Sound.TOWN_STEP;
            case VOICE -> Sound.TOWN_VOICE;
            case HAMMER -> Sound.TOWN_HAMMER;
            case SAW -> Sound.TOWN_SAW;
            case CHOP -> Sound.TOWN_CHOP;
            case SCRAPE -> Sound.TOWN_SCRAPE;
            case DIG -> Sound.TOWN_DIG;
            case KINDLE -> Sound.KINDLE;
            case SNORE -> Sound.TOWN_SNORE;
        };
        float off = work == Din.Work.VOICE ? 0.35f : 0.12f;
        heard.once(s, px, py, pz, 0.8f + 0.2f * random.nextFloat(), 1 - off / 2 + off * random.nextFloat());
    }

    @Override
    public void treads(double px, double py, double pz, float loud) {
        heard.once(Sound.TOWN_STEP, px, py, pz, loud * (0.85f + 0.15f * random.nextFloat()), 0.94f + 0.12f * random.nextFloat());
    }

    @Override
    public void runs(Din.Engine engine, int which, double px, double py, double pz, float speed) {
        Sound s = switch (engine) {
            case LIFT -> Sound.LIFT;
            case ROPEWAY -> Sound.ROPEWAY;
            case CAPSTAN -> Sound.CAPSTAN;
            case WINDLASS -> Sound.WINDLASS;
            case SAW_PIT -> Sound.TOWN_SAW;
            case BELLOWS -> Sound.BELLOWS;
            case CART -> Sound.CART;
            case SHIP -> Sound.SHIP;
        };
        if (engine == Din.Engine.SAW_PIT) {
            // Heard at the fastest of each stroke.
            boolean fast = speed > 0.55f;
            if (fast && !ran[which & 511]) {
                heard.once(s, px, py, pz, 1, 0.8f);
            }
            ran[which & 511] = fast || speed > 0.35f && ran[which & 511];
            return;
        }
        if (speed > 0.03f) {
            mixer.hold(s, which, px, py, pz, speed, engine == Din.Engine.SHIP ? 1 : 0.75f + 0.25f * speed);
        }
        if (engine == Din.Engine.LIFT) {
            boolean goes = speed > (ran[which & 511] ? 0.02f : 0.3f);
            if (ran[which & 511] && !goes) {
                heard.once(Sound.LIFT_STOP, px, py, pz, 1, 1);
            }
            ran[which & 511] = goes;
        }
    }
}
