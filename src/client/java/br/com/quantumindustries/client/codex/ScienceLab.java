package br.com.quantumindustries.client.codex;

import br.com.quantumindustries.client.gui.EfficiencyGraph;
import br.com.quantumindustries.facility.OperatingCurve;
import br.com.quantumindustries.facility.Synchrotron;
import br.com.quantumindustries.facility.PositronTrap;
import br.com.quantumindustries.facility.FissionPlant;
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.ReconstructionChamber;
import br.com.quantumindustries.facility.PrecisionLine;
import br.com.quantumindustries.facility.IsotopeCascade;
import br.com.quantumindustries.facility.FusionPlant;
import br.com.quantumindustries.facility.SorptionColumn;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import static br.com.quantumindustries.client.codex.CodexTheme.*;

/** Local experiments use the server's equations and never change a placed machine. */
public final class ScienceLab {
    private static final Map<String, Trial> TRIALS = Map.ofEntries(
            Map.entry("synchrotron", new Trial(Synchrotron.settingsCount(), (step, cold) ->
                    Synchrotron.model(step, cold ? 100 : 91))),
            Map.entry("positron_trap", new Trial(PositronTrap.settingsCount(), (step, cold) ->
                    PositronTrap.model(step, cold ? 100 : 91))),
            Map.entry("fission_plant", new Trial(FissionPlant.settingsCount(), (step, cold) ->
                    FissionPlant.model(step, cold ? 296 : 336))),
            Map.entry("calibration_chamber", new Trial(Calibration.settingsCount(), (step, cold) ->
                    Calibration.model(step, cold))),
            Map.entry("matrioshka_brain", new Trial(MatrioshkaBrain.settingsCount(), (step, cold) ->
                    MatrioshkaBrain.model(step + 2, cold))),
            Map.entry("reconstruction_chamber", new Trial(ReconstructionChamber.settingsCount(), (step, cold) ->
                    ReconstructionChamber.model(step, cold))),
            Map.entry("precision_line", new Trial(PrecisionLine.settingsCount(), (step, cold) ->
                    PrecisionLine.model(step, cold))),
            Map.entry("isotope_cascade", new Trial(IsotopeCascade.settingsCount(), (step, cold) ->
                    IsotopeCascade.model(step, cold, false))),
            Map.entry("fusion_plant", new Trial(FusionPlant.settingsCount(), (step, cold) ->
                    FusionPlant.model(step, cold))),
            Map.entry("sorption_column", new Trial(SorptionColumn.settingsCount(), (step, cold) ->
                    SorptionColumn.model(step, SorptionColumn.halfPressure(cold ? 2 : 0, 2))))
    );
    private record Trial(int steps, BiFunction<Integer, Boolean, OperatingCurve> response) {}
    private static final class Setting {
        private int step;
        private boolean cold;
    }
    private final Map<String, Setting> settings = new HashMap<>();

    private static Component tr(String key) { return Component.translatable("gui.quantumindustries.lab." + key); }

    public boolean draw(GuiGraphicsExtractor g, Font font, String id, int x, int y, double mx, double my) {
        var trial = TRIALS.get(id);
        if (trial == null) return false;
        var state = settings.computeIfAbsent(id, key -> new Setting());
        var curve = trial.response.apply(state.step, state.cold);
        drawPanel(g, x, y, 304, 230);
        drawScaledBoldText(g, font, tr(id + ".title").getString(), x + 12, y + 11, 1f, CYAN);
        g.fill(x + 12, y + 24, x + 292, y + 25, CYAN_LINE);
        lines(g, font, id + ".science", x + 12, y + 31, TEXT);
        g.fill(x + 12, y + 66, x + 136, y + 134, 0xff0e1c24);
        EfficiencyGraph.draw(g, curve, x + 20, y + 74, 107, 40);
        String high = Integer.toString(curve.maximum());
        g.text(font, Integer.toString(curve.minimum()), x + 18, y + 120, MUTED, false);
        g.text(font, high, x + 131 - font.width(high), y + 120, MUTED, false);
        g.text(font, curve.reading(), x + 147, y + 71, CYAN, false);
        g.text(font, Component.translatable("gui.quantumindustries.qui.curve.yield").append("  " + curve.percent() + "%"),
                x + 147, y + 88, AMBER, false);
        for (int i = 0; i < 3; i++) {
            int px = x + 146 + 26 * i, py = y + 107, w = i == 2 ? 94 : 23;
            boolean active = i == 2 && state.cold;
            boolean enabled = i == 2 || (i == 0 ? state.step > 0 : state.step < trial.steps - 1);
            boolean over = enabled && mx >= px && mx < px + w && my >= py && my < py + 21;
            drawTab(g, px, py, w, 21, active, over);
            String label = i == 2 ? tr(active ? "on" : "off").getString() : i == 0 ? "–" : "+";
            g.text(font, label, px + (w - font.width(label)) / 2, py + 7, enabled ? TEXT : MUTED, false);
        }
        g.text(font, tr("goal"), x + 12, y + 143, EMERALD, false);
        lines(g, font, id + ".task", x + 12, y + 157, TEXT);
        lines(g, font, id + ".game", x + 12, y + 191, AMBER);
        return true;
    }
    private static void lines(GuiGraphicsExtractor g, Font font, String key, int x, int y, int ink) {
        for (var line : font.split(tr(key), 280)) {
            g.text(font, line, x, y, ink, false);
            y += 10;
        }
    }
    public boolean click(String id, double mx, double my) {
        var trial = TRIALS.get(id);
        if (trial == null || my < 107 || my >= 128) return false;
        var state = settings.computeIfAbsent(id, key -> new Setting());
        if (mx >= 146 && mx < 169) state.step = Math.max(0, state.step - 1);
        else if (mx >= 172 && mx < 195) state.step = Math.min(trial.steps - 1, state.step + 1);
        else if (mx >= 198 && mx < 292) state.cold = !state.cold;
        else return false;
        return true;
    }
}
