package com.example.abyss.core;

import com.example.abyss.console.Commands;
import com.example.abyss.console.Commands.UsageException;
import com.example.abyss.console.Console;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Belongings;
import com.example.abyss.item.Finds;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.play.Town;
import com.example.abyss.sound.Sound;
import com.example.abyss.sound.Soundscape;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The console commands that act on the game; {@code /help} in the game lists them. */
final class GameCommands {

    /** Where {@code /tp <layer>} puts you: open air with something to look at, facing it. */
    record Spot(double x, double y, double z, float yaw, float pitch) {
    }

    static final Map<Layer, Spot> ARRIVALS = new EnumMap<>(Layer.class);

    static {
        ARRIVALS.put(Layer.SURFACE, new Spot(1250.5, 160, 0.5, 180, 0));
        ARRIVALS.put(Layer.THE_EDGE, new Spot(0.5, -380, 350.5, 90, -8));
        ARRIVALS.put(Layer.FOREST_DEPTHS, new Spot(0.5, -1080, 250.5, 90, -12));
        ARRIVALS.put(Layer.HANGING_GARDENS, new Spot(0.5, -1700, 0.5, 30, -30));
        ARRIVALS.put(Layer.THE_THROAT, new Spot(0.5, -3200, 0.5, 30, -30));
        ARRIVALS.put(Layer.CLOUD_FLOOR, new Spot(300.5, -4310, 200.5, 30, -4));
        // In the Hollow's taproot, which runs down the middle of the stone.
        ARRIVALS.put(Layer.THE_SPLINTERS, new Spot(0.5, -6900, 0.5, 90, -20));
        ARRIVALS.put(Layer.UPSIDE_DOWN_FOREST, new Spot(0.5, -7400, -2600, 90, 6));
        ARRIVALS.put(Layer.OCEANIA, new Spot(0.5, -9385, -5450, 90, -4));
        ARRIVALS.put(Layer.THE_DRAIN, new Spot(0.5, -10500, 0.5, 30, -30));
        ARRIVALS.put(Layer.THE_BOILER, new Spot(0.5, -11900, -650, 90, -16));
        ARRIVALS.put(Layer.THE_SOURCE, new Spot(0.5, -12520, -240, 90, -12));
    }

    private GameCommands() {
    }

