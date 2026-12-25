package com.example.abyss.sound;

import com.example.abyss.sound.Placeholders.Recipe;

import java.util.Locale;

import static com.example.abyss.sound.Placeholders.after;
import static com.example.abyss.sound.Placeholders.air;
import static com.example.abyss.sound.Placeholders.all;
import static com.example.abyss.sound.Placeholders.breath;
import static com.example.abyss.sound.Placeholders.bursts;
import static com.example.abyss.sound.Placeholders.hit;
import static com.example.abyss.sound.Placeholders.hum;
import static com.example.abyss.sound.Placeholders.notes;
import static com.example.abyss.sound.Placeholders.ring;
import static com.example.abyss.sound.Placeholders.stroke;
import static com.example.abyss.sound.Placeholders.turning;

/**
 * Every sound in the game. All of them are placeholders so far, or silent until there is a file: voices, of people and of the surface's animals.
 * <p>
 * <b>To replace one</b>, name a file after it ({@link #file}: {@code BED_THROAT} is {@code bed-throat}), {@code .wav} or
 * {@code .ogg}, and put it in {@code src/main/resources/sounds}, or, to try it out without building, in {@code .abyss/sounds} in the
 * home folder and say {@code /sound reload}. Nothing else changes: the recipe here is then no longer used. How loud it is in the
 * game and how far it carries stay the numbers here.
 */
public enum Sound {

    // ---- The background of each layer: heard everywhere in it, from nowhere in particular.
    BED_SURFACE(bed(0.13f), all(air(300, 1200, 0.5f, 0.17), air(150, 500, 0.3f, 0.08))),
    BED_EDGE(bed(0.30f), all(air(150, 700, 0.6f, 0.17), hum(0.25f, 110), notes(4, 700, 950, 0.8, 0.5, 0.3f))),
    BED_FOREST(bed(0.32f), all(air(400, 2400, 0.35f, 0.25), hum(0.25f, 147), notes(14, 300, 500, 0.9, 0.08, 0.5f))),
    BED_GARDENS(bed(0.28f), all(air(700, 2400, 0.15f, 0.17), hum(0.5f, 196, 294), notes(10, 1100, 1700, 0.9, 0.35, 0.25f))),
    BED_THROAT(bed(0.38f), all(air(90, 320, 0.9f, 0.08), hum(0.35f, 65, 98))),
    BED_ABOVE_CLOUD(bed(0.26f), all(air(200, 600, 0.35f, 0.08), hum(0.5f, 262, 392))),
    BED_UNDER_CLOUD(bed(0.36f), all(air(800, 2000, 0.45f, 0.08), bursts(110, 900, 2200, 0.03, 0.7f))),
    BED_SPLINTERS(bed(0.30f), all(air(100, 400, 0.4f, 0.17), hum(0.3f, 82), notes(7, 110, 190, 1.35, 0.7, 0.6f))),
    BED_HANGING_FOREST(bed(0.30f), all(air(300, 900, 0.35f, 0.17), hum(0.35f, 123, 185), notes(7, 560, 700, 1.0, 0.35, 0.3f))),
    BED_OCEANIA(bed(0.30f), all(air(120, 500, 0.7f, 0.17), hum(0.3f, 73, 110))),
    BED_DRAIN(bed(0.38f), all(air(200, 1500, 0.7f, 0.5), hum(0.3f, 55, 58))),
    BED_BOILER(bed(0.36f), all(air(60, 260, 0.7f, 0.25), air(2500, 5000, 0.08f, 0.33), notes(26, 130, 260, 1.6, 0.1, 0.6f))),
    BED_SOURCE(bed(0.34f), hum(1, 49, 73, 98)),
    /** On top of the layer's own, wherever it is closed in: a cave, a room. */
    BED_CAVE(bed(0.26f), all(air(80, 220, 0.5f, 0.08), notes(5, 700, 1500, 0.85, 0.18, 0.5f))),
    /** With the ears under water; everything else is dulled. */
    BED_UNDER_WATER(bed(0.40f), all(air(50, 220, 0.8f, 0.17), notes(9, 200, 420, 1.7, 0.12, 0.3f))),

    /** On top of it at night: crickets and whatever calls far off, down to the Gardens, and below that what little there is. */
    BED_NIGHT(bed(0.26f), all(bursts(150, 3600, 4300, 0.018, 0.5f), notes(5, 420, 460, 0.82, 0.42, 0.5f), air(200, 700, 0.12f, 0.08))),
    BED_NIGHT_BELOW(bed(0.22f), all(air(70, 240, 0.35f, 0.08), notes(4, 240, 330, 0.7, 0.9, 0.5f))),

    // ---- The air.
    WIND(bed(0.15f), all(air(160, 600, 0.9f, 0.08), air(250, 800, 0.4f, 0.25))),
    BREATH_OUT(bed(0.60f), all(air(110, 480, 0.9f, 0.17), hum(0.2f, 87))),
    BREATH_IN(bed(0.55f), all(air(250, 1000, 0.7f, 0.17), hum(0.3f, 156))),
    BREATH_WARNING(bed(0.45f), turning(1.5, 62, 0.9, 60, 180, 0.25f)),
    ERUPTION(bed(0.80f), all(air(45, 260, 0.9f, 0.5), bursts(60, 150, 1200, 0.09, 0.6f))),
    ERUPTION_BURST(event(4, 1, 12_000), all(hit(48, 40, 300, 0.7f, 0.9))),

    // ---- Water, and what else runs. Each comes from where it is.
    STREAM(from(0.40f, 3, 48), all(air(700, 2400, 0.25f, 0.5), notes(90, 450, 1200, 1.5, 0.06, 0.5f))),
    WATERFALL(from(0.75f, 10, 420), all(air(250, 3200, 0.8f, 0.5), air(80, 250, 0.4f, 0.25))),
    LAPPING(from(0.22f, 2, 24), all(air(200, 700, 0.08f, 0.33), notes(12, 220, 420, 1.5, 0.16, 0.5f))),
    SEA(from(0.55f, 10, 80), s -> s.swell(s.noise(150, 1100), 1 / 6.0, 0.8f)),
    WHIRLPOOL(from(0.90f, 60, 1400), all(air(80, 600, 0.9f, 0.5), hum(0.3f, 52))),
    LAVA(from(0.40f, 3, 40), all(air(50, 200, 0.4f, 0.25), notes(18, 70, 140, 1.7, 0.22, 0.9f))),

