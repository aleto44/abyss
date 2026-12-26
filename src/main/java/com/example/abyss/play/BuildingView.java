package com.example.abyss.play;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ImmediateModeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.build.Cubes;
import com.example.abyss.build.Furnish;
import com.example.abyss.build.Work;
import com.example.abyss.item.Pouch;
import com.example.abyss.item.Stuff;
import com.example.abyss.settings.Keys;

/** Shows what somebody is about to build, standing there half to be seen through, and what is in their pouch. Only reads. */
final class BuildingView {

    /** Vertices one batch of the renderer holds, with some to spare. */
    private static final int ROOM = 4800;

    private final Play play;
    private final GlyphLayout layout = new GlyphLayout();

    BuildingView(Play play) {
        this.play = play;
    }

    /** What would be built, what they look at that is there, and where a beam begins: after the scene, against its depth. */
    void ghost(ShapeRenderer shapes, Vector3 camera, double seconds) {
        Building b = play.building;
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        float beat = 0.5f + 0.5f * (float) Math.sin(seconds * 4);
        if (b.ghost != null) {
            boolean good = b.not.isEmpty();
            cubes(shapes, b.ghost.cubes(), camera, good ? 0.62f : 1, good ? 0.95f : 0.35f, good ? 0.72f : 0.25f, 0.36f + 0.1f * beat, 0.004f);
        }
        if (b.open != null) {
            cubes(shapes, b.open, camera, 1, 0.35f, 0.25f, 0.16f + 0.08f * beat, 0.004f);
        }
        if (b.seen != null && b.from == null && b.ghost == null) {
            cubes(shapes, b.seen.cubes(), camera, 1, 0.95f, 0.8f, 0.1f + 0.08f * beat, 0.012f);
            for (Work w : b.falls) {
                cubes(shapes, w.cubes(), camera, 1, 0.4f, 0.2f, 0.14f + 0.1f * beat, 0.012f);
            }
        }
        for (double[] p : new double[][]{b.from, b.at}) {
            if (p != null) {
                float r = 0.07f + 0.02f * beat;
                shapes.setColor(1, 0.9f, 0.6f, 0.9f);
                shapes.box((float) (p[0] - camera.x) - r, (float) (p[1] - camera.y) - r, (float) (p[2] - camera.z) + r, 2 * r, 2 * r, 2 * r);
            }
        }
        shapes.end();
    }

    /** The faces of some cubes that can be seen, a little outside them. */
    private static void cubes(ShapeRenderer shapes, Cubes c, Vector3 camera, float r, float g, float b, float a, float out) {
        ImmediateModeRenderer to = shapes.getRenderer();
        int used = ROOM;
        for (int i = 0; i < c.size(); i++) {
            long k = c.at.get(i);
            int qx = Cubes.x(k);
            int qy = Cubes.y(k);
            int qz = Cubes.z(k);
            if (used + 36 > ROOM) {
                shapes.flush();
                used = 0;
            }
            float x = (float) (qx / 4.0 - camera.x);
            float y = (float) (qy / 4.0 - camera.y);
            float z = (float) (qz / 4.0 - camera.z);
            for (int s = 0; s < 6; s++) {
                int axis = s >> 1;
                int d = (s & 1) * 2 - 1;
                float near = axis == 0 ? x + 0.125f : axis == 1 ? y + 0.125f : z + 0.125f;
                if ((near + d * 0.125f) * d > 0 || c.has(Cubes.key(qx + (axis == 0 ? d : 0), qy + (axis == 1 ? d : 0), qz + (axis == 2 ? d : 0)))) {
                    continue; // it looks away, or another lies against it
                }
                float light = axis == 1 ? d > 0 ? 1 : 0.6f : axis == 0 ? 0.86f : 0.75f;
                face(to, x, y, z, axis, d, out, r * light, g * light, b * light, a);
                used += 6;
            }
        }
    }