    static void register(Commands commands, AbyssGame game, Console console) {
        commands.add("help", List.of("?"), "/help [command]", "Lists the commands, or explains one.",
                (args, out) -> help(commands, args, out),
                before -> before.isEmpty() ? commands.all().stream().map(Commands.Command::name).toList() : List.of());

        commands.add("tp", List.of("teleport", "goto"),
                "/tp <layer> | /tp <x> <y> <z> [yaw pitch]",
                "Goes to a layer (by name, part of one, or its number in /layers) or to a position; "
                        + "~ means where you are now, ~10 ten more. Turns flying on.",
                (args, out) -> teleport(game, args, out),
                before -> before.isEmpty() ? layerWords() : List.of());

        commands.add("calm", List.of("forgive"), "/calm", "The town forgets all you did: nobody is afraid of you or after you, and somebody comes for each who died.",
                (args, out) -> {
                    Town town = game.hands().play.town();
                    if (town == null) {
                        throw new UsageException("The town isn't there yet.");
                    }
                    int came = town.calm();
                    out.info("The town has forgotten what you did." + (came == 0 ? "" : came == 1 ? " Somebody has come for the one who died." : " Others have come for the " + came + " who died."));
                },
                before -> List.of());

        commands.add("layers", "/layers", "Lists the layers, their depths, and which one you are in.",
                (args, out) -> {
                    Layer here = Layer.forY((int) Math.floor(game.player().y));
                    for (Layer l : Layer.values()) {
                        out.info(String.format("%2d  %-20s %6d to %6d%s", l.ordinal() + 1, l.displayName(),
                                l.getYStart(), l.getYEnd(), l == here ? "   <- you" : ""));
                    }
                });

        commands.add("where", List.of("pos"), "/where", "Shows where you are, as a /tp you can use again.",
                (args, out) -> {
                    Player p = game.player();
                    Layer layer = Layer.forY((int) Math.floor(p.y));
                    out.info(String.format(Locale.ROOT, "%s, %d below its top. /tp %.1f %.1f %.1f %.0f %.0f",
                            layer.displayName(), layer.getYStart() - (int) Math.floor(p.y),
                            p.x, p.y, p.z, p.yaw, p.pitch));
                }, null);

        commands.add("up", List.of(), "/up [blocks]", "Moves you straight up (default 256), flying.",
                (args, out) -> move(game, args, 1, out), null);
        commands.add("down", List.of(), "/down [blocks]", "Moves you straight down (default 256), flying.",
                (args, out) -> move(game, args, -1, out), null);

        commands.add("spawn", List.of("home"), "/spawn", "Back to where the game starts.",
                (args, out) -> {
                    game.toSpawn();
                    out.info("Back at spawn.");
                }, null);

        commands.add("fly", List.of(), "/fly [on|off]", "Flying.",
                (args, out) -> {
                    Player p = game.player();
                    p.flying = onOff(args, p.flying);
                    out.info("Flying " + (p.flying ? "on." : "off."));
                }, before -> before.isEmpty() ? List.of("on", "off") : List.of());

        commands.add("speed", List.of("flyspeed"), "/speed [blocks per second]",
                "Shows or sets how fast you fly (Alt and the mouse wheel while flying); Shift goes about four times as fast, up to 5,000.",
                (args, out) -> {
                    Player p = game.player();
                    if (!args.isEmpty()) {
                        p.setFlySpeed(parseInt(args.getFirst()));
                    }
                    out.info(String.format(Locale.ROOT, "Fly speed %.0f blocks/s (%.0f to %.0f, normally %.0f).",
                            p.flySpeed(), Player.FLY_SPEED_MIN, Player.FLY_SPEED_MAX, Player.FLY_SPEED));
                }, null);

        commands.add("third", List.of("view"), "/third [on|off]", "Third-person view, the player drawn as a figure (F5).",
                (args, out) -> {
                    game.setThirdPerson(onOff(args, game.isThirdPerson()));
                    out.info("Third person " + (game.isThirdPerson() ? "on." : "off."));
                }, before -> before.isEmpty() ? List.of("on", "off") : List.of());

        commands.add("bob", List.of(), "/bob [on|off]", "The view bobbing with your steps while walking.",
                (args, out) -> {
                    game.setHeadBob(onOff(args, game.isHeadBob()));
                    out.info("Head bob " + (game.isHeadBob() ? "on." : "off."));
                }, before -> before.isEmpty() ? List.of("on", "off") : List.of());

        commands.add("noclip", List.of(), "/noclip [on|off]", "Flying through blocks (N).",
                (args, out) -> {
                    Player p = game.player();
                    p.noclip = onOff(args, p.noclip);
                    out.info("Noclip " + (p.noclip ? "on." : "off."));
                }, before -> before.isEmpty() ? List.of("on", "off") : List.of());

        commands.add("sound", List.of("sounds"), "/sound [NAME [seconds] | list [word] | stop | volume [0-100] | mute [on|off] | reload]",
                "Plays a sound by its name (Tab lists them), or sets how loud the game is. Alone, shows what is playing now. "
                        + "reload looks again for files that replace placeholders in .abyss/sounds in the home folder.",
                (args, out) -> sound(game.sound(), args, out), GameCommands::soundWords);

        commands.add("rd", List.of("renderdistance"), "/rd [chunks]",
                "Shows or sets how many chunks out near terrain is drawn ([ and ]).",
                (args, out) -> {
                    if (!args.isEmpty()) {
                        game.setRenderDistance(parseInt(args.getFirst()));
                    }
                    out.info("Render distance " + game.renderDistance() + " chunks.");
                }, null);

        commands.add("block", List.of(), "/block [name]",
                "Shows or sets the block in your hand (replaces the selected slot).",
                (args, out) -> {
                    if (!args.isEmpty()) {
                        game.setHand(parseBlock(String.join("_", args)));
                    }
                    out.info("In hand: " + game.hand().name().toLowerCase(Locale.ROOT) + ".");
                }, before -> before.isEmpty() ? blockWords() : List.of());

        commands.add("breath", List.of("wind"), "/breath [eruption|out|lull|in|warning]",
                "Shows the breath and the wind where you are, or jumps the world's clock to the start of a stage.",
                (args, out) -> breath(game.air(), game.player(), args, out),
                before -> before.isEmpty() ? List.of("eruption", "out", "lull", "in", "warning") : List.of());

        commands.add("time", List.of("hour"), "/time [HOUR|dawn|noon|dusk|midnight | hold | go]",
                "Shows the hour, or makes it another: 21.5 is half past nine in the evening. hold stops it there, go lets it run on.",
                (args, out) -> {
                    Air air = game.air();
                    if (!args.isEmpty()) {
                        switch (args.getFirst().toLowerCase(Locale.ROOT)) {
                            case "hold" -> air.day.freeze(air.age());
                            case "go" -> air.day.hold(Double.NaN, false);
                            case "dawn" -> air.day.set(Day.SUNRISE, air.age());
                            case "noon" -> air.day.set(13, air.age());
                            case "dusk" -> air.day.set(Day.SUNSET - 0.4, air.age());
                            case "midnight" -> air.day.set(1, air.age());
                            default -> {
                                double hour;
                                try {
                                    hour = Double.parseDouble(args.getFirst());
                                } catch (NumberFormatException e) {
                                    throw new UsageException("\"" + args.getFirst() + "\" is not an hour, 0 to 24.");
                                }
                                if (!(hour >= 0 && hour < 24)) {
                                    throw new UsageException("An hour is from 0 to 24.");
                                }
                                air.day.set(hour, air.age());
                            }
                        }
                    }
                    double h = air.hour();
                    out.info(String.format(Locale.ROOT, "It is %02d:%02d%s. The moon is %.0f%% lit.", (int) h, (int) (h % 1 * 60),
                            air.day.isHeld() ? ", and stays so" : "", 100 * Day.moonLit(air.now())));
                }, before -> before.isEmpty() ? List.of("dawn", "noon", "dusk", "midnight", "hold", "go") : List.of());

        commands.add("grow", List.of("age"), "/grow [days]",
                "Makes the world this many game days older, so what was dug and built grows over; alone, shows its age.",
                (args, out) -> {
                    if (!args.isEmpty()) {
                        double days;
                        try {
                            days = Double.parseDouble(args.getFirst());
                        } catch (NumberFormatException e) {
                            throw new UsageException("\"" + args.getFirst() + "\" is not a number of days.");
                        }
                        if (!(days >= 0 && days <= 10_000)) {
                            throw new UsageException("Between 0 and 10000 days: the world can't grow younger.");
                        }
                        double hour = game.air().hour();
                        game.air().setAge(game.air().age() + days * WorldSaver.DAY);
                        game.air().day.set(hour, game.air().age());
                    }
                    out.info(String.format(Locale.ROOT, "The world is %.1f days old.", game.air().age() / WorldSaver.DAY));
                }, null);

        commands.add("power", List.of(), "/power [cut|blast|dissolve|lift|grow|off]",
                "Puts a destructive power in your hand: left click uses it instead of mining. Artifacts will do these.",
                (args, out) -> {
                    if (!args.isEmpty()) {
                        String want = args.getFirst().toUpperCase(Locale.ROOT);
                        Powers.Power found = null;
                        for (Powers.Power p : Powers.Power.values()) {
                            found = p.name().equals(want) ? p : found;
                        }
                        if (found == null && !want.equals("OFF")) {
                            throw new UsageException("No power " + args.getFirst() + ": cut, blast, dissolve, lift, grow or off.");
                        }
                        game.setPower(found);
                    }
                    Powers.Power p = game.power();
                    out.info(p == null ? "Left click mines a block."
                            : "Left click " + p.does + ".");
                }, before -> before.isEmpty() ? List.of("cut", "blast", "dissolve", "lift", "grow", "off") : List.of());

        commands.add("item", List.of("give"), "/item [name]",
                "Puts something in your hands (what you held goes into the bag, or on the ground); alone, lists what there is.",
                (args, out) -> {
                    if (args.isEmpty()) {
                        for (Kind.Sort s : Kind.Sort.values()) {
                            out.info(s.name().toLowerCase(Locale.ROOT) + ": " + String.join(", ", kinds(k -> k.sort == s)));
                        }
                        return;
                    }
                    Item i = new Item(kind(args));
                    game.hands().play.give(i);
                    out.info("In hand: " + i.kind().label + (i.kind().works ? "." : ". It does nothing yet."));
                }, before -> before.isEmpty() ? kinds(k -> true) : List.of());

        commands.add("artifacts", List.of("relics"), "/artifacts [all|weapons|utility|augments|small] [know]",
                "Lays one of each out on the ground before you, in rows; know: you know what they all are, and how they are used.",
                (args, out) -> {
                    var play = game.hands().play;
                    List<String> want = args.stream().map(a -> a.toLowerCase(Locale.ROOT)).toList();
                    String which = want.stream().filter(a -> !a.equals("know")).findFirst().orElse(want.isEmpty() ? "all" : "");
                    if (want.contains("know")) {
                        for (Kind k : Kind.values()) {
                            play.own.learn(k);
                        }
                    }
                    java.util.function.Predicate<Kind> weapon = k -> k.sort == Kind.Sort.UTILITY && k.ordinal() >= Kind.THIN_EDGE.ordinal() && k.ordinal() <= Kind.LAST_WORD.ordinal();
                    java.util.function.Predicate<Kind> of = switch (which) {
                        case "" -> k -> false;
                        case "all" -> k -> k.artifact() || k.small() && k != Kind.FIND;
                        case "weapons" -> weapon;
                        case "utility" -> k -> k.sort == Kind.Sort.UTILITY && !weapon.test(k);
                        case "augments" -> k -> k.sort == Kind.Sort.AUGMENT;
                        case "small", "trinkets" -> k -> k.small() && k != Kind.FIND;
                        default -> throw new UsageException("all, weapons, utility, augments or small.");
                    };
                    int n = 0;
                    for (Kind k : Kind.values()) {
                        if (of.test(k)) {
                            play.lays(new Item(k), 1.6 + n / 9 * 1.3, (n % 9 - 4) * 1.25);
                            n++;
                        }
                    }
                    out.info((n == 0 ? "" : n + " of them lie before you. ") + (want.contains("know") ? "You know them all." : "Point at one and press E to take it."));
                }, before -> before.isEmpty() ? List.of("all", "weapons", "utility", "augments", "small", "know") : List.of("know"));

        commands.add("delver", List.of(), "/delver [friend|wary|needy|robber|false|list|lives|none] [0-4] [too]",
                "Another delver, some way ahead of you: one who is glad of company, one who trusts nobody, one who is hurt, one who is after your bag, or one who only seems to be glad; as far down the way as the number says, and beside whoever is there already with too. list tells who is near, none sends away whoever was asked for.",
                (args, out) -> {
                    var play = game.hands().play;
                    String what = args.isEmpty() ? "list" : args.getFirst().toLowerCase(Locale.ROOT);
                    if (what.equals("list")) {
                        out.info(play.others.state().isEmpty() ? "Nobody is near." : String.join("\n", play.others.state()));
                    } else if (what.equals("lives")) {
                        out.info(String.join("\n", play.others.lives()));
                    } else if (what.equals("none")) {
                        play.others.natural();
                        out.info("They are gone.");
                    } else {
                        com.example.abyss.delve.Who.Temper temper = java.util.Arrays.stream(com.example.abyss.delve.Who.Temper.values()).filter(t -> t.name().toLowerCase(Locale.ROOT).equals(what)).findFirst().orElse(null);
                        if (temper == null) {
                            out.info("There is nobody like that. friend, wary, needy, robber or false.");
                            return;
                        }
                        boolean robber = temper == com.example.abyss.delve.Who.Temper.ROBBER;
                        double yaw = Math.toRadians(play.player().yaw);
                        double far = robber ? -20 : 18;
                        boolean came = play.others.asks(temper, args.size() > 1 && args.get(1).matches("[0-4]") ? Integer.parseInt(args.get(1)) : 1, (int) (Math.random() * 1000),
                                play.player().x + Math.cos(yaw) * far, play.player().y, play.player().z + Math.sin(yaw) * far, args.contains("too"));
                        out.info(came ? "Somebody is about." : "There is nowhere to stand for them.");
                    }
                }, before -> before.isEmpty() ? List.of("friend", "wary", "needy", "robber", "false", "list", "lives", "none") : before.size() == 1 ? List.of("0", "1", "2", "3", "4") : List.of("too"));

        commands.add("keeper", List.of(), "/keeper [list|again|LAYER [dark]]",
                "Who lives in the shelters below. list tells who is near and what they are at, and which fires burn; a layer's name takes you to its shelter, with dark after nobody has kept it for nine days; again has all of it be as it was in the beginning.",
                (args, out) -> {
                    var play = game.hands().play;
                    String what = args.isEmpty() ? "list" : args.getFirst().toUpperCase(Locale.ROOT);
                    if (what.equalsIgnoreCase("list")) {
                        List<String> all = new java.util.ArrayList<>(play.keepers.state());
                        all.addAll(play.keepers.fires());
                        out.info(all.isEmpty() ? "Nobody is near." : String.join("\n", all));
                        return;
                    }
                    if (what.equalsIgnoreCase("again")) {
                        play.keepers.anew();
                        out.info("They have never met you.");
                        return;
                    }
                    com.example.abyss.world.gen.Layer layer = java.util.Arrays.stream(com.example.abyss.world.gen.Layer.values()).filter(l -> l.name().contains(what)).findFirst().orElse(null);
                    com.example.abyss.world.gen.places.Place p = layer == null ? null
                            : com.example.abyss.world.gen.places.Places.of(game.seed()).shelter(layer, new com.example.abyss.world.gen.ProceduralGenerator(game.seed()));
                    if (p == null) {
                        out.info("Nobody keeps a lamp there.");
                        return;
                    }
                    if (args.contains("dark")) {
                        play.keepers.dies(layer, 9);
                    }
                    var r = p.refuges.getFirst();
                    play.player().teleport(r.x(), r.y() + 0.1, r.z());
                    out.info(p.name + ".");
                }, before -> before.isEmpty() ? List.of("list", "again", "edge", "forest", "gardens", "throat", "cloud", "splinters", "upside", "oceania", "drain", "boiler") : List.of("dark"));

        commands.add("spar", List.of(), "/spar [person|fight|gang|delver|guard|guards|cat|crab|goats|oxen|none] [your weapon|fists] [against their weapon|fists] [still]",
                "Puts a weapon in your hand and somebody before you to try it on: a person or a guard in plates who lets you, one who fights back (fight, guards), three at once (gang), a delver who knows how to (delver), or any creature by the name /creature has for it (still: it stands there until the first blow). Again for a fresh one.",
                (args, out) -> {
                    var play = game.hands().play;
                    String who = "person";
                    Kind mine = null;
                    boolean fists = false;
                    Kind theirs = Kind.SWORD;
                    boolean still = false;
                    boolean against = false;
                    List<String> hers = new java.util.ArrayList<>(); // a name may be of several words
                    List<String> his = new java.util.ArrayList<>();
                    for (int i = 0; i < args.size(); i++) {
                        String a = args.get(i).toLowerCase(Locale.ROOT);
                        if (a.equals("still")) {
                            still = true;
                        } else if (a.equals("against")) {
                            against = true;
                        } else if (against) {
                            if (a.equals("fists")) {
                                theirs = null;
                            } else {
                                his.add(a);
                            }
                        } else if (i == 0) {
                            who = a;
                        } else if (a.equals("fists")) {
                            fists = true;
                        } else {
                            hers.add(a);
                        }
                    }
                    if (!hers.isEmpty()) {
                        mine = kind(hers);
                    }
                    if (!his.isEmpty()) {
                        theirs = kind(his);
                    }
                    if (who.equals("none")) {
                        play.spar(who, still, theirs);
                        out.info("They are gone.");
                        return;
                    }
                    if (fists) {
                        if (play.own.hand != null) {
                            play.drop();
                        }
                    } else if (mine != null || play.own.hand == null) {
                        play.give(new Item(mine == null ? Kind.SWORD : mine));
                    }
                    String wrong = play.spar(who, still, theirs);
                    if (wrong != null) {
                        throw new UsageException(wrong);
                    }
                    if (play.own.hand != null && play.own.hand.kind() == Kind.BOW) {
                        play.own.take(new Item(Kind.ARROW, 20, ""));
                    }
                    out.info(play.own.hand != null && play.own.hand.kind() == Kind.BOW ? "Hold the left button to draw, and let go."
                            : "Move the mouse as you click: the blow goes that way. Keep still for its own way, hold and let go for a heavy one. Hold the right button to guard, F shoves, hold G and let go to throw.");
                }, before -> before.isEmpty() ? List.of("person", "fight", "gang", "delver", "guard", "guards", "cat", "crab", "goats", "oxen", "knocker", "heeler", "seamsnake", "kettleback", "glass-crab", "listener", "none")
                        : java.util.stream.Stream.concat(java.util.stream.Stream.of("still", "against", "fists"), java.util.Arrays.stream(com.example.abyss.life.Weapon.values()).filter(w -> w.kind != null).map(w -> w.kind.name().toLowerCase(Locale.ROOT))).toList());

        CreatureCommand.add(commands, game);

        commands.add("wear", List.of(), "/wear [augment|all|none] [how far grown, 0 to 100]",
                "Puts an augment into your body, grown so far (fully if you don't say).",
                (args, out) -> {
                    Belongings own = game.hands().play.own;
                    if (!args.isEmpty()) {
                        float how = args.size() > 1 ? Math.clamp(parseInt(args.getLast()), 0, 100) / 100f : 1;
                        String first = args.getFirst().toLowerCase(Locale.ROOT);
                        double since = game.air().age() - how * Numbers.GROWS_DAYS * WorldSaver.DAY;
                        if (first.equals("none")) {
                            own.shed();
                        } else if (first.equals("all")) {
                            for (Kind k : Kind.values()) {
                                if (k.sort == Kind.Sort.AUGMENT) {
                                    own.putOn(k, since);
                                }
                            }
                        } else {
                            Kind k = kind(args.size() > 1 ? args.subList(0, args.size() - 1) : args);
                            if (k.sort != Kind.Sort.AUGMENT) {
                                throw new UsageException(k.label + " is not an augment.");
                            }
                            own.putOn(k, since);
                            own.learn(k);
                        }
                    }
                    out.info(own.worn().isEmpty() ? "Nothing has grown into you." : "Grown into you: "
                            + String.join(", ", own.worn().stream().map(k -> String.format(Locale.ROOT, "%s %.0f%%", k.label, 100 * own.growth(k, game.air().age()))).toList()) + ".");
                }, before -> before.isEmpty() ? java.util.stream.Stream.concat(java.util.stream.Stream.of("all", "none"), kinds(k -> k.sort == Kind.Sort.AUGMENT).stream()).toList() : List.of());

        commands.add("hurt", List.of(), "/hurt [head|body|left_arm|right_arm|left_leg|right_leg] [break|lose]",
                "Hurts a part of you, breaks it, or takes an arm or a leg off; alone, says how you are.",
                (args, out) -> {
                    var play = game.hands().play;
                    if (!args.isEmpty()) {
                        Injuries.Part part;
                        try {
                            part = Injuries.Part.valueOf(args.getFirst().toUpperCase(Locale.ROOT));
                        } catch (IllegalArgumentException e) {
                            throw new UsageException("No part " + args.getFirst() + ".");
                        }
                        if (args.size() > 1 && args.get(1).equals("lose")) {
                            if (!play.own.injuries.lose(part)) {
                                throw new UsageException("Only an arm or a leg comes off, and only once.");
                            }
                            play.lost(part);
                        } else if (play.own.injuries.harm(part, args.size() > 1 ? 2 : 1)) {
                            play.kill("You were hurt too badly.");
                        }
                    }
                    out.info(java.util.Arrays.stream(Injuries.Part.values()).map(p -> p.label + ": " + play.own.injuries.of(p).name().toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.joining(", ")) + ".");
                }, before -> before.isEmpty() ? java.util.Arrays.stream(Injuries.Part.values()).map(p -> p.name().toLowerCase(Locale.ROOT)).toList() : List.of("break", "lose"));

        commands.add("cold", List.of(), "/cold [how cold, 0 to 100] [how wet, 0 to 100]",
                "Makes you so cold, and so wet; alone, says how cold and wet you are. It goes on from there by where you are; nobody who flies gets cold.",
                (args, out) -> {
                    var play = game.hands().play;
                    if (!args.isEmpty()) {
                        play.chills(Math.clamp(parseInt(args.getFirst()), 0, 100) / 100f, args.size() > 1 ? Math.clamp(parseInt(args.get(1)), 0, 100) / 100f : play.wet());
                    }
                    out.info(String.format(Locale.ROOT, "Cold %.0f%%, wet %.0f%%.", 100 * play.cold(), 100 * play.wet()));
                }, before -> List.of());

        commands.add("mend", "/mend", "Heals all your injuries.", (args, out) -> {
            game.hands().play.own.injuries.clear();
            out.info("Nothing hurts.");
        });

        commands.add("die", "/die", "Kills you: you leave your body and all you carry where you stand.",
                (args, out) -> game.hands().play.kill("You died."));

        commands.add("finds", List.of(), "/finds [go|gold]",
                "Tells where the nearest artifact lies that nobody has taken, or goes to it; gold: where the legendary ones lie that nobody has taken.",
                (args, out) -> {
                    Player p = game.player();
                    if (!args.isEmpty() && args.getFirst().equalsIgnoreCase("gold")) {
                        for (Finds.Find f : game.hands().play.finds.gold()) {
                            out.info(String.format(Locale.ROOT, "%s   /tp %.0f %.0f %.0f", f.kind().label, f.x(), f.y() + 1, f.z()));
                        }
                        return;
                    }
                    Finds.Find f = game.hands().play.finds.nearest(p.x, Math.min(p.y, -100), p.z, 6, i -> i.kind().artifact());
                    if (f == null) {
                        out.info("Nothing lies near here.");
                        return;
                    }
                    if (!args.isEmpty()) {
                        go(game, new Spot(f.x(), f.y() + 0.1, f.z() + 0.1, p.yaw, -60));
                    }
                    out.info(String.format(Locale.ROOT, "%s, %s   /tp %.0f %.0f %.0f", f.kind().label, f.kind().rarity.says, f.x(), f.y() + 1, f.z()));
                }, before -> before.isEmpty() ? List.of("go", "gold") : List.of());

        for (boolean hut : new boolean[]{true, false}) {
            String name = hut ? "hut" : "puddle";
            commands.add(name, List.of(), "/" + name + " [number]", hut ? "Goes to the nearest door of the old hut, or to the one that is so many from the top."
                    : "Goes to the nearest deep puddle, or to the one that is so many from the top.", (args, out) -> {
                var ways = game.hands().play.ways;
                if (ways == null) {
                    out.info("There are none in this run.");
                    return;
                }
                out.info("Looking for it.");
                ways.find(hut, args.isEmpty() ? 0 : Math.max(1, parseInt(args.getFirst())), at -> {
                    if (at == null) {
                        out.info("There is none.");
                        return;
                    }
                    Player p = game.player();
                    p.teleport(at[0], at[1], at[2]);
                    p.yaw = (float) at[3];
                    p.pitch = hut ? -5 : -50;
                    out.info(String.format(Locale.ROOT, "At %.0f %.0f %.0f. %s", at[0], at[1], at[2], hut ? "Walk in through the hide." : "Step in."));
                });
            }, before -> List.of());
        }

        commands.add("save", "/save", "Saves the world now (it also saves every minute and on closing).",
                (args, out) -> out.info(game.save() ? "Saving." : "This run keeps no save."));

        commands.add("clear", "/clear", "Clears this log.", (args, out) -> console.clear());
    }

