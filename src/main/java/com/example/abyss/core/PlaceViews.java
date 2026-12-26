package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.Kind;
import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Elsewhere;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pictures of the shelters and of a spread of abandoned places, from wherever a seed has them: from outside, from inside, and of those who died there. What a
 * view is of comes from its name, as in {@code shelter-rain-house-inside} or {@code place-edge-camp}, and where to stand is looked for on the terrain.
 */
final class PlaceViews {

    /** Whether something stops a look at a block. */
    interface Solid {
        boolean at(int x, int y, int z);
    }

    private final ProceduralGenerator generator;
    private final Solid solid;

    PlaceViews(ProceduralGenerator generator, Solid solid) {
        this.generator = generator;
        this.solid = solid;
    }

    /** Every shelter, and in each layer some of what was left behind. */
    static void add(List<View> views) {
        for (String s : List.of("stovepipe", "low-lamp", "tethered-house", "wind-door", "rain-house", "bracket-camp", "hangers", "tide-house", "waiting-bell", "last-house")) {
            views.add(of("shelter-" + s, 10));
            views.add(of("shelter-" + s + "-inside", 10));
            views.add(of("shelter-" + s + "-outside", 10));
            // Shut by the in-breath; and with the hammer at the bell, when the tide is highest.
            if (s.equals("wind-door")) {
                views.add(of("shelter-wind-door-shut", 200));
            } else if (s.equals("tide-house")) {
                views.add(of("shelter-tide-house-shaft", 24));
            }
        }
        for (String s : List.of("edge-camp", "edge-cave-house", "edge-cave-house-outside", "edge-cliff-house", "edge-cliff-house-outside", "edge-loft", "edge-walled-cave",
                "edge-dead", "forest-hut", "forest-digging", "forest-burial-cave", "forest-way-station", "forest-ring", "forest-ring-outside", "gardens-hut", "gardens-hut-outside",
                "gardens-lean-to", "gardens-round-house", "gardens-burial-cave", "throat-sleeping-hole", "throat-sleeping-hole-outside", "throat-camp", "cloud-hut", "cloud-hall",
                "cloud-round-house", "cloud-round-house-outside", "cloud-cave-house", "cloud-cache", "splinters-hut", "splinters-lean-to", "splinters-dead", "upside-basket",
                "upside-walled-cave", "upside-round-house", "upside-dead", "oceania-boat", "oceania-town-house", "oceania-town-house-outside", "oceania-cliff-house",
                "oceania-cliff-house-outside", "oceania-hall", "oceania-stair", "oceania-way-station", "drain-rock-room", "boiler-round-house", "boiler-stone-huts",
                "boiler-stone-huts-outside", "boiler-dead")) {
            views.add(of("place-" + s, 10));
        }
    }

    /** The old hut's doors and its room, and the deep puddles and what is under them ({@link Elsewhere}). */
    static void ways(List<View> views) {
        for (String s : List.of("edge", "forest", "gardens", "throat", "cloud", "splinters", "upside", "oceania", "drain", "boiler")) {
            views.add(of("hut-" + s, 10));
            views.add(of("hut-" + s + "-mouth", 10));
        }
        for (String s : List.of("hut-inside", "hut-inside-door", "hut-inside-hearth", "hut-inside-bed", "puddle-1", "puddle-2", "puddle-3", "puddle-4", "puddle-1-mouth", "puddle-inside-up",
                "puddle-inside-floor", "puddle-inside-neck")) {
            views.add(of(s, 10));
        }
    }

