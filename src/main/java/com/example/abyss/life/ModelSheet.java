package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Pictures of models without a window: what a {@link Stage} was filled with, drawn by the CPU in a second or two. For looking at a thing or an augment while its
 * shape is being made ({@code ./gradlew models -Ponly=...}); the game itself draws them with light and shadow.
 * <p>
 * Each word is one row: a kind of thing by itself ({@code THIN_EDGE}); a delver with what has grown into them ({@code +STING=1+SPINNERET=0.4}), seen from before,
 * the side and behind; with what they hold after an @ ({@code +STING=1@SWORD}), and then with what hangs on their hooks after a # ({@code @SWORD#COIL#GRAPNEL}); {@code eyes:} before either for their own arms as they see them. {@code fall:20}: how they
 * come down out of a fall of so many blocks and get up again, from the side; {@code glide:-40}: how they lie on a membrane, their nose so many degrees up. {@code cloth:GREATCOAT}: how what they wear lies when they squat, kneel, sit, cower, roll, walk
 * and climb a step, from before and behind; {@code cloth:} their own coat, and {@code cloth:washer} somebody of the town's.
 */
public final class ModelSheet {

    private static final int W = 420;
    private static final int H = 460;

    private ModelSheet() {
    }

    public static void main(String[] args) throws IOException {
        File out = new File(args[0]);
        List<BufferedImage> rows = new ArrayList<>();
        for (String word : Arrays.copyOfRange(args, 1, args.length)) {
            rows.add(row(word));
        }
        int wide = rows.stream().mapToInt(BufferedImage::getWidth).max().orElse(1);
        int high = rows.stream().mapToInt(BufferedImage::getHeight).sum();
        BufferedImage all = new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = all.createGraphics();
        int y = 0;
        for (BufferedImage r : rows) {
            g.drawImage(r, 0, y, null);
            y += r.getHeight();
        }
        g.dispose();
        out.getAbsoluteFile().getParentFile().mkdirs();
        ImageIO.write(all, "png", out);
        System.out.println(out.getAbsolutePath());
    }

    private static BufferedImage row(String word) {
        if (word.startsWith("fall:") || word.startsWith("glide:")) {
            return strip(word, moves(word.substring(word.indexOf(':') + 1), word.startsWith("fall:")));
        }
        if (word.startsWith("cloth:")) {
            return strip(word, bends(word.substring(6)));
        }
        boolean eyes = word.startsWith("eyes:");
        String what = eyes ? word.substring(5) : word;
        String[] hung = what.split("#");
        List<Item> hooks = Arrays.stream(hung).skip(1).map(k -> new Item(Kind.valueOf(k))).toList();
        String[] at = hung[0].split("@");
        Item hand = at.length > 1 ? new Item(Kind.valueOf(at[1])) : null;
        List<BufferedImage> views = new ArrayList<>();
        if (!eyes && !what.startsWith("+") && !what.startsWith("@")) {
            Things.Thing t = Things.of(Kind.valueOf(what));
            for (float yaw : new float[]{0.6f, 2.2f, 1.571f}) {
                Stage s = new Stage();
                Affine a = new Affine().stand(0, 0, 0, 0, Look.UNIT);
                float[] p = t.figure().pivot(0);
                a.move(p[0] - (t.x0() + t.x1()) / 2, p[1] - (t.y0() + t.y1()) / 2, p[2] - (t.z0() + t.z1()) / 2);
                s.add(t.figure(), t.figure().colours(), 0, new Affine[]{a}, 1, 0, 0, 0, 2);
                views.add(draw(s, yaw, 0.35f, 0, H * 0.42f / Math.max(0.05f, t.reach()), W, H));
            }
        } else {
            Map<Kind, Float> grown = new EnumMap<>(Kind.class);
            for (String one : at[0].split("\\+")) {
                if (!one.isEmpty()) {
                    String[] kv = one.split("=");
                    grown.put(Kind.valueOf(kv[0]), kv.length > 1 ? Float.parseFloat(kv[1]) : 1);
                }
            }
            Puppet p = new Puppet();
            p.wear(Outfit.player(grown, 0.5f, null, null));
            p.now();
            if (eyes) {
                Stage s = new Stage();
                p.arms(s, hand, 0, 0, 0, 0, hand == null ? 0.5f : -1, 0, 0, 0, 0, 0, 1);
                views.add(draw(s, 0, 0, 0, 0, W * 2, H));
            } else {
                for (float yaw : new float[]{0.5f, 1.571f, 3.6f}) {
                    Stage s = new Stage();
                    p.show(s, new Stance(), hand, hooks, 0, 0, 0, 1);
                    views.add(draw(s, yaw, 0.15f, 0.95f, H / 2.35f, W, H));
                }
            }
        }
        return strip(word, views);
    }

