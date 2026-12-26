package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Rarity;
import com.example.abyss.life.Look.Held;

import static com.example.abyss.life.Look.*;

/** Who there is: how each kind of person dresses, and strangers of every sort. */
final class Looks {

    private Looks() {
    }

    private static final int[] SKINS = {SKIN, SKIN, SKIN_TAN, SKIN_DARK, SKIN_LIGHT, 0x8f6446};
    private static final int[] HAIRS = {HAIR, HAIR, 0x1f1712, 0x6b4a2c, HAIR_RED, HAIR_GREY, 0xa98a54};
    private static final String[] CUTS = {"short", "long", "bun", "bob", "braid", "bald", "short"};
    private static final int[] TOPS = {SHIRT, 0xb7c4c9, 0x8c5a3c, GREEN, 0x7d6a8a, OCHRE, 0x6f8894, CREAM, 0x9a4a3a};

    private static int pick(int[] from, int dice, int salt) {
        return from[Math.floorMod(dice * 31 + salt * 17 ^ dice >>> 5, from.length)];
    }

    /** Someone's body and hair: anyone's. */
    private static Look body(Look l, int dice) {
        l.skin(pick(SKINS, dice, 1));
        String cut = CUTS[Math.floorMod(dice >>> 3, CUTS.length)];
        int hair = pick(HAIRS, dice, 2);
        l.hair(hair, cut);
        if ((cut.equals("short") || cut.equals("bald")) && (dice & 1) == 0) {
            l.beard(hair, 1 + (dice >>> 7) % 4);
        }
        return l.size(0.9f + (dice >>> 4 & 7) * 0.035f, 0.94f + (dice >>> 8 & 7) * 0.016f);
    }

    /** Somebody else in the same clothes: the colours of their figure with other skin and hair. */
    static int[] another(Look l, Figure f, int dice) {
        Look o = new Look().skin(pick(SKINS, dice, 21));
        int hair = pick(HAIRS, dice, 22);
        return f.dyed(l.skin, o.skin, l.nose, o.nose, l.hair, hair, l.beard, hair);
    }

    static Look crew(int dice) {
        Look l = body(Look.of(pick(TOPS, dice, 3), TROUSER), dice).shortSleeves().size(1.12f, 1);
        return (dice & 4) == 0 ? l.hat("kerchief", pick(new int[]{RED, NAVY, OCHRE}, dice, 4)) : l;
    }

    static Look hand(int dice) {
        return body(Look.of(0x8c5a3c, 0x3f4540), dice).apron(LEATHER2, 17).hat("flat", 0x3e4a52).size(1.08f, 1.01f).holds(Held.CRATE, Held.CHEST);
    }

    static Look clerk(int dice) {
        return body(Look.of(WHITE, 0x3c3a44), dice).coat(NAVY, 17).goggles().holds(Held.FIND, Held.LEDGER, Held.QUILL);
    }

    static Look keeper() {
        return Look.of(SHIRT, 0x39424a).hair(HAIR_GREY, "short").beard(HAIR_GREY, 4).coat(MAROON, 12).hat("tri", MAROON).belt(GOLD2).holds(Held.LEDGER, Held.QUILL);
    }

    static Look smith() {
        return Look.of(0x6b4436, 0x35312d).size(1.24f, 1.03f).skin(SKIN_TAN).hair(HAIR, "bald").beard(HAIR, 6).shortSleeves().apron(LEATHER, 13).gloves(0x4a3426)
                .holds(Held.HAMMER, Held.TONGS, Held.BARS);
    }

    /** Whoever fits the helmets: sleeves up, an apron with the marks of the work on it, spectacles pushed up for the rivets. */
    static Look fitter() {
        return Look.of(0x7f8a80, TROUSER).size(1.02f, 1.02f).skin(SKIN_TAN).hair(HAIR_GREY, "short").shortSleeves().apron(LEATHER2, 15).goggles().belt(LEATHER);
    }

    static Look apprentice() {
        return Look.of(OCHRE, TROUSER).size(0.9f, 0.9f).hair(HAIR_RED, "short").shortSleeves().apron(LEATHER2, 15).holds(Held.BARS);
    }