    private View elsewhere(View view) {
        String[] name = view.place().split("-");
        boolean hut = name[0].equals("hut");
        if (name[1].equals("inside")) {
            Place in = hut ? Elsewhere.room(AbyssGame.SEED, generator) : Elsewhere.pool(AbyssGame.SEED, 0, generator);
            Place.Moving m = Elsewhere.gate(in);
            if (view.place().endsWith("-floor")) {
                // From over one of the things that lie there, a little towards the middle.
                Place.Loose l = in.loose.getFirst();
                double off = Math.max(1, Math.hypot(l.x() - m.x(), l.z() - m.z()));
                return towards(view, l.x() - 5 * (l.x() - m.x()) / off, l.y() + 3.5, l.z() - 5 * (l.z() - m.z()) / off, l.x(), l.y(), l.z());
            }
            // So far in, to the right of the way in and up, and what is looked at from there.
            double[] a = switch (name.length < 3 ? "" : name[2]) {
                case "door" -> new double[]{5.6, -1.4, 1.75, 0, 0.2, 1.2};
                case "hearth" -> new double[]{3.6, -2.9, 1.7, 3.6, 4, 1};
                case "bed" -> new double[]{1.7, 2.9, 1.8, 5, -4, 0.6};
                case "up" -> new double[]{2.5, 1.5, -26, 0, 0, 0};
                case "neck" -> new double[]{0.1, 0, -4.5, 0, 0.1, 0};
                default -> new double[]{0.9, 0.5, 1.7, 5, -0.8, 1.1};
            };
            double c = Math.cos(m.facing());
            double s = Math.sin(m.facing());
            return towards(view, m.x() - a[0] * c + a[1] * s, m.y() + a[2], m.z() - a[0] * s - a[1] * c, m.x() - a[3] * c + a[4] * s, m.y() + a[5], m.z() - a[3] * s - a[4] * c);
        }
        List<Place> all = new ArrayList<>();
        for (Layer l : Layer.values()) {
            if (!hut) {
                all.addAll(Elsewhere.puddles(AbyssGame.SEED, l, generator));
            } else if (l.displayName().toLowerCase(Locale.ROOT).contains(name[1])) {
                all.addAll(Elsewhere.huts(AbyssGame.SEED, l, generator));
            }
        }
        int which = hut ? 0 : name[1].charAt(0) - '1';
        if (which >= all.size()) {
            System.out.printf("[capture] %s: there is none%n", view.name());
            return new View(view.name(), 0, 200, 0, 0, 0);
        }
        Place place = all.get(which);
        System.out.printf(Locale.ROOT, "[capture] %s: %s at %.0f %.0f %.0f%n", view.name(), place.name, place.x, place.y, place.z);
        if (name.length > 2) {
            return outside(view, place);
        }
        Place.Moving m = Elsewhere.gate(place);
        return hut ? before(view, m) : best(view, place.x, place.y + 0.2, place.z, place.facing, 3.2, 2, place).view;
    }

    /** From before a door, as far back as one can go in whichever direction there is most room. */
    private View before(View view, Place.Moving door) {
        double most = 0;
        double way = door.facing();
        for (double turn = -0.6; turn <= 0.61; turn += 0.1) {
            double a = door.facing() + turn;
            double out = 0.5;
            while (out < 5.5 && !solid.at((int) Math.floor(door.x() + (out + 0.4) * Math.cos(a)), (int) Math.floor(door.y() + 1.8), (int) Math.floor(door.z() + (out + 0.4) * Math.sin(a)))) {
                out += 0.1;
            }
            if (out - Math.abs(turn) > most) {
                most = out - Math.abs(turn);
                way = a;
            }
        }
        double out = most + Math.abs(way - door.facing());
        return towards(view, door.x() + out * Math.cos(way), door.y() + 1.8, door.z() + out * Math.sin(way), door.x(), door.y() + 1.2, door.z());
    }

    private static View of(String name, float time) {
        return new View(name, 0, 0, 0, 0, 0, Kind.PLACE, time);
    }

    /** The same view with somewhere to stand. */
    View find(View view) {
        if (view.name().startsWith("hut-") || view.name().startsWith("puddle-")) {
            return elsewhere(view);
        }
        boolean kept = view.place().startsWith("shelter-");
        String what = view.place().substring(view.place().indexOf('-') + 1);
        Place place = kept ? shelter(what) : left(view, what);
        if (place == null) {
            System.out.printf("[capture] %s: there is none%n", view.name());
            return new View(view.name(), 0, 200, 0, 0, 0);
        }
        System.out.printf(Locale.ROOT, "[capture] %s: %s, %s %s %.2f, at %.0f %.0f %.0f%n", view.name(), place.name, place.story.maker(), place.story.ending(), place.story.old(),
                place.x, place.y, place.z);
        if (what.endsWith("-outside")) {
            return outside(view, place);
        }
        if ((what.endsWith("-basket") || what.endsWith("-town-house")) && !place.refuges.isEmpty()) {
            return inside(view, place); // nobody sees them from outside
        }
        if (what.endsWith("-dead") && !place.dead.isEmpty()) {
            return dead(view, place).view;
        }
        if (what.endsWith("-inside") && !place.refuges.isEmpty()) {
            Place.Refuge r = place.refuges.getFirst();
            // Under canvas there is no standing back: from before its flap.
            return r.high() < 2.5 ? best(view, r.x(), r.y() + 0.8, r.z(), r.facing(), 6, 1.4, place).view : inside(view, place);
        }
        if (what.endsWith("-loft") && place.mouth != null) {
            // Between its two walls there is only one way to see it: from where one comes in, and up.
            Place.Mouth m = place.mouth;
            double c = Math.cos(m.facing());
            double t = Math.sin(m.facing());
            return towards(view, m.x() + 1.5 * c, m.y() + 1.6, m.z() + 1.5 * t, m.x() - 4 * c, m.y() + 2.4, m.z() - 4 * t);
        }
        Place.Moving first = place.moving.isEmpty() ? null : place.moving.getFirst();
        if (first != null && first.what() == Place.Works.WIND_DOOR) {
            return best(view, first.x(), first.y(), first.z(), first.facing(), 6, 0.6, null).view;
        }
        if (what.endsWith("-shaft") && first != null) {
            return best(view, first.x(), first.y() - 1.2, first.z(), first.facing(), 4, 1.6, null).view;
        }
        if (kept) {
            Place.Refuge r = place.refuges.getFirst();
            // Two of them look out on the water, and one comes to them from the side.
            boolean bell = r.good() == Place.Good.AIR;
            boolean aside = bell || place.moving.stream().anyMatch(m -> m.what() == Place.Works.TIDE_HAMMER);
            double from = aside ? Math.atan2(place.z - r.z(), place.x - r.x()) : r.facing();
            return best(view, r.x(), r.y() + 0.3 * r.high(), r.z(), from, bell ? 11 : 12 + 1.3 * Math.max(r.halfWidth(), r.halfDepth()), bell ? 5 : 4, place).view;
        }
        return within(view, place);
    }

