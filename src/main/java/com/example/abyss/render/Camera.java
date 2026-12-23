package com.example.abyss.render;

import com.badlogic.gdx.math.Frustum;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

/**
 * What the world is seen through. Matrices are camera-relative: the view has no translation, and
 * geometry is drawn at (its world position − camera position). That keeps vertex math
 * precise thousands of blocks down, where absolute float coordinates start to jitter.
 * <p>
 * With {@link #reversedZ} the drawing projection maps the near plane to depth 1 and infinity
 * to 0, which with a float depth buffer keeps depth precise from 5 cm to many kilometres
 * (see {@link SceneTarget}). The frustum for culling always comes from an ordinary projection
 * ending at {@link #far}.
 */
public final class Camera {

    public final Vector3 position = new Vector3();
    public final Vector3 direction = new Vector3(1, 0, 0);
    public final Vector3 up = new Vector3(0, 1, 0);
    public final Matrix4 projection = new Matrix4();
    public final Matrix4 view = new Matrix4();
    /** What geometry is drawn with: reversed infinite depth when {@link #reversedZ} is set. */
    public final Matrix4 viewProjection = new Matrix4();
    public final Frustum frustum = new Frustum();

    public float yawDegrees;
    public float pitchDegrees;
    /** How high the view is through the player's own eyes, in degrees. */
    public static final float FOV = 75f;
    public float fovYDegrees = FOV;
    public float near = 0.05f;
    public float far = 1200f;
    public boolean reversedZ;
    public int viewportWidth = 1;
    public int viewportHeight = 1;

    private final Matrix4 inverse = new Matrix4();
    private final Matrix4 cullViewProjection = new Matrix4();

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
        cullViewProjection.set(projection).mul(view);
        inverse.set(cullViewProjection).inv();
        frustum.update(inverse);
        if (reversedZ) {
            setReversedInfinite(projection, near, fovYDegrees, aspect);
            viewProjection.set(projection).mul(view);
        } else {
            viewProjection.set(cullViewProjection);
        }
    }

    /** Depth test that keeps the nearer surface for the current projection. */
    public int depthFunc() {
        return reversedZ ? GL_GEQUAL : GL_LEQUAL;
    }

    private static final int GL_LEQUAL = 0x0203;
    private static final int GL_GEQUAL = 0x0206;

    /** Depth = near / distance: 1 at the near plane, 0 at infinity (for 0..1 clip depth). */
    private static void setReversedInfinite(Matrix4 m, float near, float fovYDegrees, float aspect) {
        float f = 1f / (float) Math.tan(Math.toRadians(fovYDegrees) / 2.0);
        float[] v = m.val;
        java.util.Arrays.fill(v, 0f);
        v[Matrix4.M00] = f / aspect;
        v[Matrix4.M11] = f;
        v[Matrix4.M23] = near;
        v[Matrix4.M32] = -1f;
    }
}