    private static void face(ImmediateModeRenderer to, float x, float y, float z, int axis, int d, float out, float r, float g, float b, float a) {
        float s = 0.25f;
        for (int v = 0; v < 6; v++) {
            int corner = v < 3 ? v : v == 3 ? 0 : v - 2; // two triangles of a square
            float p = corner == 1 || corner == 2 ? s : 0;
            float q = corner > 1 ? s : 0;
            float f = d > 0 ? s + out : -out;
            to.color(r, g, b, a);
            if (axis == 0) {
                to.vertex(x + f, y + p, z + q);
            } else if (axis == 1) {
                to.vertex(x + p, y + f, z + q);
            } else {
                to.vertex(x + p, y + q, z + f);
            }
        }
    }

    /** What the wheel is at, what it takes, and what there is of it; {@code k} is how many times as big as letters of 15 pixels it is written. */
    void text(SpriteBatch batch, BitmapFont font, float k, int width, int height) {
        Building b = play.building;
        Work.Sort s = b.sort();
        StringBuilder what = new StringBuilder(Building.label(b.nr));
        if (s == null) {
            what.append("   ").append(Play.splint());
        }
        if (b.ghost != null) {
            for (Stuff t : Stuff.values()) {
                if (b.ghost.cost[t.ordinal()] > 0) {
                    what.append("   ").append(b.ghost.cost[t.ordinal()]).append(' ').append(t.label);
                }
            }
        }
        if (b.tints()) {
            what.append("   ").append(Furnish.COLOURS[b.colour]);
        }
        middle(batch, font, what.toString(), width, 72 * k, 1, 1, 1, 1);
        Pouch p = b.pouch();
        StringBuilder has = new StringBuilder("In your pouch:");
        for (Stuff t : Stuff.values()) {
            has.append("   ").append(t.label).append(' ').append(p.of(t));
        }
        middle(batch, font, has.toString(), width, 48 * k, 1, 0.92f, 0.75f, 0.85f);
        String right = s == null ? "right click: make one" : s == Work.Sort.BEAM || s.climbs() ? b.from == null ? "right click: from here" : "right click: to here   left click: let go" :
                s.opens() ? b.from == null ? "right click: a corner of it" : "right click: the other corner   left click: let go" : "right click: build it";
        middle(batch, font, "wheel: " + before(b) + " / " + after(b) + "   " + Keys.current().hint(right + (b.from == null && s != null ? "   left click: take down" : "") + (b.tints() ? "   R: another colour" : "") + "   Q: put the pouch away"), width, 26 * k, 1, 1, 1, 0.6f);
        if (!b.not.isEmpty()) {
            middle(batch, font, b.not, width, height / 2f - 24 * k, 1, 0.84f, 0.5f, 1);
        } else if (b.seen != null && b.from == null && b.ghost == null) {
            middle(batch, font, b.seen.name(), width, height / 2f - 24 * k, 1, 1, 1, 1);
            if (!b.falls.isEmpty()) {
                middle(batch, font, b.falls.size() == 1 ? "Something hangs from it, and would fall." : b.falls.size() + " things hang from it, and would fall.", width, height / 2f - 44 * k, 1, 0.6f, 0.45f, 1);
            }
        }
    }

    private static String before(Building b) {
        return Building.label(b.nr - 1).toLowerCase();
    }

    private static String after(Building b) {
        return Building.label(b.nr + 1).toLowerCase();
    }

    private void middle(SpriteBatch batch, BitmapFont font, String text, int width, float y, float r, float g, float b, float a) {
        layout.setText(font, text);
        if (layout.width > width - 20) { // too long for the screen
            font.getData().setScale((width - 20) / layout.width);
            layout.setText(font, text);
        }
        font.setColor(r, g, b, a);
        font.draw(batch, text, (width - layout.width) / 2, y);
        font.getData().setScale(1);
        font.setColor(1, 1, 1, 1);
    }
}
