package com.example.abyss.core;

import com.example.abyss.model.Models;
import com.example.abyss.render.ModelRenderer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PlayerFigureTest {

    private static List<ModelRenderer.Instance> posed(float yaw, float phase, float amount) {
        PlayerFigure figure = new PlayerFigure();
        figure.pose(10, 20, 30, yaw, phase, amount);
        List<ModelRenderer.Instance> models = new ArrayList<>();
        figure.show(models);
        return models;
    }

    @Test
    void isThePlayersHeight() {
        ModelRenderer.Instance body = posed(0, 0, 0).get(0);
        double top = body.y + (body.model.sizeY - body.pivotY) * body.scale;
        assertEquals(20 + 1.8, top, 1e-4);
        assertEquals(20 + Models.DELVER_HIP * Models.DELVER_CUBE, body.y, 1e-4);
    }

    @Test
    void legsAndArmsHangFromHipsAndShouldersEitherSide() {
        // Facing +x: its right is +z.
        List<ModelRenderer.Instance> parts = posed(0, 0, 0);
        ModelRenderer.Instance leftLeg = parts.get(1);
        ModelRenderer.Instance rightLeg = parts.get(2);
        ModelRenderer.Instance leftArm = parts.get(3);
        assertTrue(leftLeg.z < 30 && rightLeg.z > 30);
        assertEquals(10, leftLeg.x, 1e-6);
        assertEquals(20 + Models.DELVER_HIP * Models.DELVER_CUBE, leftLeg.y, 1e-4);
        assertEquals(20 + Models.DELVER_SHOULDER * Models.DELVER_CUBE, leftArm.y, 1e-4);
        assertEquals(leftLeg.model.sizeY, leftLeg.pivotY, 1e-6, "hangs from its top");
        // The feet are on the ground: the leg reaches down from the hip by its length.
        assertEquals(20, leftLeg.y - leftLeg.model.sizeY * leftLeg.scale, 1e-4);
    }

    @Test
    void turnsWithTheYaw() {
        // Facing +z: its right is -x.
        List<ModelRenderer.Instance> parts = posed(90, 0, 0);
        assertTrue(parts.get(1).x > 10 && parts.get(2).x < 10);
        for (ModelRenderer.Instance part : parts) {
            assertEquals(90, part.yaw, 1e-6);
        }
    }

    @Test
    void swingsLimbsAgainstEachOtherOnlyWhenStriding() {
        for (ModelRenderer.Instance part : posed(0, 1.2f, 0)) {
            assertEquals(0, part.tilt, 1e-6, "standing still");
        }
        List<ModelRenderer.Instance> parts = posed(0, (float) Math.PI / 2, 1);
        assertEquals(PlayerFigure.LEG_SWING, parts.get(1).tilt, 1e-4);
        assertEquals(-PlayerFigure.LEG_SWING, parts.get(2).tilt, 1e-4);
        assertTrue(parts.get(3).tilt < 0, "the left arm swings with the right leg");
        assertEquals(0, parts.get(0).tilt, 1e-6, "the body stays upright");
    }

    @Test
    void showAndHideAreRepeatable() {
        PlayerFigure figure = new PlayerFigure();
        List<ModelRenderer.Instance> models = new ArrayList<>();
        figure.show(models);
        figure.show(models);
        assertEquals(5, models.size());
        figure.hide(models);
        assertTrue(models.isEmpty());
    }
}