    // ---- The player.
    FALLING(bed(0.70f), all(air(300, 1500, 0.9f, 0.58), air(90, 300, 0.4f, 0.33))),
    LAND_SOFT(event(0.25, 0.35f, 12), hit(110, 200, 900, 0.5f, 0.05)),
    LAND(event(0.4, 0.60f, 24), hit(85, 150, 900, 0.6f, 0.08)),
    LAND_HARD(event(0.7, 1.00f, 60), hit(58, 80, 1200, 0.8f, 0.14)),
    SWIM(event(0.7, 0.35f, 16), all(stroke(300, 1400), notes(5, 300, 600, 1.6, 0.08, 0.5f))),
    SPLASH(event(0.9, 0.70f, 40), all(s -> s.fade(s.noise(400, 2600), 0.01, 0.13), notes(9, 350, 900, 1.6, 0.07, 0.4f))),
    SURFACING(event(0.6, 0.40f, 16), all(s -> s.fade(s.noise(600, 2600), 0.12, 0.1), notes(7, 500, 1100, 1.4, 0.05, 0.4f))),

    STEP_STONE(step(), hit(190, 900, 2600, 0.55f, 0.022)),
    STEP_RUBBLE(step(), all(hit(150, 700, 3000, 0.5f, 0.03), bursts(6, 1200, 3200, 0.02, 0.8f))),
    STEP_EARTH(step(), hit(95, 150, 700, 0.6f, 0.035)),
    STEP_SAND(step(), s -> s.fade(s.noise(900, 3500), 0.03, 0.05)),
    STEP_WOOD(step(), hit(260, 300, 1100, 0.25f, 0.035)),
    STEP_LEAVES(step(), bursts(9, 900, 2200, 0.03, 0.8f)),
    STEP_SOFT(step(), hit(70, 90, 320, 0.5f, 0.05)),
    STEP_GLASS(step(), ring(0.04, 1250, 1870)),
    STEP_METAL(step(), ring(0.05, 520, 830, 1290)),
    STEP_WATER(step(), all(s -> s.fade(s.noise(400, 1800), 0.02, 0.06), notes(4, 400, 800, 1.7, 0.05, 0.6f))),

    DIG_STONE(dig(), all(hit(150, 600, 2800, 0.8f, 0.05), bursts(8, 900, 2800, 0.03, 0.4f))),
    DIG_RUBBLE(dig(), all(hit(120, 500, 3000, 0.7f, 0.05), bursts(14, 800, 3200, 0.03, 0.6f))),
    DIG_EARTH(dig(), hit(80, 120, 900, 0.9f, 0.07)),
    DIG_SAND(dig(), s -> s.fade(s.noise(700, 3200), 0.05, 0.09)),
    DIG_WOOD(dig(), all(hit(210, 300, 1400, 0.5f, 0.06), bursts(4, 600, 2000, 0.03, 0.5f))),
    DIG_LEAVES(dig(), bursts(18, 800, 2000, 0.04, 0.8f)),
    DIG_SOFT(dig(), hit(62, 80, 420, 0.8f, 0.08)),
    DIG_GLASS(dig(), all(ring(0.07, 1400, 2090, 2650), bursts(7, 2000, 4500, 0.02, 0.4f))),
    DIG_METAL(dig(), ring(0.12, 430, 710, 1120)),

    PLACE_STONE(place(), hit(130, 500, 1600, 0.35f, 0.04)),
    PLACE_RUBBLE(place(), all(hit(115, 500, 2000, 0.4f, 0.04), bursts(5, 900, 2600, 0.02, 0.5f))),
    PLACE_EARTH(place(), hit(75, 100, 500, 0.4f, 0.05)),
    PLACE_SAND(place(), s -> s.fade(s.noise(600, 2200), 0.01, 0.05)),
    PLACE_WOOD(place(), hit(180, 250, 900, 0.2f, 0.05)),
    PLACE_LEAVES(place(), bursts(7, 1200, 3200, 0.04, 0.8f)),
    PLACE_SOFT(place(), hit(58, 80, 260, 0.3f, 0.06)),
    PLACE_GLASS(place(), ring(0.05, 1050, 1570)),
    PLACE_METAL(place(), ring(0.09, 360, 590)),
    /** A blow on a block that holds. */
    STRIKE(event(0.2, 0.45f, 32), hit(240, 900, 3200, 0.5f, 0.025)),

    // ---- What powers and powder do to the world, and the rubble of it.
    /** Near by the crack and the pieces; what is heard a long way off is only the roll of it. */
    BLAST(event(1.8, 0.80f, 240), all(hit(52, 40, 1400, 1, 0.13), breath(700, 4200, 0.001, 0.04, 0.8f), after(0.15, 0.25f, bursts(26, 500, 2600, 0.03, 0.6f)))),
    BLAST_ROLLS(event(5, 0.75f, 1200), all(breath(32, 200, 0.05, 0.55, 1), after(0.7, 0.55f, breath(40, 260, 0.2, 0.5, 1)), after(1.8, 0.3f, breath(35, 170, 0.35, 0.7, 1)))),
    FUSE(from(0.26f, 2, 20), all(air(1700, 3000, 0.25f, 13), bursts(48, 700, 2000, 0.02, 1))),
    ROCK_SPLITS(event(1.2, 0.75f, 130), all(hit(170, 500, 3200, 1, 0.03), after(0.06, 0.45f, breath(180, 1500, 0.2, 0.2, 1)), bursts(14, 400, 2400, 0.03, 0.4f))),
    ROCK_CRUMBLES(event(2.6, 0.35f, 28), all(breath(500, 2800, 0.5, 0.6, 0.7f), bursts(70, 900, 3000, 0.014, 0.5f))),
    ROCK_TEARS(event(1.3, 0.70f, 70), all(hit(62, 80, 700, 0.8f, 0.14), turning(9, 95, 0.8, 150, 1000, 0.6f))),
    ROCK_SET_DOWN(event(0.9, 0.70f, 64), all(hit(48, 60, 500, 0.8f, 0.12), breath(300, 1600, 0.02, 0.1, 0.5f))),
    GROWTH_HURRIES(event(2.4, 0.38f, 32), all(turning(4, 170, 1.3, 200, 900, 0.3f), bursts(34, 700, 2600, 0.04, 0.5f))),
    ROCK_LANDS(event(0.6, 0.70f, 90), all(hit(90, 250, 2200, 0.9f, 0.055), bursts(5, 700, 2400, 0.03, 0.4f))),
    EARTH_LANDS(event(0.4, 0.45f, 40), hit(60, 90, 520, 0.9f, 0.06)),
    TIMBER_LANDS(event(0.55, 0.55f, 64), all(hit(180, 300, 1500, 0.4f, 0.045), after(0.13, 0.5f, hit(290, 400, 1700, 0.3f, 0.03)))),
    ROCK_PLUNGES(event(1.4, 0.70f, 76), all(hit(55, 60, 500, 0.7f, 0.1), breath(300, 2200, 0.03, 0.2, 0.8f), notes(10, 160, 420, 1.5, 0.09, 0.5f))),
    /** Chips that rattle down. */
    PATTER(event(0.5, 0.26f, 22), bursts(16, 1000, 3000, 0.03, 0.8f)),
    /** A piece as big as a chair goes by in the air. */
    ROCK_WHIRRS(from(0.40f, 3, 34), s -> s.swell(s.noise(220, 1100), 7, 0.7f)),