    static Look sawyer(int dice) {
        return body(Look.of(pick(new int[]{0x9a4a3a, GREEN, 0x6f8894}, dice, 5), 0x4b443a), dice).size(1.12f, 1.02f).shortSleeves().boots(LEATHER, true).holds(Held.BOARDS, Held.LOG);
    }

    static Look lumberjack(int dice) {
        return body(Look.of(pick(new int[]{0x9a4a3a, GREEN, OCHRE}, dice, 30), 0x3f4540), dice).size(1.14f, 1.02f).boots(BOOT, true)
                .hat((dice & 2) == 0 ? "woolly" : "flat", (dice & 2) == 0 ? RED : 0x3e4a52).holds(Held.AXE, Held.LOG);
    }

    static Look timberMaster() {
        return Look.of(GREEN, 0x4b443a).size(1.06f, 1).skin(SKIN_TAN).hair(HAIR_GREY, "braid").coat(0x5a4c38, 14).hat("wide", LEATHER2).belt(GOLD2).holds(Held.LEDGER, Held.QUILL);
    }

    static Look washer(int dice) {
        return body(Look.of(pick(TOPS, dice, 6), TROUSER), dice).robe(pick(new int[]{0x6d7f8a, 0x8a5a4a, 0x5f6a4a}, dice, 7), 0.16f).apron(WHITE, 9).shortSleeves()
                .hat("kerchief", WHITE).holds(Held.BASKET);
    }

    static Look baker() {
        return Look.of(WHITE, 0x6a5a48).size(1.14f, 0.98f).belly().hair(HAIR_GREY, "short").apron(CREAM, 11).hat("woolly", WHITE).shortSleeves().holds(Held.LOAF, Held.FLOUR);
    }

    static Look innkeeper(boolean port) {
        return Look.of(port ? 0x6f8894 : 0x9a4a3a, TROUSER).size(1.16f, 1).belly().hair(port ? HAIR : HAIR_RED, "short").beard(port ? HAIR : HAIR_RED, 5).apron(CREAM, 12).shortSleeves()
                .holds(Held.MUG, Held.KEG);
    }

    static Look cook() {
        return Look.of(CREAM, TROUSER).size(1.05f, 0.95f).skin(SKIN_DARK).hair(HAIR, "bun").robe(0x8a5a4a, 0.15f).apron(WHITE, 9).shortSleeves().holds(Held.SPOON, Held.BASKET, Held.CATCH);
    }

    static Look outfitter(int dice) {
        return body(Look.of(SHIRT, 0x3c3a44), dice).coat(pick(new int[]{0x4a6662, 0x6a4a34, NAVY}, dice, 8), 16).scarf(OCHRE).holds(Held.BROOM, Held.LEDGER, Held.QUILL, Held.HIDE, Held.CLOTH);
    }

    static Look assayer() {
        return Look.of(BLACK, BLACK).size(0.92f, 1.03f).skin(SKIN_LIGHT).hair(HAIR_GREY, "bun").robe(BLACK, 0.12f).belt(GOLD).goggles().scarf(WHITE).holds(Held.FIND);
    }

    /** The leader's: all alike, and no face to be seen. */
    static Look servant() {
        return Look.of(CREAM, CREAM).size(0.92f, 1).robe(CREAM, 0.12f).belt(GOLD).hat("hood", CREAM).veiled().holds(Held.TRAY);
    }

    /** Whoever of them sees to the rest of him, behind the locked door. */
    static Look caretaker() {
        return servant().holds(Held.TRAY, Held.BROOM);
    }

    /** He, who is none of the people. */
    static Look leader() {
        Look l = new Look();
        l.throned = true;
        return l;
    }

    /** Whoever buys what the hall shouldn't hear of, at the back of the port: a hat to be under, and a coat with things in it. */
    static Look smuggler() {
        return Look.of(NAVY, 0x2a2723).skin(SKIN_TAN).hair(0x1f1712, "long").beard(0x1f1712, 3).coat(0x3d4a55, 6).boots(BOOT, true).hat("wide", 0x2b343d).scarf(MAROON).gloves(LEATHER).belt(LEATHER2)
                .holds(Held.WARES);
    }

