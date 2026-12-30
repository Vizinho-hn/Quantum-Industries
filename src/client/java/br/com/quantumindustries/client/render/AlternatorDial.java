package br.com.quantumindustries.client.render;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.client.gui.Stage;
import br.com.quantumindustries.energy.EnergyPorts;
import br.com.quantumindustries.energy.GeneratorModel;
import br.com.quantumindustries.logistics.MachineFaces;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Speed dial that hangs beside the alternator under the crosshair. Shift swaps it for {@link AlternatorInspectionHud}. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class AlternatorDial {
    private static final String KEY = "gui.quantumindustries.alternator_hud.";
    /** Drawn by tools/render-machine-view.py with the same scale: 270 degrees for 0 to 90 RPM. */
    private static final Identifier FACE = Identifier.fromNamespaceAndPath("quantumindustries", "textures/gui/workshop/rpm_dial.png");
    private static final int SIZE = 53, HUB = SIZE / 2, PLATE = 12, LAP = 1, FOOT = 50, SIGHT = 24;
    private static final double MAX_RPM = 90, FIRST_MARK = 135, SWEEP = 270;
    private static final int INK = 0xff2b2320, PAPER = 0xfff4dcb9, MUTED = 0xffaaa096, GOLD = 0xffe8bc65, BRASS = 0xffd0a24a,
            ORANGE = 0xffe68a47, RED = 0xffe16555, SHADE = 0xff14110f;

    private static BlockPos shown;
    private static double needle;
    private static long drawn;

    private AlternatorDial() {}

    static void draw(GuiGraphicsExtractor g, Minecraft game, RotaryConversionBlockEntity alternator) {
        var outline = outline(g, game, alternator.getBlockPos());
        if (outline == null) return;
        int height = SIZE + PLATE - LAP, middle = (outline[1] + outline[3]) / 2;
        // Beside the machine, never over the crosshair, the hearts or the hotbar.
        int x = Math.max(g.guiWidth() / 2 + SIGHT, Math.min(outline[2] + 12, g.guiWidth() - SIZE - 6));
        int y = Math.max(4, Math.min(middle - height / 2, g.guiHeight() - FOOT - height));
        int cx = x + HUB, cy = y + HUB;

        int from = Math.clamp(outline[2] - (outline[2] - outline[0]) / 5, g.guiWidth() / 2 + 8, x - 8);
        pointer(g, from, Math.clamp(middle, y + 10, y + SIZE - 10), x + 2, cy);
        g.blit(RenderPipelines.GUI_TEXTURED, FACE, x, y, 0, 0, SIZE, SIZE, SIZE, SIZE);

        double rpm = ease(alternator);
        String speed = Long.toString(Math.round(rpm));
        g.text(game.font, speed, cx - game.font.width(speed) / 2 + 1, cy + 5, INK, false);
        needle(g, cx, cy, rpm);
        plate(g, game, reading(alternator, rpm), cx, y + SIZE - LAP, color(alternator, rpm));
    }

    /** Machine corners on the screen as left, top, right and bottom. Null when part of it is behind the player. */
    private static int[] outline(GuiGraphicsExtractor g, Minecraft game, BlockPos pos) {
        var camera = game.gameRenderer.getMainCamera();
        var forward = Vec3.directionFromRotation(camera.xRot(), camera.yRot());
        double left = Double.MAX_VALUE, top = left, right = -left, bottom = -left;
        for (int i = 0; i < 8; i++) {
            var corner = new Vec3(pos.getX() + (i & 1), pos.getY() + (i >> 1 & 1), pos.getZ() + (i >> 2));
            // A corner beside the camera would be projected far away. Close up, the edge of the screen takes over.
            if (corner.subtract(camera.position()).dot(forward) < .1) continue;
            var point = game.gameRenderer.projectPointToScreen(corner);
            double sx = (point.x + 1) / 2 * g.guiWidth(), sy = (1 - point.y) / 2 * g.guiHeight();
            left = Math.min(left, sx);
            right = Math.max(right, sx);
            top = Math.min(top, sy);
            bottom = Math.max(bottom, sy);
        }
        if (left > right) return null;
        return new int[] { edge(left, g.guiWidth()), edge(top, g.guiHeight()), edge(right, g.guiWidth()), edge(bottom, g.guiHeight()) };
    }

    private static int edge(double value, int size) { return (int) Math.round(Math.clamp(value, 0d, size)); }

    /** The server sends the speed twice per second, so the needle glides between two readings. */
    private static double ease(RotaryConversionBlockEntity alternator) {
        double rpm = Math.abs(alternator.rpm());
        long now = Util.getMillis();
        if (!alternator.getBlockPos().equals(shown) || now - drawn > 500) needle = rpm;
        else needle += (rpm - needle) * Math.min(1, (now - drawn) / 180d);
        shown = alternator.getBlockPos();
        drawn = now;
        return needle;
    }

    static Component reading(RotaryConversionBlockEntity alternator, double rpm) {
        if (alternator.isThermalTrip()) return Component.translatable(KEY + "badge.overheat");
        if (!alternator.isEnabled()) return Component.translatable(KEY + "badge.disabled");
        if (unlit(alternator)) return Component.translatable(KEY + "badge.excitation")
                .append(" " + alternator.excitation() + "/" + GeneratorModel.FIELD_START);
        if (rpm > 65) return Component.translatable(KEY + "badge.heating");
        return Component.literal(alternator.lastGenerated() + " FE/t");
    }

    static int color(RotaryConversionBlockEntity alternator, double rpm) {
        return alternator.isThermalTrip() ? RED : !alternator.isEnabled() ? MUTED : unlit(alternator) ? GOLD : rpm > 65 ? ORANGE : PAPER;
    }

    static boolean unlit(RotaryConversionBlockEntity alternator) {
        return alternator.field() == 0 && alternator.excitation() < GeneratorModel.FIELD_START;
    }

    private static void plate(GuiGraphicsExtractor g, Minecraft game, Component label, int cx, int y, int color) {
        var stage = Stage.current();
        int w = game.font.width(label) + 9 | 1, x = cx - w / 2;
        g.fill(x + 1, y, x + w - 1, y + PLATE, SHADE);
        g.fill(x, y + 1, x + w, y + PLATE - 1, SHADE);
        g.fill(x + 1, y + 1, x + w - 1, y + PLATE - 1, stage.body);
        g.text(game.font, label, cx - game.font.width(label) / 2 + 1, y + 2, color, false);
    }

    private static void needle(GuiGraphicsExtractor g, int cx, int cy, double rpm) {
        double angle = Math.toRadians(FIRST_MARK + SWEEP * Math.min(rpm, MAX_RPM) / MAX_RPM), dx = Math.cos(angle), dy = Math.sin(angle);
        for (int i = -5; i <= 14; i++) {
            int x = cx + (int) Math.round(i * dx), y = cy + (int) Math.round(i * dy), wide = i < 9 ? 1 : 0;
            // Two pixels across, on the side that keeps the needle continuous.
            if (Math.abs(dx) > Math.abs(dy)) g.fill(x, y, x + 1, y + 1 + wide, INK);
            else g.fill(x, y, x + 1 + wide, y + 1, INK);
        }
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, 0xff553c16);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, 0xff553c16);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, BRASS);
    }

    private static void pointer(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x++) {
            int y = y0 + Math.round((y1 - y0) * (x - x0) / (float) (x1 - x0));
            g.fill(x, y, x + 1, y + 1, BRASS);
            g.fill(x, y + 1, x + 1, y + 2, 0x90000000);
        }
        g.fill(x0 - 2, y0 - 1, x0 + 1, y0 + 2, SHADE);
        g.fill(x0 - 1, y0, x0, y0 + 1, BRASS);
    }

    /** Copper marks on the machine: the turn of the shaft and each face that is delivering energy. */
    @SubscribeEvent public static void marks(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        var game = Minecraft.getInstance();
        var player = game.player;
        if (player == null || game.level == null || game.screen != null || game.options.hideGui || player.isShiftKeyDown()
                || !player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ENERGY_INSPECTION_GOGGLES.get())) return;
        if (!(player.pick(6, 0, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(game.level.getBlockEntity(hit.getBlockPos()) instanceof RotaryConversionBlockEntity alternator)
                || !alternator.isGenerator()) return;

        var pose = event.getPoseStack();
        var camera = event.getLevelRenderState().cameraRenderState.pos;
        var center = hit.getBlockPos().getCenter().subtract(camera);
        var buffers = game.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        // The batch sorts its quads by distance, so the dark rims go in one of their own, under the copper.
        for (int layer = 0; layer < 2; layer++) {
            var out = buffers.getBuffer(RenderTypes.debugQuads());
            if (alternator.isSpinning()) turn(out, pose.last(), layer, alternator.mechanicalFace(), alternator.angularVelocity() < 0);
            // A neighbour that takes everything keeps the reserve at zero.
            if (alternator.energy() > 0 || alternator.lastGenerated() > 0) for (var side : Direction.values())
                if (delivers(game.level, alternator, side))
                    for (var face : Direction.values()) if (face.getAxis() != side.getAxis()) exit(out, pose.last(), layer, face, side);
            buffers.endBatch(RenderTypes.debugQuads());
        }
        pose.popPose();
    }

    /** Same conditions the server checks before it hands energy to a neighbour. */
    private static boolean delivers(Level level, RotaryConversionBlockEntity alternator, Direction side) {
        var next = alternator.getBlockPos().relative(side);
        var neighbor = level.getBlockEntity(next);
        return neighbor instanceof br.com.quantumindustries.block.entity.EnergyInspectable
                && EnergyPorts.connects(alternator.getBlockState(), side) && EnergyPorts.connects(level.getBlockState(next), side.getOpposite())
                && MachineFaces.effective(alternator, MachineFaces.Medium.ENERGY, side).allowsOutput()
                && MachineFaces.effective(neighbor, MachineFaces.Medium.ENERGY, side.getOpposite()).allowsInput();
    }

    private static void turn(VertexConsumer out, PoseStack.Pose pose, int layer, Direction face, boolean backwards) {
        // Counterclockwise around the positive axis, as the shaft renderer turns it.
        var u = switch (face.getAxis()) { case X -> new Vec3(0, 1, 0); case Y -> new Vec3(0, 0, 1); case Z -> new Vec3(1, 0, 0); };
        var v = switch (face.getAxis()) { case X -> new Vec3(0, 0, 1); case Y -> new Vec3(1, 0, 0); case Z -> new Vec3(0, 1, 0); };
        int way = backwards ? -1 : 1, steps = 14;
        double rim = layer == 0 ? .018 : 0;
        var base = face.getUnitVec3().scale(.506 + .006 * layer);
        for (int i = 0; i < steps; i++) {
            double a = way * Math.toRadians(20 + 16 * i - (i == 0 ? rim * 160 : 0)), b = way * Math.toRadians(20 + 16 * (i + 1));
            quad(out, pose, layer, ring(base, u, v, a, .30 - rim), ring(base, u, v, a, .39 + rim), ring(base, u, v, b, .39 + rim), ring(base, u, v, b, .30 - rim));
        }
        double neck = way * Math.toRadians(244 - rim * 60), tip = way * Math.toRadians(279 + rim * 160);
        var point = ring(base, u, v, tip, .345);
        quad(out, pose, layer, ring(base, u, v, neck, .22 - rim * 1.6), ring(base, u, v, neck, .47 + rim * 1.6), point, point);
    }

    private static Vec3 ring(Vec3 base, Vec3 u, Vec3 v, double angle, double radius) {
        return base.add(u.scale(radius * Math.cos(angle))).add(v.scale(radius * Math.sin(angle)));
    }

    private static void exit(VertexConsumer out, PoseStack.Pose pose, int layer, Direction face, Direction side) {
        var along = side.getUnitVec3();
        var across = along.cross(face.getUnitVec3());
        double rim = layer == 0 ? .018 : 0;
        var base = face.getUnitVec3().scale(.506 + .006 * layer);
        quad(out, pose, layer, at(base, along, across, .10 - rim, -.05 - rim), at(base, along, across, .10 - rim, .05 + rim),
                at(base, along, across, .28, .05 + rim), at(base, along, across, .28, -.05 - rim));
        var tip = at(base, along, across, .46 + rim * 1.4, 0);
        quad(out, pose, layer, at(base, along, across, .28 - rim, -.14 - rim * 1.8), at(base, along, across, .28 - rim, .14 + rim * 1.8), tip, tip);
    }

    private static Vec3 at(Vec3 base, Vec3 along, Vec3 across, double a, double b) { return base.add(along.scale(a)).add(across.scale(b)); }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, int layer, Vec3... corners) {
        for (var c : corners) out.addVertex(pose, (float) c.x, (float) c.y, (float) c.z).setColor(layer == 0 ? 0xff3b1f14 : 0xffd08a5a);
    }
}
