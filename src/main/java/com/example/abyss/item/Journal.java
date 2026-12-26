package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a delver's knowledge book holds ({@code docs/game/knowledge.md}): what they have met, in the order they met it, and what they wrote beside
 * it. Nothing in the game asks it anything. It never says what is missing from it.
 * <p>
 * Every line on its paper is a row of words, each in somebody's hand, and any of them can be crossed out. A line is known by a key of its own, a
 * note by the page it stands on.
 */
public final class Journal {

    /** The book's own hand. */
    public static final String PRINT = "";
    /** The pages of what isn't about a layer: the town, and the lights about artifacts. */
    public static final String TOWN = "town", LIGHTS = "lights";
    /** So long is a note at most, in letters: eight words or so. */
    public static final int NOTE = 80;

    /**
     * A word on the paper.
     *
     * @param who whose hand it is in; {@link #PRINT} for the book itself
     * @param id  what it was written with: all words of one go of the pen have the same, the book's own have 0
     * @param cut whether it is crossed out
     */
    public record Word(String text, String who, long id, boolean cut) {

        Word crossed(boolean on) {
            return new Word(text, who, id, on);
        }
    }

    /** Something written on a page and not after a line of it. The page is a rarity's, the tools', a layer's, {@link #TOWN} or {@link #LIGHTS}. */
    private record Note(String page, String key) {
    }

    /** Whose book it is: that is whose hand they write in. */
    public final String owner;
    private final Set<Kind> artifacts = new LinkedHashSet<>();
    private final Set<Kind> tools = new LinkedHashSet<>();
    private final Set<Layer> layers = EnumSet.noneOf(Layer.class);
    private final Set<Hint> hints = EnumSet.noneOf(Hint.class);
    /** What was seen, and whether its note is there too. */
    private final Map<Creature, Boolean> creatures = new LinkedHashMap<>();
    /** The shelters they have come to, and whether they have been inside. */
    private final Map<Haven, Boolean> havens = new LinkedHashMap<>();
    /** Lines that aren't as the book has them, by key; and all notes. */
    private final Map<String, List<Word>> lines = new LinkedHashMap<>();
    private final List<Note> notes = new ArrayList<>();
    private long last;
    /** Counts up with every change, for whoever draws it. */
    private int changes;

    public Journal(String owner) {
        this.owner = owner;
    }

    // ------------------------------------------------------------------ what goes in

    /** An artifact they know, or a tool they have held. False if it is there already, or nothing the book has an entry for. */
    public boolean met(Kind k) {
        return about(k) != null && changed((k.artifact() || k.small() ? artifacts : tools).add(k));
    }

    public boolean been(Layer l) {
        return l != Layer.SURFACE && changed(layers.add(l));
    }

    public boolean witnessed(Hint h) {
        return changed((!h.light() && layers.add(h.layer)) | hints.add(h));
    }

    /** @param noted whether they saw it do what its note is about */
    public boolean saw(Creature c, boolean noted) {
        return enters(creatures, c, noted, key(c), c.note);
    }

    /**
     * They have come to a shelter, and so have been in its layer.
     *
     * @param inside whether they have been in it, which is what its note takes
     */
    public boolean found(Haven h, boolean inside) {
        return been(h.layer) | enters(havens, h, inside, key(h), h.note);
    }

    private <E> boolean enters(Map<E, Boolean> all, E e, boolean noted, String key, String note) {
        Boolean had = all.get(e);
        boolean now = Boolean.TRUE.equals(had) || noted;
        if (had != null && had == now) {
            return false;
        }
        all.put(e, now);
        List<Word> written = lines.get(key);
        if (now && written != null) {
            written.addAll(0, words(note, PRINT, 0)); // they wrote there before the book had anything to say
        }
        return changed(true);
    }

    /** What one of them wrote is somebody else's hand from now on. */
    public void by(String was, String now) {
        lines.values().forEach(l -> l.replaceAll(w -> w.who.equals(was) ? new Word(w.text, now, w.id, w.cut) : w));
        changes++;
    }

    /** Makes it an empty book again: for whoever begins one, and for pictures. */
    public void clear() {
        artifacts.clear();
        tools.clear();
        layers.clear();
        hints.clear();
        creatures.clear();
        havens.clear();
        lines.clear();
        notes.clear();
        changes++;
    }

    private boolean changed(boolean did) {
        changes += did ? 1 : 0;
        return did;
    }

    public int changes() {
        return changes;
    }

