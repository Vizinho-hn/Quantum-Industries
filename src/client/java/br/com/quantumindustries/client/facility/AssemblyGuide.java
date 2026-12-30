package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.gui.WorkshopTheme;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** A single local waypoint, independent of the console's projector and build queue. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class AssemblyGuide {
    private static final int LIFETIME = 20 * 120, CONFIRM = 30;
    private static AssemblyGuide active;
    private final WeakReference<Facility> console;
    private final Blueprint.Cell cell;
    private final Blueprint plan;
    private final boolean follow;
    private final ItemStack icon;
    private boolean pending;
    private int remaining = LIFETIME, success;

    private AssemblyGuide(Facility core, Blueprint.Cell cell, boolean follow) {
        console = new WeakReference<>(core);
        this.cell = cell;
        this.follow = follow;
        icon = cell.block() == Blocks.AIR ? ItemStack.EMPTY : new ItemStack(cell.block());
        plan = core.plan();
        pending = !satisfied(core);
    }

    public static Blueprint.Cell target(Facility core) {
        return active != null && core != null && active.console.get() == core && active.plan == core.plan()
                ? active.cell : null;
    }

    public static void toggle(Facility core, Blueprint.Cell cell) {
        if (cell == null) {
            if (target(core) != null) active = null;
        } else if (cell.equals(target(core))) active = null;
        else active = new AssemblyGuide(core, cell, false);
    }

    public static boolean following(Facility core) {
        return target(core) != null && active.follow;
    }

    /** Follow only the issue reported by the server. No second survey, commands or extra chunk loads. */
    public static void toggleRoute(Facility core) {
        if (following(core)) active = null;
        else if (core.problem() != null) active = new AssemblyGuide(core, core.problem(), true);
    }

    private boolean satisfied(Facility core) {
        var level = core.getLevel();
        if (level == null || !level.hasChunkAt(cell.pos())) return false;
        if (cell.equals(core.problem()) && core.fault() != Blueprint.Fault.OK) return false;
        return cell.test(level) == Blueprint.Fault.OK && (!cell.optional() || !level.isEmptyBlock(cell.pos()));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { active = null; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var guide = active;
        if (guide == null) return;
        var game = Minecraft.getInstance();
        var core = guide.console.get();
        if (core == null || game.level == null || core.getLevel() != game.level || core.isRemoved()
                || game.player == null || !game.player.isAlive() || target(core) == null
                || !game.level.hasChunkAt(core.getBlockPos()) || game.level.getBlockEntity(core.getBlockPos()) != core) {
            active = null;
            return;
        }
        if (game.isPaused()) return;
        if (--guide.remaining <= 0) { active = null; return; }
        if (guide.follow) {
            var next = core.problem();
            if (next != null && next != guide.cell) {
                active = new AssemblyGuide(core, next, true);
                return;
            }
            if (next == null) {
                if (!core.complete() || ++guide.success >= CONFIRM) active = null;
                return;
            }
            // A locally placed block can still be invalid on the server. Wait for the next survey.
            guide.success = 0;
            return;
        }
        if (!game.level.hasChunkAt(guide.cell.pos())) return;
        if (!guide.satisfied(core)) {
            guide.pending = true;
            guide.success = 0;
        } else if (guide.pending && ++guide.success >= CONFIRM) active = null;
    }

    static int ink(Facility core) {
        return active.color(active.issue(core));
    }

    private Blueprint.Fault issue(Facility core) {
        return cell.equals(core.problem()) ? core.fault() : cell.test(core.getLevel());
    }

    private int color(Blueprint.Fault fault) {
        if (success > 0) return 0x7ef69c;
        return switch (fault) {
            case OK, MISSING -> 0x70f1ff;
            case BORDER, UNLOADED -> 0xc2b2eb;
            default -> 0xff8569;
        };
    }

    @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Identifier.fromNamespaceAndPath("quantumindustries", "assembly_guide"),
                (graphics, delta) -> {
                    var guide = active;
                    if (guide != null) guide.draw(graphics, Minecraft.getInstance());
                });
    }

    private void draw(GuiGraphicsExtractor g, Minecraft game) {
        var core = console.get();
        if (game.player == null || game.level == null || game.options.hideGui || game.screen != null
                || core == null || core.getLevel() != game.level || core.isRemoved() || target(core) == null) return;
        var center = Vec3.atCenterOf(cell.pos());
        var camera = game.gameRenderer.getMainCamera();
        var delta = center.subtract(camera.position());
        int w = g.guiWidth(), h = g.guiHeight();
        if (w < 120 || h < 100) return;
        boolean forward = delta.dot(Vec3.directionFromRotation(camera.xRot(), camera.yRot())) > .1;
        int x, y;
        if (forward) {
            var point = game.gameRenderer.projectPointToScreen(center);
            x = (int)Math.round(Math.clamp((point.x + 1) * .5, -1, 2) * w);
            y = (int)Math.round(Math.clamp((1 - point.y) * .5, -1, 2) * h);
        } else {
            // A point behind the camera projects onto the wrong side. Turn toward it along the shorter arc.
            x = delta.dot(Vec3.directionFromRotation(0, camera.yRot() + 90)) >= 0 ? w : 0;
            y = h / 2;
        }
        var fault = issue(core);
        int color = 0xff000000 | color(fault);
        int meters = (int)Math.round(center.distanceTo(game.player.position()));
        var name = success > 0 ? label("done") : cell.block() == Blocks.AIR ? label("clear") : cell.block().getName();
        var line = Component.literal(meters + " m");
        if (cell.face() != null) {
            var side = Component.translatable("gui.quantumindustries.qui.facility." + cell.face().getName());
            line.append("  •  ").append(fault == Blueprint.Fault.TURN
                    ? Component.translatable("gui.quantumindustries.qui.model.turnTo", side) : side);
        }
        var font = game.font;
        String title = font.plainSubstrByWidth(name.getString(), Math.min(159, w - 59));
        if (follow) line.append("  •  " + core.matched() + "/" + plan.required());
        int inset = icon.isEmpty() ? 7 : 27;
        String status = font.plainSubstrByWidth(line.getString(), w - inset - 32);
        int width = Math.max(font.width(title), font.width(status)) + inset + 5;
        int left = Math.clamp(x - width / 2, 13, w - width - 13);
        // Leave the highlighted block, the arrow and the tip of the guide visible at close range.
        int above = y - 45, below = y + 20;
        if (forward) {
            var head = game.gameRenderer.projectPointToScreen(center.add(0, 1.28, 0));
            var foot = game.gameRenderer.projectPointToScreen(center.add(0, -.68, 0));
            above = Math.min(above, (int)Math.round(Math.clamp((1 - head.y) * .5, -1, 2) * h) - 31);
            below = Math.max(below, (int)Math.round(Math.clamp((1 - foot.y) * .5, -1, 2) * h) + 6);
        }
        int top = Math.clamp(above < 8 && below <= h - 76 ? below : above, 8, h - 76);
        if (x <= 8 || x >= w - 8) top = Math.clamp(y - 13, 8, h - 76);
        // The inspection card occupies the upper left. Jade also uses the top centre.
        if (top < 120 && left < 222) {
            if (below >= 120 && below <= h - 76 && x > 8 && x < w - 8) top = below;
            else if (w - width >= 235 && x > 8) left = Math.max(222, left);
            else top = Math.min(120, h - 76);
        }
        if (top < 56 && left + width > w / 2 - 144 && left < w / 2 + 144) top = 56;
        WorkshopTheme.plate(g, left, top, width, 26);
        g.fill(left + 2, top + 3, left + 4, top + 23, color);
        if (!icon.isEmpty()) g.item(icon, left + 7, top + 5);
        g.text(font, title, left + inset, top + 4, 0xfff4f3e8, false);
        g.text(font, status, left + inset, top + 14, color, false);
        int dx = x < 9 ? -1 : x >= w - 9 ? 1 : 0;
        int dy = dx != 0 ? 0 : y < 8 ? -1 : y > h - 11 ? 1 : 0;
        if (dx != 0 || dy != 0) {
            int tx = dx == 0 ? left + width / 2 : dx > 0 ? w - 4 : 3;
            int ty = dy == 0 ? top + 12 : dy > 0 ? h - 5 : 3;
            for (int j = 0; j < 5; j++) {
                int px = tx - dx * j, py = ty - dy * j;
                int rx = Math.abs(dy) * j, ry = Math.abs(dx) * j;
                g.fill(px - rx, py - ry, px + rx + 1, py + ry + 1, color);
            }
        } else {
            for (int i : new int[]{-1, 1}) for (int j : new int[]{-1, 1}) {
                int px = x + i * 7, py = y + j * 7;
                g.fill(px - (i > 0 ? 3 : 0), py, px + (i < 0 ? 4 : 1), py + 1, color);
                g.fill(px, py - (j > 0 ? 3 : 0), px + 1, py + (j < 0 ? 4 : 1), color);
            }
        }
    }

    private static Component label(String key) {
        return Component.translatable("gui.quantumindustries.qui.model." + key);
    }
}
