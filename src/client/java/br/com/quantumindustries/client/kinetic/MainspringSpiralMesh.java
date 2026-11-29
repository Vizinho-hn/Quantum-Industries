package br.com.quantumindustries.client.kinetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Procedural spiral spring ribbon geometry for the Mainspring Drum.
 *
 * <p>Precomputes a 65-step lookup table parameterized by normalized tension {@code u in [0, 1]} so
 * render frames interpolate in O(N) with zero heap allocations. Total strip length is approximately
 * conserved by solving the radial concentration exponent per tension step, while keeping the outer
 * end anchored at the housing clamp (+X, 3 o'clock) and coiling inner turns around the rotating hub.
 */
public final class MainspringSpiralMesh {
    public static final int TENSION_STEPS = 65;
    public static final int SEGMENTS = 88;
    private static final int STATIONS = SEGMENTS + 1;

    private static final float CENTER = 0.5f;
    private static final float R_INNER = 2.05f / 16.0f;
    private static final float R_OUTER = 4.90f / 16.0f;
    private static final float HALF_THICK = 0.16f / 16.0f;
    private static final float Z_FRONT = 3.6f / 16.0f;
    private static final float Z_BACK = 9.2f / 16.0f;

    private static final float BASE_TURNS = 2.15f;
    private static final float EXTRA_TURNS = 1.25f;

    // Bright spring-steel tile (32, 96, 32, 32) on 128x128 texture -> UV [0.25..0.50, 0.75..1.00]
    private static final float U0 = 34.0f / 128.0f;
    private static final float U1 = 62.0f / 128.0f;
    private static final float V0 = 96.0f / 128.0f;
    private static final float V1 = 128.0f / 128.0f;

    private static final float[][] CENTER_X = new float[TENSION_STEPS][STATIONS];
    private static final float[][] CENTER_Y = new float[TENSION_STEPS][STATIONS];
    private static final float[][] RADIAL_NX = new float[TENSION_STEPS][STATIONS];
    private static final float[][] RADIAL_NY = new float[TENSION_STEPS][STATIONS];
    private static final float[] INNER_ANGLE_DEG = new float[TENSION_STEPS];

    static {
        double targetLength = buildStep(0, BASE_TURNS, 1.0);
        for (int step = 1; step < TENSION_STEPS; step++) {
            double u = (double) step / (TENSION_STEPS - 1);
            double turns = BASE_TURNS + EXTRA_TURNS * u;
            // Binary-search radial concentration exponent p >= 1.0 so arc length matches relaxed spring.
            double lo = 1.0;
            double hi = 4.5;
            for (int iter = 0; iter < 24; iter++) {
                double mid = 0.5 * (lo + hi);
                double len = computeArcLength(turns, mid);
                if (len > targetLength) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            buildStep(step, turns, 0.5 * (lo + hi));
        }
    }

    private MainspringSpiralMesh() {}

    private static double computeArcLength(double turns, double exponent) {
        double total = 0.0;
        double prevX = 0.0, prevY = 0.0;
        for (int i = 0; i < STATIONS; i++) {
            double s = (double) i / SEGMENTS;
            double angle = -2.0 * Math.PI * turns * (1.0 - s);
            double r = R_INNER + (R_OUTER - R_INNER) * Math.pow(s, exponent);
            double x = r * Math.cos(angle);
            double y = r * Math.sin(angle);
            if (i > 0) {
                total += Math.hypot(x - prevX, y - prevY);
            }
            prevX = x;
            prevY = y;
        }
        return total;
    }

    private static double buildStep(int step, double turns, double exponent) {
        double total = 0.0;
        double prevX = 0.0, prevY = 0.0;
        INNER_ANGLE_DEG[step] = (float) (-360.0 * turns);
        for (int i = 0; i < STATIONS; i++) {
            double s = (double) i / SEGMENTS;
            double angle = -2.0 * Math.PI * turns * (1.0 - s);
            double r = R_INNER + (R_OUTER - R_INNER) * Math.pow(s, exponent);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double x = CENTER + r * cos;
            double y = CENTER + r * sin;
            CENTER_X[step][i] = (float) x;
            CENTER_Y[step][i] = (float) y;
            RADIAL_NX[step][i] = (float) cos;
            RADIAL_NY[step][i] = (float) sin;
            if (i > 0) {
                total += Math.hypot(x - prevX, y - prevY);
            }
            prevX = x;
            prevY = y;
        }
        return total;
    }

    /** Inner hub twist angle in degrees matching the inner spiral anchor at tension {@code u in [0, 1]}. */
    public static float innerTwistDegrees(float normalizedTension) {
        float clamped = Math.clamp(normalizedTension, 0.0f, 1.0f);
        float scaled = clamped * (TENSION_STEPS - 1);
        int i0 = Math.min(TENSION_STEPS - 2, (int) scaled);
        float f = scaled - i0;
        return INNER_ANGLE_DEG[i0] + (INNER_ANGLE_DEG[i0 + 1] - INNER_ANGLE_DEG[i0]) * f;
    }

    /** Submits the continuous steel spring ribbon without heap allocations. */
    public static void submit(float normalizedTension, PoseStack.Pose pose, VertexConsumer out, int packedLight) {
        float clamped = Math.clamp(normalizedTension, 0.0f, 1.0f);
        float scaled = clamped * (TENSION_STEPS - 1);
        int s0 = Math.min(TENSION_STEPS - 2, (int) scaled);
        int s1 = s0 + 1;
        float alpha = scaled - s0;
        float oneMinus = 1.0f - alpha;

        Matrix4f m4 = pose.pose();
        Matrix3f m3 = pose.normal();

        float[] cx0 = CENTER_X[s0], cy0 = CENTER_Y[s0], nx0 = RADIAL_NX[s0], ny0 = RADIAL_NY[s0];
        float[] cx1 = CENTER_X[s1], cy1 = CENTER_Y[s1], nx1 = RADIAL_NX[s1], ny1 = RADIAL_NY[s1];

        float prevOx = cx0[0] * oneMinus + cx1[0] * alpha + (nx0[0] * oneMinus + nx1[0] * alpha) * HALF_THICK;
        float prevOy = cy0[0] * oneMinus + cy1[0] * alpha + (ny0[0] * oneMinus + ny1[0] * alpha) * HALF_THICK;
        float prevIx = cx0[0] * oneMinus + cx1[0] * alpha - (nx0[0] * oneMinus + nx1[0] * alpha) * HALF_THICK;
        float prevIy = cy0[0] * oneMinus + cy1[0] * alpha - (ny0[0] * oneMinus + ny1[0] * alpha) * HALF_THICK;
        float prevRnx = nx0[0] * oneMinus + nx1[0] * alpha;
        float prevRny = ny0[0] * oneMinus + ny1[0] * alpha;

        // Z face normals transformed once
        float fnx = -m3.m20(), fny = -m3.m21(), fnz = -m3.m22();
        float fLen = invLen(fnx, fny, fnz);
        fnx *= fLen; fny *= fLen; fnz *= fLen;
        float bnx = -fnx, bny = -fny, bnz = -fnz;

        for (int i = 1; i < STATIONS; i++) {
            float rnx = nx0[i] * oneMinus + nx1[i] * alpha;
            float rny = ny0[i] * oneMinus + ny1[i] * alpha;
            float rLen = invLen(rnx, rny, 0.0f);
            rnx *= rLen; rny *= rLen;

            float cx = cx0[i] * oneMinus + cx1[i] * alpha;
            float cy = cy0[i] * oneMinus + cy1[i] * alpha;
            float ox = cx + rnx * HALF_THICK;
            float oy = cy + rny * HALF_THICK;
            float ix = cx - rnx * HALF_THICK;
            float iy = cy - rny * HALF_THICK;

            // Front face (-Z): CCW from viewer looking at -Z -> (prevO, curO, curI, prevI)
            emitQuad(out, m4, packedLight, fnx, fny, fnz,
                    prevOx, prevOy, Z_FRONT, U0, V0,
                    ox, oy, Z_FRONT, U1, V0,
                    ix, iy, Z_FRONT, U1, V1,
                    prevIx, prevIy, Z_FRONT, U0, V1);

            // Back face (+Z): CCW from +Z -> (prevI, curI, curO, prevO)
            emitQuad(out, m4, packedLight, bnx, bny, bnz,
                    prevIx, prevIy, Z_BACK, U0, V1,
                    ix, iy, Z_BACK, U1, V1,
                    ox, oy, Z_BACK, U1, V0,
                    prevOx, prevOy, Z_BACK, U0, V0);

            // Outer radial wall (+r): tangent T goes CCW, outward +r x +z is forward
            float avgNx = 0.5f * (prevRnx + rnx);
            float avgNy = 0.5f * (prevRny + rny);
            float onx = m3.m00() * avgNx + m3.m10() * avgNy;
            float ony = m3.m01() * avgNx + m3.m11() * avgNy;
            float onz = m3.m02() * avgNx + m3.m12() * avgNy;
            float oLen = invLen(onx, ony, onz);
            onx *= oLen; ony *= oLen; onz *= oLen;

            emitQuad(out, m4, packedLight, onx, ony, onz,
                    prevOx, prevOy, Z_BACK, U0, V0,
                    ox, oy, Z_BACK, U1, V0,
                    ox, oy, Z_FRONT, U1, V1,
                    prevOx, prevOy, Z_FRONT, U0, V1);

            // Inner radial wall (-r)
            emitQuad(out, m4, packedLight, -onx, -ony, -onz,
                    prevIx, prevIy, Z_FRONT, U0, V0,
                    ix, iy, Z_FRONT, U1, V0,
                    ix, iy, Z_BACK, U1, V1,
                    prevIx, prevIy, Z_BACK, U0, V1);

            prevOx = ox; prevOy = oy;
            prevIx = ix; prevIy = iy;
            prevRnx = rnx; prevRny = rny;
        }
    }

    private static float invLen(float x, float y, float z) {
        float lenSq = x * x + y * y + z * z;
        return lenSq > 1e-12f ? 1.0f / (float) Math.sqrt(lenSq) : 1.0f;
    }

    private static void emitQuad(VertexConsumer out, Matrix4f m, int light,
            float nx, float ny, float nz,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3) {
        vertex(out, m, x0, y0, z0, u0, v0, light, nx, ny, nz);
        vertex(out, m, x1, y1, z1, u1, v1, light, nx, ny, nz);
        vertex(out, m, x2, y2, z2, u2, v2, light, nx, ny, nz);
        vertex(out, m, x3, y3, z3, u3, v3, light, nx, ny, nz);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z,
            float u, float v, int light, float nx, float ny, float nz) {
        out.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(),
                        m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                        m.m02() * x + m.m12() * y + m.m22() * z + m.m32())
                .setColor(0xFFFFFFFF).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(nx, ny, nz);
    }
}
