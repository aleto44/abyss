package com.example.abyss.render;

/** GLSL for chunk geometry. Vertex format is described in {@code ChunkMeshData}. */
final class WorldShaders {

    static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;

            uniform mat4 u_viewProj;
            uniform vec3 u_chunkOffset;
            uniform vec4 u_materials[32];

            out vec4 v_color;
            out float v_shade;
            out vec3 v_local;
            out vec3 v_normal;
            out float v_dist;

            const vec3 NORMALS[6] = vec3[](
                vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0),
                vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));
            const float FACE_SHADE[6] = float[](0.80, 0.80, 1.00, 0.55, 0.68, 0.68);

            void main() {
                int face = int(a_pos.w);
                vec3 rel = a_pos.xyz + u_chunkOffset;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_color = u_materials[int(a_data.x)];
                float ao = a_data.y / 3.0;
                v_shade = FACE_SHADE[face] * mix(0.40, 1.0, ao);
                v_normal = NORMALS[face];
                v_local = a_pos.xyz;
                v_dist = length(rel);
            }
            """;

    static final String FRAGMENT = """
            #version 330 core
            in vec4 v_color;
            in float v_shade;
            in vec3 v_local;
            in vec3 v_normal;
            in float v_dist;

            uniform vec3 u_chunkOrigin;
            uniform vec3 u_fogColor;
            uniform float u_fogStart;
            uniform float u_fogEnd;
            uniform float u_light;

            out vec4 fragColor;

            float hash(vec3 p) {
                p = fract(p * 0.3183099 + 0.1);
                p *= 17.0;
                return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
            }

            void main() {
                vec3 voxel = floor(v_local - v_normal * 0.5) + u_chunkOrigin;
                float grain = 0.92 + 0.16 * hash(voxel);
                vec3 color = v_color.rgb * grain * v_shade * u_light;
                float fog = smoothstep(u_fogStart, u_fogEnd, v_dist);
                fragColor = vec4(mix(color, u_fogColor, fog), v_color.a);
            }
            """;

    private WorldShaders() {
    }
}
