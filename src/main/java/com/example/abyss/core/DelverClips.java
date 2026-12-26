package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.delve.Who.Temper;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Footing;
import com.example.abyss.mob.Pit;
import com.example.abyss.play.Play;
import com.example.abyss.sound.Noises;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;

import java.util.List;
import java.util.Optional;

/** Clips of meeting other delvers in the Forest Depths ({@link ClipRecorder}): one who is glad of company, and one who is after a bag. */
final class DelverClips {

    static final List<String> NAMES = List.of("delver-friend", "delver-robber", "delver-robber-front", "delver-false", "delver-wary", "delver-needy", "delver-beast", "delver-two",
            "delver-rope", "delver-arts-crescent", "delver-arts-line", "delver-arts-whip", "delver-arts-moon", "delver-arts-knives", "delver-arts-wind", "delver-arts-downstroke", "delver-arts-edge",
            "delver-hides", "delver-strikes", "delver-lured", "delver-hush", "delver-away-legs", "delver-away-springs", "delver-away-silk", "delver-quick", "delver-dead", "delver-news", "delver-afar", "delver-afar-over", "delver-afar-day", "delver-afar-day-over");

    /** The frame at which they minded the blade; 0 until then. */
    private static int since;

    private DelverClips() {
    }

    static boolean ours(Clip clip) {
        return clip.name().startsWith("delver-");
    }