    /** Their friend at the ropeway, who looks like anybody there. */
    static Look crateKeeper() {
        return Look.of(OCHRE, TROUSER).size(1.08f, 1).skin(SKIN_LIGHT).hair(HAIR, "bob").shortSleeves().apron(LEATHER, 14).hat("flat", GREY).scarf(GREEN).belt(LEATHER2).holds(Held.LIDDED);
    }

    /** Whoever walks the path to the port with a stick, and sees that nothing lies on it. */
    static Look warden() {
        return Look.of(MAROON, 0x35312d).size(1.1f, 1.05f).coat(MAROON, 15).belt(GOLD).boots(BOOT, true).hat("tri", BLACK).holds(Held.STAFF);
    }

    /**
     * One of the town's guards: 0 for the watch, in a coat and a hat; 1 for those in a breastplate, who have been in fights; 2 for
     * the hall's own, the biggest there are, in iron and gold. A sword hangs on all but the watch.
     */
    static Look guard(int dice, int rank) {
        Look l = body(Look.of(MAROON, 0x35312d), dice).coat(MAROON, 15).belt(GOLD).boots(BOOT, true).holds(Held.SPEAR);
        l.guard = rank;
        if (rank == 0) {
            return l.size(1.08f, 1.03f).hat("tri", BLACK);
        }
        l.hooks.add(new Item(Kind.SWORD, 1, "the town"));
        return rank == 1 ? l.plate(IRON, 0x4d5257).hat("iron", IRON).size(1.14f, 1.05f)
                : l.plate(0x3b3f46, GOLD).hat("iron", 0x3b3f46).shawl(RED).size(1.26f, 1.14f);
    }

    static Look mapKeeper() {
        return Look.of(PURPLE, 0x3c3a44).size(0.9f, 0.97f).skin(SKIN_DARK).hair(HAIR_WHITE, "short").beard(HAIR_WHITE, 9).robe(PURPLE, 0.14f).goggles().holds(Held.BOOK, Held.QUILL);
    }

    /**
     * A delver, as far as they have come: 0 for one who was taken on this week, with the bag and the helmet they were given and little else; 1 with gear of
     * their own; 2 seasoned, the first thing growing in them; 3 a veteran, patched and changed; 4 for one of the few who go all
     * the way down, in rags, with more of the abyss in them than not. Of the last two about half have covered it up, and the others let it
     * show. What hangs on their hooks is what they use.
     */
    static Look delver(int dice, int rank) {
        return delver(dice, rank, null);
    }

