package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Who eats whom, from the ledges to the Boiler ({@code docs/game/ecology.md}, "Who meets whom"). Whatever eats something is run from by it, and whatever is many
 * times as heavy is made way for; the rest is with each kind. Nothing here knows of anybody who came down from above.
 */
final class Web {

    private static final Map<Creature, Set<Creature>> EATS = new EnumMap<>(Creature.class);
    /** What the dead are eaten by, whatever they died of. */
    private static final Set<Creature> CARRION = EnumSet.of(Creature.HEELERS, Creature.SECOND_SHORE, Creature.GLASS_CRAB, Creature.FALSE_SHELF, Creature.LISTENER, Creature.GLIDER, Creature.KITE,
            Creature.FLOATER, Creature.PACKWEARER, Creature.KNOCKER);

    static {
        // Out of the rock and into it again with whatever it felt walk there.
        eats(Creature.KNOCKER, Creature.STAIRGOAT, Creature.PACKWEARER, Creature.SNUFFER, Creature.ISLEHOPPER, Creature.HEELERS, Creature.SEAMSNAKE, Creature.LIMPET);
        eats(Creature.GLIDER, Creature.SWEEPS, Creature.RISERS, Creature.LAMPMOTH, Creature.LIMPET, Creature.TUMBLER);
        eats(Creature.KITE, Creature.SWEEPS);
        eats(Creature.NET_SPINNER, Creature.KITE, Creature.SWEEPS, Creature.RISERS, Creature.TUMBLER, Creature.LAMPMOTH, Creature.GLIDER, Creature.LIMPET);
        eats(Creature.LISTENER, Creature.HEELERS, Creature.GLIDER, Creature.FLOATER, Creature.RISERS, Creature.SWEEPS);
        eats(Creature.HEELERS, Creature.TRUNDLER, Creature.RISERS, Creature.LISTENER, Creature.TUMBLER);
        eats(Creature.FLOATER, Creature.RISERS, Creature.SWEEPS, Creature.GLIDER);
        eats(Creature.SEAMSNAKE, Creature.FALSE_SHELF, Creature.BORERS, Creature.SWEEPS);
        eats(Creature.FALSE_SHELF, Creature.SWEEPS, Creature.BORERS);
        eats(Creature.PODFALL, Creature.UNDERSWINGER);
        eats(Creature.UNDERSHADOW, Creature.UNDERSWINGER, Creature.SWEEPS);
        eats(Creature.SECOND_SHORE, Creature.CLIMBERS, Creature.LEAFWHALE, Creature.LOGBACK);
        eats(Creature.HOLDFAST, Creature.CLIMBERS);
        eats(Creature.GLASS_CRAB, Creature.VENT_WORMS);
        eats(Creature.KETTLEBACK, Creature.VENT_WORMS, Creature.GLASS_CRAB);
        eats(Creature.CURTAIN_CAT, Creature.STAIRGOAT, Creature.SWEEPS, Creature.ISLEHOPPER);
        eats(Creature.STUMP, Creature.STAIRGOAT);
    }

    private Web() {
    }

    private static void eats(Creature who, Creature... what) {
        EATS.put(who, EnumSet.of(what[0], what));
    }

    static boolean eats(Creature who, Creature what) {
        return EATS.getOrDefault(who, Set.of()).contains(what);
    }

    /** Whether one goes to what is dead already. */
    static boolean scavenges(Creature who) {
        return CARRION.contains(who);
    }

    /** Whether one of a kind, seen or heard near by, is a reason to be somewhere else for one of another. */
    static boolean fears(Mob who, Mob what) {
        return !what.dead && who.creature() != what.creature() && (eats(what.creature(), who.creature()) || what.weight() > 14 * who.weight() && Math.hypot(what.vx, what.vz) > 2.5);
    }
}
