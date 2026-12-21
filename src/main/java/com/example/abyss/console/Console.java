package com.example.abyss.console;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.TimeUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The in-game chat: Enter (or /) opens a line at the bottom of the screen, Enter runs it, Esc
 * closes it. A line starting with "/" is a command ({@link Commands}); anything else is just
 * written to the log. Up and Down walk earlier lines, Tab completes.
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

    private static final Color INFO = new Color(0.92f, 0.92f, 0.92f, 1f);
    private static final Color ERROR = new Color(1f, 0.48f, 0.42f, 1f);
    private static final Color ECHO = new Color(0.62f, 0.78f, 1f, 1f);

    private record Message(String text, Color color, long time) {
    }

    private final Commands commands;
    private final Deque<Message> log = new ArrayDeque<>();
    private final List<String> history = new ArrayList<>();
    private final StringBuilder line = new StringBuilder();
    private int historyIndex;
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
        historyIndex = history.size();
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
            case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER -> submit();
            case Input.Keys.UP -> recall(-1);
            case Input.Keys.DOWN -> recall(1);
            case Input.Keys.TAB -> complete();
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
            }
        } else if (character >= 32 && character < 127 && line.length() < MAX_LINE) {
            line.append(character);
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

    private void recall(int step) {
        if (history.isEmpty()) {
            return;
        }
        historyIndex = Math.clamp(historyIndex + step, 0, history.size());
        line.setLength(0);
        if (historyIndex < history.size()) {
            line.append(history.get(historyIndex));
        }
    }

    private void complete() {
        Commands.Completion c = commands.complete(line.toString());
        line.setLength(0);
        line.append(c.line());
        if (!c.options().isEmpty()) {
            info(String.join("  ", c.options()));
        }
    }

    /**
     * Draws the log and, when open, the input line, in screen pixels with (0, 0) at the bottom
     * left. Expects blending on and both renderers set to a screen projection, neither begun.
     */
    public void draw(SpriteBatch batch, ShapeRenderer shapes, BitmapFont font, int width) {
        long now = TimeUtils.millis();
        float lineHeight = font.getLineHeight();
        float left = 10;
        float inputBottom = 8;
        float logBottom = inputBottom + lineHeight + 40;

        List<Message> shown = new ArrayList<>();
        int max = open ? SHOWN_OPEN : SHOWN_CLOSED;
        var it = log.descendingIterator();
        while (it.hasNext() && shown.size() < max) {
            Message m = it.next();
            if (!open && now - m.time() > FADE_AFTER_MS + FADE_MS) {
                break;
            }
            shown.add(m);
        }
        if (shown.isEmpty() && !open) {
            return;
        }

        float logWidth = Math.min(width - 2 * left, 760);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        if (open) {
            shapes.setColor(0f, 0f, 0f, 0.55f);
            shapes.rect(left - 4, inputBottom, logWidth + 8, lineHeight + 4);
        }
        if (!shown.isEmpty()) {
            float alpha = open ? 0.4f : 0.25f * fade(shown.getFirst(), now);
            shapes.setColor(0f, 0f, 0f, alpha);
            shapes.rect(left - 4, logBottom - 4, logWidth + 8, shown.size() * lineHeight + 6);
        }
        shapes.end();

        batch.begin();
        float y = logBottom + lineHeight;
        for (Message m : shown) {
            scratch.set(m.color());
            scratch.a = open ? 1f : fade(m, now);
            font.setColor(scratch);
            font.draw(batch, m.text(), left, y, logWidth, com.badlogic.gdx.utils.Align.left, false);
            y += lineHeight;
        }
        if (open) {
            boolean caret = (now / 500) % 2 == 0;
            font.setColor(Color.WHITE);
            font.draw(batch, line + (caret ? "_" : ""), left, inputBottom + lineHeight, logWidth,
                    com.badlogic.gdx.utils.Align.left, false);
        }
        font.setColor(Color.WHITE);
        batch.end();
    }

    private static float fade(Message m, long now) {
        long age = now - m.time();
        if (age <= FADE_AFTER_MS) {
            return 1f;
        }
        return Math.max(0f, 1f - (age - FADE_AFTER_MS) / (float) FADE_MS);
    }
}
