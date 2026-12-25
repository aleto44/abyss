package com.example.abyss.item;

import com.example.abyss.life.Things;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Whether everything there has to be for an artifact, an augment or a small find is there: each failure names the kind and what it lacks ({@code docs/engine/adding.md}). */
class KindsCompleteTest {

    private static List<Kind> all() {
        return Stream.of(Kind.values()).filter(k -> k.artifact() || k.small()).toList();
    }

    /** @param lacks what a kind lacks, or null */
    private static void none(Function<Kind, String> lacks) {
        List<String> out = new ArrayList<>();
        for (Kind k : all()) {
            String s;
            try {
                s = lacks.apply(k);
            } catch (RuntimeException e) {
                s = e.toString();
            }
            if (s != null) {
                out.add(k + ": " + s);
            }
        }
        assertEquals(List.of(), out);
    }

    @Test
    void eachHasAShapeOfItsOwn() {
        none(k -> {
            Things.Thing t = Things.of(k);
            if (t.reach() <= 0.02f || t.reach() > 3) {
                return "its shape in life/Things is " + 2 * t.reach() + " blocks long";
            }
            for (Kind o : all()) {
                if (o != k && Things.of(o).figure() == t.figure()) {
                    return "it looks the same as " + o;
                }
            }
            return null;
        });
    }

    @Test
    void eachHasANoteAndIsSaidHowToUse() {
        none(k -> {
            String note = Journal.about(k);
            if (note == null) {
                return "no note in Journal.about";
            }
            if (note.length() > 60) {
                return "its note is " + note.length() + " letters long, and may be 60";
            }
            if (Uses.of(k).isEmpty()) {
                return "nothing in Uses.of";
            }
            String hint = Uses.hint(k);
            if (hint.length() > 140) {
                return "its hint is " + hint.length() + " letters long, and has to fit across the screen: " + hint;
            }
            return k.does.isBlank() || k.label.isBlank() ? "no name, or no word on what it does" : null;
        });
    }

    @Test
    void eachHasAPlaceInTheBook() {
        none(k -> {
            Journal j = new Journal("Alex");
            return !j.met(k) ? "the book doesn't take it" : !j.artifacts().contains(k) ? "it is among the tools in the book" : null;
        });
    }

    @Test
    void eachTakesRoomAndIsWorthSomething() {
        none(k -> {
            if (k.rarity == null) {
                return "no rarity";
            }
            if (k.wide < 1 || k.high < 1 || k.wide > Numbers.BAG_WIDE || k.high > Numbers.BAG_HIGH) {
                return k.wide + " by " + k.high + " doesn't fit a bag";
            }
            int worth = Numbers.worth(k);
            int least = k.small() ? 10 : 80;
            if (worth < least) {
                return "worth only " + worth + " coins";
            }
            return Numbers.leaderWants(new Item(k)) < worth ? "bought for less than it is sold for" : null;
        });
    }

    /** Everything but the legendary ones, which have places of their own, turns up in a cell at some depth. */
    @Test
    void eachCanBeFound() {
        java.util.Set<Kind> met = java.util.EnumSet.noneOf(Kind.class);
        for (long h = 0; h < 400_000; h++) {
            met.add(Finds.artifact(h * 0x9E3779B97F4A7C15L, h % 11 / 10.0));
        }
        for (long h = 0; h < 200; h++) {
            met.add(Kind.trinket(h));
        }
        none(k -> k == Kind.FIND || k.rarity == Rarity.LEGENDARY || met.contains(k) ? null : "it lies nowhere (item/Finds)");
    }

    /** Where what they do can be written: everything that acts, and nothing that only shows, tells, sells or lays out. */
    private static final List<String> NOT = List.of("PlayView.java", "Pages.java", "Notices.java", "Shop.java", "Fill.java", "FitterWords.java", "Handling.java", "HallView.java", "Dealers.java");

    @Test
    void eachDoesSomething() throws IOException {
        StringBuilder code = new StringBuilder();
        for (String dir : List.of("play", "art", "entity")) {
            try (Stream<Path> files = Files.list(Path.of("src/main/java/com/example/abyss", dir))) {
                for (Path p : files.filter(f -> f.toString().endsWith(".java") && !NOT.contains(f.getFileName().toString())).toList()) {
                    code.append(Files.readString(p).replaceAll("//.*|/\\*(?s:.)*?\\*/", ""));
                }
            }
        }
        code.append(Files.readString(Path.of("src/main/java/com/example/abyss/item/Belongings.java")));
        String text = code.toString();
        none(k -> k == Kind.FIND || java.util.regex.Pattern.compile("\\b" + k.name() + "\\b").matcher(text).find() ? null : "nothing in play/, art/ or entity/ asks for it, so it does nothing");
    }

    @Test
    void noButtonDoesTwoThingsAtOnce() {
        assertEquals(List.of(), Uses.clashes());
    }

    @Test
    void theDocsHaveTheSameTable() throws IOException {
        String is = Files.exists(Uses.DOCS) ? Files.readString(Uses.DOCS).replace("\r\n", "\n") : "";
        assertEquals(Uses.page(is), is, "run item.Uses to write docs/game/controls.md anew");
    }

    /** What a save has of an artifact there is no more is left out, and all that comes after it is read as it was. */
    @Test
    void aSaveWithSwallowedThunderInItLoads() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeUTF("SWALLOWED_THUNDER"); // as an item was written
        out.writeInt(1);
        out.writeUTF("");
        new Item(Kind.GLUTTON, 1, "").keeping(3).write(out);
        new Item(Kind.FIND, 4, "").write(out);
        new Item(Kind.SLOW_CANDLE, 1, "").keeping(200).keeping("lit").write(out);
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        assertNull(Item.read(in));
        assertEquals(3, Item.read(in).marks());
        assertEquals(4, Item.read(in).count());
        Item candle = Item.read(in);
        assertTrue(candle.marks() == 200 && candle.blood().equals("lit"));
        assertEquals(0, in.available());
    }

    @Test
    void whatIsOutOfTheHandSaysSoOnlyWhileItIs() {
        for (String[] w : new String[][]{{"GIVE_AND_TAKE", "pull"}, {"HOUND_KNIVES", "send them"}}) {
            assertTrue(Uses.hint(Kind.valueOf(w[0]), true).contains(w[1]), w[0]);
            assertTrue(!Uses.hint(Kind.valueOf(w[0])).contains(w[1]), w[0] + " is still in the hand");
        }
    }
}