    private static List<String> kinds(java.util.function.Predicate<Kind> which) {
        return java.util.Arrays.stream(Kind.values()).filter(which).map(k -> k.name().toLowerCase(Locale.ROOT)).toList();
    }

    private static Kind kind(List<String> words) {
        String want = String.join("_", words).toUpperCase(Locale.ROOT).replace('-', '_');
        for (Kind k : Kind.values()) {
            if (k.name().equals(want)) {
                return k;
            }
        }
        // As it is called, or run together, or a piece of it.
        String bare = bare(want);
        List<Kind> close = java.util.Arrays.stream(Kind.values()).filter(k -> bare(k.name()).equals(bare) || bare(k.label).equals(bare) || bare(k.label).equals("THE" + bare)).toList();
        if (close.isEmpty()) {
            close = java.util.Arrays.stream(Kind.values()).filter(k -> !bare.isEmpty() && (bare(k.name()).contains(bare) || bare(k.label).contains(bare))).toList();
        }
        if (close.size() == 1) {
            return close.getFirst();
        }
        throw new UsageException("Nothing called \"" + String.join(" ", words) + "\". /item lists what there is.");
    }

    private static String bare(String name) {
        return name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
    }

    private static void breath(Air air, Player p, List<String> args, Commands.Output out) {
        if (!args.isEmpty()) {
            float phase = switch (args.getFirst().toLowerCase(Locale.ROOT)) {
                case "eruption", "erupt" -> 0f;
                case "out" -> 0.04f;
                case "lull" -> 0.40f;
                case "in" -> 0.50f;
                case "warning", "warn" -> 0.86f;
                default -> throw new UsageException("No stage " + args.getFirst() + ": eruption, out, lull, in or warning.");
            };
            float start = air.time() - Breath.phase(air.time()) * Breath.PERIOD;
            air.setTime(start + phase * Breath.PERIOD + 0.01f);
        }
        float t = air.time();
        float[] w = new float[3];
        air.wind((float) p.x, (float) p.y, (float) p.z, w);
        out.info(String.format(Locale.ROOT, "Breath: %s, flow %+.2f, next eruption in %.0f s. Wind here %.1f %.1f %.1f blocks/s (x y z, y up).",
                Breath.stage(t).name().toLowerCase(Locale.ROOT).replace('_', '-'), Breath.flow(t),
                Breath.untilEruption(t), w[0], w[1], w[2]));
    }