    /** From wherever in its cave or its hollow one sees most of what they left there, for the way in turns a corner. */
    private View within(View view, Place place) {
        int[] box = place.box();
        List<double[]> built = new ArrayList<>();
        for (int y = box[1]; y <= box[4]; y++) {
            for (int z = box[2]; z <= box[5]; z++) {
                for (int x = box[0]; x <= box[3]; x++) {
                    if (place.built(x, y, z) && solid.at(x, y, z) && (place.mouth == null || place.mouth.inside(x + 0.5, y, z + 0.5))) {
                        built.add(new double[]{x + 0.5, y + 0.5, z + 0.5});
                    }
                }
            }
        }
        double[] mid = new double[3];
        for (double[] b : built) {
            for (int a = 0; a < 3; a++) {
                mid[a] += b[a] / built.size();
            }
        }
        int step = Math.max(1, built.size() / 160);
        double most = 0;
        View best = null;
        for (int k = 0; k < 1300; k++) {
            if (k == 900 && (best != null || place.refuges.isEmpty())) {
                break;
            }
            // From inside a room only if there is nowhere else: some are hardly wider than who looks.
            Place.Refuge inside = k < 900 ? null : place.refuges.get(k % place.refuges.size());
            double r = (inside == null ? 11 : Math.max(inside.halfWidth(), inside.halfDepth())) * Math.sqrt(k * 0.7549 % 1);
            double x = (inside == null ? mid[0] : inside.x()) + r * Math.cos(k * 2.39996);
            double y = inside == null ? mid[1] - 1.5 + 5 * (k * 0.5698 % 1) : inside.y() + 1 + (inside.high() - 1.3) * (k * 0.5698 % 1);
            double z = (inside == null ? mid[2] : inside.z()) + r * Math.sin(k * 2.39996);
            double room = in(x, y, z) ? 0 : Double.MAX_VALUE;
            for (int n = 0; n < 16 && room > 0.7; n++) {
                room = Math.min(room, reach(x, y, z, n * Math.PI / 4, n < 8 ? 0.3 : -0.4, 2));
            }
            if (room < 0.7 || reach(x, y, z, 0, -1.55, 5) > 4 || place.mouth != null && !place.mouth.inside(x, y, z)) {
                continue; // too close to something, over nothing, or still outside
            }
            double[] to = new double[4];
            for (int i = 0; i < built.size(); i += step) {
                double[] b = built.get(i);
                double far = Math.sqrt((b[0] - x) * (b[0] - x) + (b[1] - y) * (b[1] - y) + (b[2] - z) * (b[2] - z));
                if (far > 1.5 && reach(x, y, z, Math.atan2(b[2] - z, b[0] - x), Math.asin((b[1] - y) / far), far) > far - 1) {
                    // As big as it looks, but nothing for being right before the eye.
                    double counts = Math.min(1, 5 / far);
                    to[3] += counts;
                    for (int a = 0; a < 3; a++) {
                        to[a] += counts * b[a];
                    }
                }
            }
            if (to[3] > most) {
                most = to[3];
                best = towards(view, x, y, z, to[0] / to[3], to[1] / to[3], to[2] / to[3]);
            }
        }
        return best != null ? best : best(view, place.x, place.y + 1.4, place.z, place.facing, 13, 4, place).view;
    }