    // ------------------------------------------------------------------ what is there

    public boolean empty() {
        return artifacts.isEmpty() && tools.isEmpty() && layers.isEmpty() && hints.isEmpty() && notes.isEmpty();
    }

    public List<Kind> artifacts() {
        return List.copyOf(artifacts);
    }

    public List<Kind> tools() {
        return List.copyOf(tools);
    }

    public Set<Layer> layers() {
        return Collections.unmodifiableSet(layers);
    }

    public List<Hint> hints(Layer l) {
        return hints.stream().filter(h -> h.layer == l).toList();
    }

    /** What it says of the lights about artifacts. */
    public List<Hint> lights() {
        return hints.stream().filter(Hint::light).toList();
    }

    public List<Creature> creatures(Layer l) {
        return creatures.keySet().stream().filter(c -> c.layer == l).toList();
    }

    /** The shelter of a layer, if they have come to it; or null. */
    public Haven haven(Layer l) {
        Haven h = Haven.in(l);
        return h != null && havens.containsKey(h) ? h : null;
    }

    public static String key(Kind k) {
        return "a-" + k.name();
    }

    public static String key(Hint h) {
        return "h-" + h.name();
    }

    public static String key(Creature c) {
        return "c-" + c.name();
    }

    public static String key(Haven h) {
        return "s-" + h.name();
    }

    /** What stands in a line now. Empty for one there is none of. */
    public List<Word> line(String key) {
        List<Word> l = lines.get(key);
        return l != null ? List.copyOf(l) : printed(key);
    }

    /** What the book itself says there. */
    private List<Word> printed(String key) {
        String name = key.substring(2);
        String text = switch (key.charAt(0)) {
            case 'a' -> about(Kind.valueOf(name));
            case 'h' -> Hint.valueOf(name).text;
            case 'c' -> Boolean.TRUE.equals(creatures.get(Creature.valueOf(name))) ? Creature.valueOf(name).note : "";
            case 's' -> Boolean.TRUE.equals(havens.get(Haven.valueOf(name))) ? Haven.valueOf(name).note : "";
            default -> "";
        };
        return words(text, PRINT, 0);
    }

    private static List<Word> words(String text, String who, long id) {
        List<Word> out = new ArrayList<>();
        for (String w : text.strip().split("\\s+")) {
            if (!w.isEmpty()) {
                out.add(new Word(w, who, id, false));
            }
        }
        return out;
    }

    /** The keys of the notes on a page, as they were written. */
    public List<String> notes(String page) {
        return notes.stream().filter(n -> n.page.equals(page)).map(Note::key).toList();
    }

    // ------------------------------------------------------------------ the pen

    private long pen() {
        last = Math.max(last + 1, System.currentTimeMillis()); // two books never have the same ones
        return last;
    }

    /** Writes on after a line. */
    public void write(String key, String text) {
        List<Word> more = words(cap(text), owner, pen());
        if (!more.isEmpty()) {
            List<Word> l = new ArrayList<>(line(key));
            l.addAll(more);
            if (!key.startsWith("p-")) {
                lines.put(key, l);
            }
            changes++;
        }
    }

    /** Writes a note of its own on a page. */
    public void note(String page, String text) {
        long id = pen();
        List<Word> l = words(cap(text), owner, id);
        if (!l.isEmpty()) {
            String key = "n-" + owner + "-" + id;
            notes.add(new Note(page, key));
            if (!key.startsWith("p-")) {
                lines.put(key, l);
            }
            changes++;
        }
    }

    /** A note by somebody who isn't there, their {@code nr}th. Does nothing if it is there already, whatever has been written on it since. */
    public void signed(String page, String who, int nr, String text) {
        String key = "n-" + who + "-" + nr;
        if (notes.stream().noneMatch(n -> n.key.equals(key))) {
            notes.add(new Note(page, key));
            lines.put(key, words(cap(text), who, nr));
            changes++;
        }
    }

    private static String cap(String text) {
        return text.length() > NOTE ? text.substring(0, NOTE) : text;
    }

    /** Crosses out the words from one to another of a line; or, if they all are already, brings them back. */
    public void strike(String key, int from, int to) {
        List<Word> l = new ArrayList<>(line(key));
        int a = Math.max(0, Math.min(from, to));
        int b = Math.min(l.size() - 1, Math.max(from, to));
        if (a > b) {
            return;
        }
        boolean all = l.subList(a, b + 1).stream().allMatch(Word::cut);
        for (int i = a; i <= b; i++) {
            l.set(i, l.get(i).crossed(!all));
        }
        lines.put(key, l);
        changes++;
    }

