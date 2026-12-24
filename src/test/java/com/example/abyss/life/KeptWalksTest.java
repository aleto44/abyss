package com.example.abyss.life;

import com.example.abyss.world.gen.Kept;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ways that were found once are the ones that would be found again. */
class KeptWalksTest {

    @TempDir
    Path dir;

    /** Something new to ask that isn't written down would be worked out anew each time, or answered by what somebody else asked. */
    @Test
    void everythingItCanBeAskedIsWrittenDown() {
        assertEquals(List.of("street(List)"), missing(Walks.class, KeptWalks.class), "street(List) hands on to street(Way), which is written down");
        assertEquals(List.of(), missing(Walks.Blocks.class, Arrays.stream(KeptWalks.class.getDeclaredClasses()).filter(c -> c.getSimpleName().equals("Asked")).findFirst().orElseThrow()));
    }

    private static List<String> missing(Class<?> all, Class<?> written) {
        List<String> out = new ArrayList<>();
        for (Method m : all.getDeclaredMethods()) {
            if (m.isSynthetic() || (m.getModifiers() & (Modifier.PRIVATE | Modifier.STATIC | Modifier.FINAL)) != 0) {
                continue;
            }
            try {
                written.getDeclaredMethod(m.getName(), m.getParameterTypes());
            } catch (NoSuchMethodException e) {
                out.add(m.getName() + "(" + String.join(", ", Arrays.stream(m.getParameterTypes()).map(Class::getSimpleName).toList()) + ")");
            }
        }
        return out;
    }

    @Tag("slow")
    @Test
    void everybodyIsTheSameWithThem() {
        long seed = 42;
        List<String> without = people(seed, new Kept(null));
        Kept files = new Kept(dir);
        assertNull(KeptWalks.told(seed, files));
        same(without, people(seed, files), "the first time");
        assertTrue(Kept.settle(60));
        assertNotNull(KeptWalks.told(seed, files));
        same(without, people(seed, files), "from the file");
    }

    /** Somebody asks for something else than the last time, when most are made: all is worked out again, and that is kept. */
    @Tag("slow")
    @Test
    void withOtherQuestionsTheyAreMadeAnew() {
        long seed = -1155869325;
        Kept files = new Kept(dir);
        List<String> first = people(seed, files);
        assertTrue(Kept.settle(60));
        byte[] ways = files.look(KeptWalks.NAME, seed, byte[].class, KeptWalks.CODE);
        byte[] others = Arrays.copyOf(ways, ways.length * 3 / 4);
        files.keep(KeptWalks.NAME, seed, others, KeptWalks.CODE);
        assertTrue(Kept.settle(60));
        same(first, people(seed, files), "with other questions");
        assertTrue(Kept.settle(60));
        assertTrue(Arrays.equals(ways, files.look(KeptWalks.NAME, seed, byte[].class, KeptWalks.CODE)), "the whole list is there again");
        same(first, people(seed, files), "from the file");
    }

    private static void same(List<String> a, List<String> b, String when) {
        assertEquals(a.size(), b.size(), when);
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i), b.get(i), when);
        }
    }

    /** Everybody and everything that moves: what they look like, and where they are and what they do through two days. */
    private static List<String> people(long seed, Kept files) {
        List<Mover> movers = new ArrayList<>();
        Cast cast = Life.cast(seed, movers, new Clock(), files);
        List<String> out = new ArrayList<>(cast.lost);
        for (Person p : cast.people) {
            long looks = Arrays.hashCode(p.colours);
            for (int level = 0; level < 3; level++) {
                looks = looks * 31 + Arrays.hashCode(p.figure.mesh(level).vertices());
            }
            long days = 0;
            Timeline.Moment now = new Timeline.Moment();
            for (double t = 0; t < 2 * Clock.DAY; t += Clock.DAY / 400 + 0.37) {
                p.doings.at(t, now);
                days = days * 31 + Arrays.hashCode(new double[]{now.x, now.y, now.z, now.yaw});
                days = days * 31 + String.valueOf(now.doing).hashCode();
            }
            out.add(p.id + " " + p.name() + " looks " + looks + " days " + days + " " + p.lantern + p.straw);
        }
        Mover.Pose at = new Mover.Pose();
        for (Mover m : movers) {
            long days = 0;
            for (double t = 0; t < 2 * Clock.DAY; t += Clock.DAY / 300 + 0.37) {
                m.now(t, at);
                days = days * 31 + Arrays.hashCode(new double[]{at.x, at.y, at.z, at.yaw, at.gone ? 1 : 0});
            }
            out.add(m.getClass().getSimpleName() + " " + days);
        }
        out.add(cast.up.size() + " up, " + cast.rounds.size() + " rounds, " + cast.acts.size() + " acts, " + cast.tied.size() + " tied");
        return out;
    }
}
