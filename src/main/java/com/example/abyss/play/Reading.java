package com.example.abyss.play;

import com.example.abyss.item.Journal;
import com.example.abyss.play.BookPainter.Box;
import com.example.abyss.play.BookPainter.What;

import java.util.List;

/**
 * The knowledge book, open in somebody's hands: which page, and what the mouse and the pen do to it. The world goes on meanwhile. A click after a line writes on
 * behind it, one on blank paper begins a note, and dragging across words crosses them out or brings them back.
 */
public final class Reading {

    private final Journal book;
    boolean open;
    /** The section, as its slip says; and which double page of it. */
    String at;
    int page;
    /** How many double pages the section has, as it was last painted. */
    int sheets = 1;
    /** Counts the times a page was turned, forwards or backwards. */
    int turned;
    boolean forwards;

    /** The line or the page that is being written on, or null; and whether it is a line. */
    String pen;
    private boolean after;
    final StringBuilder writing = new StringBuilder();

    /** The line a stroke is being drawn through. */
    String cut;
    int from;
    int to;
    private boolean slid;
    private Box down;
    private double downX;

    Reading(Journal book) {
        this.book = book;
    }

    public boolean open() {
        return open;
    }

    /** Whether the keys are for writing. */
    public boolean writes() {
        return open && pen != null;
    }

    void opens() {
        open = true;
        at = Pages.leads(book, at);
    }

    void closes() {
        done();
        cut = null;
        down = null;
        open = false;
    }

    // ------------------------------------------------------------------ leafing

    void slip(String id) {
        done();
        String to = Pages.leads(book, id);
        if (to != null && (!to.equals(at) || page != 0)) {
            at = to;
            page = 0;
        }
    }

    public void leaf(int by) {
        turnTo(page + by);
    }

    void turnTo(int to) {
        done();
        if (to >= 0 && to < sheets && to != page) {
            forwards = to > page;
            page = to;
            turned++;
        }
    }

    // ------------------------------------------------------------------ the mouse

    static Box under(List<Box> boxes, double x, double y) {
        for (Box b : boxes) {
            if (b.has(x, y)) {
                return b;
            }
        }
        return null;
    }

    /** The button went down somewhere on the book, in the picture's own pixels. */
    void press(List<Box> boxes, double x, double y) {
        down = under(boxes, x, y);
        downX = x;
        slid = false;
        if (down != null && down.what() == What.WORD) {
            from = to = down.nr();
        }
    }

    /** It is held, and the mouse is there now. */
    void drag(List<Box> boxes, double x, double y) {
        if (down == null || down.what() != What.WORD) {
            return;
        }
        if (Math.abs(x - downX) > 8 && !slid) {
            slid = true;
            done();
            cut = down.key();
        }
        if (slid) {
            Box b = under(boxes, x, y);
            if (b != null && b.what() == What.WORD && b.key().equals(cut)) {
                to = b.nr();
            }
        }
    }

    void release() {
        Box b = down;
        down = null;
        if (slid) {
            slid = false;
            book.strike(cut, from, to);
            cut = null;
            return;
        }
        if (b == null) {
            done();
            return;
        }
        switch (b.what()) {
            case SLIP -> slip(b.key());
            case FLAG, BACK, ON -> turnTo(b.nr());
            case WORD, LINE -> writes(b.key(), true);
            case PAGE -> writes(b.key(), false);
        }
    }

    // ------------------------------------------------------------------ the pen

    /** Begins to write behind a line, or on a page. */
    public void writes(String key, boolean after) {
        if (key.equals(pen)) {
            return;
        }
        done();
        pen = key;
        this.after = after;
    }

    /** A letter was typed. */
    public void type(char c) {
        if (pen == null) {
            return;
        }
        if (c == '\b') {
            if (!writing.isEmpty()) {
                writing.setLength(writing.length() - 1);
            }
        } else if (c >= 32 && c != 127 && writing.length() < Journal.NOTE && (c != ' ' || !writing.isEmpty() && writing.charAt(writing.length() - 1) != ' ')) {
            writing.append(c);
        }
    }

    /** Puts the pen down: what was written stays. */
    public void done() {
        if (pen != null && !writing.toString().isBlank()) {
            if (after) {
                book.write(pen, writing.toString());
            } else {
                book.note(pen, writing.toString());
            }
        }
        forget();
    }

    /** Puts the pen down, and nothing was written. */
    public void forget() {
        pen = null;
        writing.setLength(0);
    }
}
