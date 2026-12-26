package com.example.abyss.console;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.TimeUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The in-game chat: Enter (or /) opens a line at the bottom of the screen, Enter runs it, Esc
 * closes it. A line starting with "/" is a command ({@link Commands}); anything else is just
 * written to the log. While a command is typed, what the word could be is listed above the line:
 * Up and Down mark one, Tab fills it in (so does Enter once one was marked with the arrows).
 * With nothing listed, Up and Down walk earlier lines.
 * <p>
 * It is the first input processor, so it sees keys before the game; while it is open (and on
 * the frame it closes) the game ignores the keyboard, which it reads by polling
 * ({@link #capturesKeys}). The log stays on screen for a few seconds after each message, and
 * all of its recent lines show while the console is open.
 */
public final class Console extends InputAdapter implements Commands.Output {

    private static final int MAX_LOG = 100;
    private static final int MAX_HISTORY = 50;
    private static final int MAX_LINE = 200;
    private static final int SHOWN_OPEN = 16;
    private static final int SHOWN_CLOSED = 8;
    private static final long FADE_AFTER_MS = 8000;
    private static final long FADE_MS = 1000;
    private static final float LEFT = 10;
    private static final float PADDING = 6;
    private static final float MAX_WIDTH = 760;
    private static final int SHOWN_SUGGESTIONS = 8;
    private static final float DETAIL_GAP = 16;

    private static final Color INFO = new Color(0.92f, 0.92f, 0.92f, 1f);
    private static final Color ERROR = new Color(1f, 0.48f, 0.42f, 1f);
    private static final Color ECHO = new Color(0.62f, 0.78f, 1f, 1f);

    private static final Color DIM = new Color(0.6f, 0.62f, 0.66f, 1f);
    private static final Color MARKED = new Color(1f, 0.86f, 0.4f, 1f);

    private record Message(String text, Color color, long time) {
    }

    private final Commands commands;
    /** Above the HUD's bottom row, which names what's in the hand. */
    private float foot;
    private final Deque<Message> log = new ArrayDeque<>();
    private final List<String> history = new ArrayList<>();
    private final StringBuilder line = new StringBuilder();
    private int historyIndex;
    private Commands.Suggestions suggestions = Commands.Suggestions.NONE;
    private int marked;
    /** Whether the arrows marked it, rather than it being the first of the list. */
    private boolean picked;
    private boolean open;
    private boolean justClosed;
    private final Color scratch = new Color();

    public Console(Commands commands) {
        this.commands = commands;
    }

    public boolean isOpen() {
        return open;
    }

    /**
     * Whether the game should leave the keyboard alone this frame: the console is open, or it
     * closed this frame (so the Esc or Enter that closed it does nothing else). Call once a
     * frame.
     */
    public boolean capturesKeys() {
        boolean closed = justClosed;
        justClosed = false;
        return open || closed;
    }

    public void open(String start) {
        open = true;
        line.setLength(0);
        line.append(start);
        edited();
    }

    /** The line as typed so far. */
    String line() {
        return line.toString();
    }

    /** After typing: suggests anew, and Up and Down no longer walk earlier lines. */
    private void edited() {
        historyIndex = history.size();
        suggestions = commands.suggest(line.toString());
        marked = 0;
        picked = false;
    }

    public void close() {
        open = false;
        justClosed = true;
        line.setLength(0);
    }

    @Override
    public void info(String text) {
        add(text, INFO);
    }

    @Override
    public void error(String text) {
        add(text, ERROR);
    }

    public void clear() {
        log.clear();
    }

    private void add(String text, Color color) {
        for (String part : text.split("\n")) {
            log.addLast(new Message(part, color, TimeUtils.millis()));
        }
        while (log.size() > MAX_LOG) {
            log.removeFirst();
        }
    }

    @Override
    public boolean keyDown(int keycode) {
        if (!open) {
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
                open("");
                return true;
            }
            return false;
        }
        switch (keycode) {
            case Input.Keys.ESCAPE -> close();
            case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> {
                if (picked) {
                    accept();
                } else {
                    submit();
                }
            }
            case Input.Keys.UP -> upOrDown(-1);
            case Input.Keys.DOWN -> upOrDown(1);
            case Input.Keys.TAB -> accept();
            default -> {
            }
        }
        return true;
    }

    @Override
    public boolean keyTyped(char character) {
        if (!open) {
            // "/" opens the console with the slash already typed.
            if (character == '/') {
                open("/");
                return true;
            }
            return false;
        }
        if (character == '\b') {
            if (!line.isEmpty()) {
                line.setLength(line.length() - 1);
                edited();
            }
        } else if (character >= 32 && character < 127 && line.length() < MAX_LINE) {
            line.append(character);
            edited();
        }
        return true;
    }

    @Override
    public boolean keyUp(int keycode) {
        return open;
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {
        return open;
    }

    private void submit() {
        String text = line.toString().strip();
        close();
        if (text.isEmpty()) {
            return;
        }
        if (history.isEmpty() || !history.getLast().equals(text)) {
            history.add(text);
            if (history.size() > MAX_HISTORY) {
                history.removeFirst();
            }
        }
        add("> " + text, ECHO);
        if (text.startsWith("/")) {
            commands.execute(text, this);
        }
    }

    private void upOrDown(int step) {
        int count = suggestions.options().size();
        if (count > 0) {
            marked = Math.floorMod(marked + step, count);
            picked = true;
        } else {
            recall(step);
        }
    }

    private void recall(int step) {
        if (history.isEmpty()) {
            return;
        }
        historyIndex = Math.clamp(historyIndex + step, 0, history.size());
        line.setLength(0);
        if (historyIndex < history.size()) {
            line.append(history.get(historyIndex));
        }
        suggestions = Commands.Suggestions.NONE; // so the arrows keep walking the history
        picked = false;
    }

    /** Fills in the marked suggestion. */
    private void accept() {
        if (suggestions.options().isEmpty()) {
            suggestions = commands.suggest(line.toString()); // a recalled line shows none yet
        }
        if (suggestions.options().isEmpty()) {
            return;
        }
        String filled = suggestions.accept(marked);
        line.setLength(0);
        line.append(filled);
        edited();
    }

    /**
     * Draws the log and, when open, the input line under it, as one box, in screen pixels with
     * (0, 0) at the bottom left. It keeps left of {@code right} and above {@code foot}, where the HUD's bottom row ends.
     * Expects both renderers set to a screen projection, neither begun.
     */
    public void draw(SpriteBatch batch, ShapeRenderer shapes, BitmapFont font, float right, float foot) {
        this.foot = foot;
        long now = TimeUtils.millis();
        float lineHeight = font.getLineHeight();
        float textWidth = Math.clamp(right - LEFT - PADDING, 200, MAX_WIDTH);
        float inputHeight = lineHeight + PADDING;

        // Newest first, long messages wrapped, until the rows run out.
        List<Message> shown = new ArrayList<>();
        List<GlyphLayout> texts = new ArrayList<>();
        int maxRows = open ? SHOWN_OPEN : SHOWN_CLOSED;
        int rows = 0;
        var it = log.descendingIterator();
        while (it.hasNext()) {
            Message m = it.next();
            if (!open && now - m.time() > FADE_AFTER_MS + FADE_MS) {
                break;
            }
            scratch.set(m.color());
            scratch.a = open ? 1f : fade(m, now);
            GlyphLayout text = new GlyphLayout(font, m.text(), scratch, textWidth, Align.left, true);
            if (rows > 0 && rows + rowsOf(text, font) > maxRows) {
                break;
            }
            rows += rowsOf(text, font);
            shown.add(m);
            texts.add(text);
        }
        if (shown.isEmpty() && !open) {
            return;
        }

        // SpriteBatch turns blending off when it ends, which would make the box solid black.
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        float boxLeft = LEFT - PADDING;
        float boxWidth = textWidth + 2 * PADDING;
        float logBottom = foot + inputHeight;
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        if (open) {
            shapes.setColor(0f, 0f, 0f, 0.75f);
            shapes.rect(boxLeft, foot, boxWidth, inputHeight);
        }
        if (!shown.isEmpty()) {
            shapes.setColor(0f, 0f, 0f, open ? 0.5f : 0.3f * fade(shown.getFirst(), now));
            shapes.rect(boxLeft, logBottom, boxWidth, rows * lineHeight + PADDING);
        }
        shapes.end();

        batch.begin();
        float y = logBottom;
        for (GlyphLayout text : texts) {
            y += rowsOf(text, font) * lineHeight;
            font.draw(batch, text, LEFT, y);
        }
        batch.end();
        if (open) {
            drawLine(batch, shapes, font, textWidth, now);
        }
    }

    /** The line being typed, the rest of the marked suggestion dimly after it, and the list above. */
    private void drawLine(SpriteBatch batch, ShapeRenderer shapes, BitmapFont font, float textWidth, long now) {
        float lineHeight = font.getLineHeight();
        float caretWidth = new GlyphLayout(font, "_").width;
        // The end of a line too long for the box is what's being typed, so keep that in view.
        // Measured with the caret, because a layout leaves out spaces at its end.
        String visible = line.toString();
        float width = new GlyphLayout(font, visible + "_").width;
        while (width > textWidth && !visible.isEmpty()) {
            visible = visible.substring(1);
            width = new GlyphLayout(font, visible + "_").width;
        }
        float caretX = LEFT + width - caretWidth;

        List<Commands.Suggestion> options = suggestions.options();
        String typed = suggestions.typed();
        String rest = "";
        if (!options.isEmpty()) {
            String option = options.get(marked).text();
            if (option.regionMatches(true, 0, typed, 0, typed.length())) {
                rest = option.substring(typed.length());
            }
        }
        batch.begin();
        font.setColor(DIM);
        font.draw(batch, rest, caretX, foot + lineHeight);
        font.setColor(Color.WHITE);
        font.draw(batch, visible, LEFT, foot + lineHeight);
        if ((now / 500) % 2 == 0) {
            font.draw(batch, "_", caretX, foot + lineHeight);
        }
        batch.end();

        // The list: a window of the options that keeps the marked one in it, then the hint.
        int count = Math.min(options.size(), SHOWN_SUGGESTIONS);
        int first = Math.clamp(marked - SHOWN_SUGGESTIONS / 2, 0, options.size() - count);
        String hint = suggestions.hint();
        if (options.size() > count) {
            String place = (marked + 1) + " of " + options.size();
            hint = hint.isEmpty() ? place : place + "   " + hint;
        }
        int rows = count + (hint.isEmpty() ? 0 : 1);
        if (rows == 0) {
            return;
        }
        float nameWidth = 0;
        for (Commands.Suggestion option : options) {
            nameWidth = Math.max(nameWidth, new GlyphLayout(font, option.text()).width);
        }
        float detailWidth = Math.max(0, textWidth - nameWidth - DETAIL_GAP);
        GlyphLayout hintText = clipped(font, hint, DIM, textWidth);
        float listWidth = hintText.width;
        List<GlyphLayout> details = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            GlyphLayout detail = clipped(font, options.get(first + i).detail(), DIM, detailWidth);
            details.add(detail);
            listWidth = Math.max(listWidth, nameWidth + (detail.width > 0 ? DETAIL_GAP + detail.width : 0));
        }
        // Under the word it completes, unless that would run out of the box.
        float wordX = caretX - new GlyphLayout(font, typed + "_").width + caretWidth;
        float x = Math.max(LEFT, Math.min(wordX, LEFT + textWidth - listWidth));
        float bottom = foot + lineHeight + PADDING;

        Gdx.gl.glEnable(GL20.GL_BLEND);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.07f, 0.08f, 0.1f, 1f); // solid: it covers the log
        shapes.rect(x - PADDING, bottom, listWidth + 2 * PADDING, rows * lineHeight + PADDING);
        if (count > 0) {
            shapes.setColor(0.2f, 0.23f, 0.3f, 1f);
            shapes.rect(x - PADDING, bottom + (rows - 1 - (marked - first)) * lineHeight + PADDING / 2,
                    listWidth + 2 * PADDING, lineHeight);
        }
        shapes.end();

        batch.begin();
        float y = bottom + rows * lineHeight;
        for (int i = 0; i < count; i++) {
            font.setColor(first + i == marked ? MARKED : Color.WHITE);
            font.draw(batch, options.get(first + i).text(), x, y);
            font.draw(batch, details.get(i), x + nameWidth + DETAIL_GAP, y);
            y -= lineHeight;
        }
        font.draw(batch, hintText, x, y);
        font.setColor(Color.WHITE);
        batch.end();
    }

    /** One row of text, cut short with "..." where it would pass {@code width}. */
    private static GlyphLayout clipped(BitmapFont font, String text, Color color, float width) {
        return new GlyphLayout(font, text, 0, text.length(), color, width, Align.left, false, "...");
    }

    private static int rowsOf(GlyphLayout text, BitmapFont font) {
        return 1 + Math.max(0, Math.round((text.height - font.getCapHeight()) / font.getLineHeight()));
    }

    private static float fade(Message m, long now) {
        long age = now - m.time();
        if (age <= FADE_AFTER_MS) {
            return 1f;
        }
        return Math.max(0f, 1f - (age - FADE_AFTER_MS) / (float) FADE_MS);
    }
}
