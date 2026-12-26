package com.example.abyss.play;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Haven;
import com.example.abyss.item.Hint;
import com.example.abyss.item.Journal;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Rarity;
import com.example.abyss.world.gen.Layer;

import java.util.ArrayList;
import java.util.List;

/**
 * How what a {@link Journal} holds is laid over its pages ({@code docs/game/knowledge.md}): paper slips along the edge, one for each section there is
 * anything in; every rarity on a page of its own; so many entries to a page as fit; notes after the last of them, and over the page when the paper is
 * full. Made for hundreds of entries. Pure: how high things are is told by whoever draws them.
 */
final class Pages {

    /** A section's paper slip. Those of the artifacts have small ones under theirs. */
    record Slip(String id, String label, boolean small) {
    }

    /** An entry: an artifact or a tool, a creature, a shelter, or something about a layer or a light. */
    record Row(String key, Kind kind, Creature creature, Haven haven, String name, List<Journal.Word> words) {
        boolean hint() {
            return kind == null && creature == null && haven == null;
        }

        /** Whether its drawing takes more room than that of a thing. */
        boolean large() {
            return creature != null || haven != null;
        }

        /** What it says of the light about an artifact, if it does. */
        Hint light() {
            Hint h = hint() && key.startsWith("h-") ? Hint.valueOf(key.substring(2)) : null;
            return h != null && h.light() ? h : null;
        }
    }

    /** A note somebody wrote. */
    record Note(String key, List<Journal.Word> words) {
    }

    /**
     * What stands together, beginning on a page of its own.
     *
     * @param page   what its notes are kept under
     * @param rarity null where there is none
     * @param full   the most entries on a page, and {@code last} on the last one, which leaves paper for notes
     */
    record Group(String page, String head, Rarity rarity, int full, int last, List<Row> rows, List<Note> notes) {
    }

    /**
     * One side of a sheet.
     *
     * @param first whether the group begins here
     * @param blank whether there is room for another note
     */
    record Leaf(Group group, boolean first, List<Row> rows, List<Note> notes, boolean blank) {
    }

    /** How much of a page's height something takes. */
    interface Measure {
        double row(Row r);

        double note(Note n);
    }

    private static final int UNDER = 3;
    private static final int NOTES = 9;
    static final String ARTIFACTS = "artifacts", UTILITY = "utility", SMALL = "small", AUGMENTS = "augments", TOOLS = "tools", LIGHTS = Journal.LIGHTS, TOWN = Journal.TOWN;

    private Pages() {
    }

    // ------------------------------------------------------------------ sections

    /** The slips there are: a section has none before there is something in it. */
    static List<Slip> slips(Journal j) {
        List<Slip> out = new ArrayList<>();
        List<Kind> all = j.artifacts();
        boolean lights = !j.lights().isEmpty();
        if (!all.isEmpty() || lights) {
            out.add(new Slip(ARTIFACTS, "Artifacts", false));
        }
        if (all.stream().anyMatch(k -> k.sort == Kind.Sort.UTILITY || k.small())) {
            out.add(new Slip(UTILITY, "Utility", true));
        }
        if (all.stream().anyMatch(k -> k.sort == Kind.Sort.AUGMENT)) {
            out.add(new Slip(AUGMENTS, "Augments", true));
        }
        if (lights) {
            out.add(new Slip(LIGHTS, "Their light", true));
        }
        if (!j.tools().isEmpty()) {
            out.add(new Slip(TOOLS, "Tools", false));
        }
        if (!j.notes(TOWN).isEmpty()) {
            out.add(new Slip(TOWN, "The town", false));
        }
        for (Layer l : j.layers()) {
            out.add(new Slip(l.name(), l.displayName(), false));
        }
        return out;
    }

    /** Where a slip leads: the big one of the artifacts to the first of its small ones. Something that isn't there leads to the last thing that is; null in an empty book. */
    static String leads(Journal j, String id) {
        List<Slip> all = slips(j);
        if (all.isEmpty()) {
            return null;
        }
        if (ARTIFACTS.equals(id) && all.getFirst().id.equals(ARTIFACTS)) {
            return all.get(1).id;
        }
        return all.stream().anyMatch(s -> s.id.equals(id)) ? id : all.getLast().id.equals(ARTIFACTS) ? all.get(1).id : all.getLast().id;
    }

