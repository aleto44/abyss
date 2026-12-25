package com.example.abyss.play;

import com.example.abyss.sound.Sound;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** What an Echo Shell can sound like: whatever its holder has heard that means something to whoever hears it, and how it goes on. A sound that has no recording yet belongs here once it has one. */
final class Echoes {

    /** What one of them is called, and how many seconds there are from one to the next. */
    record Echo(String name, double every) {
    }

    private static final Map<Sound, Echo> ALL = new EnumMap<>(Sound.class);

    private static void add(String name, double every, Sound... sounds) {
        for (Sound s : sounds) {
            ALL.put(s, new Echo(name, every));
        }
    }

    static {
        add("footsteps", 0.52, Sound.STEP_STONE);
        add("footsteps on wood", 0.52, Sound.STEP_WOOD);
        add("hooves", 0.3, Sound.GOAT_STEP);
        add("a pick on stone", 0.9, Sound.DIG_STONE);
        add("digging", 0.9, Sound.TOWN_DIG);
        add("an axe on wood", 0.9, Sound.TOWN_CHOP);
        add("a hammer on iron", 0.8, Sound.TOWN_HAMMER, Sound.PEG_DRIVEN);
        add("a saw", 0.7, Sound.TOWN_SAW);
        add("a chisel", 0.7, Sound.CHISEL);
        add("a blast", 7, Sound.BLAST);
        add("thunder", 6, Sound.THUNDER);
        add("falling rock", 2.2, Sound.ROCK_LANDS, Sound.ROCK_TEARS);
        add("a stone that skips", 1.4, Sound.STONE_SKIPS);
        add("a falling tree", 3, Sound.TIMBER_LANDS);
        add("wood breaking", 2, Sound.WOOD_BREAKS);
        add("something heavy in water", 3, Sound.ROCK_PLUNGES, Sound.PLOP);
        add("a splash", 2, Sound.SPLASH);
        add("the town's bell", 5, Sound.TOWN_BELL);
        add("a door", 2.4, Sound.DOOR_OPENS, Sound.DOOR_SHUTS);
        add("coins", 1.6, Sound.COINS);
        add("blades", 0.9, Sound.HIT_PLATE);
        add("somebody in armor", 0.6, Sound.CLANK);
        add("a bowstring", 1.8, Sound.BOW_LOOSE);
        add("teeth that chatter", 1.4, Sound.TEETH);
        add("somebody snoring", 3.2, Sound.TOWN_SNORE);
        add("a goat", 2.4, Sound.GOAT_BLEAT);
        add("a tern", 1.8, Sound.TERN_SCREAM);
        add("a snuffer", 2.6, Sound.SNUFFER_GURGLE);
        add("crabs", 1.2, Sound.CRAB_CLATTER);
        add("an ox", 4, Sound.OX_LOW);
        add("a cat's growl", 3, Sound.CAT_GROWL, Sound.CAT_YOWL);
        add("a creaking stump", 3, Sound.STUMP_CREAK);
        add("something that calls, far off", 6, Sound.FOLLOWER_CALL);
    }

    private Echoes() {
    }

    /** What a sound is as a shell makes it, or null for what isn't worth keeping. */
    static Echo of(Sound s) {
        return s == null ? null : ALL.get(s);
    }

    /** The sound a shell keeps by its name, or null. */
    static Sound named(String name) {
        for (Sound s : ALL.keySet()) {
            if (s.name().equals(name)) {
                return s;
            }
        }
        return null;
    }

    /** Whether whoever lives below runs from it. */
    static boolean frightens(Sound s) {
        return switch (s) {
            case BLAST, THUNDER, CAT_GROWL, CAT_YOWL, FOLLOWER_CALL, ROCK_LANDS, TIMBER_LANDS -> true;
            default -> false;
        };
    }

    /**
     * The next sound on a shell: round all they have heard, the latest first, and footsteps, which everybody has.
     *
     * @param now the one it makes, or "" for none yet
     */
    static Sound next(List<String> heard, String now) {
        List<String> all = new java.util.ArrayList<>(heard);
        all.removeIf(n -> named(n) == null);
        if (!all.contains(Sound.STEP_STONE.name())) {
            all.add(Sound.STEP_STONE.name());
        }
        String said = now.isEmpty() ? "" : of(named(now)) == null ? "" : of(named(now)).name;
        int at = all.indexOf(now);
        for (int k = 1; k <= all.size(); k++) {
            String n = all.get((at + k) % all.size());
            if (!of(named(n)).name.equals(said)) { // two of the same kind are one to whoever turns it
                return named(n);
            }
        }
        return named(all.getFirst());
    }
}
