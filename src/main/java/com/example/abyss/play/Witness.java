package com.example.abyss.play;

import com.example.abyss.entity.Player;
import com.example.abyss.item.Creature;
import com.example.abyss.item.Haven;
import com.example.abyss.item.Hint;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Beast;
import com.example.abyss.world.air.Eruption;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.voxel.VoxelType;

import java.util.List;

/**
 * Notices what the player sees happen, and puts it in their knowledge book ({@code docs/game/knowledge.md}): nothing goes in that they haven't
 * met. It only watches; nothing in the game waits for it.
 */
final class Witness {

    /** From where on growth and animals are seen, in blocks. */
    private static final double GROWTH = 18, GOAT = 45, BIRD = 130;
    /** So near its door somebody has come to a shelter, in blocks. */
    private static final double DOOR = 14;
    /** So many blocks have to grow before their eyes. */
    private static final int GROWN = 3;

    /** The animals that are about. */
    interface Beasts {
        List<Beast> near(double x, double y, double z, double within);
    }

    private final Play play;
    Beasts beasts = (x, y, z, w) -> List.of();
    private final float[] air = new float[4];
    private Layer in = Layer.SURFACE;
    /** Seconds in this layer without leaving it, and off the ground. */
    private double stays;
    private double flies;
    private boolean blewUp;
    private boolean blewDown;
    private int grew;
    private int ticks;
    private double lookX;
    private double lookY;
    private double lookZ;

    Witness(Play play) {
        this.play = play;
    }

    void tick(float dt) {
        Player p = play.player;
        Layer l = Layer.forY((int) Math.floor(p.y));
        if (l != in) {
            in = l;
            stays = 0;
            grew = 0;
            blewUp = blewDown = false;
        }
        stays += dt;
        if (p.onGround || p.flying || p.noclip || p.submerged > 0.2f || p.climbing) {
            if (flies > 1.1 && p.onGround && l == Layer.HANGING_GARDENS) {
                saw(Hint.GARDENS_LEAPS);
            }
            flies = 0;
        } else {
            flies += dt;
        }
        if (++ticks % 10 != 0) {
            return;
        }
        for (Kind k : Kind.values()) {
            if (k.artifact() && play.own.knows(k)) {
                play.book.met(k);
            }
        }
        if (play.own.hand != null && !play.own.hand.kind().artifact()) {
            play.book.met(play.own.hand.kind());
        }
        look();
        feels(p, l);
        if (ticks % 30 == 0) {
            animals(p);
            shelters(p);
        }
    }

    private void look() {
        double yaw = Math.toRadians(play.player.yaw);
        double pitch = Math.toRadians(play.player.pitch);
        lookX = Math.cos(yaw) * Math.cos(pitch);
        lookY = Math.sin(pitch);
        lookZ = Math.sin(yaw) * Math.cos(pitch);
    }

    private void saw(Hint h) {
        play.book.witnessed(h);
    }

    // ------------------------------------------------------------------ what a layer does

    private void feels(Player p, Layer l) {
        switch (l) {
            case THE_THROAT -> {
                play.air.wind((float) p.x, (float) p.y + 1, (float) p.z, air);
                blewUp |= air[1] > 4;
                blewDown |= air[1] < -4;
                if (blewUp && blewDown) {
                    saw(Hint.THROAT_BREATHES);
                }
            }
            case UPSIDE_DOWN_FOREST -> {
                if (p.pitch < -35 && stays > 3) {
                    saw(Hint.UPSIDE_LIT);
                }
            }
            case THE_DRAIN -> {
                if (stays > 15) {
                    saw(Hint.DRAIN_RUNS);
                }
                if (stays > 2 && Eruption.strength(play.air.time()) > 0.6f) {
                    saw(Hint.DRAIN_ERUPTS);
                }
            }
            case THE_BOILER -> {
                if (play.body.heat > 0.12f) {
                    saw(Hint.BOILER_HEAT);
                }
            }
            case THE_SOURCE -> {
                if (stays > 6) {
                    saw(Hint.SOURCE_IS);
                }
            }
            case OCEANIA -> {
                if (play.body.heat > 0.05f && play.world.getBlock((int) Math.floor(p.x), (int) Math.floor(p.y + 0.4), (int) Math.floor(p.z)) == VoxelType.BRINE.id()) {
                    saw(Hint.OCEANIA_COOKS);
                }
            }
            default -> {
            }
        }
    }

    /** A fall hurt them, or worse. */
    void fell() {
        if (Layer.forY((int) Math.floor(play.player.y)) == Layer.THE_EDGE) {
            saw(Hint.EDGE_FALLS);
        }
    }

    /** They broke a block. */
    void broke() {
        if (Layer.forY((int) Math.floor(play.player.y)) == Layer.HANGING_GARDENS) {
            saw(Hint.GARDENS_LEAPS);
        }
    }

    /** Something grew there. */
    void grown(int x, int y, int z) {
        Hint h = Hint.grows(in);
        if (h == null || Layer.forY(y) != in || stays < 3 || !sees(x + 0.5, y + 0.5, z + 0.5, GROWTH)) {
            return;
        }
        if (++grew >= GROWN) {
            saw(h);
        }
    }

    // ------------------------------------------------------------------ where people live

    /** A shelter counts once they stand before its door and see it, or are in one of its rooms, however they got there. */
    private void shelters(Player p) {
        if (play.ruins == null) {
            return;
        }
        Place in = play.ruins.refuge(p.x, p.y, p.z);
        for (Place s : play.ruins.near()) {
            Haven h = s.kept() ? Haven.in(s.layer) : null;
            if (h != null && (s == in || sees(s.x, s.y + 1, s.z, DOOR))) {
                play.book.found(h, s == in);
            }
        }
    }

    // ------------------------------------------------------------------ what lives there

    /** Animals count for the layer they live in once somebody has been there: the book says nothing of places they haven't seen. */
    private void animals(Player p) {
        List<Creature> had = play.book.creatures(Layer.THE_EDGE);
        if (!play.book.layers().contains(Layer.THE_EDGE) || had.contains(Creature.GOAT) && had.contains(Creature.BONEDROPPER)) {
            return;
        }
        for (Beast b : beasts.near(p.x, p.y, p.z, BIRD)) {
            boolean goat = b.name().equals("goat");
            if (goat && b.y() < -4 && sees(b.x(), b.y() + 0.7, b.z(), GOAT)) {
                play.book.saw(Creature.GOAT, false);
            } else if (b.name().equals("bonedropper") && sees(b.x(), b.y(), b.z(), BIRD)) {
                play.book.saw(Creature.BONEDROPPER, false);
            }
        }
    }

    /** Whether something is before their eyes, with nothing in between. */
    private boolean sees(double x, double y, double z, double within) {
        Player p = play.player;
        double ex = p.x;
        double ey = p.y + p.eyes();
        double ez = p.z;
        double dx = x - ex;
        double dy = y - ey;
        double dz = z - ez;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d > within || dx * lookX + dy * lookY + dz * lookZ < 0.72 * d) {
            return false;
        }
        for (double s = 0.5; s < d - 1; s += 0.5) {
            int at = play.world.getBlock((int) Math.floor(ex + dx * s / d), (int) Math.floor(ey + dy * s / d), (int) Math.floor(ez + dz * s / d));
            if (at >= 0 && VoxelType.isOpaque(at)) {
                return false;
            }
        }
        return true;
    }
}
