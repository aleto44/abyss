package com.example.abyss.render;

import com.badlogic.gdx.math.Frustum;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

/**
 * First-person camera. Matrices are camera-relative: the view has no translation, and
 * geometry is drawn at (its world position − camera position). That keeps vertex math
 * precise thousands of blocks down, where absolute float coordinates start to jitter.
 */
public final class Camera {

    public final Vector3 position = new Vector3();
    public final Vector3 direction = new Vector3(1, 0, 0);
    public final Vector3 up = new Vector3(0, 1, 0);
    public final Matrix4 projection = new Matrix4();
    public final Matrix4 view = new Matrix4();
    public final Matrix4 viewProjection = new Matrix4();
    public final Frustum frustum = new Frustum();

    public float yawDegrees;
    public float pitchDegrees;
    public float fovYDegrees = 75f;
    public float near = 0.05f;
    public float far = 1200f;
    public int viewportWidth = 1;
    public int viewportHeight = 1;

    private final Matrix4 inverse = new Matrix4();

    public void update() {
        float yaw = yawDegrees * MathUtils.degreesToRadians;
        float pitch = pitchDegrees * MathUtils.degreesToRadians;
        direction.set(
                MathUtils.cos(pitch) * MathUtils.cos(yaw),
                MathUtils.sin(pitch),
                MathUtils.cos(pitch) * MathUtils.sin(yaw)).nor();
        float aspect = viewportWidth / (float) Math.max(1, viewportHeight);
        projection.setToProjection(near, far, fovYDegrees, aspect);
        view.setToLookAt(direction, up);
        viewProjection.set(projection).mul(view);
        inverse.set(viewProjection).inv();
        frustum.update(inverse);
    }
}
