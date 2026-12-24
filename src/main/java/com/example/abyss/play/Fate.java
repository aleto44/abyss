package com.example.abyss.play;

import com.example.abyss.item.Item;
import com.example.abyss.item.Journal;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Remains;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Who is down there now, who was before them, and what dying takes ({@code docs/game/modes_and_death.md}). In a Normal world whoever gave the
 * town's blood relic a drop of blood is made again there, and loses what they carried. In a Hard one there is no blood relic, and who dies is
 * dead: somebody else is given a helmet, and knows nothing of what the one before them knew until they find their book. The same happens in a
 * Normal world to whoever never gave any blood, so that no death ends a world.
 */
public final class Fate {

    /** What delvers are called who get their helmets now: names that say nothing about anybody. */
    private static final String[] NAMES = {"Ada", "Alder", "Ash", "Bennet", "Brice", "Cass", "Clem", "Dara", "Darrow", "Eden", "Ellis", "Emery", "Esker", "Fallow", "Finch", "Flint", "Gray", "Harper", "Haven", "Hollis",
            "Indy", "Jules", "Juniper", "Kerr", "Kit", "Lennox", "Linden", "Lou", "Maren", "Marlow", "Mika", "Nico", "Oakley", "Orrin", "Perrin", "Quincy", "Reed", "Remy", "Robin", "Rowan", "Rue", "Sage", "Sam",
            "Shea", "Sky", "Sorrel", "Tamsin", "Tarn", "Teal", "Thorne", "Toby", "Vale", "Wilder", "Winter", "Yarrow"};

    /** Somebody who was down there and is dead for good. */
    public static final class Gone {
        public final String name;
        /** The world's age when they died, by which their body is known; and of what. */
        public final double since;
        public final String how;
        /** Whose blood and whose hand it was: what {@link Fate#me} said while they lived. */
        final String id;
        /** What stands in their book and what they knew, until somebody has read it; null after that, and for those who had none. */
        private byte[] book;
        private final Set<Kind> known = EnumSet.noneOf(Kind.class);

        private Gone(String name, double since, String how, String id) {
            this.name = name;
            this.since = since;
            this.how = how;
            this.id = id;
        }

        boolean hasBook() {
            return book != null;
        }
    }

    private final long seed;
    private boolean hard;
    /** Whether the town's relic has their blood. Everybody who was there before one had to give it has given it. */
    private boolean linked = true;
    /** How many were there before them. */
    private int nr;
    /** What they are called; "" for whoever nobody has asked. */
    private String name = "";
    private final List<Gone> gone = new ArrayList<>();

    Fate(long seed) {
        this.seed = seed;
    }

    /** A world begins, and somebody in it who has given nobody any blood. */
    void begins(boolean hard) {
        this.hard = hard;
        linked = false;
        name = names();
    }

    /** What dying takes in this world: who they are, and not only what they carry. */
    public boolean hard() {
        return hard;
    }

    /** Whether the town's relic makes them again. */
    public boolean linked() {
        return linked && !hard;
    }

    void bleeds() {
        linked = true;
    }

    public String name() {
        return name;
    }

    /** How many were there before them. */
    public int nr() {
        return nr;
    }

    public List<Gone> gone() {
        return Collections.unmodifiableList(gone);
    }

    /** Who they are to a blood relic and to a book: not their name, which others have too. */
    String me() {
        return id(nr);
    }

    private static String id(int nr) {
        return nr == 0 ? Play.ME : Play.ME + " " + (nr + 1);
    }

    /** A name for whoever is there now: another than any before them had, as long as there are any. */
    private String names() {
        for (int k = 0; ; k++) {
            long h = (seed * 0x9E3779B97F4A7C15L ^ nr * 0xC2B2AE3D27D4EB4FL) + k * 0x165667B19E3779F9L;
            h = (h ^ h >>> 29) * 0xBF58476D1CE4E5B9L;
            String n = NAMES[(int) Math.floorMod(h ^ h >>> 32, (long) NAMES.length)];
            if (k > 400 || gone.stream().noneMatch(g -> g.name.equals(n))) {
                return n;
            }
        }
    }

    // ------------------------------------------------------------------ who dies for good

    /** Whoever is there now stays where they fell, with their book; somebody else takes their place, who has nothing and knows nothing. */
    void another(Play play, Remains body) {
        Gone g = new Gone(name.isEmpty() ? "A delver" : name, body == null ? play.air.age() : body.since, body == null ? "" : body.how, me());
        // What they wrote is in their hand and not in the next one's.
        play.book.by(Play.ME, g.id);
        play.master.by(Play.ME, g.id);
        if (body != null) {
            try {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                play.book.write(new DataOutputStream(bytes));
                g.book = bytes.toByteArray();
            } catch (IOException e) {
                throw new UncheckedIOException(e); // memory doesn't fail
            }
            g.known.addAll(play.own.known());
            body.bag.put(new Item(Kind.BOOK));
        }
        gone.add(g);
        nr++;
        linked = false;
        name = names();
        play.own.anew();
        play.book.clear();
    }

    /** Who of those before them a body is; null if it is their own. */
    public Gone whose(Remains body) {
        for (Gone g : gone) {
            if (g.since == body.since) {
                return g;
            }
        }
        // They may have died before and been made again: whoever was there at that time.
        for (Gone g : gone) {
            if (body.since < g.since) {
                return g;
            }
        }
        return null;
    }

    /** Whose book something on a body is; null if it isn't one, or only a book. */
    Gone writer(Remains body, Item i) {
        Gone g = i == null || i.kind() != Kind.BOOK ? null : whose(body);
        return g != null && g.hasBook() && g.since == body.since ? g : null;
    }

    /** They read the book of one before them: from then on it is in their own. */
    void reads(Play play, Gone g) {
        Journal theirs = new Journal(g.id);
        try {
            theirs.read(new DataInputStream(new ByteArrayInputStream(g.book)));
        } catch (IOException e) {
            throw new UncheckedIOException("The book of " + g.name + " can't be read", e);
        }
        play.book.copy(theirs);
        g.known.forEach(play.own::learn);
        g.book = null;
        g.known.clear();
    }

    // ------------------------------------------------------------------ keeping

    void write(DataOutputStream out) throws IOException {
        out.writeByte(1);
        out.writeBoolean(hard);
        out.writeBoolean(linked);
        out.writeInt(nr);
        out.writeUTF(name);
        out.writeInt(gone.size());
        for (Gone g : gone) {
            out.writeUTF(g.name);
            out.writeDouble(g.since);
            out.writeUTF(g.how);
            out.writeUTF(g.id);
            out.writeInt(g.book == null ? -1 : g.book.length);
            if (g.book != null) {
                out.write(g.book);
            }
            out.writeInt(g.known.size());
            for (Kind k : g.known) {
                out.writeUTF(k.name());
            }
        }
    }

    void read(DataInputStream in) throws IOException {
        int kind = in.readByte();
        if (kind != 1) {
            throw new IOException("Written by a newer game");
        }
        hard = in.readBoolean();
        linked = in.readBoolean();
        nr = in.readInt();
        name = in.readUTF();
        gone.clear();
        for (int n = in.readInt(); n > 0; n--) {
            Gone g = new Gone(in.readUTF(), in.readDouble(), in.readUTF(), in.readUTF());
            int bytes = in.readInt();
            if (bytes >= 0) {
                g.book = new byte[bytes];
                in.readFully(g.book);
            }
            for (int k = in.readInt(); k > 0; k--) {
                Kind known = Kind.named(in.readUTF());
                if (known != null) {
                    g.known.add(known);
                }
            }
            gone.add(g);
        }
    }
}
