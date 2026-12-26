package com.example.abyss.play;

import com.badlogic.gdx.Input;
import com.example.abyss.item.Party;
import com.example.abyss.settings.Settings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** What is clicked and pressed in the book of the world one is in. */
class WorldBookTest {

    private final WorldBook book = new WorldBook();
    private int left;

    @BeforeEach
    void open() {
        book.kept(new Settings(), new WorldBook.Keeper() {
            @Override
            public Shelf.Book tells() {
                return new Shelf.Book("w", "Here", 42, false, Party.ALONE, 1, true, "", 0);
            }

            @Override
            public void leaves() {
                left++;
            }

            @Override
            public void sets() {
            }
        });
        book.opens();
    }

    private void click(String what) {
        book.mouse(what, null, true, true);
        book.mouse(what, null, false, false);
    }

    private ShelfPainter.Leaf leaf() {
        return book.page(1).leaf();
    }

    @Test
    void itsTabsLeadToTheSettingsAndBack() {
        assertNull(leaf(), "it opens at the story");
        click("leaf:2");
        assertEquals(ShelfPainter.Leaf.KEYS, leaf().nr());
        book.wheel(-1);
        assertEquals(ShelfPainter.Leaf.UI, leaf().nr(), "the wheel goes through them one by one");
        click("leaf:0");
        assertEquals(0, leaf().nr());
        click("story");
        assertNull(leaf());
        click("leaf:0");
        assertEquals(0, leaf().nr());
        book.key(Input.Keys.ESCAPE);
        assertFalse(book.isOpen());
        book.opens();
        assertNull(leaf(), "and at the story again");
    }

    @Test
    void whileTheWorldIsPausedOnlyUnpauseDoesAnything() {
        click("pause");
        for (String s : new String[]{"back", "leave", "story", "leaf:0", "leaf:1", "leaf:2", null}) {
            click(s);
        }
        book.key(Input.Keys.ESCAPE);
        assertTrue(book.paused() && book.isOpen());
        assertNull(leaf());
        assertEquals(0, left);
        click("unpause");
        assertFalse(book.paused());
        click("leave");
        assertEquals(1, left);
        assertFalse(book.isOpen());
    }
}
