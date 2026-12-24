package com.example.abyss.core;

import com.example.abyss.core.ClipRecorder.Clip;
import com.example.abyss.core.ClipRecorder.Step;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.play.Play;
import com.example.abyss.play.Spread;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.power.Powers;

import java.util.List;
import java.util.Optional;

/** Clips made to be listened to ({@link ClipRecorder}): powder, a farm, things that are handled, and a trade. */
final class SoundClips {

    static final List<String> NAMES = List.of("sound-powder", "sound-farm", "sound-things", "sound-trade");

    /** What is let fall one after the other, each {@value #EACH} frames after the last. */
    private static final Kind[] THINGS = {Kind.JOINT_PICK, Kind.BOTTLE, Kind.BOARDS, Kind.STONE, Kind.CLOTH, Kind.BONE_OF_CONTENTION};
    private static final int EACH = 48;

    private final World world;
    private final Air air;
    private final Player player;
    private final Play play;
    private final TownScenes town;
    private final Life life;

    SoundClips(World world, Air air, Player player, Play play, Powers powers, Life life) {
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
        this.life = life;
        town = new TownScenes(world, air, player, play, powers, life);
    }

    static Optional<Clip> of(String name) {
        return Optional.ofNullable(switch (name) {
            // Set down and lit, away from it up the slope, and round again to see it go.
            case "sound-powder" -> Clip.at(name, List.of(Step.stand(1.2f), new Step(2.9f, 1, 0, true, true, 0), Step.look(0.5f, 360, 0), Step.stand(9)),
                    -414, 71.5f, 958, 125, -12, 1).fromBehind();
            case "sound-farm" -> { // out of the dog's sight until it begins
                TownMap.Building farm = TownMap.of(AbyssGame.SEED).all(TownPlan.Kind.FARM).getFirst();
                double[] hens = farm.at(farm.front() * 0.7, -10);
                double[] from = farm.at(farm.front() * 0.7, -34);
                yield Clip.at(name, List.of(Step.stand(4), Step.walk(3.4f), Step.stand(7), new Step(1.6f, 1, 0, false, true, 0), Step.stand(4)),
                        (float) from[0], farm.y() + 25, (float) from[1], (float) Math.toDegrees(Math.atan2(hens[1] - from[1], hens[0] - from[0])), -8, 1).fromBehind();
            }
            case "sound-things" -> {
                TownMap.Building square = TownMap.of(AbyssGame.SEED).all(TownPlan.Kind.SQUARE).getFirst();
                double[] from = square.at(62, 8);
                double[] to = square.at(56, 54);
                yield Clip.at(name, List.of(Step.stand(THINGS.length * EACH / 30f + 9)), (float) from[0], square.y() + 0.7f, (float) from[1],
                        (float) Math.toDegrees(Math.atan2(to[1] - from[1], to[0] - from[0])) - 70, -38, 1);
            }
            case "sound-trade" -> Clip.at(name, List.of(Step.stand(13)), 0, 90, 0, 0, 0, 1);
            default -> null;
        });
    }

    /** Before frame {@code frame} of one: -1 while the place loads. */
    void act(Clip clip, int frame) {
        air.day.hold(11, false);
        switch (clip.name()) {
            case "sound-powder" -> {
                if (frame == 0) {
                    lands();
                } else if (frame == 8) {
                    play.give(new Item(Kind.POWDER));
                } else if (frame == 24) {
                    uses(-40);
                }
            }
            case "sound-farm" -> {
                if (frame == 0) {
                    lands();
                }
            }
            case "sound-things" -> things(frame);
            case "sound-trade" -> trade(clip, frame);
            default -> {
            }
        }
    }

    /** Stands them on the ground there. */
    private void lands() {
        double g = Footing.ground(world, player.x, player.y, player.z, 12, 30);
        player.teleport(player.x, Double.isNaN(g) ? player.y : g + 0.02, player.z);
    }