    /** @param grown what has grown into them, or null for whatever goes with their number */
    static Look delver(int dice, int rank, java.util.Map<Kind, Float> grown) {
        Look l = body(Look.of(SHIRT, TROUSER), dice).boots(BOOT, true).holds(Held.PACK, Held.FIND, Held.PICK, Held.COIL);
        l.beard = -1;
        Outfit o = new Outfit().colours(pick(new int[]{0x4a6662, 0x6a4a34, 0x5a5f4a, 0x74502f, 0x4f5468}, dice, 9),
                pick(new int[]{SCARF, OCHRE, TEALCLOTH, PURPLE}, dice, 10));
        o.dice = dice;
        o.wear = new float[]{0.02f, 0.2f, 0.5f, 0.75f, 1}[rank];
        o.pack = new float[]{0.15f, 0.35f, 0.6f, 0.85f, 1}[rank];
        o.bedroll = rank > 0;
        // Which have grown into them: any may meet any.
        Kind[] all = java.util.Arrays.stream(Kind.values()).filter(k -> k.sort == Kind.Sort.AUGMENT && k.rarity != Rarity.LEGENDARY && (rank > 2 || k.rarity != Rarity.UNIQUE)).toArray(Kind[]::new);
        if (grown != null) {
            grown.forEach(o::grow);
        }
        for (int i = 0; grown == null && i < new int[]{0, 0, 1, 2, 4}[rank]; i++) {
            Kind k = all[Math.floorMod(dice * 7 + i * 3 + (dice >>> 6), all.length)];
            o.grow(k, rank == 2 ? 0.45f : rank == 3 ? 0.7f + 0.2f * i : 1);
        }
        // Kinds they use, the better the longer they have been at it.
        Kind[] utility = {Kind.JOINT_PICK, Kind.DEPTH_METER, Kind.ROCKSIGHT_LANTERN, Kind.BREATH_ANCHOR, Kind.ENDLESS_ROPE};
        if (rank == 0) {
            l.hooks.add(new Item(Kind.LAMP));
        } else if (rank == 1) {
            l.hooks.add(new Item(Kind.LAMP));
            l.hooks.add(new Item(Kind.KNIFE));
        } else {
            for (int i = 0; i < (rank == 2 ? 1 : 3); i++) {
                l.hooks.add(new Item(utility[Math.floorMod((dice >>> 3) + i * 2, utility.length)]));
            }
            if (rank == 2) {
                l.hooks.add(new Item(Kind.LAMP));
            }
        }
        l.rank = rank;
        int taste = Math.floorMod(dice * 0x9E3779B9 >>> 7, 1 << 20);
        if (rank > 2) {
            if ((taste & 1) == 0) {
                o.over(new Kind[]{Kind.GREATCOAT, Kind.ROBE, Kind.MANTLE, Kind.BOILED, Kind.CAPE, Kind.MANTLE}[(taste >> 1) % 6]);
                o.over(o.body == Kind.ROBE ? Kind.COWL : new Kind[]{Kind.HOOD, Kind.WIDE_HAT, Kind.CREST, null}[(taste >> 5) % 4]);
            } else if ((taste >> 1 & 3) == 0) {
                o.over(Kind.CREST);
            } else if ((taste >> 1 & 7) == 1) {
                o.over(Kind.PLATES);
            }
        } else if (rank > 0) {
            o.over(new Kind[]{Kind.HOOD, null, Kind.WIDE_HAT, Kind.HOOD, null}[taste % 5]); // nothing to hide yet, but it drips
            o.over(new Kind[]{Kind.QUILT, rank > 1 ? Kind.BOILED : null, null, null, null, null, null}[(taste >> 6) % 7]);
        }
        return o.fit(l);
    }

    private static final int TEALCLOTH = 0x3f7a78;

    static Look oldDelver() {
        Look l = Look.of(0x6f6a5a, TROUSER).size(0.92f, 0.96f).boots(BOOT, true).holds(Held.STAFF);
        Outfit o = new Outfit().colours(0x6a4a34, OCHRE).grow(Kind.HEARTWOOD, 0.95f).over(Kind.MANTLE);
        o.wear = 0.9f;
        o.pack = 0.2f;
        o.bedroll = false;
        l.rank = 3;
        return o.fit(l);
    }

