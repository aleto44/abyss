package com.example.abyss.mob;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** What to call a creature in a command. */
public final class Called {

    private Called() {
    }

    /** What each is called, and what it is called in the code. */
    public static final Map<String, String> NAMES = new TreeMap<>();

    static {
        String[] all = {"goat GOATS", "tern TERNS", "snuffer SNUFFER", "packwearer PACKWEARER", "ox OXEN", "moth MOTHS", "cat CAT", "stump STUMP", "follower FOLLOWER", "glim GLIMS",
                "knocker KNOCKER", "islehopper ISLEHOPPERS", "tumbler TUMBLERS", "limpet LIMPETS", "glider GLIDERS", "kite KITES", "net-spinner NETSPINNER", "listener LISTENER", "heeler HEELERS", "trundler TRUNDLERS",
                "stiltwalker STILTWALKER", "floater FLOATERS", "seamsnake SEAMSNAKE", "false-shelf FALSESHELF", "borer BORERS", "underswinger UNDERSWINGERS", "podfall PODFALL",
                "undershadow UNDERSHADOW", "logback LOGBACK", "leafwhale LEAFWHALE", "eel EELS", "old-one OLDONE", "lily HOLDFASTS", "climber CLIMBERS", "vent-worm VENTWORMS",
                "glass-crab GLASSCRABS", "kettleback KETTLEBACK", "risers -", "sweeps -"};
        for (String a : all) {
            NAMES.put(a.split(" ")[0], a.split(" ")[1]);
        }
    }

    /** The kind somebody means: "stilt", "stiltwalkers" and "STILTWALKER" are all the stiltwalker. Null if there is no such one. */
    public static String kind(String word) {
        String w = plain(word).replaceAll("ies$", "y");
        for (var e : NAMES.entrySet()) {
            if (w.equals(plain(e.getKey())) || w.equals(plain(e.getValue())) || w.equals(plain(e.getKey()) + "s")) {
                return e.getValue().equals("-") ? e.getKey() : e.getValue();
            }
        }
        return w.length() < 3 ? null : NAMES.entrySet().stream().filter(e -> plain(e.getKey()).startsWith(w) || w.startsWith(plain(e.getKey()))).findFirst()
                .map(e -> e.getValue().equals("-") ? e.getKey() : e.getValue()).orElse(null);
    }

    private static String plain(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }
}