    private void things(int frame) {
        if (frame < 10) {
            return;
        }
        int nr = (frame - 10) / EACH;
        int at = (frame - 10) % EACH;
        if (nr < THINGS.length) {
            if (at == 0) {
                player.yaw += 24;
                play.give(new Item(THINGS[nr]));
            } else if (at == 18) {
                play.drop();
            }
            return;
        }
        switch (frame - 10 - THINGS.length * EACH) {
            case 5 -> takes(Kind.BONE_OF_CONTENTION);
            case 35 -> play.own.bag.put(Item.coins(1));
            case 110 -> play.own.bag.put(Item.coins(60));
            case 170 -> play.layOut();
            case 205 -> play.own.bag.put(new Item(Kind.DRESSING));
            case 235 -> play.close();
            default -> {
            }
        }
    }

    private void trade(Clip clip, int frame) {
        if (frame < 0) {
            if (play.arrived()) {
                play.folk().patient = true;
                double[] at = life.whereIs("smith", 0, play.folk().time());
                clip.site()[0] = (float) at[0];
                clip.site()[1] = (float) at[1] + 3;
                clip.site()[2] = (float) at[2];
                if (play.own.bag.coins() < 300) {
                    play.own.bag.put(Item.coins(300));
                    play.own.bag.put(new Item(Kind.BARS));
                }
            }
            return;
        }
        switch (frame) {
            case 0 -> {
                Person p = town.by("smith", 1.8);
                player.vx = player.vy = player.vz = 0;
            }
            case 30 -> {
                Person p = play.folk().near().stream().filter(q -> q.role().equals("smith")).findFirst().orElseThrow();
                double dx = p.x() - player.x;
                double dz = p.z() - player.z;
                player.yaw = (float) Math.toDegrees(Math.atan2(dz, dx));
                player.pitch = (float) Math.toDegrees(Math.atan2(p.y() + 1.2 - player.y - Player.EYE_HEIGHT, Math.hypot(dx, dz)));
                looks(player.yaw, player.pitch);
                play.interact();
            }
            case 55 -> play.choose(0);
            case 100, 175 -> clicks(s -> true);
            case 245 -> play.layOut();
            case 285 -> clicks(s -> s.item().kind() == Kind.BARS);
            case 350 -> play.close();
            default -> {
            }
        }
    }

    private void clicks(java.util.function.Predicate<Spread.Slot> what) {
        if (play.spread() == null) {
            com.badlogic.gdx.Gdx.app.log("Clip", "nothing is open");
            return;
        }
        play.spread().slots.stream().filter(what).findFirst().ifPresentOrElse(s -> {
            play.point(s.u() + 0.3, s.v() + 0.3);
            looks(player.yaw, player.pitch);
            play.mouse(true, true, true, false);
            play.mouse(true, false, false, false);
        }, () -> com.badlogic.gdx.Gdx.app.log("Clip", "nothing to click on"));
    }

    private float[] looks(double yaw, double pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        float[] d = {(float) (Math.cos(p) * Math.cos(y)), (float) Math.sin(p), (float) (Math.cos(p) * Math.sin(y))};
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, d[0], d[1], d[2]);
        return d;
    }

    private void uses(double pitch) {
        float[] d = looks(player.yaw, pitch);
        play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, d[0], d[1], d[2], 1 / 60f);
    }

    /** Takes up again what lies there. */
    private void takes(Kind k) {
        for (Loose l : play.lying.all()) {
            if (l.item.kind() == k) {
                player.yaw = (float) Math.toDegrees(Math.atan2(l.z - player.z, l.x - player.x));
                looks(player.yaw,
                        Math.toDegrees(Math.atan2(l.y + 0.1 - player.y - Player.EYE_HEIGHT, Math.hypot(l.x - player.x, l.z - player.z))));
                play.interact();
                return;
            }
        }
    }
}