    /**
     * Whoever lives in one of the shelters below. Those of the town's two camps are townspeople; whoever keeps a lamp further down was a delver once, still has the helmet, and
     * wears what there is where they are.
     *
     * @param who the shelter and which of its people: {@code low-0} is the Low Lamp's innkeeper
     */
    static Look below(String who) {
        return switch (who) {
            // The town's: aprons, and sleeves rolled up.
            case "stove-0" -> Look.of(0x6f8894, 0x3c3a44).size(1.02f, 1).skin(SKIN_TAN).hair(HAIR_GREY, "bun").apron(LEATHER2, 14).shortSleeves().scarf(OCHRE).belt(LEATHER).boots(BOOT, true).holds(Held.LEDGER, Held.QUILL, Held.CRATE);
            case "stove-1" -> Look.of(CREAM, TROUSER).size(1.12f, 0.97f).belly().skin(SKIN_DARK).hair(0x1f1712, "bald").beard(0x1f1712, 4).apron(WHITE, 10).shortSleeves().hat("kerchief", RED).holds(Held.SPOON, Held.BROOM);
            case "stove-2" -> Look.of(GREEN, 0x4b443a).size(1.14f, 1.03f).skin(SKIN_LIGHT).hair(HAIR_RED, "braid").shortSleeves().boots(BOOT, true).hat("woolly", 0x3e4a52).scarf(SCARF).holds(Held.PACK, Held.HAMMER);
            case "low-0" -> Look.of(0x9a4a3a, TROUSER).size(1.12f, 0.99f).belly().skin(SKIN).hair(HAIR_GREY, "bun").apron(CREAM, 12).shortSleeves().shawl(0x4a6662).holds(Held.MUG, Held.KEG, Held.LEDGER, Held.QUILL);
            case "low-1" -> Look.of(OCHRE, 0x4b443a).size(1.04f, 1.04f).skin(SKIN_TAN).hair(HAIR, "short").beard(HAIR, 5).apron(LEATHER2, 12).shortSleeves().holds(Held.SPOON, Held.BROOM);
            case "low-2" -> Look.of(0x7d6a8a, TROUSER).size(0.88f, 0.92f).skin(SKIN).hair(HAIR, "braid").apron(CREAM, 12).boots(LEATHER, true).holds(Held.BROOM, Held.PAIL);
            case "low-3" -> Look.of(0x7d6a4a, 0x3f4540).size(1.06f, 0.96f).skin(SKIN_TAN).hair(HAIR_WHITE, "short").beard(HAIR_WHITE, 7).coat(0x5a4c38, 13).hat("wide", LEATHER2).boots(BOOT, true).holds(Held.STAFF, Held.PACK);
            // Years without weight: long, thin, and never quite standing.
            case "tether-0" -> kept(Look.of(0xb7c4c9, 0x6a705a).size(0.8f, 1.1f).skin(SKIN_LIGHT).hair(HAIR_WHITE, "long"), 0x6f7f5a, 0x93a06a, 0.85f, null, null, Kind.FLOATER_SACS, 0.8f);
            // Wool over the ears, and shell on the hands.
            case "wind-0" -> kept(Look.of(0x7d7a72, 0x4a463e).size(1.2f, 0.95f).skin(SKIN_TAN).hair(HAIR_GREY, "short"), 0x5f5a50, 0x8a7a5a, 0.8f, Kind.HOOD, Kind.MANTLE, Kind.LIMPET_GRIP, 1f);
            // All moss, and no sound.
            case "rain-0" -> kept(Look.of(0x6f7a68, 0x3f4540).size(0.94f, 1).skin(SKIN_DARK).hair(0x1f1712, "bob"), 0x4c5a3c, 0x7a8a6a, 0.7f, Kind.WIDE_HAT, Kind.CAPE, Kind.SMALL_WEATHER, 0.8f);
            // Three partners, in what others wore.
            case "bracket-0" -> kept(Look.of(0x8c5a3c, 0x3c3a44).size(1.1f, 1.02f).skin(SKIN).hair(HAIR, "long"), 0x74502f, 0x7a2f45, 0.45f, Kind.WIDE_HAT, Kind.GREATCOAT, Kind.QUILLS, 0.5f);
            case "bracket-1" -> kept(Look.of(PURPLE, TROUSER).size(0.92f, 0.96f).skin(SKIN_DARK).hair(0x1f1712, "braid"), 0x4f5468, OCHRE, 0.4f, Kind.CREST, Kind.BOILED, Kind.SPARE_HANDS, 0.7f);
            case "bracket-2" -> kept(Look.of(SHIRT, 0x4b443a).size(1.24f, 1.06f).skin(SKIN_LIGHT).hair(HAIR_RED, "bald"), 0x5a5f4a, SCARF, 0.6f, null, Kind.PLATES, Kind.BOULDER, 0.6f);
            case "hanger-0" -> kept(Look.of(0x7a8a6a, 0x5a4c38).size(0.96f, 1.02f).skin(SKIN_TAN).hair(HAIR_GREY, "bun"), 0x5a4a34, 0x6f8a4a, 0.8f, null, Kind.MANTLE, Kind.MENDING_HANDS, 1f);
            case "tide-0" -> kept(Look.of(0x6f8894, 0x3f4a50).size(1.02f, 1.04f).skin(SKIN_DARK).hair(HAIR_WHITE, "long"), 0x3f5a66, 0xc9c0a8, 0.75f, Kind.COWL, Kind.ROBE, Kind.BRINE_GILLS, 1f);
            case "bell-0" -> kept(Look.of(0x4a4240, 0x2a2723).size(1.04f, 1.03f).skin(SKIN_LIGHT).hair(0x1f1712, "short"), 0x3e4a52, 0x7a3a2a, 0.9f, Kind.HOOD, Kind.GREATCOAT, Kind.TIDAL_BLOOD, 0.9f);
            // More of the abyss in them than not. A helmet, and what has grown.
            case "last-0" -> kept(Look.of(0x2f2a2c, 0x2a2527).size(1.12f, 1.1f).skin(0x4a3a3c).hair(HAIR_WHITE, "bald"), 0x2f2a2c, 0x6a4a5a, 1, null, null, Kind.EMBER_HEART, 1f,
                    Kind.HEARTWOOD, 1f, Kind.QUILLS, 1f, Kind.HOLLOW_CHEST, 1f);
            default -> throw new IllegalArgumentException("nobody lives in " + who);
        };
    }

