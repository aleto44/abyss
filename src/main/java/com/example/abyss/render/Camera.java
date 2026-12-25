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

    /** The sides of {@link #frustum}, for {@link #sees}: four a side, which way in is and how far off, and how far a cube of half size 1 reaches that way. */
    private final float[] sides = new float[6 * 4];
    private final float[] reaches = new float[6];
    /** Blocks a cube may be outside and still count as in view: more than rounding makes. */
    private static final float SLACK = 0.05f;
    /** Which of the sides of a {@link Frustum} is the one at {@link #far}. */
    private static final int FAR_SIDE = 1;

    /** How far up or down it can be tilted: straight up or down has no left and right, and there would be no view at all. */
    private static final float STEEPEST = 89.9f;

    private final Matrix4 inverse = new Matrix4();
    private final Matrix4 cullViewProjection = new Matrix4();

    public void update() {
        pitchDegrees = MathUtils.clamp(pitchDegrees, -STEEPEST, STEEPEST); // who looks at their feet may be jolted, sway or roll besides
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
        for (int i = 0; i < 6; i++) {
            Vector3 in = frustum.planes[i].normal;
            sides[i * 4] = in.x;
            sides[i * 4 + 1] = in.y;
            sides[i * 4 + 2] = in.z;
            sides[i * 4 + 3] = frustum.planes[i].d;
            reaches[i] = Math.abs(in.x) + Math.abs(in.y) + Math.abs(in.z);
        }
        if (reversedZ) {
            setReversedInfinite(projection, near, fovYDegrees, aspect);
            viewProjection.set(projection).mul(view);
        } else {
            viewProjection.set(cullViewProjection);
        }
    }

    /**
     * Whether any of a cube may be in view, centred there from the camera and {@code half} as big each way. As
     * {@code frustum.boundsInFrustum}, which tries all eight corners against each side, but by the one furthest in: thousands are asked about each frame.
     */
    public boolean sees(float x, float y, float z, float half) {
        float[] s = sides;
        for (int i = 0; i < 6; i++) {
            int o = i * 4;
            if (s[o] * x + s[o + 1] * y + s[o + 2] * z + s[o + 3] + reaches[i] * half < -SLACK) {
                return false;
            }
        }
        return true;
    }

    /** The same for a box, half as big each way as given, however far off it is. */
    public boolean seesFar(float x, float y, float z, float halfX, float halfY, float halfZ) {
        float[] s = sides;
        for (int i = 0; i < 6; i++) {
            int o = i * 4;
            float reach = Math.abs(s[o]) * halfX + Math.abs(s[o + 1]) * halfY + Math.abs(s[o + 2]) * halfZ;
            if (i != FAR_SIDE && s[o] * x + s[o + 1] * y + s[o + 2] * z + s[o + 3] + reach < -SLACK) {
                return false;
            }
        }
        return true;
    }

    /** Whether any of a ball there, however far off, may be in view, or any of its shadow, which goes on without end from it away from a light in that direction. */
    public boolean seesShadowed(float x, float y, float z, float reach, float[] light) {
        float[] s = sides;
        for (int i = 0; i < 6; i++) {
            int o = i * 4;
            boolean leadsIn = s[o] * light[0] + s[o + 1] * light[1] + s[o + 2] * light[2] < 0f;
            if (i != FAR_SIDE && !leadsIn && s[o] * x + s[o + 1] * y + s[o + 2] * z + s[o + 3] < -reach) {
                return false;
            }
        }
        return true;
    }

    /** Whether any of an endless level surface may be in view, that many blocks above the camera or, below 0, under it. */
    public boolean seesLevel(float above) {
        float high = (float) Math.tan(Math.toRadians(fovYDegrees) / 2.0);
        float wide = high * viewportWidth / Math.max(1, viewportHeight);
        // How far up or down the corners of the view look, beside its middle.
        float corners = Math.abs(view.val[Matrix4.M11]) * high + Math.abs(view.val[Matrix4.M01]) * wide + 0.01f;
        return above > 0f ? direction.y + corners > 0f : direction.y - corners < 0f;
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
