package com.example.abyss.debug;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFontCache;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.example.abyss.engine.profile.FrameProfiler;

import java.util.List;

/** Draws the F3 text panel and a frame-time graph at the bottom right (green under 16.7 ms, red over 33 ms). */
public final class DebugOverlay {

    private static final float LINE_HEIGHT = 17f;
    private static final float GRAPH_HEIGHT_PER_MS = 3f;
    private static final float GRAPH_BAR_WIDTH = 2f;
    private static final float GRAPH_WIDTH = FrameProfiler.HISTORY * GRAPH_BAR_WIDTH;
    /** Above the HUD's bottom row. */
    private static final float GRAPH_BOTTOM = 54f;

    private final SpriteBatch batch;
    private final BitmapFont font;
    private final ShapeRenderer shapes;
    private final Matrix4 screen = new Matrix4();
    /** The text laid out, and the lines and window that was for: they are the same for many frames, and laying them out is most of the work. */
    private final BitmapFontCache text;
    private List<String> textLines;
    private int textWidth;
    private int textHeight;

    public DebugOverlay(SpriteBatch batch, BitmapFont font, ShapeRenderer shapes) {
        this.batch = batch;
        this.font = font;
        this.shapes = shapes;
        text = new BitmapFontCache(font);
    }

    /** Where the graph starts from the left; the console, at the bottom left, stays short of it. */
    public static float graphLeft(int width) {
        return width - GRAPH_WIDTH - 14;
    }

    /** Draws these lines; when they are to be others, it takes another list. */
    public void render(List<String> lines, FrameProfiler profiler) {
        int width = Gdx.graphics.getWidth();
        int height = Gdx.graphics.getHeight();
        screen.setToOrtho2D(0, 0, width, height);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        float panelWidth = 0;
        for (String line : lines) {
            panelWidth = Math.max(panelWidth, line.length() * 7.2f);
        }
        float panelHeight = lines.size() * LINE_HEIGHT + 10;
        shapes.setProjectionMatrix(screen);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0f, 0f, 0f, 0.55f);
        shapes.rect(4, height - panelHeight - 4, panelWidth + 12, panelHeight);
        drawGraph(profiler, graphLeft(width) + 4);
        shapes.end();

        if (lines != textLines || width != textWidth || height != textHeight) {
            textLines = lines;
            textWidth = width;
            textHeight = height;
            text.clear();
            text.setColor(font.getColor());
            float y = height - 10;
            for (String line : lines) {
                text.addText(line, 10, y);
                y -= LINE_HEIGHT;
            }
            text.addText("frame time (ms): 16.7 / 33.3 lines", graphLeft(width) + 4,
                    GRAPH_BOTTOM + 34 * GRAPH_HEIGHT_PER_MS + 20);
        }
        batch.setProjectionMatrix(screen);
        batch.begin();
        text.draw(batch);
        batch.end();
    }

    private void drawGraph(FrameProfiler profiler, float baseX) {
        float baseY = GRAPH_BOTTOM;
        float graphHeight = 34 * GRAPH_HEIGHT_PER_MS;
        shapes.setColor(0f, 0f, 0f, 0.55f);
        shapes.rect(baseX - 4, baseY - 4, GRAPH_WIDTH + 8, graphHeight + 8);
        for (int i = 0; i < FrameProfiler.HISTORY; i++) {
            float ms = profiler.frameMsAt(i);
            Color color = ms > 33.4f ? Color.RED : (ms > 16.8f ? Color.ORANGE : Color.GREEN);
            shapes.setColor(color);
            float barHeight = Math.min(ms, 34f) * GRAPH_HEIGHT_PER_MS;
            shapes.rect(baseX + i * GRAPH_BAR_WIDTH, baseY, GRAPH_BAR_WIDTH - 0.5f, barHeight);
        }
        shapes.setColor(1f, 1f, 1f, 0.5f);
        shapes.rect(baseX, baseY + 16.7f * GRAPH_HEIGHT_PER_MS, GRAPH_WIDTH, 1);
        shapes.rect(baseX, baseY + 33.3f * GRAPH_HEIGHT_PER_MS, GRAPH_WIDTH, 1);
    }
}