    /** Somebody who came down as a delver and stayed: no pack, for they are at home, and what has grown into them: a kind and how far, by turns. */
    private static Look kept(Look l, int coat, int scarf, float wear, Kind head, Kind body, Object... grown) {
        l.boots(BOOT, true).holds(Held.BROOM, Held.HAMMER, Held.SPOON);
        l.beard = -1;
        l.rank = 3;
        Outfit o = new Outfit().colours(coat, scarf).over(head).over(body);
        o.wear = wear;
        o.pack = -1;
        o.bedroll = false;
        for (int i = 0; i < grown.length; i += 2) {
            o.grow((Kind) grown[i], (Float) grown[i + 1]);
        }
        return o.fit(l);
    }

    static Look goatherd() {
        return Look.of(0x7d6a4a, TROUSER).skin(SKIN_TAN).hair(HAIR, "braid").shawl(HIDE).hat("wide", THATCH).boots(LEATHER, true).holds(Held.STAFF, Held.PAIL);
    }

    static Look farmer(int dice) {
        Look l = body(Look.of(pick(TOPS, dice, 11), 0x5a4c38), dice).hat("wide", THATCH).boots(LEATHER, true).holds(Held.HOE, Held.BASKET, Held.SICKLE, Held.SHEAF);
        return (dice & 2) == 0 ? l.robe(0x7a6a4a, 0.15f).apron(CREAM, 10) : l.shortSleeves();
    }

    static Look fisher(int dice) {
        return body(Look.of(pick(new int[]{0xb7c4c9, NAVY, CREAM}, dice, 12), 0x3f4a50), dice).boots(0x2c2622, true).hat((dice & 1) == 0 ? "woolly" : "wide", (dice & 1) == 0 ? RED : THATCH)
                .holds(Held.ROD, Held.FISH, Held.NET, Held.CATCH);
    }

    static Look captain() {
        return Look.of(WHITE, 0x2b2f38).size(1.1f, 1.04f).hair(HAIR_GREY, "long").beard(HAIR_GREY, 6).coat(NAVY, 10).belt(GOLD).boots(BLACK, true).hat("tri", NAVY).holds(Held.LEDGER, Held.QUILL);
    }

    static Look sailor(int dice) {
        return body(Look.of(pick(new int[]{WHITE, 0xb7c4c9, 0x6f8894}, dice, 13), NAVY), dice).shortSleeves().hat("kerchief", pick(new int[]{RED, NAVY, OCHRE}, dice, 14))
                .holds(Held.CRATE, Held.SACK, Held.CASE, Held.BROOM);
    }

    static Look docker(int dice) {
        return body(Look.of(pick(TOPS, dice, 15), 0x3f4540), dice).size(1.12f, 1.01f).shortSleeves().hat((dice & 3) == 0 ? "flat" : null, 0x3e4a52).holds(Held.CRATE, Held.SACK, Held.BOARDS, Held.CASE);
    }

