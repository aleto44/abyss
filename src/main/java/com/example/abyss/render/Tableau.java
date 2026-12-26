package com.example.abyss.render;

import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;
import com.example.abyss.world.World;

import static org.lwjgl.opengl.GL33.*;

/**
 * Draws a {@link Stage} and paper ({@link Sheets}) by themselves, with no world round them, as they would look in it: for the shelf of books the game
 * begins with. There are no shadows; the light is that of the {@link Atmosphere}'s lamps, and as much of the day's as it says.
 */
public final class Tableau {

    private final int indexBuffer = WorldRenderer.createQuadIndexBuffer();
    private final Movers movers = new Movers(indexBuffer);
    private final LifeRenderer life = new LifeRenderer(movers);
    private final SheetRenderer paper = new SheetRenderer();
    private final SceneTarget target = new SceneTarget();
    /** Nothing stands in their way: there are no blocks here. */
    private final LampTextures lamps = new LampTextures(new Lights(new World(), null, null), false);

    /** @param air what it is drawn in from now on: its lamps are this one's, and whoever sets the stage lights them */
    public Tableau(Atmosphere air) {
        air.lamps = lamps;
    }

    /** Whether the edges of shapes are smoothed, and whether what is bright glows. */
    public void smooth(boolean edges, boolean glow) {
        target.setSmooth(edges);
        target.setBloom(glow);
    }

    /** Whether depth is reversed; the camera must match. */
    public boolean isReversedZ() {
        return target.isReversedZ();
    }

    /** Draws it all into the window, so many pixels wide and high, over the air's colour. */
    public void draw(Stage stage, Sheets sheets, Camera camera, Atmosphere air, float time, int width, int height) {
        lamps.update(camera.position.x, camera.position.y, camera.position.z);
        movers.clear();
        life.gather(stage);
        life.show(stage, camera);
        movers.send();
        target.begin(width, height, air.fogColor.r, air.fogColor.g, air.fogColor.b);
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(camera.depthFunc());
        glDepthMask(true);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);
        glFrontFace(GL_CCW);
        glDisable(GL_BLEND);
        life.draw(stage, camera, air, time, null, false);
        paper.draw(sheets, camera, air, time, null, false);
        glDepthMask(true);
        glDisable(GL_BLEND);
        glDisable(GL_CULL_FACE);
        glBindVertexArray(0);
        glUseProgram(0);
        target.end(air);
    }

    public void dispose() {
        life.dispose();
        paper.dispose();
        movers.dispose();
        target.dispose();
        lamps.dispose();
        glDeleteBuffers(indexBuffer);
    }
}