    // ---- What is handled, by what it is made of: taken up, and dropped or laid down ({@link Matter}).
    TAKE_METAL(take(), all(ring(0.028, 1350, 2240), hit(500, 900, 3000, 0.4f, 0.01))),
    TAKE_WOOD(take(), hit(330, 400, 1500, 0.4f, 0.02)),
    TAKE_CLOTH(take(), breath(500, 2600, 0.06, 0.05, 1)),
    TAKE_STONE(take(), all(hit(215, 700, 2400, 0.8f, 0.012), after(0.05, 0.6f, breath(900, 2600, 0.03, 0.04, 1)))),
    TAKE_CLAY(take(), ring(0.03, 1050, 1720)),
    TAKE_PAPER(take(), bursts(6, 1100, 2700, 0.035, 0.8f)),
    TAKE_SOFT(take(), hit(120, 150, 700, 0.6f, 0.03)),
    TAKE_BONE(take(), all(hit(640, 700, 2400, 0.3f, 0.013), after(0.07, 0.5f, hit(820, 800, 2400, 0.3f, 0.01)))),
    DROP_METAL(drop(), all(ring(0.055, 860, 1390, 2310), after(0.14, 0.45f, ring(0.04, 980, 1580)), after(0.23, 0.2f, ring(0.03, 1120, 1720)))),
    DROP_WOOD(drop(), all(hit(230, 300, 1300, 0.4f, 0.035), after(0.11, 0.4f, hit(300, 400, 1500, 0.3f, 0.025)))),
    DROP_CLOTH(drop(), all(hit(85, 110, 520, 0.9f, 0.04), breath(400, 1700, 0.02, 0.05, 0.4f))),
    DROP_STONE(drop(), all(hit(165, 600, 2600, 0.8f, 0.028), after(0.12, 0.4f, hit(210, 700, 2600, 0.8f, 0.02)))),
    DROP_CLAY(drop(), all(ring(0.045, 740, 1210), hit(210, 400, 1600, 0.4f, 0.02), after(0.12, 0.35f, ring(0.03, 820, 1340)))),
    DROP_PAPER(drop(), all(hit(150, 300, 1300, 0.8f, 0.02), bursts(7, 1400, 3800, 0.03, 0.4f))),
    DROP_SOFT(drop(), hit(68, 100, 620, 1, 0.045)),
    DROP_BONE(drop(), all(hit(520, 600, 2200, 0.3f, 0.018), after(0.1, 0.6f, hit(640, 700, 2200, 0.3f, 0.014)), after(0.17, 0.35f, hit(700, 700, 2200, 0.3f, 0.012)))),
    /** What two people carry, on top of what it is made of. */
    HEAVY_LANDS(event(0.6, 0.65f, 60), hit(47, 60, 380, 0.7f, 0.09)),
    PLOP(event(0.45, 0.35f, 20), all(notes(3, 260, 520, 1.7, 0.09, 0.8f), breath(500, 2200, 0.01, 0.05, 0.5f))),
    BAG_OPENS(event(0.7, 0.24f, 8), all(ring(0.02, 1650, 2500), after(0.08, 0.8f, breath(250, 1500, 0.12, 0.12, 1)))),
    BAG_RUSTLES(event(0.4, 0.20f, 6), all(breath(300, 1700, 0.09, 0.07, 0.8f), bursts(5, 900, 2800, 0.03, 0.4f))),
    HOOK_ON(event(0.16, 0.22f, 9), all(ring(0.016, 2350, 3240), after(0.05, 0.5f, ring(0.012, 2600, 3500)))),
    WEAR(event(0.9, 0.24f, 8), all(breath(260, 1500, 0.2, 0.12, 1), after(0.35, 0.7f, breath(350, 1900, 0.12, 0.1, 1)))),
    LID(event(0.8, 0.34f, 18), all(turning(9, 310, 1.15, 400, 1300, 0.25f), after(0.55, 1.4f, hit(150, 250, 1100, 0.5f, 0.04)))),
    PAGE(event(0.45, 0.20f, 6), all(breath(800, 2500, 0.2, 0.04, 0.9f), after(0.24, 0.5f, hit(260, 500, 1800, 0.9f, 0.015)))),

    // ---- Artifacts at work.
    ROPE_RUNS(event(1.6, 0.34f, 24), all(breath(400, 2000, 0.1, 0.45, 0.8f), bursts(16, 200, 1100, 0.04, 0.6f))),
    PEG_DRIVEN(event(0.45, 0.60f, 64), all(ring(0.06, 1850, 2790), hit(240, 700, 2600, 0.5f, 0.02))),
    NAIL_HOLDS(event(1.8, 0.50f, 44), all(ring(0.35, 220, 331, 523), hit(70, 90, 600, 0.6f, 0.08))),
    DOOR_THROUGH(event(0.8, 0.36f, 14), all(breath(90, 700, 0.22, 0.07, 1), after(0.24, 0.8f, hit(74, 80, 400, 0.4f, 0.06)))),
    /** All there is to hear is drawn in, and is gone. */
    QUIET_OPENS(event(1, 0.30f, 10), all(breath(200, 2000, 0.5, 0.05, 1), s -> Synth.scaled(s.fade(s.tone(620), 0.5, 0.05), 0.25f))),
    QUIET_SHUTS(event(0.2, 0.28f, 10), hit(410, 300, 1200, 0.3f, 0.02)),
    BUCKET_POURED(event(1.4, 0.42f, 26), all(breath(400, 2000, 0.1, 0.3, 0.7f), notes(14, 260, 700, 1.7, 0.09, 0.6f))),
    /** Water that falls up. */
    WATER_RISES(from(0.32f, 2.5f, 32), all(air(500, 1900, 0.2f, 0.5), notes(70, 240, 620, 1.9, 0.1, 0.5f))),
    SWARMS(event(1, 0.42f, 24), all(s -> Synth.scaled(s.fade(shaken(s, 172, 43, 0.8f), 0.12, 0.35), 0.5f), breath(900, 3200, 0.12, 0.35, 0.5f))),
    MIST_GATHERS(event(1.5, 0.22f, 10), breath(250, 1100, 0.6, 0.3, 1)),
    MEMBRANE_FILLS(event(0.45, 0.36f, 20), all(hit(125, 180, 1300, 0.9f, 0.04), after(0.08, 0.4f, bursts(6, 200, 1000, 0.04, 0.8f)))),
    SUCKERS(event(0.18, 0.20f, 8), notes(2, 300, 460, 1.8, 0.05, 1)),
    /** Something settles in, for good: two beats, and what is soft moving. */
    GROWS_IN(event(1.6, 0.34f, 8), all(hit(54, 60, 240, 0.4f, 0.07), after(0.22, 0.7f, hit(48, 60, 220, 0.4f, 0.07)), after(0.85, 0.8f, hit(54, 60, 240, 0.4f, 0.07)), after(1.07, 0.55f, hit(48, 60, 220, 0.4f, 0.07)), breath(150, 700, 0.4, 0.3, 0.3f))),

