package com.example.abyss.core;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Haven;
import com.example.abyss.item.Hint;
import com.example.abyss.item.Journal;
import com.example.abyss.item.Kind;
import com.example.abyss.play.Play;
import com.example.abyss.play.Reading;
import com.example.abyss.world.gen.Layer;

import java.util.List;

/** Fills the knowledge book for pictures of it: {@code book-} views. */
final class BookScenes {

    private BookScenes() {
    }

    static void set(Play play, String name) {
        Journal b = play.book;
        b.clear();
        String what = name.substring(name.lastIndexOf('-') + 1);
        String at = null;
        int page = 0;
        if (name.startsWith("book-copied-")) { // a beginner's, after the ledger
            b.met(Kind.LAMP);
            b.met(Kind.KNIFE);
            if (play.town() == null) { // the book by itself, without a world: as it reads in some other one
                com.example.abyss.item.Ledger.camps(play.master, "The Stovepipe's ours. 230 under the noon lift, to sunrise. Red rags.", "The Low Lamp. 500 under the Stovepipe, to sundown. Beds, and a mule.");
            } else {
                play.keepers.writesNow();
            }
            b.copy(play.master);
            play.reads(what.equals("edge") ? "THE_EDGE" : what, 0);
            return;
        }
        if (!what.equals("empty")) {
            for (Kind k : List.of(Kind.ROCKSIGHT_LANTERN, Kind.HEARTWOOD, Kind.BREATH_ANCHOR, Kind.JOINT_PICK, Kind.LAMP, Kind.COIL, Kind.PEG, Kind.HAMMER, Kind.DRESSING, Kind.KNIFE)) {
                b.met(k);
            }
            b.been(Layer.THE_EDGE);
            b.been(Layer.FOREST_DEPTHS);
            b.been(Layer.HANGING_GARDENS);
            b.witnessed(Hint.EDGE_FALLS);
            b.witnessed(Hint.EDGE_GROWS);
            b.witnessed(Hint.DEPTHS_GROWS);
            b.found(Haven.STOVEPIPE, true);
            b.found(Haven.TETHERED_HOUSE, false);
            b.saw(Creature.GOAT, false);
            b.saw(Creature.BONEDROPPER, false);
            b.write(Journal.key(Hint.EDGE_FALLS), "Count to four, then it's too late.");
            b.write(Journal.key(Kind.BREATH_ANCHOR), "Both hands!");
            b.note("THE_EDGE", "Dry ledge under the second station, room for three.");
            Journal friend = new Journal("Wren");
            friend.note("THE_EDGE", "Rope down the north side is mine. Use it.");
            friend.write(Journal.key(Hint.EDGE_GROWS), "Took my door in two days.");
            b.copy(friend);
        }
        if (List.of("many", "arms", "small", "rare", "grown", "writing", "creatures", "deep").contains(what)) {
            for (Kind k : Kind.values()) {
                b.met(k);
            }
            for (Hint h : Hint.values()) {
                b.witnessed(h);
            }
            for (Haven h : Haven.values()) {
                b.found(h, true);
            }
            b.copy(play.master);
            b.note("utility-COMMON", "Sell the second one to the man at the port, not to the hall.");
        }
        switch (what) {
            case "tools" -> at = "tools";
            case "layer" -> at = "THE_EDGE";
            case "trips", "behind" -> at = "utility";
            case "many" -> at = "utility";
            case "arms", "small" -> {
                at = "utility";
                page = what.equals("arms") ? 1 : 99; // the last there is
            }
            case "grown" -> at = "augments";
            case "rare" -> {
                at = "augments";
                page = 1;
            }
            case "creatures" -> at = "HANGING_GARDENS";
            case "deep" -> at = "OCEANIA";
            case "writing" -> at = "THE_DRAIN";
            case "striking" -> at = "THE_EDGE";
            default -> {
            }
        }
        play.reads(at, page);
        if (what.equals("writing")) {
            play.reading.writes("THE_DRAIN", false);
            "Steam comes up nine minutes after".chars().forEach(c -> play.reading.type((char) c));
        }
        if (what.equals("striking")) {
            b.strike(Journal.key(Hint.EDGE_FALLS), 0, 2);
            b.strike(Journal.key(Hint.EDGE_GROWS), 5, 8);
        }
    }

    // ------------------------------------------------------------------ filmed

    /** What happens in the film of the book: at which frame, thirty a second, and with which hand on what. */
    static void film(PlayMode hands, int frame) {
        Play play = hands.play;
        Reading r = play.reading;
        String falls = Journal.key(Hint.EDGE_FALLS);
        switch (frame) {
            case 1 -> {
                set(play, "book-many");
                play.read(); // put away again, and taken out before the camera
            }
            case 15 -> play.read();
            case 60 -> click(hands, "ON", null, -1);
            case 105 -> click(hands, "SLIP", "THE_EDGE", 0);
            case 140 -> drag(hands, falls, 0, 2);
            case 175 -> click(hands, "WORD", Journal.key(Hint.EDGE_GROWS), 1);
            case 260 -> r.done();
            case 300 -> click(hands, "SLIP", "augments", 0);
            case 365 -> click(hands, "FLAG", null, 1);
            case 410 -> play.read();
            default -> {
            }
        }
        String says = "Mind the ones by the ladder.";
        int letter = (frame - 185) / 2;
        if (frame >= 185 && (frame & 1) == 1 && letter < says.length()) {
            r.type(says.charAt(letter));
        }
    }

    private static double[] find(PlayMode hands, String what, String key, int nr) {
        double[] at = hands.view.inBook(what, key, nr);
        if (at == null) {
            throw new IllegalStateException("There is no " + what + " " + key + " on this page");
        }
        return at;
    }

    private static void click(PlayMode hands, String what, String key, int nr) {
        double[] at = find(hands, what, key, nr);
        hands.view.reads(at[0], at[1], true, true);
        hands.view.reads(at[0], at[1], false, false);
    }

    private static void drag(PlayMode hands, String key, int from, int to) {
        double[] a = find(hands, "WORD", key, from);
        double[] b = find(hands, "WORD", key, to);
        hands.view.reads(a[0], a[1], true, true);
        hands.view.reads(b[0], b[1], false, true);
        hands.view.reads(b[0], b[1], false, false);
    }
}
