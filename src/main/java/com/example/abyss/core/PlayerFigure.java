package com.example.abyss.core;

import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.model.FineModel;
import com.example.abyss.model.Models;
import com.example.abyss.render.ModelRenderer;

import java.util.List;

/**
 * The player's stand-in: a delver built from models ({@link Models#delverBody} and its legs and
 * arms), drawn with the world's light and shadows like any other model. {@link #pose} stands it
 * at the player's feet facing their yaw, and swings the legs and arms about the hips and
 * shoulders with their stride ({@link com.example.abyss.entity.Player#stridePhase}). Shown in
 * third person and in captured views that call for a figure.
 */
final class PlayerFigure {

    /** Largest swing of the legs at walking speed, in degrees; the arms swing a little less. */
    static final float LEG_SWING = 32f;
    static final float ARM_SWING = 26f;

    private final ModelRenderer.Instance body = part(Models.delverBody());
    private final ModelRenderer.Instance leftLeg = part(Models.delverLeg());
    private final ModelRenderer.Instance rightLeg = part(Models.delverLeg());
    private final ModelRenderer.Instance leftArm = part(Models.delverArm());
    private final ModelRenderer.Instance rightArm = part(Models.delverArm());
    private final List<ModelRenderer.Instance> parts = List.of(body, leftLeg, rightLeg, leftArm, rightArm);

    /** A part hanging from its top (the body stands on its bottom), drawn at the delver's size. */
    private static ModelRenderer.Instance part(FineModel model) {
        ModelRenderer.Instance in = new ModelRenderer.Instance(model, 0, 0, 0, 0);
        in.scale = Models.DELVER_CUBE;
        if (model != Models.delverBody()) {
            in.pivotY = model.sizeY;
        }
        return in;
    }

    /**
     * Stands the figure with its feet at (x, y, z), facing {@code yawDegrees}, mid-stride at
     * {@code phase} radians with the stride showing {@code amount} (0 standing still).
     */
    void pose(double x, double y, double z, float yawDegrees, float phase, float amount) {
        float swing = MathUtils.sin(phase) * Math.min(amount, 1.5f);
        place(body, x, y, z, yawDegrees, 0, Models.DELVER_HIP, 0, 0f);
        place(leftLeg, x, y, z, yawDegrees, 0, Models.DELVER_HIP, -Models.DELVER_LEG_SIDE, swing * LEG_SWING);
        place(rightLeg, x, y, z, yawDegrees, 0, Models.DELVER_HIP, Models.DELVER_LEG_SIDE, -swing * LEG_SWING);
        // Each arm swings with the opposite leg.
        place(leftArm, x, y, z, yawDegrees, 0, Models.DELVER_SHOULDER, -Models.DELVER_ARM_SIDE, -swing * ARM_SWING);
        place(rightArm, x, y, z, yawDegrees, 0, Models.DELVER_SHOULDER, Models.DELVER_ARM_SIDE, swing * ARM_SWING);
    }

    /**
     * Puts a part's pivot at the joint (forward, up, side) cubes from the feet in the figure's own
     * frame (+x forward, +z to its right), turned with the figure, and tilts it there.
     */
    private static void place(ModelRenderer.Instance part, double x, double y, double z, float yawDegrees,
                              int forward, int up, int side, float tilt) {
        float yaw = yawDegrees * MathUtils.degreesToRadians;
        float c = MathUtils.cos(yaw);
        float s = MathUtils.sin(yaw);
        float f = forward * Models.DELVER_CUBE;
        float r = side * Models.DELVER_CUBE;
        part.x = x + c * f - s * r;
        part.y = y + up * Models.DELVER_CUBE;
        part.z = z + s * f + c * r;
        part.yaw = yawDegrees;
        part.tilt = tilt;
    }

    /** Adds the figure's parts to the models drawn, unless they are there already. */
    void show(List<ModelRenderer.Instance> models) {
        if (!models.contains(body)) {
            models.addAll(parts);
        }
    }

    /** Takes the figure's parts out of the models drawn. */
    void hide(List<ModelRenderer.Instance> models) {
        models.removeAll(parts);
    }
}