    private static void help(Commands commands, List<String> args, Commands.Output out) {
        if (!args.isEmpty()) {
            Commands.Command c = commands.get(args.getFirst().replaceFirst("^/", ""));
            if (c == null) {
                throw new UsageException("No command /" + args.getFirst() + ".");
            }
            out.info(c.usage() + (c.aliases().isEmpty() ? "" : "   (also /" + String.join(", /", c.aliases()) + ")"));
            out.info("  " + c.help());
            return;
        }
        for (Commands.Command c : commands.all()) {
            out.info(String.format("%-44s %s", c.usage(), c.help()));
        }
        out.info("Tab takes the marked suggestion, Up and Down pick another (or bring back earlier lines), Esc closes.");
    }

    private static void teleport(AbyssGame game, List<String> args, Commands.Output out) {
        if (args.isEmpty()) {
            throw new UsageException("Where to?");
        }
        Player p = game.player();
        if ((args.size() == 3 || args.size() == 5) && args.stream().allMatch(GameCommands::isCoordinate)) {
            double x = coordinate(args.get(0), p.x);
            double y = coordinate(args.get(1), p.y);
            double z = coordinate(args.get(2), p.z);
            float yaw = args.size() == 5 ? (float) coordinate(args.get(3), p.yaw) : p.yaw;
            float pitch = args.size() == 5 ? (float) coordinate(args.get(4), p.pitch) : p.pitch;
            if (y < Layer.BOTTOM || y > Layer.SURFACE.getYStart() + 2000) {
                throw new UsageException(String.format("y %.0f is outside the world.", y));
            }
            go(game, new Spot(x, y, z, yaw, Math.clamp(pitch, -89.5f, 89.5f)));
            out.info(String.format(Locale.ROOT, "Teleported to %.1f %.1f %.1f (%s).", x, y, z,
                    Layer.forY((int) Math.floor(y)).displayName()));
            return;
        }
        String words = String.join(" ", args);
        List<Layer> found = Layer.find(words);
        if (found.isEmpty()) {
            throw new UsageException("No layer called \"" + words + "\". /layers lists them.");
        }
        if (found.size() > 1) {
            throw new UsageException("\"" + words + "\" could be "
                    + String.join(", ", found.stream().map(Layer::displayName).toList()) + ".");
        }
        Layer layer = found.getFirst();
        go(game, ARRIVALS.get(layer));
        out.info("Teleported to " + layer.displayName() + ".");
    }