    static Look porter(int dice) {
        return body(Look.of(pick(TOPS, dice, 16), TROUSER), dice).boots(LEATHER, true).hat((dice & 1) == 0 ? "wide" : null, THATCH).scarf(SCARF).holds(Held.PACK, Held.SACK, Held.CATCH, Held.CHEST, Held.CRATE, Held.LOG, Held.STONE);
    }

    static Look builder(int dice) {
        return body(Look.of(pick(TOPS, dice, 17), 0x4b443a), dice).shortSleeves().apron(LEATHER2, 18).holds(Held.HAMMER, Held.BOARDS);
    }

    static Look harbourClerk() {
        return Look.of(WHITE, 0x3c3a44).size(0.9f, 0.98f).skin(SKIN_DARK).hair(HAIR, "short").coat(0x3f6f9a, 14).hat("flat", NAVY).goggles().holds(Held.LEDGER, Held.QUILL);
    }

    static Look lamplighter(int dice) {
        return body(Look.of(pick(TOPS, dice, 19), 0x35312d), dice).coat(0x4a4038, 14).hat("tri", BLACK).scarf(SCARF).boots(BOOT, true).holds(Held.TAPER);
    }

    static Look lightKeeper() {
        return Look.of(0x6f8894, 0x3f4a50).size(1, 0.98f).hair(HAIR_WHITE, "short").beard(HAIR_WHITE, 5).coat(OCHRE, 13).hat("woolly", NAVY).holds(Held.BROOM);
    }

    static Look hunter(int dice) {
        return body(Look.of(pick(new int[]{GREEN, 0x6a5a40}, dice, 31), 0x4b443a), dice).coat(0x5a4a34, 13).hat("hood", 0x4c5a3c).boots(LEATHER, true).holds(Held.BOW, Held.GAME);
    }

    static Look butcher() {
        return Look.of(0x9a4a3a, TROUSER).size(1.18f, 1).belly().hair(HAIR, "short").beard(HAIR, 3).shortSleeves().apron(CREAM, 14).holds(Held.CLEAVER, Held.GAME, Held.MEAT, Held.HIDE);
    }

    static Look tanner() {
        return Look.of(OCHRE, 0x4b443a).size(0.98f, 0.97f).skin(SKIN_DARK).hair(HAIR, "braid").shortSleeves().apron(LEATHER, 15).gloves(0x4a3426).holds(Held.HIDE);
    }

    static Look miller() {
        return Look.of(WHITE, 0x8b8272).size(1.12f, 1).belly().hair(HAIR_WHITE, "short").beard(HAIR_WHITE, 4).apron(CREAM, 13).hat("woolly", WHITE).shortSleeves().holds(Held.SACK, Held.FLOUR);
    }

    /** One of those who turn the stones, or beat out the grain. */
    static Look millhand(int dice) {
        return body(Look.of(pick(new int[]{CREAM, 0xb7c4c9, 0x8c5a3c}, dice, 32), 0x5a4c38), dice).size(1.1f, 1).shortSleeves().hat((dice & 1) == 0 ? "kerchief" : null, CREAM)
                .holds(Held.FLAIL, Held.SHEAF, Held.SACK, Held.FLOUR, Held.BROOM);
    }

    static Look quarryman(int dice) {
        return body(Look.of(pick(new int[]{0x7d7a72, 0x8c5a3c, 0x6f8894}, dice, 33), 0x4a463e), dice).size(1.16f, 1).shortSleeves().boots(BOOT, true).hat("kerchief", pick(new int[]{RED, OCHRE, CREAM}, dice, 34))
                .holds(Held.PICK, Held.STONE, Held.HAMMER);
    }

    static Look carpenter(int dice) {
        return body(Look.of(pick(TOPS, dice, 35), 0x4b443a), dice).shortSleeves().apron(LEATHER2, 16).hat((dice & 1) == 0 ? "flat" : null, 0x5a4c38).holds(Held.HAMMER, Held.BOARDS, Held.STONE);
    }

    static Look wellKeeper(int dice) {
        return body(Look.of(0x6f8894, TROUSER), dice).shortSleeves().apron(0x4a6662, 16).hat("kerchief", 0x3f6f9a).holds(Held.PAIL);
    }