    /** One after the other, as fast as the game would show them, and some of them drawn. */
    private static List<BufferedImage> moves(String how, boolean falls) {
        Puppet p = new Puppet();
        p.wear(Outfit.player(falls ? Map.of() : Map.of(Kind.GLIDER_MEMBRANE, 1f), 0.5f, null, null));
        p.now();
        Stance st = new Stance();
        st.dt = 1 / 60f;
        List<BufferedImage> out = new ArrayList<>();
        float by = Float.parseFloat(how);
        if (falls) {
            st.crash = new Crash();
            st.way = Stance.Way.AIR;
            st.vy = -(float) Math.sqrt(2 * com.example.abyss.entity.Body.GRAVITY * by);
        } else {
            st.way = Stance.Way.GLIDE;
            st.nose = (float) Math.toRadians(by);
            st.vx = 18;
        }
        float[] at = {0, 0.05f, 0.1f, 0.2f, 0.35f, 0.6f, 1, 1.5f, 2, 2.4f, 2.9f, 3.4f, 3.9f, 4.4f};
        int next = 0;
        for (int i = -40; next < (falls ? at.length : 1); i++) {
            if (i == 0 && falls) {
                st.way = Stance.Way.FOOT;
                st.vy = 0;
                st.crash.begins(by, true);
            }
            Stage s = new Stage();
            p.show(s, st, null, List.of(), 0, 0, 0, 1);
            if (i >= 0 && i / 60f >= at[next] - 1e-3) {
                out.add(draw(s, falls ? 1.1f : 1.571f, 0.12f, falls ? 0.75f : 0.95f, falls ? 118 : 150, falls ? 230 : W, falls ? 260 : H));
                next++;
                if (falls && !st.crash.on() && i > 0) {
                    break;
                }
            }
            st.t += st.dt;
            st.crash = falls ? st.crash : null;
            if (falls) {
                st.crash.tick(st.dt, false, false);
            }
        }
        return out;
    }

    private static List<BufferedImage> bends(String worn) {
        List<BufferedImage> out = new ArrayList<>();
        Look one = worn.isEmpty() || worn.equals(worn.toUpperCase()) ? null : switch (worn) {
            case "washer" -> Looks.washer(3);
            case "servant" -> Looks.servant();
            case "warden" -> Looks.warden();
            case "clerk" -> Looks.clerk(2);
            case "innkeeper" -> Looks.innkeeper(false);
            case "smith" -> Looks.smith();
            default -> Looks.oldDelver();
        };
        Puppet p = new Puppet();
        p.wear(Outfit.player(Map.of(), 0.5f, null, worn.isEmpty() || one != null ? null : new Item(Kind.valueOf(worn))));
        p.now();
        Actor a = new Actor();
        Figure f = one == null ? null : one.finish(false);
        for (float yaw : new float[]{0.75f, 3.7f}) {
            for (int i = 0; i < 9; i++) {
                Stance st = new Stance();
                st.dt = 1 / 60f;
                switch (i) {
                    case 0 -> st.low = 0.5f;
                    case 1 -> st.low = 1;
                    case 2, 3 -> {
                        st.crash = new Crash();
                        st.crash.begins(i == 2 ? 12 : 20, true);
                        for (int n = 0; n < 45; n++) {
                            st.crash.tick(st.dt, false, false);
                        }
                    }
                    case 4 -> st.seat = 1;
                    case 5 -> st.way = Stance.Way.COWER;
                    case 6 -> {
                        st.way = Stance.Way.ROLL;
                        st.rolled = 0.3f;
                    }
                    case 7 -> {
                        st.pace = 0.4f;
                        st.vx = 1.4f;
                        st.step = 1.2f;
                    }
                    default -> {
                        st.way = Stance.Way.CLIMB;
                        st.step = 1;
                    }
                }
                Stage s = new Stage();
                if (one == null) {
                    for (int n = 0; n < 30; n++) {
                        s = new Stage();
                        p.show(s, st, null, List.of(), 0, 0, 0, 1);
                        st.t += st.dt;
                    }
                } else {
                    a.free(one, 0, 0, 0, st);
                    s.add(f, f.colours(), 0, a.at, 1, 0, 0, 0, 3);
                }
                out.add(draw(s, yaw, 0.2f, 0.7f, 190, 260, 330));
            }
        }
        return out;
    }