    /** The mouth of the hollow a place is in, from outside: where a delver first comes across it. */
    private View outside(View view, Place place) {
        Place.Mouth m = place.mouth;
        return (m == null ? best(view, place.x, place.y + 1.4, place.z, place.facing, 17, 3, place) : best(view, m.x(), m.y() + 1, m.z(), m.facing(), 14, 5, null)).view;
    }

    /** The first of those who died in a place, from beside them. */
    private Look dead(View view, Place place) {
        Place.Dead d = place.dead.getFirst();
        return best(view, d.x(), d.y() + 0.35, d.z(), d.facing(), 2.6, 1.3, null);
    }

    private static String slug(String name) {
        return name.toLowerCase(Locale.ROOT).replaceFirst("^the ", "").replace(' ', '-');
    }

    private Place shelter(String what) {
        for (Layer l : Layer.values()) {
            Place p = l == Layer.SURFACE ? null : Places.of(AbyssGame.SEED).shelter(l, generator);
            if (p != null && what.startsWith(slug(p.name))) {
                return p;
            }
        }
        return null;
    }

    /** The one of a sort in a layer that is nearest the middle of the world; of the dead, the nearest who can be seen where they are, and of the drowned houses one with a room left. */
    private Place left(View view, String what) {
        String layer = what.substring(0, what.indexOf('-'));
        String sort = what.substring(what.indexOf('-') + 1).replaceFirst("-outside$", "");
        for (Layer l : Layer.values()) {
            if (!l.displayName().toLowerCase(Locale.ROOT).contains(layer)) {
                continue;
            }
            boolean dead = sort.equals("dead");
            List<Place> all = Places.of(AbyssGame.SEED).in(l, generator).stream().filter(p -> !p.kept() && (dead ? !p.dead.isEmpty() : slug(p.name).equals(sort)))
                    .sorted(Comparator.comparingDouble(p -> p.x * p.x + p.z * p.z)).toList();
            return all.stream().filter(p -> dead ? dead(view, p).good > 2.2 : !sort.equals("town-house") || !p.refuges.isEmpty()).findFirst()
                    .orElse(all.isEmpty() ? null : all.getFirst());
        }
        return null;
    }

    /** Somewhere to look from, and how much there is to see from there: 3 is all of it. */
    private record Look(View view, double good) {
    }

    /**
     * From about so far before something and so high over it, a little to a side, wherever least is in the way.
     *
     * @param of the place itself, whose own walls are not in the way; or null if everything is
     */
    private Look best(View view, double x, double y, double z, double facing, double far, double up, Place of) {
        double most = -Double.MAX_VALUE;
        View best = null;
        for (int a = 0; a < 15; a++) {
            double turn = (a + 1) / 2 * 0.28 * (a % 2 == 0 ? 1 : -1) + 0.4;
            for (double d : new double[]{1, 0.8, 1.25, 0.6, 0.4}) {
                for (double h : new double[]{1, 0.4, 1.7, 0}) {
                    double cx = x + far * d * Math.cos(facing + turn);
                    double cy = y + up * h;
                    double cz = z + far * d * Math.sin(facing + turn);
                    double sees = 0;
                    for (int k = -1; k <= 1; k++) {
                        double w = k * far * 0.16;
                        sees += clear(cx, cy, cz, x - w * Math.sin(facing + turn), y + (k == 0 ? 0 : 0.03 * far), z + w * Math.cos(facing + turn), of);
                    }
                    // Nothing right before the eye, whatever it leaves to be seen.
                    double yaw = Math.atan2(z - cz, x - cx);
                    double pitch = Math.atan2(y - cy, Math.hypot(x - cx, z - cz));
                    for (int k = 0; k < 9 && sees > 0; k++) {
                        sees -= 0.12 * (4 - reach(cx, cy, cz, yaw + (k % 3 - 1) * 0.5, pitch + (k / 3 - 1) * 0.35, 4));
                    }
                    double score = sees - 0.12 * Math.abs(turn - 0.4) - 0.3 * Math.abs(d - 1) - 0.12 * Math.abs(h - 1);
                    if (score > most) {
                        most = score;
                        best = towards(view, cx, cy, cz, x, y, z);
                    }
                }
            }
        }
        return new Look(best, most);
    }

