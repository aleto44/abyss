package com.example.abyss.play;

import com.example.abyss.play.Notices.Notice;
import com.example.abyss.world.gen.island.Buildings;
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
