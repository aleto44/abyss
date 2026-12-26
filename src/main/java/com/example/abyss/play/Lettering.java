package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * The letters written on the screen: as big as the window and the settings ask for, and made at just that size, so they are sharp at any.
 * Main thread only.
 */
final class Lettering {

    static {
        System.setProperty("java.awt.headless", "true"); // pictures only, no windows
    }

    /** How big letters are when all is as usual, in heights of the screen: what is written on it, and what people say. */
    static final float UI = 0.02f, TALK = 0.024f;
    static final Font FACE = BookPainter.first(Font.SANS_SERIF, "Arial", "Liberation Sans", "Helvetica");
    /** Smaller ones can't be read. */
    private static final int LEAST = 11;
    /** So many sizes are kept; there are more only while a window is being drawn larger. */
    private static final int KEPT = 8;
    private static final int ACROSS = 16;
    private static final String MORE = "\u2010\u2011\u2013\u2014\u2018\u2019\u201c\u201d\u2022\u2026\u00d7";

    private final Map<Integer, BitmapFont> made = new HashMap<>();

    /** Letters of a share of the screen's height; in a narrow window they go by its width. */
    static float pixels(double share, int width, int height) {
        return (float) (share * Math.min(height, width * 9 / 16.0));
    }

    /** Letters so many pixels big. */
    BitmapFont at(float pixels) {
        return made.computeIfAbsent(Math.max(LEAST, Math.round(pixels)), Lettering::make);
    }

    /** Call it while nothing is being drawn. */
    void tidy() {
        if (made.size() > KEPT) {
            dispose();
        }
    }

    void dispose() {
        made.values().forEach(BitmapFont::dispose);
        made.clear();
    }

    private static BitmapFont make(int size) {
        StringBuilder all = new StringBuilder();
        for (char c = 32; c < 256; c++) {
            if (c < 127 || c > 159) {
                all.append(c);
            }
        }
        for (char c : MORE.toCharArray()) {
            if (all.indexOf(String.valueOf(c)) < 0) {
                all.append(c);
            }
        }
        Font face = FACE.deriveFont((float) size);
        FontRenderContext context = new FontRenderContext(null, true, false);
        var line = face.getLineMetrics("Mg", context);
        int base = (int) Math.ceil(line.getAscent()) + 2; // of a line, from its top down
        int cell = (int) Math.ceil(face.getMaxCharBounds(context).getHeight()) + size;
        BufferedImage image = new BufferedImage(cell * ACROSS, cell * ((all.length() + ACROSS - 1) / ACROSS), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(face);
        g.setColor(Color.WHITE);

        BitmapFont.BitmapFontData data = new BitmapFont.BitmapFontData();
        for (int i = 0; i < all.length(); i++) {
            char c = all.charAt(i);
            GlyphVector v = face.createGlyphVector(context, String.valueOf(c));
            Rectangle2D b = v.getVisualBounds();
            BitmapFont.Glyph glyph = new BitmapFont.Glyph();
            glyph.id = c;
            glyph.xadvance = (int) Math.round(v.getGlyphMetrics(0).getAdvance());
            if (!b.isEmpty()) {
                int left = (int) Math.floor(b.getX()) - 1;
                int top = (int) Math.floor(b.getY()) - 1;
                glyph.srcX = i % ACROSS * cell + 1;
                glyph.srcY = i / ACROSS * cell + 1;
                glyph.width = Math.min(cell - 2, (int) Math.ceil(b.getMaxX()) + 1 - left);
                glyph.height = Math.min(cell - 2, (int) Math.ceil(b.getMaxY()) + 1 - top);
                glyph.xoffset = left;
                glyph.yoffset = -(glyph.height + base + top);
                g.drawString(String.valueOf(c), glyph.srcX - left, glyph.srcY - top);
            }
            data.setGlyph(c, glyph);
        }
        g.dispose();
        data.capHeight = Math.round(-face.createGlyphVector(context, "M").getVisualBounds().getY());
        data.xHeight = Math.round(-face.createGlyphVector(context, "x").getVisualBounds().getY());
        data.spaceXadvance = data.getGlyph(' ').xadvance;
        data.lineHeight = Math.round(line.getHeight());
        data.down = -data.lineHeight;
        data.ascent = base - data.capHeight;
        data.descent = -line.getDescent();

        Pixmap pixels = new Pixmap(image.getWidth(), image.getHeight(), Pixmap.Format.RGBA8888);
        pixels.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                pixels.drawPixel(x, y, 0xffffff00 | image.getRGB(x, y) >>> 24);
            }
        }
        Texture texture = new Texture(pixels);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pixels.dispose();
        BitmapFont font = new BitmapFont(data, new TextureRegion(texture), true);
        font.setOwnsTexture(true);
        return font;
    }
}
