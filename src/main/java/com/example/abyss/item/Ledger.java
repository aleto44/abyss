package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;

import java.util.List;

/**
 * What is in the master ledger before anybody has played ({@code docs/game/knowledge.md}): what every delver of the town knows, and what lives in the layers
 * they came back from. Whoever copies out of it has that in their own book too; nobody has to. It says what the lights about artifacts mean, but names no
 * artifact, and tells of no layer below the first.
 * <p>
 * Notes are signed by those who wrote them and have the same keys in every world, so that putting them in again changes nothing: worlds that are older than a
 * note get it as well.
 */
public final class Ledger {

    /** One of the notes: the page it stands on, whose it is, and which of theirs. Once a number is given to one it stays that one's. */
    private record Says(String page, String who, int nr, String text) {
    }

    /** What is everybody's to know, of what the book has a line for. */
    private static final List<Kind> TOOLS = List.of(Kind.LAMP, Kind.COIL, Kind.GRAPNEL, Kind.PEG, Kind.HAMMER, Kind.DRESSING);

    private static final List<Says> NOTES = List.of(
            new Says(Journal.TOWN, "Marit", 1, "The hall buys what you bring up. New things pay more, to all of you alike."),
            new Says(Journal.TOWN, "Wendel", 1, "The assayer tells you what a ? is. " + Numbers.LOOK + " coins."),
            new Says(Journal.TOWN, "Bas", 1, "The lifts stop at the ledges. From there you climb."),
            new Says(Journal.TOWN, "Marit", 2, "Walls, roof, a door that shuts. Rest in there and you mend."),
            new Says(Journal.TOWN, "Bas", 2, "A lamp burning far down is a shelter. A dark doorway isn't."),
            new Says(Journal.TOWN, "Tam", 1, "If anybody finds a left boot, it's mine."),
            new Says(Journal.LIGHTS, "Marit", 3, "A blue one won't show how rare it is. Not until you know it."),
            new Says(Journal.LIGHTS, "Wendel", 3, "That hand on the sideboard is mine. It was a blue one."),
            new Says(Layer.THE_EDGE.name(), "Bas", 3, (int) Math.ceil(Numbers.FALLS[2]) + " blocks down is both legs. Count first."),
            new Says(Layer.THE_EDGE.name(), "Marit", 4, "It breathes. When it breathes out, be off the rope."),
            new Says(Layer.THE_EDGE.name(), "Tam", 2, "Look under the ledges. Nobody looks under the ledges."));

    /** What becomes of the dead, which isn't the same in every world: nobody is made again in a Hard one. */
    private static final Says DEAD = new Says(Journal.TOWN, "Wendel", 4, "Bleed once on the stone behind the arch. If you die, it gives some of us back.");
    private static final Says DEAD_FOR_GOOD = new Says(Journal.TOWN, "Wendel", 2, "Whoever dies down there stays dead. We cut the name in the wall.");

    private Ledger() {
    }

    /** The two camps the town keeps up below, and how to get there, which is another way in every world: each has its drawing beside it. */
    public static final String STOVEPIPE = "n-Bas-4";
    public static final String LOW_LAMP = "n-Marit-5";

    /**
     * Where the town's camps are, once that is known ({@code docs/game/keepers.md}).
     *
     * @param edge  how one gets to the one in the Edge from the nearest lift, and {@code depths} to the other
     */
    public static void camps(Journal ledger, String edge, String depths) {
        if (edge != null) {
            ledger.signed(Journal.TOWN, "Bas", 4, edge);
        }
        if (depths != null) {
            ledger.signed(Journal.TOWN, "Marit", 5, depths);
        }
    }

    /**
     * Puts in what isn't there yet, and leaves everything else as it is.
     *
     * @param hard whether nobody is made again in this world
     */
    public static void begin(Journal ledger, boolean hard) {
        for (Hint h : Hint.values()) {
            if (h.layer == Layer.SURFACE || h.layer == Layer.THE_EDGE) {
                ledger.witnessed(h);
            }
        }
        TOOLS.forEach(ledger::met);
        for (Creature c : Creature.values()) {
            if (c.drawn()) {
                ledger.saw(c, !c.about());
            }
        }
        for (Says s : NOTES) {
            ledger.signed(s.page, s.who, s.nr, s.text);
        }
        Says dead = hard ? DEAD_FOR_GOOD : DEAD;
        ledger.signed(dead.page, dead.who, dead.nr, dead.text);
    }
}