    private static void move(AbyssGame game, List<String> args, int sign, Commands.Output out) {
        int blocks = args.isEmpty() ? 256 : parseInt(args.getFirst());
        Player p = game.player();
        double y = Math.clamp(p.y + sign * blocks, Layer.BOTTOM + 2, Layer.SURFACE.getYStart() + 2000);
        go(game, new Spot(p.x, y, p.z, p.yaw, p.pitch));
        out.info(String.format(Locale.ROOT, "Now at y %.0f (%s).", y, Layer.forY((int) Math.floor(y)).displayName()));
    }

    static void go(AbyssGame game, Spot spot) {
        Player p = game.player();
        p.teleport(spot.x(), spot.y(), spot.z());
        p.yaw = spot.yaw();
        p.pitch = spot.pitch();
        p.flying = true;
    }

    private static boolean onOff(List<String> args, boolean current) {
        if (args.isEmpty()) {
            return !current;
        }
        return switch (args.getFirst().toLowerCase(Locale.ROOT)) {
            case "on", "true", "1", "yes" -> true;
            case "off", "false", "0", "no" -> false;
            default -> throw new UsageException("On or off?");
        };
    }

    private static boolean isCoordinate(String word) {
        String number = word.startsWith("~") ? word.substring(1) : word;
        if (number.isEmpty()) {
            return word.equals("~");
        }
        try {
            Double.parseDouble(number);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** A number, or ~ (the current value) with an optional number added. */
    static double coordinate(String word, double current) {
        if (word.startsWith("~")) {
            return word.length() == 1 ? current : current + Double.parseDouble(word.substring(1));
        }
        return Double.parseDouble(word);
    }

    private static int parseInt(String word) {
        try {
            return Integer.parseInt(word);
        } catch (NumberFormatException e) {
            throw new UsageException("\"" + word + "\" is not a whole number.");
        }
    }

    private static VoxelType parseBlock(String name) {
        String want = name.toUpperCase(Locale.ROOT).replace('-', '_');
        for (VoxelType type : VoxelType.values()) {
            if (type.name().equals(want) && placeable(type)) {
                return type;
            }
        }
        throw new UsageException("No block called \"" + name + "\". Tab lists them.");
    }

    private static void sound(Soundscape sound, List<String> args, Commands.Output out) {
        if (!sound.audible()) {
            out.info("There is no device to play sound on.");
            return;
        }
        String first = args.isEmpty() ? "" : args.getFirst().toLowerCase(Locale.ROOT);
        List<String> rest = args.isEmpty() ? args : args.subList(1, args.size());
        switch (first) {
            case "" -> {
                List<String> now = sound.playing();
                out.info(String.format(Locale.ROOT, "Volume %.0f%s. %s", sound.volume() * 100, sound.muted() ? ", muted" : "",
                        now.isEmpty() ? "Nothing plays." : "Playing, the loudest first:"));
                for (int i = 0; i < now.size(); i += 5) {
                    out.info("  " + String.join(", ", now.subList(i, Math.min(now.size(), i + 5))));
                }
            }
            case "list" -> {
                List<String> names = new ArrayList<>();
                for (Sound s : Sound.values()) {
                    if (rest.isEmpty() || s.file().contains(rest.getFirst().toLowerCase(Locale.ROOT))) {
                        names.add(s.file() + (sound.silent(s) ? " (silent)" : sound.from(s) == null ? "" : " (a file)"));
                    }
                }
                out.info(names.size() + " sounds, placeholders but for those marked as a file, or as silent until there is one:");
                for (int i = 0; i < names.size(); i += 6) {
                    out.info("  " + String.join(", ", names.subList(i, Math.min(names.size(), i + 6))));
                }
            }
            case "stop" -> {
                sound.stop();
                out.info("Stopped.");
            }
            case "volume" -> {
                if (!rest.isEmpty()) {
                    sound.setVolume(parseInt(rest.getFirst()) / 100f);
                }
                out.info(String.format(Locale.ROOT, "Volume %.0f.", sound.volume() * 100));
            }
            case "mute" -> {
                sound.setMuted(onOff(rest, sound.muted()));
                out.info(sound.muted() ? "Muted." : "Not muted.");
            }
            case "reload" -> {
                sound.reload();
                out.info("Reading the sounds again.");
            }
            default -> {
                Sound s = Sound.find(first);
                if (s == null) {
                    throw new UsageException("No sound called \"" + first + "\". /sound list shows them.");
                }
                if (sound.silent(s)) {
                    out.info(s.file() + " is silent until there is a file of that name.");
                    return;
                }
                int seconds = rest.isEmpty() ? 8 : parseInt(rest.getFirst());
                sound.play(s, seconds);
                out.info("Playing " + s.file() + (Soundscape.goesOn(s) ? " for " + seconds + " s, over what is heard here." : "."));
            }
        }
    }

    private static List<String> soundWords(List<String> before) {
        if (before.isEmpty()) {
            List<String> out = new ArrayList<>(List.of("list", "stop", "volume", "mute", "reload"));
            for (Sound s : Sound.values()) {
                out.add(s.file());
            }
            return out;
        }
        return before.size() == 1 && before.getFirst().equals("mute") ? List.of("on", "off") : List.of();
    }

    private static boolean placeable(VoxelType type) {
        return type != VoxelType.AIR && type != VoxelType.FINE;
    }

    private static List<String> layerWords() {
        List<String> out = new ArrayList<>();
        for (Layer l : Layer.values()) {
            out.add(l.name().toLowerCase(Locale.ROOT).replaceFirst("^the_", ""));
        }
        return out;
    }

    private static List<String> blockWords() {
        List<String> out = new ArrayList<>();
        for (VoxelType type : VoxelType.values()) {
            if (placeable(type)) {
                out.add(type.name().toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }
}
