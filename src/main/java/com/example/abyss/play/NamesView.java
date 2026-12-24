package com.example.abyss.play;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.life.Life;
import com.example.abyss.life.Sculpt;
import com.example.abyss.render.Sheets;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan;

import java.util.List;
import java.util.Locale;

/**
 * The names on the Wall of Names that weren't there when the world began: those of the player's own dead ({@link Fate#gone}). For each the stone is dressed smooth and the name cut into it, so
 * that the new ones stand paler among the old. Only reads; main thread only.
 */
final class NamesView {

    private static final double SEEN = 48;
    /** The picture, in pixels, so many to a block; and how the names stand in it. */
    private static final int WIDE = 256, HIGH = 80, COLUMN = 64, ROW = 16;
    private static final double PIXEL = 1 / 26.0;
    /** Its lower edge over the ground before the wall, in blocks. */
    private static final double LOW = 0.62;
    private static final int[] DRESSED = {0xb4a78a, 0xaca083, 0xbbae92, 0xb1a386}, CUT = {0x3a332a, 0x443c31, 0x2f2922};
    private static final int LIT = 0xdccfb0, DEEP = 0x1d1914;
    /** Which column and which row is filled first: what is at eye height in the middle, then what is round it. */
    private static final int[] COLUMNS = {1, 2, 0, 3}, ROWS = {2, 1, 3, 0, 4};

    /** Letters as somebody cuts them who has a chisel and does this often: no curves. Seven rows of five, the uppermost first. */
    private static final String[] LETTERS = {
            "01110100011000111111100011000110001", "11110100011000111110100011000111110", "01111100001000010000100001000001111", "11110100011000110001100011000111110",
            "11111100001000011110100001000011111", "11111100001000011110100001000010000", "01111100001000010011100011000101111", "10001100011000111111100011000110001",
            "11111001000010000100001000010011111", "00111000010000100001000011000101110", "10001100101010011000101001001010001", "10000100001000010000100001000011111",
            "10001110111010110101100011000110001", "10001110011010110011100011000110001", "01110100011000110001100011000101110", "11110100011000111110100001000010000",
            "01110100011000110001101011001001101", "11110100011000111110101001001010001", "01111100001000001110000010000111110", "11111001000010000100001000010000100",
            "10001100011000110001100011000101110", "10001100011000110001100010101000100", "10001100011000110101101011101110001", "10001100010101000100010101000110001",
            "10001100010101000100001000010000100", "11111000010001000100010001000011111"};

    private final Play play;
    private Texture cut;
    private int names;

    NamesView(Play play) {
        this.play = play;
    }

    void dispose() {
        if (cut != null) {
            cut.dispose();
            cut = null;
        }
    }

    void show(Sheets sheets, Vector3 camera) {
        List<Fate.Gone> gone = play.fate.gone();
        if (play.town == null || gone.isEmpty()) {
            return;
        }
        for (Building b : play.town.map.all(TownPlan.Kind.WALL_OF_NAMES)) {
            double[] m = b.at(b.front() / 2.0, b.deep() - 10 - 0.06);
            if (Math.hypot(m[0] - camera.x, m[1] - camera.z) > SEEN || Math.abs(b.y() - camera.y) > SEEN) {
                continue;
            }
            if (cut == null || names != gone.size()) {
                dispose();
                names = gone.size();
                Pixmap p = paint(gone);
                cut = Sheets.texture(p);
                cut.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Nearest);
                p.dispose();
            }
            double yaw = b.facing(0, -1);
            float nx = (float) Math.cos(yaw);
            float nz = (float) Math.sin(yaw);
            // To the right of whoever stands before it.
            float rx = nz;
            float rz = -nx;
            float x = (float) (m[0] - camera.x);
            float z = (float) (m[1] - camera.z);
            float low = (float) (b.y() + LOW - camera.y);
            float top = low + (float) (HIGH * PIXEL);
            float w = (float) (WIDE * PIXEL / 2);
            sheets.light(0, 1.1f, Life.open(play.world, m[0], b.y() + 1.6, m[1]));
            sheets.sheet(cut);
            for (int k : new int[]{0, 1, 3, 0, 3, 2}) {
                float s = k % 2 == 0 ? -w : w;
                sheets.corner(x + rx * s, k < 2 ? top : low, z + rz * s, nx, 0, nz, k % 2, k / 2, 1, 1, 1, 1);
            }
        }
    }

    /** All of them, as long as there is room; when there is none, new ones are cut over the oldest. */
    static Pixmap paint(List<Fate.Gone> gone) {
        Pixmap p = new Pixmap(WIDE, HIGH, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        int columns = WIDE / COLUMN;
        int room = columns * (HIGH / ROW);
        int from = Math.max(0, gone.size() - room);
        for (int i = from; i < gone.size(); i++) {
            int at = i % room;
            String name = gone.get(i).name.toUpperCase(Locale.ROOT);
            // No two are cut on quite the same line.
            int wide = name.length() * 6 - 1;
            int x = COLUMNS[at % columns] * COLUMN + Math.max(3, (COLUMN - wide) / 2 + (int) (Sculpt.hash(i, 4, 1) * 7) - 3);
            int y = ROWS[at / columns] * ROW + 4 + (int) (Sculpt.hash(i, 9, 6) * 3);
            for (int px = x - 3; px < x + wide + 3; px++) {
                int up = (int) (Sculpt.noise(px * 0.21f, i * 5, 1) * 2.4f);
                int down = (int) (Sculpt.noise(px * 0.17f, i * 5, 7) * 2.4f);
                for (int py = y - 1 - up; py < y + 8 + down; py++) {
                    boolean end = px == x - 3 || px == x + wide + 2;
                    if (py < 0 || py >= HIGH || end && Sculpt.hash(px, py, i) < 0.5f) {
                        continue;
                    }
                    p.drawPixel(px, py, DRESSED[(int) (Sculpt.hash(px / 2, py, i) * 3.99f)] << 8 | 0xff);
                }
            }
            for (char c : name.toCharArray()) {
                if (c >= 'A' && c <= 'Z') {
                    letter(p, LETTERS[c - 'A'], x, y + (Sculpt.hash(x, y, 2) > 0.8f ? 1 : 0), i);
                }
                x += 6;
            }
        }
        return p;
    }

    private static void letter(Pixmap p, String l, int x, int y, int salt) {
        for (int i = 0; i < 35; i++) {
            if (l.charAt(i) == '0') {
                continue;
            }
            int px = x + i % 5;
            int py = y + i / 5;
            boolean over = i >= 5 && l.charAt(i - 5) == '1';
            // Cut in, its upper edge is in the dark, and its lower one catches the light.
            int c = over ? CUT[(int) (Sculpt.hash(px, py, salt) * 2.99f)] : DEEP;
            p.drawPixel(px, py, c << 8 | 0xff);
            boolean under = i < 30 && l.charAt(i + 5) == '1';
            if (!under) {
                p.drawPixel(px, py + 1, LIT << 8 | 0xff);
            }
        }
    }
}