    static List<Group> groups(Journal j, String at) {
        List<Group> out = new ArrayList<>();
        switch (at) {
            case UTILITY, AUGMENTS -> {
                Kind.Sort sort = at.equals(UTILITY) ? Kind.Sort.UTILITY : Kind.Sort.AUGMENT;
                List<Kind> all = j.artifacts().stream().filter(k -> k.sort == sort).toList();
                for (Rarity r : Rarity.values()) {
                    List<Row> rows = all.stream().filter(k -> k.rarity == r).map(k -> row(j, k)).toList();
                    if (!rows.isEmpty()) {
                        out.add(group(j, at + "-" + r.name(), switch (r) {
                            case COMMON -> "Common ";
                            case RARE -> "Rare ";
                            case UNIQUE -> "Epic ";
                            case LEGENDARY -> "Legendary ";
                        } + (at.equals(UTILITY) ? "utility artifacts" : "augments"), r, 7, 5, rows));
                    }
                }
                List<Row> small = at.equals(UTILITY) ? j.artifacts().stream().filter(Kind::small).map(k -> row(j, k)).toList() : List.of();
                if (!small.isEmpty()) {
                    out.add(group(j, SMALL, "Small finds", null, 7, 5, small));
                }
            }
            case TOOLS -> out.add(group(j, TOOLS, "Tools", null, 7, 5, j.tools().stream().map(k -> row(j, k)).toList()));
            case LIGHTS -> out.add(group(j, LIGHTS, "The light about artifacts", null, 7, 5, hints(j, j.lights())));
            case TOWN -> out.add(group(j, TOWN, "The town", null, 7, 5, List.of()));
            default -> {
                Layer l = Layer.valueOf(at);
                List<Row> layer = new ArrayList<>(hints(j, j.hints(l)));
                Haven haven = j.haven(l);
                if (haven != null) {
                    layer.add(new Row(Journal.key(haven), null, null, haven, haven.label, j.line(Journal.key(haven))));
                }
                out.add(group(j, at, l.displayName(), null, 10, 7, layer));
                List<Row> seen = j.creatures(l).stream().map(c -> new Row(Journal.key(c), null, c, null, c.label, j.line(Journal.key(c)))).toList();
                if (!seen.isEmpty()) {
                    out.add(group(j, at + "-c", "Creatures", null, 5, 4, seen));
                }
            }
        }
        return out;
    }

    private static List<Row> hints(Journal j, List<Hint> of) {
        return of.stream().map(h -> new Row(Journal.key(h), null, null, null, "", j.line(Journal.key(h)))).toList();
    }

    private static Row row(Journal j, Kind k) {
        return new Row(Journal.key(k), k, null, null, k.label, j.line(Journal.key(k)));
    }

    private static Group group(Journal j, String page, String head, Rarity r, int full, int last, List<Row> rows) {
        return new Group(page, head, r, full, last, rows, j.notes(page).stream().map(n -> new Note(n, j.line(n))).toList());
    }

    // ------------------------------------------------------------------ pages

    /**
     * Lays groups over pages.
     *
     * @param room  how high a page is under its heading
     * @param blank how much of that a new note needs
     * @return the pages, two and two open together; the last may be null
     */
    static List<Leaf> leaves(List<Group> groups, double room, double blank, Measure m) {
        List<Leaf> out = new ArrayList<>();
        for (Group g : groups) {
            int at = 0;
            double used;
            do {
                int left = g.rows.size() - at;
                int most = left <= g.last ? left : Math.min(g.full, left - 1);
                int n = 0;
                used = 0;
                while (n < most && (n == 0 || used + m.row(g.rows.get(at + n)) <= room)) {
                    used += m.row(g.rows.get(at + n++));
                }
                out.add(new Leaf(g, at == 0, g.rows.subList(at, at + n), List.of(), false));
                at += n;
            } while (at < g.rows.size());
            notes(out, g, used, room, blank, m);
        }
        if (out.size() % 2 == 1) {
            Leaf l = out.getLast();
            if (!l.rows.isEmpty()) {
                // The paper beside it is free, so that is what the notes are written on.
                out.removeLast();
                out.add(new Leaf(l.group, l.first, l.rows, List.of(), false));
                out.add(new Leaf(l.group, false, List.of(), l.notes, true));
            } else {
                out.add(null);
            }
        }
        return out;
    }

    /** Writes a group's notes under its last entries, and on over the page. */
    private static void notes(List<Leaf> out, Group g, double used, double room, double blank, Measure m) {
        List<Note> here = new ArrayList<>();
        int most = g.rows.isEmpty() ? NOTES : UNDER;
        int at = 0;
        while (true) {
            while (at < g.notes.size() && here.size() < most && (used + m.note(g.notes.get(at)) <= room || used == 0)) {
                used += m.note(g.notes.get(at));
                here.add(g.notes.get(at++));
            }
            boolean free = at == g.notes.size() && here.size() < most && used + blank <= room;
            Leaf l = out.removeLast();
            out.add(new Leaf(g, l.first, l.rows, here, free));
            if (free) {
                return;
            }
            out.add(new Leaf(g, false, List.of(), List.of(), false));
            here = new ArrayList<>();
            used = 0;
            most = NOTES;
        }
    }
}
