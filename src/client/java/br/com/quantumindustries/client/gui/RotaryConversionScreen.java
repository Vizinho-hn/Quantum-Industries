package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.mechanical.StopReason;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.GeneratorModel;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.menu.RotaryConversionMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.block.entity.RotaryConversionBlockEntity.*;
import static br.com.quantumindustries.menu.RotaryConversionMenu.Layout.*;

/** The motor reads from power to shaft and the alternator from shaft to power. */
public final class RotaryConversionScreen extends PanelScreen<RotaryConversionMenu> {
    public RotaryConversionScreen(RotaryConversionMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.generator
                ? ModBlocks.ELECTROMAGNETIC_GENERATOR.get() : ModBlocks.ELECTRIC_MOTOR.get(), WIDTH, HEIGHT);
    }

    @Override protected void init() {
        super.init();
        if (page() != Page.MAIN) return;
        key("drive.on", SWITCH_X, SWITCH_Y, 44, menu::enabled, () -> press(RotaryConversionMenu.ENABLE));
        key("drive.off", SWITCH_X + 44, SWITCH_Y, 44, () -> !menu.enabled(), () -> press(RotaryConversionMenu.DISABLE));
    }

    @Override protected Port fixedPort(Direction side) {
        if (side == front().getClockWise())
            return menu.generator ? new Port("drive.input_shaft", ConnectionMode.PULL) : new Port("thermal.output_shaft", ConnectionMode.PUSH);
        if (side != front().getCounterClockWise()) return null;
        return menu.generator ? new Port("drive.fe_out", ConnectionMode.PUSH) : new Port("drive.fe_in", ConnectionMode.PULL);
    }

    private Component status() {
        if (!menu.enabled()) return tr("steam.disabled");
        if (menu.tripped()) return tr("drive.overheat");
        if (menu.stopReason() != StopReason.NONE && menu.stopReason() != StopReason.NO_SOURCE) return tr("thermal.blocked");
        if (!menu.generator) return menu.power() > 0 || menu.mechanical() > 0 ? null : tr(menu.rpmTenths() == 0 ? "drive.no_power" : "steam.coasting");
        if (menu.energy() >= menu.capacity() && menu.capacity() > 0) return tr("bio.full");
        if (menu.field() == 0 && menu.excitation() < GeneratorModel.FIELD_START) return tr("drive.no_field");
        if (menu.rpmTenths() == 0) return tr("drive.no_shaft");
        return GeneratorModel.netRate(menu.rpmTenths() / 10d) == 0 ? tr("drive.speed_range") : null;
    }

    private String speed() { return decimal(Math.abs(menu.rpmTenths()) / 10d) + " RPM"; }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        int power = menu.generator ? RIGHT_X : LEFT_X, shaft = menu.generator ? LEFT_X : RIGHT_X;
        int tube = power + (LEFT_W - 11) / 2;
        tube(g, tube, LEFT_Y, menu.energy(), menu.capacity());
        labelMiddle(g, Component.literal(speed()), shaft, LEFT_Y + 12, LEFT_W, look.pencil());
        labelMiddle(g, Component.literal(menu.mechanical() + " UM"), shaft, LEFT_Y + 23, LEFT_W, look.soft());
        labelMiddle(g, Component.literal(menu.power() + " FE/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        arrow(g, PROGRESS_X, PROGRESS_Y, menu.generator ? menu.power() : Math.abs(menu.rpmTenths()), menu.generator ? GENERATOR_MAX : menu.limitTenths());
        footer(g, STATUS_X, STATUS_Y, STATUS_W, status());
        if (over(tube, LEFT_Y, 11, LEFT_H, mx, my)) energyHint(g, menu.energy(), menu.capacity(), String.valueOf(menu.power()));
        else if (over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my))
            tooltip(g, menu.generator ? tr("drive.band") : tr("steam.max_speed", decimal(menu.limitTenths() / 10d) + " RPM"));
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        row(g, 0, tr("steam.rotation"), speed());
        if (menu.generator) {
            row(g, 1, tr("drive.load"), menu.mechanical() + " / " + GENERATOR_LOAD + " UM");
            boolean excited = menu.field() > 0;
            row(g, 2, tr(excited ? "drive.field" : "drive.start"), excited ? menu.field() + " / " + GeneratorModel.MAX_FIELD
                    : menu.excitation() + " / " + GeneratorModel.FIELD_START + " FE");
            row(g, 3, tr("drive.heat"), menu.heat() + " / " + GeneratorModel.MAX_HEAT);
        } else {
            row(g, 1, tr("steam.capacity"), menu.mechanical() + " / " + MOTOR_CAPACITY * menu.gear() + " UM");
            row(g, 2, tr("drive.consumed"), menu.power() + " FE/t");
            row(g, 3, menu.governed() ? tr("panel.governor") : tr("drive.autonomy"), menu.governed()
                    ? "×" + menu.gear() + " · " + menu.governorDebit() + " FE/t" : decimal(menu.energy() / MOTOR_COST / 20d) + " s");
        }
        row(g, 4, tr("panel.energy"), menu.energy() + " / " + menu.capacity() + " FE");
        footer(g, STATUS_X, STATUS_Y, STATUS_W, null);
    }
}
