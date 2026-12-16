package com.example.abyss.debug;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.example.abyss.engine.profile.FrameProfiler;

import java.util.List;

/** Draws the F3 text panel and a frame-time graph (green under 16.7 ms, red over 33 ms). */
public final class DebugOverlay {

    private static final float LINE_HEIGHT = 17f;
    private static final float GRAPH_HEIGHT_PER_MS = 3f;

    private final SpriteBatch batch;
    private final BitmapFont font;
    private final ShapeRenderer shapes;
    private final Matrix4 screen = new Matrix4();

    public DebugOverlay(SpriteBatch batch, BitmapFont font, ShapeRenderer shapes) {
        this.batch = batch;
        this.font = font;
        this.shapes = shapes;
    }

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
        drawGraph(profiler);
        shapes.end();

        batch.setProjectionMatrix(screen);
        batch.begin();
        float y = height - 10;
        for (String line : lines) {
            font.draw(batch, line, 10, y);
            y -= LINE_HEIGHT;
        }
        font.draw(batch, "frame time (ms): 16.7 / 33.3 lines", 10, 12 + 100 * GRAPH_HEIGHT_PER_MS / 3f + 14);
        batch.end();
    }

    private void drawGraph(FrameProfiler profiler) {
        float baseX = 10;
        float baseY = 10;
        float barWidth = 2;
        float graphWidth = FrameProfiler.HISTORY * barWidth;
        float graphHeight = 34 * GRAPH_HEIGHT_PER_MS;
        shapes.setColor(0f, 0f, 0f, 0.55f);
        shapes.rect(baseX - 4, baseY - 4, graphWidth + 8, graphHeight + 8);
        for (int i = 0; i < FrameProfiler.HISTORY; i++) {
            float ms = profiler.frameMsAt(i);
            Color color = ms > 33.4f ? Color.RED : (ms > 16.8f ? Color.ORANGE : Color.GREEN);
            shapes.setColor(color);
            float barHeight = Math.min(ms, 34f) * GRAPH_HEIGHT_PER_MS;
            shapes.rect(baseX + i * barWidth, baseY, barWidth - 0.5f, barHeight);
        }
        shapes.setColor(1f, 1f, 1f, 0.5f);
        shapes.rect(baseX, baseY + 16.7f * GRAPH_HEIGHT_PER_MS, graphWidth, 1);
        shapes.rect(baseX, baseY + 33.3f * GRAPH_HEIGHT_PER_MS, graphWidth, 1);
    }
}