    static Optional<Clip> of(String name) {
        if (!NAMES.contains(name)) {
            return Optional.empty();
        }
        Pit.Seen h = WildScenes.find(new Pit(AbyssGame.SEED, new Noises()), name.startsWith("delver-arts-") || name.equals("delver-two") ? "GOATS" : "OXEN");
        if (name.equals("delver-false")) {
            return Optional.of(Clip.at(name, List.of(Step.stand(27)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1).filmed(155, -8, 5, 0));
        }
        if (name.equals("delver-beast") || name.equals("delver-two") || name.startsWith("delver-arts-")) {
            return Optional.of(Clip.at(name, List.of(Step.stand(name.equals("delver-arts-edge") ? 7.5f : name.startsWith("delver-arts-") ? 14 : 18)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1).filmed(name.startsWith("delver-arts-") ? 80 : 70, -12, name.startsWith("delver-arts-") ? 9 : 8, 0));
        }
        if (name.equals("delver-hides") || name.equals("delver-strikes")) {
            return Optional.of(Clip.at(name, List.of(Step.stand(name.equals("delver-strikes") ? 25 : 22)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1).filmed(155, -8, 5, 0));
        }
        if (name.equals("delver-lured") || name.equals("delver-hush")) {
            // The second: light and noise as long as nothing is against them; then the lamp covered and on in a crouch; and then a noise.
            return Optional.of(Clip.at(name, name.equals("delver-lured") ? List.of(Step.stand(24))
                    : List.of(Step.stand(1), Step.walk(3), Step.stand(2), Step.walk(6).down(), Step.stand(9)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1).filmed(155, -8, 5, 0));
        }
        if (name.startsWith("delver-afar")) {
            // Out over the abyss, 500 blocks from where one of them goes about, and then across to them; or from the other side.
            var generator = new com.example.abyss.world.gen.ProceduralGenerator(AbyssGame.SEED);
            var layer = com.example.abyss.world.gen.Layer.FOREST_DEPTHS;
            var spots = com.example.abyss.world.gen.places.Places.of(AbyssGame.SEED).spots(layer, generator);
            double[] s = new double[4];
            com.example.abyss.delve.Careers.of(AbyssGame.SEED).all().stream().filter(l -> !l.dead() && !l.home() && l.at() == layer && Math.floorMod(l.spot(), 4) > 0).map(l -> {
                List<double[]> about = java.util.stream.IntStream.range(0, 4).mapToObj(k -> spots.get(Math.floorMod(l.spot() + k * 7919, spots.size()))).toList();
                return com.example.abyss.delve.Round.of(generator, about, false, l.spot());
            }).max(java.util.Comparator.comparingDouble(com.example.abyss.delve.Round::length)).orElseThrow().at(0, s);
            double far = Math.hypot(s[0], s[2]);
            double off = name.endsWith("-over") ? 1100 : 500;
            return Optional.of(Clip.at(name, List.of(Step.stand(name.contains("-day") ? 10 : off > 500 ? 20 : 34)), (float) (s[0] - s[0] / far * off), (float) s[1] + 30, (float) (s[2] - s[2] / far * off),
                    (float) Math.toDegrees(Math.atan2(s[2], s[0])), -7));
        }
        if (name.equals("delver-news")) {
            return Optional.of(Clip.at(name, List.of(Step.stand(24)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1));
        }
        if (name.equals("delver-dead")) {
            return Optional.of(Clip.at(name, List.of(Step.stand(8)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1));
        }
        if (name.equals("delver-quick")) {
            return Optional.of(Clip.at(name, List.of(Step.stand(16)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1));
        }
        if (name.startsWith("delver-away-")) {
            // A moment's fight; they are hurt, and off; and the player runs after them.
            return Optional.of(Clip.at(name, List.of(Step.stand(3), new Step(9, 1, 0, false, true, 0)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1).filmed(80, -12, 9, 0));
        }
        if (name.equals("delver-rope")) {
            return Optional.of(Clip.at(name, List.of(Step.stand(26)), (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1));
        }
        List<Step> script = switch (name) {
            case "delver-wary" -> List.of(Step.stand(22));
            case "delver-needy" -> List.of(Step.stand(6), Step.walk(2.2f), Step.stand(12));
            // Seen, called to; up to them with a blade in hand; and once that is away, a word.
            case "delver-friend" -> List.of(Step.stand(5), Step.walk(1.7f), Step.stand(25));
            default -> List.of(Step.stand(2.5f), Step.walk(6), Step.stand(26));
        };
        Clip c = Clip.at(name, script, (float) h.x(), (float) h.y() + 1.5f, (float) h.z(), 0, -8, 1);
        return Optional.of(name.endsWith("-front") ? c.filmed(160, -10, 5.5f, 0) : c);
    }

    static void act(Clip clip, int frame, Play play, Player player, Air air, World world) {
        if (!ours(clip)) {
            return;
        }
        if (!clip.name().equals("delver-friend") && !clip.name().startsWith("delver-robber")) {
            MeetClips.act(clip, frame, play, player, air, world);
            return;
        }
        boolean friend = clip.name().equals("delver-friend");
        air.day.hold(friend ? 13 : 17, false);
        Pit pit = play.pit();
        pit.empty();
        if (frame < 0) {
            play.own.hand = null;
            return;
        }
        if (frame == 1) {
            WildClips.begins(player, world, -22, 30);
            if (friend) { // further along that way, where it is open
                double a = Math.toRadians(player.yaw);
                double y = player.y;
                double[] to = null;
                for (int s = 1; s <= 24; s++) {
                    double g = Footing.ground(world, player.x + Math.cos(a) * s, y, player.z + Math.sin(a) * s, 2, 3);
                    if (Double.isNaN(g)) {
                        break;
                    }
                    y = g;
                    to = new double[]{player.x + Math.cos(a) * s, g + 0.05, player.z + Math.sin(a) * s};
                }
                if (to != null) {
                    player.teleport(to[0], to[1], to[2]);
                }
            }
            clip.site()[3] = player.yaw;
            double a = Math.toRadians(player.yaw);
            double off = friend ? 15 : -16;
            boolean there = false;
            for (int i = 0; i < 24 && !there; i++) { // or as near to that as somebody can stand
                double b = a + (i % 3 - 1) * 0.25;
                double r = off * (1 - i / 3 * 0.06);
                there = play.others.asks(friend ? Temper.FRIEND : Temper.ROBBER, friend ? 1 : 2, player.x + Math.cos(b) * r, player.y, player.z + Math.sin(b) * r);
            }
            if (!there) {
                throw new IllegalStateException("nowhere for them to stand");
            }
            play.own.hooks.clear();
            play.lit("lamp");
            play.own.hand = friend ? new Item(Kind.SWORD) : null;
        }
        double[] at = play.others.whereIs(0);
        if (at == null) {
            return;
        }
        String how = play.others.state().getFirst();
        if (frame % 30 == 0) {
            com.badlogic.gdx.Gdx.app.log("Clip", frame / 30 + " s: " + how);
        }
        double away = Math.hypot(at[0] - player.x, at[2] - player.z);
        boolean turns = friend ? frame > 40 : frame > 8 * 30 + 45;
        if (turns) {
            double yaw = Math.toDegrees(Math.atan2(at[2] - player.z, at[0] - player.x));
            player.yaw += (float) (Math.IEEEremainder(yaw - player.yaw, 360) * 0.08);
            player.pitch += (float) ((Math.toDegrees(Math.atan2(at[1] + 1.2 - player.y - Player.EYE_HEIGHT, away)) - player.pitch) * 0.08);
        }
        if (friend) {
            if (how.contains("GUARDS") && since == 0) {
                since = frame;
            }
            int on = since == 0 ? -1 : frame - since;
            if (on == 5 * 30) {
                play.own.hooks.add(play.own.hand);
                play.own.hand = null;
            } else if (on == 9 * 30) {
                play.others.meets(0);
            } else if (on == 12 * 30) {
                play.others.says(0);
            }
        } else if (how.contains("DEMANDS") && play.own.hand == null && frame > 14 * 30) {
            play.own.hand = new Item(Kind.SWORD);
        } else if (how.contains("fighting") && away < 2.6 && frame % 45 == 0 && !play.spared()) {
            play.blade.act(frame % 90 == 0 ? new float[]{1, 0} : new float[]{-1, 0}, false);
        }
    }
}