    private static BufferedImage strip(String word, List<BufferedImage> views) {
        int wide = views.stream().mapToInt(BufferedImage::getWidth).sum();
        BufferedImage row = new BufferedImage(wide, views.getFirst().getHeight() + 18, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = row.createGraphics();
        int x = 0;
        for (BufferedImage v : views) {
            g.drawImage(v, x, 18, null);
            x += v.getWidth();
        }
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.drawString(word, 6, 13);
        g.dispose();
        return row;
    }

    private static final float[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /**
     * Draws a stage.
     *
     * @param yaw   from where it is seen: 0 from +x, which is where a figure of yaw 0 looks; {@code pitch} from how far above, radians
     * @param up    what height is in the middle of the picture
     * @param scale pixels a block, seen from far off; or 0 to see it from where the camera is, looking along +x
     */
    public static BufferedImage draw(Stage s, float yaw, float pitch, float up, float scale, int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        float[] depth = new float[w * h];
        Arrays.fill(depth, Float.MAX_VALUE);
        int[] px = new int[w * h];
        Arrays.fill(px, 0x5c666c);
        float cy = (float) Math.cos(yaw);
        float sy = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch);
        float sp = (float) Math.sin(pitch);
        float focus = h / 2f / (float) Math.tan(Math.toRadians(35));
        float[] joints = s.joints();
        float[] hung = new float[Stage.JOINT_FLOATS];
        for (Stage.Batch b : s.batches()) {
            Figure.Mesh m = b.figure.mesh(b.lod);
            int[] v = m.vertices();
            for (int k = 0; k < b.count; k++) {
                int first = (int) b.members[k * 4];
                int[] colours = s.palettes().get((int) b.members[k * 4 + 1]);
                float[][] q = new float[4][3];
                for (int i = 0; i + 7 < v.length; i += 8) {
                    int o = (first + (v[i + 1] >>> 16)) * Stage.JOINT_FLOATS;
                    boolean bends = v[i + 1] >>> 16 == Look.SKIRT && b.members[k * 4] != first;
                    float[] j = bends ? hung : joints;
                    o = bends ? 0 : o;
                    for (int c = 0; c < 4; c++) {
                        int p = v[i + c * 2];
                        float x = m.originX() + (p & 255) * m.cube();
                        float y = m.originY() + (p >> 8 & 255) * m.cube();
                        float z = m.originZ() + (p >> 16 & 255) * m.cube();
                        if (bends) {
                            Cloth.weigh(joints, (first - Cloth.NODES) * Stage.JOINT_FLOATS, x, y, z, hung);
                        }
                        float wx = j[o] * x + j[o + 1] * y + j[o + 2] * z + j[o + 3];
                        float wy = j[o + 4] * x + j[o + 5] * y + j[o + 6] * z + j[o + 7];
                        float wz = j[o + 8] * x + j[o + 9] * y + j[o + 10] * z + j[o + 11];
                        if (scale == 0) {
                            q[c][2] = wx;
                            q[c][0] = w / 2f + wz / Math.max(0.05f, wx) * focus;
                            q[c][1] = h / 2f - wy / Math.max(0.05f, wx) * focus;
                        } else {
                            // Seen from a direction: it looks back along it.
                            float to = wx * cy + wz * sy;
                            float side = wx * sy - wz * cy;
                            float yy = wy - up;
                            q[c][2] = -(to * cp + yy * sp);
                            q[c][0] = w / 2f + side * scale;
                            q[c][1] = h / 2f - (yy * cp - to * sp) * scale;
                        }
                    }
                    if (scale == 0 && (q[0][2] < 0.06f || q[1][2] < 0.06f || q[2][2] < 0.06f || q[3][2] < 0.06f)) {
                        continue;
                    }
                    float[] n = FACES[v[i] >>> 24];
                    float ny = j[o + 4] * n[0] + j[o + 5] * n[1] + j[o + 6] * n[2];
                    float nx = j[o] * n[0] + j[o + 1] * n[1] + j[o + 2] * n[2];
                    float nz = j[o + 8] * n[0] + j[o + 9] * n[1] + j[o + 10] * n[2];
                    float len = Math.max(1e-6f, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
                    int colour = colours[v[i + 1] & 255];
                    float glow = (colour >>> 24) / 127f;
                    int ao = v[i + 1] >> 8 & 255;
                    float shut = ((ao & 3) + (ao >> 2 & 3) + (ao >> 4 & 3) + (ao >> 6 & 3)) / 12f;
                    float light = (0.62f + 0.3f * ny / len + 0.16f * Math.abs(nx) / len) * (0.72f + 0.28f * shut);
                    light = light + (1.1f - light) * glow;
                    int rgb = 0;
                    for (int c = 0; c <= 16; c += 8) {
                        rgb |= Math.min(255, Math.round((colour >> c & 255) * light)) << c;
                    }
                    triangle(px, depth, w, h, q[0], q[1], q[2], rgb);
                    triangle(px, depth, w, h, q[0], q[2], q[3], rgb);
                }
            }
        }
        im.setRGB(0, 0, w, h, px, 0, w);
        return im;
    }

    private static void triangle(int[] px, float[] depth, int w, int h, float[] a, float[] b, float[] c, int rgb) {
        float area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(area) < 1e-6f) {
            return;
        }
        int x0 = Math.max(0, (int) Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
        int x1 = Math.min(w - 1, (int) Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int y0 = Math.max(0, (int) Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
        int y1 = Math.min(h - 1, (int) Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                float u = ((b[0] - x) * (c[1] - y) - (b[1] - y) * (c[0] - x)) / area;
                float v = ((c[0] - x) * (a[1] - y) - (c[1] - y) * (a[0] - x)) / area;
                float t = 1 - u - v;
                if (u < -1e-3f || v < -1e-3f || t < -1e-3f) {
                    continue;
                }
                float d = u * a[2] + v * b[2] + t * c[2];
                if (d < depth[y * w + x]) {
                    depth[y * w + x] = d;
                    px[y * w + x] = rgb;
                }
            }
        }
    }
}
