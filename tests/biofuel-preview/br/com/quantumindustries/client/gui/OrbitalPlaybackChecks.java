package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.StellarProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.lwjgl.glfw.GLFW;

/** Deterministic clock checks before the mouse-driven observatory test. */
public final class OrbitalPlaybackChecks {
    private OrbitalPlaybackChecks() {}
    public static void verify() {
        var p = new OrbitalPlayback();
        p.observe(0, 0, 10, 0);
        p.replay();
        check(p.live() && p.position() == 0, "future construction");
        p.observe(165, 161.5f, 23999.5f, .5f);
        check(p.live() && p.position() == 161.5f, "shared interpolation");
        p.toggle();
        p.tick();
        p.observe(170, 166, 0, .25f);
        check(p.paused() && p.position() == 161.5f && p.time() == 23999.5f, "freeze at day boundary");
        p.seek(40);
        check(p.time() == 8 && p.position() == 170, "step past midnight");
        p.seek(-40);
        check(p.time() == 23968 && p.position() == 130, "step back across midnight");
        p.replay();
        for (int i = 0; i < 120; i++) {
            p.tick();
            p.observe(170, 170, 450 - i, .25f);
            p.observe(170, 170, 450 - i, .25f);
        }
        check(!p.live() && !p.paused() && p.position() == 120, "independent clock, repeated frame");
        p.toggle();
        p.seek(-40);
        check(p.paused() && p.position() == 80 && p.time() == 80, "back two seconds");
        p.seek(40);
        p.toggle();
        p.tick();
        p.observe(170, 170, 60, 1);
        p.observe(170, 170, 59, .75f);
        check(p.position() == 121.75f && !p.paused(), "resume and fractional time");
        p.seek(400);
        check(p.paused() && p.position() == 170, "upper bound");
        p.seek(-400);
        check(p.paused() && p.position() == 0, "lower bound");
        p.select(4, 201, 244, 350);
        check(p.selected() == -1 && p.position() == 0, "no future builder");
        p.select(0, 41, 79, 198);
        check(p.selected() == 0 && p.position() == 51 && !p.live() && !p.paused(), "follow an earlier route");
        p.select(0, 41, 79, 198);
        check(p.selected() == -1 && p.position() == 51, "close tracking in place");
        p.select(0, 41, 79, 198);
        p.seek(100);
        p.select(1, 71, 107, 226);
        check(p.selected() == 1 && p.position() == 81 && !p.paused(), "see a new approach when switching builders");
        p.observe(5, 3, 11, .5f);
        check(p.live() && p.position() == 3 && p.selected() == -1, "lower saved progress");
    }
    public static void scrub(Minecraft game, boolean complete) {
        var screen = game.screen;
        var rail = screen.children().stream().filter(OrbitalTimeline.class::isInstance)
                .map(OrbitalTimeline.class::cast).findFirst().orElseThrow();
        double cx = screen.width / 2d, cy = screen.height / 2d;
        double scale = Math.min(1d, Math.min((screen.width - 4d) / 416, (screen.height - 4d) / 282));
        double y = cy + (rail.getY() + 5 - cy) * scale;
        double x = cx + (rail.getX() - cx) * scale;
        var left = new MouseButtonInfo(0, 0);
        var down = new MouseButtonEvent(x + 4 * scale, y, left);
        check(screen.mouseClicked(down, false), "rail focus");
        check(rail.frame() == 10, "absolute click");
        var drag = new MouseButtonEvent(x + 220 * scale, y, left);
        check(screen.mouseDragged(drag, drag.x() - down.x(), 0), "drag past end");
        int high = rail.frame();
        check(complete ? high == StellarProgress.FINISHED : high > 0 && high < StellarProgress.FINISHED,
                "drag bound on confirmed construction");
        var portal = new MouseButtonEvent(x + 16 * scale, y, left);
        check(screen.mouseDragged(portal, portal.x() - drag.x(), 0) && rail.frame() == 38, "drag into portal");
        screen.mouseReleased(portal);
        check(screen.mouseScrolled(portal.x(), portal.y(), 0, 1) && rail.frame() == 39, "wheel step");
        check(screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_LEFT, 0, 0)) && rail.frame() == 38, "left step");
        if (complete) {
            check(screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_HOME, 0, 0)) && rail.frame() == 0, "start");
            check(screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_END, 0, 0)) && rail.frame() == 420, "end");
        }
    }
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError("Observatory playback: " + label);
    }
}