    // ---- Money, however much: put down once. It is heard often, so it is short and says nothing more.
    COINS(event(0.22, 0.20f, 10), all(hit(210, 250, 900, 0.3f, 0.025), s -> Synth.scaled(ring(0.022, 1480, 2310).make(s), 0.4f))),

    // ---- Light, and what gives it.
    FIRE(from(0.30f, 2, 18), all(air(140, 600, 0.25f, 0.6), bursts(46, 900, 3200, 0.018, 0.8f))),
    TORCH(from(0.16f, 1.5f, 14), all(air(180, 700, 0.5f, 2.4), bursts(14, 1200, 3000, 0.015, 0.5f))),
    FLARE(from(0.55f, 3, 60), all(air(900, 2600, 0.7f, 3.1), bursts(60, 900, 2800, 0.02, 0.5f))),
    FLARE_CATCHES(event(0.9, 0.80f, 60), all(hit(140, 600, 2400, 0.9f, 0.16), s -> s.fade(s.noise(1000, 2800), 0.02, 0.5))),
    KINDLE(event(0.5, 0.30f, 16), all(bursts(3, 2600, 5200, 0.02, 0.9f), s -> s.fade(s.noise(300, 1300), 0.12, 0.2))),
    HISS(event(0.8, 0.45f, 18), s -> s.fade(s.noise(1000, 2700), 0.01, 0.28)),
    SHUTTER(event(0.18, 0.28f, 10), all(ring(0.018, 1900, 2700), hit(420, 900, 2600, 0.3f, 0.012))),
    NOON_OPENS(event(1.4, 0.45f, 24), all(hit(300, 300, 1200, 0.3f, 0.02), s -> s.fade(s.tone(784), 0.5, 0.5), s -> s.fade(s.tone(1175), 0.7, 0.4))),
    DARK_FALLS(event(1.2, 0.45f, 18), all(s -> s.fade(s.noise(60, 260), 0.35, 0.4), s -> s.fade(s.tone(58), 0.3, 0.5))),
    THORNS_GROW(event(1.1, 0.60f, 40), all(bursts(22, 700, 3000, 0.02, 0.8f), turning(7, 180, 1.2, 250, 1100, 0.3f))),
    THORNS_TEAR(event(0.4, 0.40f, 24), all(bursts(9, 700, 2400, 0.03, 0.8f), s -> Synth.scaled(s.fade(s.noise(400, 1800), 0.05, 0.12), 0.6f))),
    STONE_SKIPS(event(0.3, 0.75f, 46), all(ring(0.05, 1240, 2010), hit(480, 900, 3200, 0.5f, 0.02))),
    THUNDER_IN(event(1.2, 0.60f, 30), all(s -> s.fade(s.noise(50, 420), 0.9, 0.08), s -> s.fade(s.tone(49), 0.8, 0.15))),
    THUNDER(event(2.6, 1, 260), all(hit(44, 50, 900, 1, 0.5), s -> s.fade(s.noise(40, 260), 0.02, 0.9), s -> Synth.scaled(s.fade(s.noise(1200, 5200), 0.005, 0.09), 0.7f))),
    /** Quills, on somebody who runs. */
    RATTLE(event(0.34, 0.30f, 26), all(bursts(12, 1100, 2900, 0.016, 0.6f), s -> Synth.scaled(s.fade(s.noise(900, 2400), 0.05, 0.1), 0.6f))),
    /** Teeth, of somebody who is cold. */
    TEETH(event(0.9, 0.34f, 22), all(bursts(15, 1100, 2300, 0.030, 0.9f), bursts(13, 600, 1100, 0.034, 0.7f))),
    LIE_DOWN(event(0.7, 0.30f, 10), s -> s.fade(s.noise(300, 1500), 0.14, 0.2)),
    // ---- The delvers' house: a helmet put on, seen to and let go of; a drop of blood; a name cut into stone.
    HELMET_ON(event(0.9, 0.55f, 14), all(s -> s.fade(s.noise(140, 900), 0.16, 0.12), hit(130, 260, 1500, 0.5f, 0.06))),
    HELMET_RING(event(0.35, 0.40f, 14), all(ring(0.045, 610, 930), hit(260, 700, 2600, 0.3f, 0.015))),
    HELMET_TAP(event(0.3, 0.45f, 16), ring(0.06, 410, 655)),
    DROP(event(0.5, 0.40f, 14), all(notes(2, 420, 760, 1.5, 0.09, 0.6f), hit(180, 300, 1200, 0.3f, 0.03))),
    CHISEL(event(0.3, 0.45f, 40), all(ring(0.03, 1180, 1790), bursts(5, 1400, 3400, 0.02, 0.4f))),