    // ------------------------------------------------------------------ two books

    /**
     * Copies out of another book whatever this one doesn't have: what was met, notes, and what was written after lines. What is crossed out in the
     * other stays readable here, but for what its owner struck out of their own. What lives where they have never been stays out: the book says nothing
     * of places they haven't seen.
     *
     * @return whether there was anything
     */
    public boolean copy(Journal from) {
        int before = changes;
        from.artifacts.forEach(this::met);
        from.tools.forEach(this::met);
        from.layers.forEach(this::been);
        from.hints.forEach(this::witnessed);
        from.creatures.forEach((c, noted) -> {
            if (layers.contains(c.layer)) {
                saw(c, noted);
            }
        });
        from.havens.forEach(this::found);
        for (Note n : from.notes) {
            if (notes.stream().noneMatch(m -> m.key.equals(n.key))) {
                notes.add(n);
                lines.put(n.key, new ArrayList<>());
                changes++;
            }
        }
        from.lines.forEach((key, theirs) -> {
            List<Word> mine = new ArrayList<>(line(key));
            Set<Long> had = new java.util.HashSet<>();
            mine.forEach(w -> had.add(w.id));
            boolean did = false;
            for (int i = 0; i < theirs.size(); i++) {
                Word w = theirs.get(i);
                boolean own = w.who.equals(from.owner);
                if (w.id != 0 && !had.contains(w.id)) {
                    mine.add(w.crossed(own && w.cut));
                    did = true;
                } else if (own && w.id != 0 && !w.who.equals(owner)) {
                    int at = nth(mine, w.id, nr(theirs, i));
                    if (at >= 0 && mine.get(at).cut != w.cut) {
                        mine.set(at, w);
                        did = true;
                    }
                }
            }
            if (did) {
                lines.put(key, mine);
                changes++;
            }
        });
        last = Math.max(last, from.last);
        return changes != before;
    }

    /** How many words of the same go of the pen are before this one. */
    private static int nr(List<Word> l, int i) {
        int n = 0;
        for (int k = 0; k < i; k++) {
            n += l.get(k).id == l.get(i).id ? 1 : 0;
        }
        return n;
    }