    /** From where one stands in a room and sees most of it. */
    private View inside(View view, Place place) {
        for (double free : new double[]{0.8, 0.5, 0.3}) {
            View best = inside(view, place, free);
            if (best != null) {
                return best;
            }
        }
        return towards(view, place.x, place.y + 1.6, place.z, place.x - Math.cos(place.facing), place.y + 1.5, place.z - Math.sin(place.facing));
    }

    /** The same with nothing nearer than {@code free} to the eye, or null if there is no such spot. */
    private View inside(View view, Place place, double free) {
        double most = -Double.MAX_VALUE;
        View best = null;
        for (Place.Refuge r : place.refuges) {
            double c = Math.cos(r.facing());
            double s = Math.sin(r.facing());
            for (int k = 0; k < 500; k++) {
                double right = ((k * 0.7549 % 1) * 2 - 1) * r.halfWidth();
                double out = ((k * 0.5698 % 1) * 2 - 1) * r.halfDepth();
                double x = r.x() + out * c + right * s;
                double z = r.z() + out * s - right * c;
                double y = r.y() + 1.6 + (k % 4) * 0.2;
                double room = Double.MAX_VALUE;
                for (int n = 0; n < 24; n++) {
                    room = Math.min(room, reach(x, y, z, n * Math.PI / 6, n < 12 ? 0.25 : -0.4, 3));
                }
                if (room < free || !r.has(x, y, z) || reach(x, y, z, 0, -1.55, 4) > 3) {
                    continue; // too close to something, or not standing in it
                }
                for (int n = 0; n < 24; n++) {
                    double yaw = n * Math.PI / 12;
                    double far = -12 * (2.2 - reach(x, y, z, yaw, -0.45, 2.2)); // not right behind a crate
                    for (int side = -2; side <= 2; side++) {
                        double t = reach(x, y, z, yaw + side * 0.25, -0.2, 10);
                        // What shows the room counts, not a look out of its door.
                        far += (r.has(x + t * 0.95 * Math.cos(yaw + side * 0.25), y - t * 0.19, z + t * 0.95 * Math.sin(yaw + side * 0.25)) || t < 2 ? Math.min(t, 8) : 1) * (3 - Math.abs(side));
                    }
                    if (far > most) {
                        most = far;
                        best = towards(view, x, y, z, x + 5 * Math.cos(yaw), y - 1.2, z + 5 * Math.sin(yaw));
                    }
                }
            }
            if (best != null) {
                return best; // its best room comes first
            }
        }
        return null;
    }

    /** How far one sees one way, up to {@code most}. */
    private double reach(double x, double y, double z, double yaw, double pitch, double most) {
        double c = Math.cos(pitch);
        for (double t = 0; t < most; t += 0.25) {
            if (in(x + t * c * Math.cos(yaw), y + t * Math.sin(pitch), z + t * c * Math.sin(yaw))) {
                return t;
            }
        }
        return most;
    }

    private boolean in(double x, double y, double z) {
        return solid.at((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    /** How much of the way from one point to another is free, 0 to 1; nothing if the first is walled in. */
    private double clear(double x, double y, double z, double tx, double ty, double tz, Place but) {
        for (int k = 0; k < 6; k++) {
            if (in(x + (k == 0 ? 0.8 : k == 1 ? -0.8 : 0), y + (k == 2 ? 0.7 : k == 3 ? -0.7 : 0), z + (k == 4 ? 0.8 : k == 5 ? -0.8 : 0))) {
                return -1;
            }
        }
        double far = Math.sqrt((tx - x) * (tx - x) + (ty - y) * (ty - y) + (tz - z) * (tz - z));
        int n = Math.max(1, (int) (far / 0.4));
        for (int i = 0; i < n; i++) {
            double t = i / (double) n;
            double px = x + (tx - x) * t;
            double py = y + (ty - y) * t;
            double pz = z + (tz - z) * t;
            if (in(px, py, pz)) {
                boolean own = but != null && but.around((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz)) && t > 0.4;
                return own ? 1 : t;
            }
        }
        return 1;
    }

    private static View towards(View view, double x, double y, double z, double tx, double ty, double tz) {
        double yaw = Math.toDegrees(Math.atan2(tz - z, tx - x));
        double pitch = Math.toDegrees(Math.atan2(ty - y, Math.hypot(tx - x, tz - z)));
        return new View(view.name(), (float) x, (float) (y - com.example.abyss.entity.Player.EYE_HEIGHT), (float) z, (float) yaw, (float) pitch, Kind.FREE, view.time());
    }
}