    // ---- Fighting: what goes through the air, and what it meets.
    /** A sudden wind out of something small; softly, a breath. */
    GUST(event(1.6, 0.5f, 40), all(s -> s.fade(s.noise(120, 800), 0.2, 0.45), s -> Synth.scaled(s.fade(s.noise(900, 2600), 0.12, 0.25), 0.3f))),
    SWISH(event(0.5, 0.36f, 22), s -> s.fade(s.noise(260, 1100), 0.16, 0.1)),
    HIT_FLESH(event(0.3, 0.55f, 34), all(hit(72, 110, 520, 0.7f, 0.04), s -> Synth.scaled(s.fade(s.noise(320, 1300), 0.03, 0.09), 0.55f))),
    HIT_BONE(event(0.35, 0.60f, 40), all(hit(210, 500, 2100, 0.6f, 0.02), bursts(5, 900, 2600, 0.018, 0.6f))),
    HIT_SHELL(event(0.35, 0.55f, 60), all(hit(310, 500, 1900, 0.6f, 0.03), hit(140, 200, 900, 0.5f, 0.05))),
    SHELL_CRACKS(event(0.6, 0.65f, 70), all(hit(240, 500, 2400, 0.7f, 0.03), bursts(14, 900, 3200, 0.028, 0.9f))),
    HIT_PLATE(event(0.9, 0.60f, 95), all(ring(0.16, 420, 1015), ring(0.07, 1570, 2290), hit(110, 200, 1200, 0.7f, 0.05))),
    /** Iron plates at a step. */
    CLANK(event(0.4, 0.26f, 60), all(ring(0.05, 540, 860), ring(0.035, 1240, 1730), bursts(4, 700, 2300, 0.03, 0.45f))),
    /** Hard leather at a step. */
    CREAK(event(0.3, 0.12f, 12), s -> Synth.scaled(turning(6, 310, 1.3, 380, 1200, 0.18f).make(s), 0.7f)),
    HIT_WOOD(event(0.3, 0.50f, 40), all(hit(430, 500, 1900, 0.5f, 0.025), hit(190, 300, 1100, 0.5f, 0.04))),
    WOOD_BREAKS(event(0.6, 0.60f, 50), all(hit(260, 400, 2200, 0.7f, 0.03), bursts(10, 600, 2600, 0.03, 0.8f))),
    ROCK_HIT(event(0.3, 0.45f, 44), all(hit(520, 800, 2800, 0.5f, 0.02), bursts(4, 1200, 3000, 0.02, 0.4f))),
    BOW_DRAW(event(0.9, 0.18f, 9), turning(5, 260, 1.5, 300, 1000, 0.4f)),
    BOW_LOOSE(event(0.35, 0.45f, 32), all(ring(0.03, 185, 262), hit(320, 600, 2400, 0.4f, 0.014))),
    ARROW_STICKS(event(0.3, 0.45f, 34), all(hit(260, 400, 1700, 0.7f, 0.02), ring(0.03, 340, 455))),
    ARROW_CLATTERS(event(0.5, 0.35f, 28), all(hit(760, 900, 2900, 0.4f, 0.014), bursts(4, 700, 2200, 0.05, 0.6f))),

    // ---- The town.
    TOWN_BELL(event(5, 0.60f, 420), all(ring(1.1, 392, 588, 941), s -> {
        float[] out = s.silence();
        for (int i = 1; i < 4; i++) {
            s.ping(out, i * 1.1, 392, 391, 1.6, 0.9f);
            s.ping(out, i * 1.1, 941, 940, 0.8, 0.4f);
        }
        return out;
    })),
    TOWN_SNORE(event(1.3, 0.13f, 9), s -> s.fade(s.noise(90, 340), 0.5, 0.35)),
    // People are silent until they are recorded: made of tones, nobody knew them for people.
    TOWN_MURMUR(from(0.35f, 14, 110)),
    TOWN_VOICE(event(0.6, 0.30f, 22)),
    TOWN_STEP(event(0.15, 0.16f, 14), hit(120, 300, 1200, 0.4f, 0.02)),
    /** A door on its hinges, and falling to. */
    DOOR_OPENS(event(0.5, 0.26f, 22), all(hit(330, 500, 1700, 0.3f, 0.015), s -> Synth.scaled(turning(7, 240, 1.35, 350, 1100, 0.2f).make(s), 0.45f))),
    DOOR_SHUTS(event(0.35, 0.34f, 30), all(hit(120, 200, 1100, 0.6f, 0.05), hit(420, 900, 2400, 0.25f, 0.012))),
    TOWN_HAMMER(event(0.35, 0.22f, 80), ring(0.05, 940, 1410)),
    TOWN_SAW(event(0.5, 0.30f, 45), stroke(900, 2600)),
    TOWN_CHOP(event(0.3, 0.50f, 80), hit(170, 400, 1800, 0.6f, 0.04)),
    TOWN_SCRAPE(event(0.45, 0.20f, 24), stroke(1100, 2200)),
    TOWN_DIG(event(0.3, 0.35f, 45), hit(95, 200, 1500, 0.8f, 0.05)),
    BELLOWS(from(0.35f, 3, 36), all(turning(0.38, 60, 1, 200, 900, 1), bursts(24, 1200, 3000, 0.03, 0.2f))),
    WINDLASS(from(0.30f, 3, 36), turning(2, 420, 1.2, 500, 1400, 0.15f)),
    CART(from(0.35f, 3, 45), all(turning(1.5, 230, 1.15, 150, 700, 0.5f), bursts(20, 150, 700, 0.05, 0.4f))),
    // ---- The port.
    HARBOUR(from(0.45f, 20, 160), all(s -> Synth.scaled(s.swell(s.noise(180, 900), 0.25, 0.7f), 0.5f), notes(7, 210, 330, 1.2, 0.3, 0.3f), notes(5, 1300, 1700, 0.75, 0.3, 0.2f))),
    SHIP(from(0.40f, 10, 90), all(air(120, 400, 0.15f, 0.17), notes(8, 95, 170, 1.4, 0.8, 0.7f))),
    // ---- The ropeway and the lifts.
    ROPEWAY(from(0.35f, 4, 70), all(air(400, 1300, 0.15f, 0.5), turning(3, 330, 1.05, 400, 1200, 0.2f))),
    LIFT(from(0.45f, 4, 80), all(air(150, 600, 0.2f, 0.5), turning(1.25, 150, 1.2, 200, 900, 0.3f))),
    LIFT_STOP(event(0.6, 0.55f, 70), all(hit(75, 120, 700, 0.6f, 0.09), notes(2, 300, 340, 1.1, 0.2, 0.3f))),
    CAPSTAN(from(0.45f, 4, 60), all(turning(4, 520, 0.8, 600, 1600, 0.3f), hum(0.12f, 92))),

