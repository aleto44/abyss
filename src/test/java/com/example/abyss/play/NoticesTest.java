package com.example.abyss.play;

import com.example.abyss.play.Notices.Notice;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoticesTest {

    @Test
    void everyBoardHasNoticesThatFitOnIt() {
        assertEquals(Buildings.BOARDS.size(), Notices.ALL.size());
        for (int i = 0; i < Notices.ALL.size(); i++) {
            double wide = (Buildings.BOARDS.get(i).wide() + 1) * Notices.BLOCK / 4;
            double high = (Buildings.BOARDS.get(i).high() + 1) * Notices.BLOCK / 4;
            for (Notice n : Notices.ALL.get(i)) {
                assertTrue(n.x() - n.wide() / 2 > 4 && n.x() + n.wide() / 2 < wide - 4, n + " hangs over the side");
                assertTrue(n.y() - n.high() / 2 > 4 && n.y() + n.high() / 2 < high - 4, n + " hangs over the edge");
            }
        }
    }

    @Test
    void theNoteAboutTheRelicHangsNextToTheArchAndPointsAtIt() {
        for (int[] face : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
            for (boolean mirrored : new boolean[]{false, true}) {
                boolean deep = face[1] != 0;
                TownMap.Building b = new TownMap.Building(TownPlan.Kind.HEADQUARTERS, null, 100, 70, 200, deep ? 28 : 25, deep ? 25 : 28, face[0], face[1], mirrored, false);
                // As somebody sees it who stands in the hall: the arch and the board, from left to right.
                double[] eye = b.at(63, 40);
                double[] ahead = b.at(63, 41);
                double[] arch = b.at(Buildings.SHRINE[0], 70);
                boolean left = (ahead[0] - eye[0]) * (arch[1] - eye[1]) - (ahead[1] - eye[1]) * (arch[0] - eye[0]) < 0;
                assertEquals(left, HallView.archLeft(b), b.toString());
                for (boolean hard : new boolean[]{false, true}) {
                    List<Notice> all = Notices.on(3, hard, left);
                    Notice relic = all.stream().filter(n -> n.head().equals("In there")).findFirst().orElseThrow();
                    Notice ledger = all.stream().filter(n -> n.head().equals("The ledger")).findFirst().orElseThrow();
                    assertEquals(left, relic.x() < ledger.x(), "the ledger's note is between it and the arch");
                    assertEquals(left ? Notices.Doodle.ARROW_LEFT : Notices.Doodle.ARROW, relic.drawn()[0]);
                }
            }
        }
    }

    @Test
    void whatIsWrittenFitsOnThePaper() {
        StringBuilder wrong = new StringBuilder();
        for (List<Notice> board : Notices.ALL) {
            for (Notice n : board) {
                if (Notices.head(n)[0] > Notices.head(n)[1]) {
                    wrong.append(n.head()).append(" is too wide by ").append(Notices.head(n)[0] - Notices.head(n)[1]).append('\n');
                }
                if (Notices.needs(n) > n.high()) {
                    wrong.append(n.head()).append(" needs ").append(Notices.needs(n)).append(" and has ").append(n.high()).append('\n');
                }
            }
        }
        assertTrue(wrong.isEmpty(), wrong.toString());
    }
}
