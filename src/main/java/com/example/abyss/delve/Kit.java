package com.example.abyss.delve;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;

/**
 * What a delver has on their hooks: what they fight with, what gets them about, and what else they have found and know how to use. All of it is to be seen on them before
 * anybody is near enough to talk, and all of it is to be had from them. Nobody carries The Last Word: what it was pointed at would be gone for good.
 */
public final class Kit {

    private static final Kind[][] ARMS = {
            {Kind.KNIFE, Kind.STAFF, Kind.KNIFE, Kind.HAMMER},
            {Kind.AXE, Kind.SPEAR, Kind.CLEAVER, Kind.SPEAR},
            {Kind.SWORD, Kind.SPEAR, Kind.JOINT_PICK, Kind.BACKBONE, Kind.CRESCENT, Kind.SWORD},
            {Kind.BACKBONE, Kind.CRESCENT, Kind.GIVE_AND_TAKE, Kind.STANDING_CUT, Kind.DOWNSTROKE, Kind.GLUTTON, Kind.SPEAR},
            {Kind.BACKBONE, Kind.SMALL_MOON, Kind.GIVE_AND_TAKE, Kind.STANDING_CUT, Kind.DOWNSTROKE, Kind.CRESCENT, Kind.FIRST_LIGHT}};
    private static final Kind[][] BESIDES = {
            {},
            {Kind.QUICKTHORN, Kind.SKIPSTONE, Kind.DRESSING},
            {Kind.QUICKTHORN, Kind.BOTTLE_OF_BREATH, Kind.SKIPSTONE, Kind.BONE_OF_CONTENTION, Kind.DRESSING},
            {Kind.HOUND_KNIVES, Kind.BOTTLE_OF_BREATH, Kind.THICK_AIR, Kind.FAR_FIST, Kind.BONE_OF_CONTENTION, Kind.MENDING_THREAD},
            {Kind.HOUND_KNIVES, Kind.FAR_FIST, Kind.THICK_AIR, Kind.BOTTLE_OF_BREATH, Kind.MENDING_THREAD}};
    /** One in so many of those who have come furthest has an edge that nothing stops. It ends most fights with one blow. */
    private static final int THIN = 14;

    private Kit() {
    }

    /**
     * @param grown how far something has grown into them: who has hands that hold on any wall needs no rope
     * @return the lamp first, then what they fight with, then the rest
     */
    public static List<Item> of(int dice, int rank, Who.Temper temper, ToDoubleFunction<Kind> grown) {
        Random r = new Random(dice * 0x9E3779B97F4A7C15L + rank);
        r.nextInt();
        List<Item> out = new ArrayList<>();
        out.add(new Item(Kind.LAMP));
        Kind arm = ARMS[rank][r.nextInt(ARMS[rank].length)];
        if (rank == 4 && r.nextInt(THIN) == 0) {
            arm = Kind.THIN_EDGE;
        }
        out.add(new Item(arm));
        if (arm == Kind.CRESCENT || arm == Kind.GIVE_AND_TAKE || arm == Kind.SMALL_MOON) {
            out.add(new Item(rank > 2 ? Kind.JOINT_PICK : Kind.KNIFE)); // for as long as that is somewhere else
        }
        boolean moves = grown.applyAsDouble(Kind.GLIDER_MEMBRANE) >= Means.GLIDES || grown.applyAsDouble(Kind.LIMPET_GRIP) >= Means.GRIPS || grown.applyAsDouble(Kind.FLOATER_SACS) >= Means.FLOATS;
        if (rank > 2 && !moves || rank == 2 && r.nextBoolean()) {
            // Nobody comes through the Throat on their legs alone.
            out.add(new Item(rank > 2 && r.nextInt(3) == 0 ? Kind.UMBRELLA : Kind.ENDLESS_ROPE));
        } else if (rank == 1 && r.nextInt(3) == 0) {
            out.add(new Item(Kind.COIL));
        }
        int many = new int[]{0, r.nextInt(2), 1, 2, 2}[rank];
        for (int i = 0; i < 12 && many > 0; i++) {
            Kind k = BESIDES[rank][r.nextInt(BESIDES[rank].length)];
            if (temper == Who.Temper.NEEDY && (k == Kind.DRESSING || k == Kind.MENDING_THREAD)) {
                continue; // they would have seen to themselves
            }
            if (out.stream().noneMatch(o -> o.kind() == k)) {
                out.add(k == Kind.HOUND_KNIVES ? new Item(k, rank - 1, "") : new Item(k));
                many--;
            }
        }
        if (temper == Who.Temper.FALSE) {
            // Two lamps too many: somebody else came down with those.
            out.add(new Item(Kind.LAMP));
            out.add(new Item(Kind.LAMP));
        }
        return out;
    }
}