    // ---- What lives on the ledges and in the forest below ({@code mob/}): from the first of these to the last nothing there minds any of them itself.
    // The harmless are high and dry, what weighs something is low, and what hunts is wet, or slow, or wood.
    GOAT_BLEAT(event(0.7, 0.45f, 60), all(s -> s.fade(shaken(s, 520, 19, 0.35f), 0.04, 0.22), s -> Synth.scaled(s.fade(shaken(s, 1040, 19, 0.35f), 0.04, 0.16), 0.4f))),
    GOAT_SNORT(event(0.35, 0.45f, 24), s -> s.fade(s.noise(500, 1900), 0.01, 0.07)),
    GOAT_STEP(event(0.12, 0.30f, 26), hit(520, 900, 3200, 0.5f, 0.014)),
    TERN_SCREAM(event(0.45, 0.40f, 70), all(s -> s.fade(shaken(s, 1750, 31, 0.6f), 0.02, 0.13), s -> Synth.scaled(s.fade(s.noise(1400, 2800), 0.02, 0.1), 0.4f))),
    TERN_DIVE(event(0.6, 0.40f, 24), s -> s.fade(s.noise(700, 2300), 0.35, 0.08)),
    TERN_CLACK(event(0.15, 0.50f, 24), all(hit(900, 1200, 3600, 0.5f, 0.012), ring(0.02, 1500, 2300))),
    SNUFFER_GURGLE(event(1.2, 0.55f, 44), all(notes(16, 90, 210, 1.7, 0.09, 0.9f), s -> s.fade(s.noise(80, 420), 0.4, 0.4))),
    SNUFFER_STEP(event(0.3, 0.32f, 28), all(hit(95, 200, 900, 0.7f, 0.05), s -> Synth.scaled(s.fade(s.noise(900, 2600), 0.08, 0.05), 0.35f))),
    SNUFFER_GULP(event(0.8, 0.80f, 36), all(hit(70, 90, 500, 0.6f, 0.12), notes(3, 130, 260, 0.6, 0.14, 1))),
    SNUFFER_COUGH(event(0.6, 0.65f, 40), all(hit(120, 200, 1500, 1, 0.09), notes(6, 160, 420, 1.4, 0.05, 0.6f))),
    CRAB_CLATTER(event(0.45, 0.35f, 26), all(bursts(12, 1100, 2900, 0.02, 0.7f), bursts(7, 260, 900, 0.045, 0.7f), s -> Synth.scaled(s.fade(s.noise(300, 1500), 0.05, 0.16), 0.45f))),
    CRAB_PINCH(event(0.16, 0.60f, 20), all(hit(700, 1200, 4200, 0.7f, 0.014), hit(240, 300, 900, 0.3f, 0.03))),
    OX_LOW(event(2.2, 0.75f, 110), all(s -> s.fade(shaken(s, 78, 5, 0.12f), 0.35, 0.7), s -> Synth.scaled(s.fade(shaken(s, 156, 5, 0.12f), 0.3, 0.5), 0.5f), s -> Synth.scaled(s.fade(s.noise(90, 400), 0.3, 0.6), 0.3f))),
    OX_SNORT(event(0.9, 0.85f, 50), all(s -> s.fade(s.noise(160, 1100), 0.05, 0.22), hit(60, 80, 300, 0.4f, 0.1))),
    OX_STEP(event(0.4, 0.50f, 40), hit(46, 60, 320, 0.6f, 0.09)),
    MOTH_WINGS(event(0.5, 0.18f, 9), all(bursts(18, 500, 1700, 0.022, 0.5f), s -> Synth.scaled(s.fade(s.noise(300, 1300), 0.12, 0.16), 0.6f))),
    CAT_CREAK(event(0.8, 0.50f, 24), turning(9, 260, 1.3, 400, 1300, 0.3f)),
    CAT_GROWL(event(1.5, 0.55f, 30), s -> s.fade(shaken(s, 82, 27, 0.8f), 0.3, 0.45)),
    CAT_YOWL(event(0.8, 0.65f, 60), all(s -> s.fade(shaken(s, 420, 9, 0.3f), 0.06, 0.2), s -> Synth.scaled(s.fade(s.noise(700, 2600), 0.03, 0.18), 0.5f))),
    STUMP_CREAK(event(1.3, 0.45f, 34), turning(5, 140, 0.8, 180, 700, 0.35f)),
    STUMP_BREATH(event(1.5, 0.60f, 16), all(s -> s.fade(s.noise(60, 380), 0.6, 0.35), s -> Synth.scaled(s.fade(s.tone(54), 0.6, 0.3), 0.5f))),
    STUMP_BITE(event(0.4, 0.95f, 44), all(hit(110, 150, 1400, 0.8f, 0.05), hit(300, 500, 2000, 0.4f, 0.02))),
    FOLLOWER_SNIFF(event(1.1, 0.50f, 42), s -> {
        float[] out = s.silence();
        float[] air = s.noise(700, 2600);
        // Three short ones in, wet, and a long one out.
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) Synth.RATE;
            double in = t < 0.54 ? Math.pow(Math.max(0, Math.sin(t / 0.18 * Math.PI)), 2) * (0.5 + t) : 0.45 * Math.exp(-(t - 0.6) * 5) * Math.min(1, Math.max(0, (t - 0.56) * 14));
            out[i] = (float) (air[i] * in);
        }
        return out;
    }),
    FOLLOWER_CLICK(event(0.1, 0.24f, 26), hit(1300, 1500, 4200, 0.4f, 0.008)),
    FOLLOWER_HISS(event(0.9, 0.80f, 44), all(s -> s.fade(s.noise(1400, 4800), 0.08, 0.3), s -> Synth.scaled(s.fade(shaken(s, 190, 23, 0.7f), 0.06, 0.3), 0.7f))),
    /** Far off, and only when it has found where somebody walked. */
    FOLLOWER_CALL(event(3, 0.60f, 240), all(s -> s.fade(shaken(s, 233, 3.1, 0.25f), 0.9, 0.9), s -> Synth.scaled(s.fade(shaken(s, 247, 2.7, 0.25f), 1.1, 0.8), 0.6f))),
    FOLLOWER_EATS(event(0.8, 0.45f, 26), all(bursts(8, 200, 1400, 0.05, 0.9f), notes(4, 120, 240, 1.3, 0.08, 0.6f))),
    // The animals of the surface, which nothing below minds either. They are silent until they are recorded: made of tones,
    // nobody knew what they were, and they got on the nerves.
    SHEEP_BLEATS(event(0.9, 0.40f, 60)),
    HEN_CLUCKS(event(0.7, 0.20f, 24)),
    HEN_SQUAWKS(event(0.8, 0.36f, 44)),
    DOG_BARKS(event(0.3, 0.45f, 120)),
    CAT_MEOWS(event(0.8, 0.26f, 30)),
    CAT_HISSES(event(0.6, 0.30f, 14)),
    GULL_CRIES(event(1.6, 0.36f, 150)),
    SWALLOW_TWITTERS(event(0.7, 0.18f, 46)),
    BONEDROPPER_CALLS(event(1.7, 0.36f, 260)),
    /** Off the ground in a hurry. */
    WINGS_CLAP(event(0.8, 0.28f, 26)),
    GLIM_SHUTS(event(0.12, 0.25f, 14), hit(1900, 2200, 4200, 0.3f, 0.01)),
    // Below the forest. What goes up and down the whole shaft, and what lives in the Throat.
    SWEEPS_PASS(event(0.7, 0.34f, 130), all(s -> s.fade(s.noise(260, 1500), 0.22, 0.24), bursts(16, 900, 2600, 0.02, 0.5f), s -> Synth.scaled(s.fade(shaken(s, 2100, 37, 0.7f), 0.15, 0.2), 0.12f))),
    LIMPET_CLICK(event(0.12, 0.42f, 34), all(hit(840, 900, 2900, 0.5f, 0.012), hit(1500, 1700, 3900, 0.3f, 0.006))),
    GLIDER_CRY(event(0.9, 0.42f, 80), all(s -> s.fade(shaken(s, 940, 13, 0.7f), 0.1, 0.3), s -> Synth.scaled(s.fade(shaken(s, 1420, 17, 0.6f), 0.05, 0.2), 0.35f))),
    KITE_CRY(event(1.4, 0.30f, 170), all(s -> s.fade(shaken(s, 2250, 10, 0.45f), 0.06, 0.8), s -> Synth.scaled(s.fade(shaken(s, 2790, 12, 0.5f), 0.03, 0.35), 0.3f))),
    NET_TWANG(event(0.9, 0.45f, 46), all(ring(0.28, 131, 196, 262), hit(170, 200, 900, 0.3f, 0.05))),
    // Under the clouds.
    LISTENER_CLICKS(event(0.7, 0.45f, 60), all(bursts(9, 1200, 3600, 0.02, 0.7f), s -> Synth.scaled(s.fade(shaken(s, 70, 3, 0.2f), 0.2, 0.3), 0.55f))),
    LISTENER_STRIKES(event(0.8, 0.75f, 60), all(s -> s.fade(s.noise(300, 2600), 0.25, 0.4), s -> Synth.scaled(s.fade(shaken(s, 120, 22, 0.6f), 0.05, 0.4), 0.6f))),
    HEELER_CALL(event(0.7, 0.55f, 110), all(s -> s.fade(shaken(s, 240, 18, 0.5f), 0.04, 0.35), s -> Synth.scaled(s.fade(s.noise(500, 2400), 0.03, 0.4), 0.35f))),
    HEELER_RATTLE(event(0.9, 0.45f, 50), all(bursts(40, 1300, 3400, 0.03, 0.6f), s -> Synth.scaled(s.fade(s.noise(900, 2800), 0.08, 0.3), 0.3f))),
    FLOATER_HISS(event(1.2, 0.26f, 26), all(s -> s.fade(s.noise(900, 3400), 0.3, 0.7))),
    FLOATER_STING(event(0.5, 0.50f, 30), all(bursts(14, 2600, 8000, 0.01, 0.9f), s -> Synth.scaled(s.fade(shaken(s, 900, 40, 0.7f), 0.01, 0.3), 0.3f))),
    STILT_STEPS(event(3.2, 0.95f, 700), all(hit(28, 34, 260, 0.9f, 0.7), hit(52, 60, 700, 0.6f, 0.3), s -> Synth.scaled(s.fade(s.noise(60, 420), 0.1, 2.4), 0.4f))),
    // Between the slabs, and in the great dead tree.
    SNAKE_SLIDES(event(1.0, 0.5f, 40), all(s -> s.fade(s.noise(500, 2800), 0.3, 0.5), bursts(12, 900, 3000, 0.02, 0.35f))),
    SNAKE_HISSES(event(0.7, 0.6f, 36), all(s -> s.fade(s.noise(1000, 2900), 0.05, 0.5))),
    BORER_CHEWS(event(0.45, 0.55f, 44), all(bursts(5, 300, 1500, 0.035, 0.95f), s -> Synth.scaled(s.fade(shaken(s, 85, 14, 0.6f), 0.03, 0.2), 0.45f))),
    // In the sea, up the Drain, and on the floor of the Boiler.
    LOGBACK_GROANS(event(2.6, 0.75f, 110), all(s -> s.fade(shaken(s, 58, 3, 0.25f), 0.4, 0.9), s -> Synth.scaled(s.fade(shaken(s, 87, 5, 0.3f), 0.6, 0.8), 0.45f), s -> Synth.scaled(s.fade(s.noise(80, 320), 0.3, 1.2), 0.3f))),
    WHALE_SINGS(event(3.4, 0.6f, 220), all(notes(3, 118, 236, 1.6, 0.8, 0.7f), s -> Synth.scaled(s.fade(shaken(s, 77, 2, 0.2f), 0.9, 1.4), 0.5f))),
    WHALE_BREACHES(event(2.4, 0.9f, 160), all(hit(46, 50, 600, 0.8f, 0.3), s -> s.fade(s.noise(200, 2400), 0.1, 1.9), s -> Synth.scaled(s.fade(s.noise(60, 260), 0.05, 1.2), 0.8f))),
    EEL_GULPS(event(0.4, 0.4f, 26), all(hit(150, 120, 700, 0.5f, 0.05), bursts(3, 200, 900, 0.05, 0.6f))),
    EEL_BITES(event(0.35, 0.7f, 34), all(hit(210, 300, 2200, 0.6f, 0.03), s -> Synth.scaled(s.fade(s.noise(300, 2600), 0.01, 0.2), 0.5f))),
    OLD_BREATHES(event(5.2, 0.85f, 420), all(s -> s.fade(s.noise(90, 700), 1.1, 3.4), s -> Synth.scaled(s.fade(shaken(s, 38, 1, 0.2f), 1.4, 2.6), 0.6f))),
    CLIMBER_LEAPS(event(0.6, 0.45f, 40), all(hit(120, 200, 1500, 0.4f, 0.05), s -> s.fade(s.noise(400, 3200), 0.02, 0.45))),
    LILY_FOLDS(event(0.9, 0.5f, 44), all(bursts(7, 240, 1300, 0.07, 0.7f), s -> Synth.scaled(s.fade(s.noise(160, 700), 0.1, 0.6), 0.5f))),
    WORMS_PULL(event(0.3, 0.55f, 40), all(bursts(6, 500, 2600, 0.03, 0.8f), hit(260, 200, 1200, 0.3f, 0.04))),
    VENT_BLOWS(event(4.6, 0.85f, 110), all(s -> s.fade(s.noise(300, 5200), 0.15, 2.2), s -> Synth.scaled(s.fade(s.noise(50, 240), 0.1, 2.6), 0.8f))),
    CRAB_CLINKS(event(0.5, 0.45f, 30), all(notes(4, 1900, 3300, 0.4, 0.06, 0.5f), hit(900, 1400, 5200, 0.3f, 0.02))),
    KETTLE_STEPS(event(0.45, 0.7f, 60), all(hit(48, 60, 420, 0.8f, 0.12), bursts(4, 200, 1600, 0.05, 0.4f))),
    KETTLE_WHISTLES(event(5.8, 0.85f, 170), all(s -> s.fade(shaken(s, 1180, 14, 0.12f), 1.8, 0.4), s -> Synth.scaled(s.fade(shaken(s, 1766, 11, 0.12f), 3, 0.4), 0.5f), s -> Synth.scaled(s.fade(s.noise(2000, 6000), 2.4, 0.3), 0.35f))),
    KETTLE_BLOWS(event(3.6, 1f, 200), all(hit(52, 60, 900, 0.8f, 0.2), s -> s.fade(s.noise(250, 6000), 0.03, 2.4), s -> Synth.scaled(s.fade(s.noise(40, 200), 0.03, 1.8), 0.8f))),
    // In the forest that hangs.
    SWINGER_CALL(event(0.6, 0.55f, 80), all(notes(3, 420, 900, 0.5, 0.09, 0.8f), s -> Synth.scaled(s.fade(shaken(s, 520, 30, 0.3f), 0.03, 0.2), 0.3f))),
    POD_OPENS(event(0.5, 0.65f, 34), all(bursts(5, 400, 2600, 0.03, 0.9f), s -> Synth.scaled(s.fade(s.noise(300, 1800), 0.02, 0.3), 0.5f))),
    POD_SHUTS(event(0.4, 0.75f, 40), all(hit(140, 90, 1400, 0.6f, 0.08), bursts(4, 900, 3600, 0.012, 0.6f))),
    UNDERSHADOW_SNAPS(event(0.9, 0.8f, 70), all(hit(62, 60, 900, 0.7f, 0.16), s -> Synth.scaled(s.fade(s.noise(120, 900), 0.08, 0.7), 0.6f))),
    // Among the floating islands, and in the rock.
    HOPPER_CALL(event(0.8, 0.40f, 70), all(s -> s.fade(shaken(s, 330, 6, 0.3f), 0.12, 0.25), s -> Synth.scaled(s.fade(shaken(s, 495, 6, 0.3f), 0.2, 0.2), 0.3f))),
    HOPPER_LANDS(event(0.35, 0.40f, 30), all(hit(130, 200, 900, 0.4f, 0.05), hit(420, 700, 2000, 0.3f, 0.015))),
    TUMBLER_HUM(event(1.1, 0.24f, 20), all(s -> s.fade(shaken(s, 174, 4, 0.2f), 0.3, 0.35), s -> Synth.scaled(s.fade(s.noise(200, 900), 0.15, 0.2), 0.3f))),
    KNOCKER_TAP(event(0.25, 0.55f, 70), all(hit(310, 360, 1500, 0.5f, 0.02), hit(92, 120, 500, 0.4f, 0.07))),
    KNOCKER_GRUNT(event(0.9, 0.60f, 46), all(s -> s.fade(shaken(s, 96, 14, 0.5f), 0.12, 0.3), s -> Synth.scaled(s.fade(s.noise(140, 900), 0.08, 0.25), 0.4f))),
    KNOCKER_HAMMER(event(0.6, 0.90f, 90), all(hit(74, 100, 900, 0.8f, 0.12), hit(620, 700, 2600, 0.5f, 0.03))),
    KNOCKER_BREAKS(event(1.4, 0.90f, 100), all(hit(60, 80, 800, 0.9f, 0.16), bursts(22, 260, 1800, 0.05, 0.8f))),
    HURT_SMALL(event(0.4, 0.45f, 30), s -> s.fade(shaken(s, 640, 24, 0.5f), 0.02, 0.1)),
    THUD(event(0.6, 0.70f, 60), hit(52, 70, 700, 0.8f, 0.12));

    /** Whether it goes on for ever once it is started, until nothing keeps it. */
    final boolean loops;
    /** Whether it comes from somewhere. The background and what the player hears of themselves don't. */
    final boolean placed;
    /** How loud it is at the most, 0 to 1. */
    final float level;
    /** Up to where it is as loud as that, and where it can no longer be heard, in blocks. */
    final float near;
    public final float far;
    /** Seconds it takes to come and to go. */
    final float fade;
    /** Seconds its placeholder lasts, and how that is made. */
    final double secs;
    /** How its placeholder is made, or null: then it is silent until there is a file. */
    final Recipe recipe;

    /** Silent until there is a file: for what can't be made so that anyone knows it. */
    Sound(Shape as) {
        this(as, null);
    }

    Sound(Shape as, Recipe recipe) {
        loops = as.loops;
        placed = as.far > 0;
        level = as.level;
        near = as.near;
        far = as.far;
        fade = as.loops ? as.far > 0 ? 0.7f : 1.6f : 0;
        secs = as.secs;
        this.recipe = recipe;
    }

    /** A tone with overtones that trembles so many times a second: a throat. */
    private static float[] shaken(Synth s, double hertz, double times, float how) {
        float[] out = s.silence();
        double phase = 0;
        for (int i = 0; i < out.length; i++) {
            double t = i / (double) Synth.RATE;
            double w = Math.sin(2 * Math.PI * times * t);
            phase += 2 * Math.PI * hertz * (1 + how * 0.09 * w) / Synth.RATE;
            out[i] = (float) ((Math.sin(phase) + 0.5 * Math.sin(2 * phase) + 0.33 * Math.sin(3 * phase) + 0.2 * Math.sin(5 * phase)) * 0.55 * (1 - how * 0.5 + how * 0.5 * w));
        }
        return out;
    }

    private record Shape(boolean loops, double secs, float level, float near, float far) {
    }

    /** Goes on and on, all round. */
    private static Shape bed(float level) {
        return new Shape(true, 12, level, 0, 0);
    }

    /** Goes on and on where it is. */
    private static Shape from(float level, float near, float far) {
        return new Shape(true, 8, level, near, far);
    }

    /** Happens once. */
    private static Shape event(double secs, float level, float far) {
        return new Shape(false, secs, level, Math.max(1.5f, far / 12), far);
    }

    private static Shape step() {
        return event(0.22, 0.26f, 14);
    }

    /** Something small in a hand, heard about as far as a soft step. */
    private static Shape take() {
        return event(0.25, 0.22f, 7);
    }

    /** As it is let fall from as high as a hand; laid down it is a quarter as loud. */
    private static Shape drop() {
        return event(0.45, 0.50f, 40);
    }

    private static Shape dig() {
        return event(0.4, 0.60f, 40);
    }

    private static Shape place() {
        return event(0.3, 0.45f, 24);
    }

    /** What it is called: in the console, and what a file that replaces it is named. */
    public String file() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** The one called that, or null. */
    public static Sound find(String name) {
        for (Sound s : values()) {
            if (s.file().equals(name.toLowerCase(Locale.ROOT).replace('_', '-'))) {
                return s;
            }
        }
        return null;
    }

    /** How far off it can still be heard when it is so loud, in blocks. */
    public float carries(float loud) {
        return far * Math.min(1, loud);
    }

    /** How much of it is left at a distance, 1 to 0. */
    float left(double away) {
        if (!placed) {
            return 1;
        }
        if (away >= far) {
            return 0;
        }
        double edge = 1 - away / far * (away / far);
        return (float) (Math.min(1, near / Math.max(away, 1e-6)) * edge * edge);
    }
}