    private static int nth(List<Word> l, long id, int nr) {
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).id == id && nr-- == 0) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ what it says of things

    /** What the book has to say of an artifact or a tool: as short as it can be. Null for what has no entry. */
    public static String about(Kind k) {
        return switch (k) {
            case ENDLESS_ROPE -> "Never runs out.";
            case ROCKSIGHT_LANTERN -> "Its light goes through rock.";
            case DEPTH_METER -> "How deep you are. When it breathes.";
            case BREATH_ANCHOR -> "Hold it out: nothing moves you. Not even falling.";
            case JOINT_PICK -> "Splits stone along its joints. Shells and plates too.";
            case NAIL -> "Nailed things stay put. Even in mid-air. Feet, too.";
            case HALF_DOOR -> "Two halves. In one, out the other.";
            case JAR_OF_QUIET -> "Open: no sound near it.";
            case EARLY_MAP -> "Shows a place after its next regrowth.";
            case UPWARD_BUCKET -> "Poured water falls up. So does what stands in it.";
            case BOTTLED_NOON -> "Fill it in the sun. Uncork it in the dark. Look away.";
            case DARK_LANTERN -> "Gives off dark. Nothing sees in. You see out.";
            case QUICKTHORN -> "Thorns where it lands. Half a minute.";
            case SKIPSTONE -> "Seven skips. Each hits harder.";
            case BONE_OF_CONTENTION -> "They fight over it. Each falls for it once.";
            case MENDING_THREAD -> "Mends one hurt part. Once.";
            case MENDING_HANDS -> "Hold a hurt part. Keep still.";
            case QUILLS -> "What hits you gets them. Rattle when you run.";
            case CURTAIN_PELT -> "Sells.";
            case STUMP_FEATHER -> "Under the boots: no steps to hear.";
            case PALE_SKIN -> "Rub it on: nothing to smell.";
            case KNUCKLE -> "Lash it to a pick.";
            case KNUCKLE_PICK -> "Goes through granite.";
            case SHED_GLASS -> "Wind cloth round one end: a blade.";
            case GLASS_BLADE -> "Sharper than steel. Glances off iron.";
            case EMBER_HEART -> "Stand more and more heat.";
            case FLOATER_SACS -> "Fall slower. Grown: hang in an updraft.";
            case GLIDER_MEMBRANE -> "Hold to glide. Look down: faster.";
            case LIMPET_GRIP -> "Hold to cling, even to polished rock.";
            case HEARTWOOD -> "Hold to grip wood. Heals slowly. Hits like a staff.";
            case BRINE_GILLS -> "Breathe under water. Grown: brine too.";
            case SWARM -> "Through a thin wall, pack and all.";
            case HOLLOW_CHEST -> "Bigger bag. Whistles in the wind.";
            case PASSENGER -> "Its head turns to artifacts nearby.";
            case SMALL_WEATHER -> "Mist to hide in. Its rain takes your scent.";
            case UMBRELLA -> "Open in a fall: float. Mind the wind.";
            case PATIENT_HAMMER -> "Hit, hit, hit. Then all of it at once.";
            case FAR_FIST -> "Punch here. Lands over there.";
            case THICK_AIR -> "Held up: what's fast goes slow. Slow things walk in.";
            case OTHERS_COAT -> "They see one of their own. They still smell you.";
            case SLOW_CANDLE -> "All in its light goes slow. Put it out to save it.";
            case BOTTLE_OF_BREATH -> "Fill it in the wind. Then all that wind at once.";
            case ECHO_SHELL -> "Has every sound you've heard. Makes it where it lies.";
            case FOLDING_STAIR -> "Twenty steps. Pull the last one.";
            case HOMESICK_COMPASS -> "Points to where you last set it down.";
            case THIN_EDGE -> "Cuts anything. Don't lay it down bare.";
            case HOUND_KNIVES -> "Go for what you fight. Hold: they come.";
            case SMALL_MOON -> "Hold: round and round. Let go: there it goes.";
            case FIRST_LIGHT -> "Goes through plates. Stops no blow.";
            case STANDING_CUT -> "Its cuts stay in the air. Mind your own.";
            case GLUTTON -> "Eats what it kills. Grows.";
            case BACKBONE -> "A sword, or a whip. As a whip it is never quite still.";
            case GIVE_AND_TAKE -> "Stick it in, pull. The lighter one goes.";
            case CRESCENT -> "Flick it. Out in a curve, cuts, and back.";
            case GRUDGE -> "Take their blows on it. Shove: all back.";
            case DOWNSTROKE -> "Only down. Hold, and it takes you up first.";
            case LAST_WORD -> "Hold. Let go. Gone for good. Then it rests a day.";
            case SPARE_HANDS -> "Two more hands. Light, tools. No weapons.";
            case BELL_THROAT -> "Call, and see the walls. Everything hears it.";
            case BOULDER -> "Hold: a stone. Nothing hurts. Heavy as one.";
            case SPRING_SHINS -> "Hold jump, let go. Lands soft, too.";
            case SPINNERET -> "A line from the wrist. Swing on it.";
            case TIDAL_BLOOD -> "Out-breath: light. In-breath: heavy.";
            case RAM_BROW -> "Run, head first. Grown: rock too.";
            case STORM_VEIN -> "Fast through the air fills it. Mind what you touch.";
            case FEELERS -> "Bend to whatever is alive.";
            case MOULT -> "Out of your skin. They go for the skin.";
            case MANTIS_ARMS -> "Empty hand, hit: blades.";
            case STING -> "Gets what comes from behind. By itself.";
            case FIND -> "A light in a bone. The hall pays.";
            case WARM_SPOON -> "Never cools. Good for stiff hands.";
            case DOWNHILL_MARBLE -> "Rolls the way down.";
            case WET_MATCH -> "Burns when it's wet. Only then.";
            case LOYAL_COIN -> "Throw it. Clink. Back in the pocket.";
            case DRY_SOCK -> "Rub it over you. Dry.";
            case FRIENDS_WHISTLE -> "Heard by who shared your fire. Nobody else.";
            case COIL -> "Tie it off. Climb.";
            case GRAPNEL -> "Throw it up. Pull before you trust it.";
            case LAMP -> "Light. Works from a hook. Cover it when you hear something.";
            case TORCH -> "Brighter than a lantern. Burns down. Not under water.";
            case CAP_LAMP -> "Light where you look. Both hands free.";
            case FLARE -> "White light, half a minute. Loud.";
            case GLOWCAP -> "Cold light. Sticks where it lands, also under water.";
            case CANDLE -> "A small light. Marks the way back.";
            case PICK -> "Soil and soft rock. Deep rock: slow.";
            case HAMMER -> "Drives pegs.";
            case PEG -> "Peg in rock, rope on peg.";
            case DRESSING -> "Broken becomes hurt. Heal at a base.";
            case BLOOD_RELIC -> "Let it root. Bleed on it. It gives some back.";
            case POWDER -> "Set it down. Get away.";
            case AXE -> "Roots, vines, wood.";
            case SAW -> "Wood, faster.";
            case HOE -> "Soil, sand, ash. Not rock.";
            case KNIFE -> "For rope, and worse.";
            case SWORD -> "The town's. They know their own.";
            case SPEAR -> "Reaches further than they do.";
            case BOW -> "Needs arrows.";
            default -> null;
        };
    }

    // ------------------------------------------------------------------ keeping it

    public void write(DataOutputStream out) throws IOException {
        out.writeByte(4);
        names(out, artifacts);
        names(out, tools);
        names(out, layers);
        names(out, hints);
        noted(out, creatures);
        noted(out, havens);
        out.writeInt(notes.size());
        for (Note n : notes) {
            out.writeUTF(n.page);
            out.writeUTF(n.key);
        }
        out.writeInt(lines.size());
        for (Map.Entry<String, List<Word>> e : lines.entrySet()) {
            out.writeUTF(e.getKey());
            out.writeInt(e.getValue().size());
            for (Word w : e.getValue()) {
                out.writeUTF(w.text);
                out.writeUTF(w.who);
                out.writeLong(w.id);
                out.writeBoolean(w.cut);
            }
        }
        out.writeLong(last);
    }

    private static void noted(DataOutputStream out, Map<? extends Enum<?>, Boolean> all) throws IOException {
        out.writeInt(all.size());
        for (Map.Entry<? extends Enum<?>, Boolean> e : all.entrySet()) {
            out.writeUTF(e.getKey().name());
            out.writeBoolean(e.getValue());
        }
    }

    private static void names(DataOutputStream out, Set<? extends Enum<?>> all) throws IOException {
        out.writeInt(all.size());
        for (Enum<?> e : all) {
            out.writeUTF(e.name());
        }
    }

    /** Reads what {@link #write} wrote. What the game has no name for any more is left out. */
    public void read(DataInputStream in) throws IOException {
        int kind = in.readByte();
        if (kind < 1 || kind > 4) {
            throw new IOException("A knowledge book of a newer kind");
        }
        if (kind == 2) { // two augments that grew together had an entry then
            for (int n = in.readInt(); n > 0; n--) {
                in.readUTF();
            }
        }
        names(in, Kind.class, artifacts);
        names(in, Kind.class, tools);
        names(in, Layer.class, layers);
        names(in, Hint.class, hints);
        noted(in, Creature.class, creatures);
        havens.clear();
        if (kind > 3) { // shelters had no entry before
            noted(in, Haven.class, havens);
        }
        notes.clear();
        for (int n = in.readInt(); n > 0; n--) {
            String page = in.readUTF();
            notes.add(new Note(page.startsWith("pairs-") ? "augments-" + page.substring(6) : page, in.readUTF()));
        }
        lines.clear();
        for (int n = in.readInt(); n > 0; n--) {
            String key = in.readUTF();
            List<Word> l = new ArrayList<>();
            for (int k = in.readInt(); k > 0; k--) {
                l.add(new Word(in.readUTF(), in.readUTF(), in.readLong(), in.readBoolean()));
            }
            if (!key.startsWith("p-")) {
                lines.put(key, l);
            }
        }
        last = in.readLong();
        changes++;
    }

    private static <E extends Enum<E>> void noted(DataInputStream in, Class<E> of, Map<E, Boolean> into) throws IOException {
        into.clear();
        for (int n = in.readInt(); n > 0; n--) {
            E e = named(of, in.readUTF());
            boolean noted = in.readBoolean();
            if (e != null) {
                into.put(e, noted);
            }
        }
    }

    private static <E extends Enum<E>> void names(DataInputStream in, Class<E> of, Set<E> into) throws IOException {
        into.clear();
        for (int n = in.readInt(); n > 0; n--) {
            E e = named(of, in.readUTF());
            if (e != null) {
                into.add(e);
            }
        }
    }

    private static <E extends Enum<E>> E named(Class<E> of, String name) {
        for (E e : of.getEnumConstants()) {
            if (e.name().equals(name)) {
                return e;
            }
        }
        return null;
    }
}
