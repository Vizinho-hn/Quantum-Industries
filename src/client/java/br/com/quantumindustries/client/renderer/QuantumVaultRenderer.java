package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.entity.QuantumVaultBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Renders the stored item above the Quantum Pedestal's central projector as a polished hologram. */
public final class QuantumVaultRenderer implements BlockEntityRenderer<QuantumVaultBlockEntity, QuantumVaultRenderer.State> {
    private static final Identifier HOLO_TEXTURE = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/quantum_hologram.png");
    private static final float DISSOLVE_TICKS = 14.0f;
    private static final int FULL_BRIGHT = 0x00F000F0;
    private final ItemModelResolver items;
    private final Map<QuantumVaultBlockEntity, DissolveTracker> trackers = new WeakHashMap<>();

    private static final class DissolveTracker {
        ItemStack lastItem = ItemStack.EMPTY;
        float dissolveStart = -1.0f;
    }

    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        int count;
        float time;
        float dissolveProgress;
    }

    public QuantumVaultRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(QuantumVaultBlockEntity entity, State state, float partial, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        float now = (entity.getLevel() != null ? entity.getLevel().getGameTime() : 0) + partial;
        state.time = now;
        state.count = entity.storedCount();
        state.item.clear();
        state.dissolveProgress = 0.0f;

        DissolveTracker tracker = trackers.computeIfAbsent(entity, ignored -> new DissolveTracker());
        ItemStack current = entity.storedItem();
        if (!current.isEmpty() && state.count > 0) {
            tracker.lastItem = current.copyWithCount(1);
            tracker.dissolveStart = -1.0f;
            items.updateForTopItem(state.item, current, ItemDisplayContext.FIXED, entity.getLevel(), null, 0);
        } else if (!tracker.lastItem.isEmpty()) {
            if (tracker.dissolveStart < 0.0f) {
                tracker.dissolveStart = now;
            }
            float elapsed = now - tracker.dissolveStart;
            if (elapsed >= DISSOLVE_TICKS) {
                tracker.lastItem = ItemStack.EMPTY;
                tracker.dissolveStart = -1.0f;
            } else {
                state.dissolveProgress = Math.clamp(elapsed / DISSOLVE_TICKS, 0.0f, 1.0f);
                items.updateForTopItem(state.item, tracker.lastItem, ItemDisplayContext.FIXED, entity.getLevel(), null, 0);
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        boolean dissolving = state.count <= 0 && state.dissolveProgress > 0.0f;
        if (state.item.isEmpty() || (state.count <= 0 && !dissolving)) return;

        float fade = dissolving ? (1.0f - state.dissolveProgress) : 1.0f;
        float bob = (float) Math.sin(state.time * 0.06f) * 0.030f;
        float angle = (state.time * 1.35f) % 360.0f;
        float rise = dissolving ? state.dissolveProgress * 0.18f : 0.0f;
        float scale = 0.50f * (dissolving ? (1.0f - state.dissolveProgress * 0.85f) : 1.0f);

        // The glass case is a full block high, so the projector sits on its lid.
        pose.pushPose();
        pose.translate(0, .11, 0);

        // 1. Dynamic floating, slowly rotating item centered above the projector
        if (scale > 0.04f) {
            pose.pushPose();
            pose.translate(0.5, 1.24 + bob + rise, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.scale(scale, scale, scale);
            state.item.submit(pose, collector, FULL_BRIGHT, 655360, 0);
            pose.popPose();
        }

        // 2. Outer translucent frustum beam + hollow scanline rings (never slicing through the item)
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(HOLO_TEXTURE), (p, v) -> {
            PoseStack stack = new PoseStack();
            stack.last().pose().set(p.pose());
            stack.last().normal().set(p.normal());
            drawHologramBeam(stack, v, state.time, fade, state.dissolveProgress);
        });
        pose.popPose();
    }

    private static void drawHologramBeam(PoseStack pose, VertexConsumer out, float time, float fade, float dissolveProgress) {
        float pulse = 0.70f + 0.30f * (float) Math.sin(time * 0.10f);
        int alphaBase = Math.clamp((int) (210 * pulse * fade), 0, 255);
        int alphaRing = Math.clamp((int) (165 * fade), 0, 255);
        int alphaBeam = Math.clamp((int) (120 * fade), 0, 255);

        int colorBase = (alphaBase << 24) | 0x8CF8FF;
        int colorRing = (alphaRing << 24) | 0x5CEEFF;
        int colorBeam = (alphaBeam << 24) | 0x38E4FF;

        // Hollow glowing projector ring just above the central lens (y = 0.895)
        addHollowRing(pose, out, 0.15f, 0.895f, colorBase);

        // 2 subtle hollow scanline frames rising smoothly around the item (y = 0.94..1.52)
        for (int i = 0; i < 2; i++) {
            float phase = ((time * 0.012f) + i * 0.5f) % 1.0f;
            float scanY = 0.94f + phase * 0.56f + dissolveProgress * 0.14f;
            float ringAlpha = (float) Math.sin(phase * Math.PI);
            int a = Math.clamp((int) (160 * ringAlpha * fade), 0, 255);
            if (a > 6) {
                float r = 0.18f + phase * 0.07f + dissolveProgress * 0.09f;
                addHollowRing(pose, out, r, scanY, (a << 24) | 0x7CF6FF);
            }
        }

        // 4-sided outer translucent frustum wrapping around the hologram (v=0.49 at bottom -> v=0.0 at top fade)
        float b = 0.145f; // bottom half-width at projector
        float t = 0.255f + dissolveProgress * 0.08f; // top half-width
        float y0 = 0.89f;
        float y1 = 1.56f + dissolveProgress * 0.16f;

        addFrustumWall(pose, out, 0.5f - b, y0, 0.5f - b, 0.5f + b, y0, 0.5f - b,
                0.5f + t, y1, 0.5f - t, 0.5f - t, y1, 0.5f - t, 0, 0, -1, colorBeam);
        addFrustumWall(pose, out, 0.5f + b, y0, 0.5f + b, 0.5f - b, y0, 0.5f + b,
                0.5f - t, y1, 0.5f + t, 0.5f + t, y1, 0.5f + t, 0, 0, 1, colorBeam);
        addFrustumWall(pose, out, 0.5f - b, y0, 0.5f + b, 0.5f - b, y0, 0.5f - b,
                0.5f - t, y1, 0.5f - t, 0.5f - t, y1, 0.5f + t, -1, 0, 0, colorBeam);
        addFrustumWall(pose, out, 0.5f + b, y0, 0.5f - b, 0.5f + b, y0, 0.5f + b,
                0.5f + t, y1, 0.5f + t, 0.5f + t, y1, 0.5f - t, 1, 0, 0, colorBeam);
    }

    private static void addHollowRing(PoseStack pose, VertexConsumer out, float halfSize, float y, int color) {
        float x0 = 0.5f - halfSize, x1 = 0.5f + halfSize;
        float z0 = 0.5f - halfSize, z1 = 0.5f + halfSize;
        float[][] verts = {{x0, y, z0}, {x1, y, z0}, {x1, y, z1}, {x0, y, z1}};
        // Uses bottom half of quantum_hologram.png (v = 0.50..1.00) which is a crisp hollow frame
        float[] u = {0f, 1f, 1f, 0f};
        float[] v = {0.50f, 0.50f, 1.0f, 1.0f};
        for (int i = 0; i < 4; i++) {
            out.addVertex(pose.last(), verts[i][0], verts[i][1], verts[i][2])
                    .setColor(color).setUv(u[i], v[i])
                    .setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
        }
    }

    private static void addFrustumWall(PoseStack pose, VertexConsumer out,
                                       float x0, float y0, float z0,
                                       float x1, float y1, float z1,
                                       float x2, float y2, float z2,
                                       float x3, float y3, float z3,
                                       float nx, float ny, float nz, int color) {
        // Uses top half of quantum_hologram.png (v = 0.48 at bottom -> 0.00 at top) for smooth upward fade
        float[][] pos = {{x0, y0, z0}, {x1, y1, z1}, {x2, y2, z2}, {x3, y3, z3}};
        float[] u = {0f, 1f, 1f, 0f};
        float[] v = {0.48f, 0.48f, 0.0f, 0.0f};
        for (int i = 0; i < 4; i++) {
            out.addVertex(pose.last(), pos[i][0], pos[i][1], pos[i][2])
                    .setColor(color).setUv(u[i], v[i])
                    .setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pose.last(), nx, ny, nz);
        }
    }

    @Override
    public AABB getRenderBoundingBox(QuantumVaultBlockEntity entity) {
        return new AABB(entity.getBlockPos()).expandTowards(0, 1.0, 0);
    }
}
