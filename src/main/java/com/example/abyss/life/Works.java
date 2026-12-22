package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Stores.Pile;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;

import java.util.List;

import static com.example.abyss.life.Cast.hand;
import static com.example.abyss.life.Cast.in;
import static com.example.abyss.life.Cast.up;

/** How the town gets its houses: stone broken in the quarry and boards from the timber yard ({@link Timber}) come together where the next one is going up. */
final class Works {

    private Works() {
    }

    static void gather(Cast cast, Stores stores) {
        Building site = stores.first(Kind.BUILDING_SITE);
        Building quarry = stores.first(Kind.QUARRY);
        Pile stone = stores.pile(site, Held.STONE, 7, 4, 7, 9.5, 2, 2, 8);
        Pile boards = stores.pile(site, Held.BOARDS, 26, 3, 26, 8.5, 1, 1, 6);
        if (quarry != null) {
            Pile broken = stores.pile(quarry, Held.STONE, 10, 5, 10, 10.5, 2, 2, 8);
            for (int k = 0; k < 2; k++) {
                double u = k == 0 ? 17 : 38;
                Stop face = in(quarry, u, 18, u + 0.1, 24, Doing.PICK, Held.PICK, cast.about(34)).then(Held.PICK);
                Stop lifts = hand(quarry, u, 18, u + 0.1, 24, Held.PICK, Held.STONE);
                cast.round("quarryman", Looks.quarryman(cast.dice()), List.of(face, lifts, broken.put(Held.PICK)));
            }
            // Squares what is wanted square.
            cast.round("stone cutter", Looks.quarryman(cast.dice()), List.of(in(quarry, 37, 5, 41, 5, Doing.HAMMER, Held.HAMMER, 24), in(quarry, 49, 13, 46, 9, Doing.HAMMER, Held.HAMMER, 20)));
            if (stone != null) {
                for (int k = 0; k < 2; k++) {
                    cast.round("stone porter", Looks.porter(cast.dice()), List.of(broken.take(), stone.put(), stone.by(Doing.LEAN, null, 5)));
                }
            }
        }
        if (site == null) {
            return;
        }
        cast.boardsFor = boards;
        Stop block = in(site, 20.5, 5.5, 16, 5.5, Doing.HAMMER, Held.HAMMER, 24);
        Stop wall = in(site, 36.5, 14.5, 36.5, 18, Doing.HAMMER, Held.HAMMER, 16);
        cast.round("mason", Looks.quarryman(cast.dice()), List.of(stone.take(), swap(block, Held.STONE, Held.HAMMER), block, swap(block, Held.HAMMER, Held.STONE), swap(wall, Held.STONE, Held.HAMMER), wall));
        Stop trestle = in(site, 38, 10, 38, 6, Doing.PLANE, null, 20);
        Stop post = in(site, 9.5, 26.5, 5, 26.5, Doing.NAIL, Held.HAMMER, 22);
        cast.round("carpenter", Looks.carpenter(cast.dice()), List.of(boards.take(), swap(trestle, Held.BOARDS, null), trestle, swap(trestle, null, Held.BOARDS), swap(post, Held.BOARDS, Held.HAMMER), post));
        Stop above = up(in(site, 32.8, 25, 32.8, 20, Doing.NAIL, Held.HAMMER, 24), 14);
        Stop rafter = up(in(site, site.front() - 10, 28, site.front() - 6, 28, Doing.NAIL, Held.HAMMER, 20), 14);
        cast.round("carpenter", Looks.carpenter(cast.dice()), List.of(boards.take(), swap(above, Held.BOARDS, Held.HAMMER), above, rafter));
        cast.round("master builder", Looks.timberMaster(), List.of(in(site, 24, 12, 30, 22, Doing.WEIGH, Held.LEDGER, 16).then(Held.LEDGER), in(site, 31, 28, 20, 28, Doing.TALK, Held.LEDGER, 9).then(Held.LEDGER)));
    }

    static Stop swap(Stop s, Held from, Held to) {
        return new Stop(s.x(), s.y(), s.z(), s.yaw(), Doing.LIFT, from, to, 1.3, to);
    }
}