    static Look waterCarrier(int dice) {
        return body(Look.of(pick(TOPS, dice, 36), TROUSER), dice).boots(LEATHER, true).hat((dice & 1) == 0 ? "wide" : "kerchief", (dice & 1) == 0 ? THATCH : 0x3f6f9a).holds(Held.YOKE, Held.PAILS);
    }

    /** Carries food about: from the fields, the oven and the racks to where it is sold and eaten. */
    static Look carrier(int dice) {
        return body(Look.of(pick(TOPS, dice, 37), 0x5a4c38), dice).apron(CREAM, 14).hat((dice & 1) == 0 ? "wide" : "kerchief", (dice & 1) == 0 ? THATCH : CREAM)
                .holds(Held.BASKET, Held.LOAF, Held.MEAT, Held.CATCH, Held.HIDE, Held.KEG);
    }

    static Look grainCarrier(int dice) {
        return body(Look.of(pick(TOPS, dice, 38), 0x5a4c38), dice).size(1.1f, 1).shortSleeves().hat("wide", THATCH).boots(LEATHER, true).holds(Held.SHEAF, Held.SACK, Held.FLOUR);
    }

    static Look merchant(int dice) {
        return body(Look.of(WHITE, 0x3c3a44), dice).coat(pick(new int[]{MAROON, 0x3f6f9a, PURPLE, 0x4a6662, NAVY, 0x74502f}, dice, 39), 14).belt(GOLD2)
                .hat((dice & 1) == 0 ? "tri" : null, BLACK).holds(Held.LEDGER, Held.QUILL);
    }

    static Look unpacker(int dice) {
        return body(Look.of(pick(TOPS, dice, 40), 0x3f4540), dice).size(1.1f, 1).shortSleeves().apron(LEATHER2, 15)
                .holds(Held.HAMMER, Held.CRATE, Held.SACK, Held.BARS, Held.CLOTH, Held.COIL, Held.KEG);
    }

    /** One of the hall's own, who go down to the ships with what is too good to send by the rope. */
    static Look bearer(int dice) {
        return body(Look.of(MAROON, 0x35312d), dice).size(1.12f, 1.02f).belt(GOLD).boots(BOOT, true).holds(Held.CASE, Held.TRAY, Held.HAMMER);
    }

    static Look seller(int dice) {
        return body(Look.of(pick(TOPS, dice, 18), TROUSER), dice).robe(pick(new int[]{0x6d7f8a, MAROON, 0x5f6a4a, 0x7a6a4a}, dice, 19), 0.15f).apron(CREAM, 12).holds(Held.BASKET, Held.LOAF);
    }

    static Look townsfolk(int dice) {
        Look l = body(Look.of(pick(TOPS, dice, 20), pick(new int[]{TROUSER, 0x3f4540, 0x5a4c38}, dice, 21)), dice);
        switch (Math.floorMod(dice >>> 6, 5)) {
            case 0 -> l.robe(pick(new int[]{0x6d7f8a, 0x8a5a4a, 0x5f6a4a, 0x7d6a8a}, dice, 22), 0.15f).shawl(pick(TOPS, dice, 23));
            case 1 -> l.coat(pick(new int[]{0x4a6662, 0x6a4a34, 0x5a5f4a}, dice, 24), 15);
            case 2 -> l.robe(pick(new int[]{MAROON, 0x3f4a50, 0x7a6a4a}, dice, 25), 0.14f).hat("kerchief", CREAM);
            case 3 -> l.hat("flat", 0x3e4a52).scarf(pick(TOPS, dice, 26));
            default -> l.shortSleeves();
        }
        return l.holds(Held.BASKET, Held.BROOM, Held.MUG);
    }

    static Look child(int dice) {
        Look l = body(Look.of(pick(TOPS, dice, 27), pick(new int[]{TROUSER, 0x5a4c38}, dice, 28)), dice).size(1.06f, 0.62f + (dice & 3) * 0.03f);
        l.beard = -1;
        l.hair(pick(HAIRS, dice & 63, 29), new String[]{"short", "bob", "braid"}[Math.floorMod(dice, 3)]);
        return l.shortSleeves();
    }
}
