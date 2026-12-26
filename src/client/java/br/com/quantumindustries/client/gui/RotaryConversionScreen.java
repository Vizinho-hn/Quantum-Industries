package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.GeneratorModel;
import br.com.quantumindustries.mechanical.StopReason;
import br.com.quantumindustries.menu.RotaryConversionMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.block.entity.RotaryConversionBlockEntity.*;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class RotaryConversionScreen extends QuiConversionScreen<RotaryConversionMenu> {
    public RotaryConversionScreen(RotaryConversionMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.generator
                ? ModBlocks.ELECTROMAGNETIC_GENERATOR.get() : ModBlocks.ELECTRIC_MOTOR.get());
    }

    @Override protected void init() {
        super.init();
        if (page != Page.PORTS) {
            tab("drive.on", null, 270, 66, 51, 17, menu::enabled, () -> setEnabled(true));
            tab("drive.off", null, 325, 66, 52, 17, () -> !menu.enabled(), () -> setEnabled(false));
        }
    }

    private void setEnabled(boolean enabled) {
        if (minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                    enabled ? RotaryConversionMenu.ENABLE : RotaryConversionMenu.DISABLE);
    }

    @Override String port(Direction face, Direction front) {
        if (face == front.getClockWise()) return menu.generator ? "drive.input_shaft" : "thermal.output_shaft";
        if (face == front.getCounterClockWise()) return menu.generator ? "drive.fe_out" : "drive.fe_in";
        return "fixed";
    }

    private String status() {
        if (!menu.enabled()) return "steam.disabled";
        if (menu.tripped()) return "drive.overheat";
        if (menu.stopReason() != StopReason.NONE && menu.stopReason() != StopReason.NO_SOURCE)
            return "thermal.blocked";
        if (!menu.generator) {
            if (menu.power() > 0 || menu.mechanical() > 0) return "running";
            return menu.rpmTenths() == 0 ? "drive.no_power" : "steam.coasting";
        }
        if (menu.energy() >= menu.capacity() && menu.capacity() > 0) return "output_full";
        if (menu.field() == 0 && menu.excitation() < GeneratorModel.FIELD_START) return "drive.no_field";
        if (menu.rpmTenths() == 0) return "drive.no_shaft";
        if (GeneratorModel.netRate(menu.rpmTenths() / 10d) == 0) return "drive.speed_range";
        return menu.power() > 0 ? "drive.generating" : "drive.spinning";
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        String status = status();
        int tint = switch (status) {
            case "drive.generating", "running" -> GOOD;
            case "drive.speed_range", "drive.no_field", "drive.no_power" -> POWER;
            case "drive.overheat", "thermal.blocked" -> HOT;
            default -> IDLE;
        };
        frame(g, tr(status), tint);
        if (page == Page.PORTS) {
            drawPorts(g);
        } else {
            controls(g);
            String flow = menu.generator ? "drive.generated" : "drive.consumed";
            String rate = menu.power() + " FE/t";
            switch (page) {
                case MONITOR -> {
                    meterCard(g, 46, "energy", menu.energy() + " / " + menu.capacity() + " FE",
                            menu.energy(), menu.capacity(), POWER,
                            tr(menu.generator ? "drive.max_power" : "drive.cost", menu.generator ? GENERATOR_MAX : MOTOR_COST));
                    int speed = Math.abs(menu.rpmTenths());
                    meterCard(g, 119, "steam.rotation", decimal(speed / 10d) + " RPM", speed,
                            menu.limitTenths(), MECHANICAL, menu.generator ? tr("drive.band")
                                    : tr("steam.max_speed", decimal(menu.limitTenths() / 10d) + " RPM"));
                    preview(g, 32, tr(flow), rate, menu.generator ? GOOD : POWER);
                }
                case SUPPLY -> {
                    section(g, "drive.setup");
                    Direction front = front();
                    hint(g, 0, new ItemStack(ModItems.COPPER_BUSBAR.get()), port(front.getCounterClockWise(), front),
                            tr(menu.generator ? "drive.cable_out" : "drive.cable_in", direction(front.getCounterClockWise())));
                    hint(g, 1, new ItemStack(ModItems.MECHANICAL_SHAFT_BLOCK.get()), port(front.getClockWise(), front),
                            tr(menu.generator ? "drive.shaft_in" : "drive.shaft_out", direction(front.getClockWise())));
                    if (menu.generator)
                        hint(g, 2, new ItemStack(ModItems.EXCITATION_COIL.get()), "drive.start",
                                tr("drive.charge", GeneratorModel.FIELD_START));
                    else
                        hint(g, 2, new ItemStack(ModItems.LEAD_ACID_ACCUMULATOR.get()), "drive.consumed",
                                tr("drive.supply", MOTOR_COST, MOTOR_CAPACITY));
                }
                case DIAGNOSTICS -> {
                    section(g, "diagnostics");
                    row(g, 0, tr("status"), tr(status), tint);
                    row(g, 1, flow, rate, POWER);
                    row(g, 2, "steam.rotation", decimal(menu.rpmTenths() / 10d) + " RPM", MECHANICAL);
                    row(g, 3, menu.generator ? "drive.load" : "steam.capacity", menu.mechanical() + " UM", MECHANICAL);
                    if (menu.generator) row(g, 4, "drive.heat", menu.heat() + " / " + GeneratorModel.MAX_HEAT, HOT);
                    else row(g, 4, "energy", menu.energy() + " / " + menu.capacity() + " FE", POWER);
                    row(g, 5, tr("thermal.qks_network"), Component.translatable("gui.quantumindustries.mechanical.stop_reason."
                            + menu.stopReason().name().toLowerCase(Locale.ROOT)), TEXT);
                }
                default -> {}
            }
        }
        finish(g, mx, my, pt);
    }

    private void controls(GuiGraphicsExtractor g) {
        panelAt(g, 263, 46, 121, 44);
        fitted(g, tr("drive.switch"), 270, 53, 107, .92f, MUTED);
        panelAt(g, 263, 93, 121, 95);
        int limit = menu.generator ? GENERATOR_LOAD : MOTOR_CAPACITY * menu.gear();
        fitted(g, tr(menu.generator ? "drive.load" : "steam.capacity"), 270, 100, 107, .92f, MUTED);
        value(g, menu.mechanical() + " / " + limit + " UM", 270, 112, MECHANICAL);
        bar(g, 270, 125, 107, 7, menu.mechanical(), limit, MECHANICAL);
        if (menu.generator) {
            boolean excited = menu.field() > 0;
            int field = excited ? menu.field() : menu.excitation();
            int max = excited ? GeneratorModel.MAX_FIELD : GeneratorModel.FIELD_START;
            fitted(g, tr(excited ? "drive.field" : "drive.start"), 270, 140, 107, .91f, MUTED);
            value(g, field + " / " + max + (excited ? "" : " FE"), 270, 152, ACCENT);
            bar(g, 270, 165, 107, 7, field, max, ACCENT);
            if (menu.tripped()) {
                String help = Math.abs(menu.rpmTenths()) > 650 ? "drive.reduce" : "drive.cool";
                fitted(g, tr(help), 270, 176, 107, .83f, HOT);
            }
        } else {
            fitted(g, tr("drive.autonomy"), 270, 140, 107, .91f, MUTED);
            value(g, decimal((menu.energy() / MOTOR_COST) / 20d) + " s", 270, 153, POWER);
            if (menu.governed())
                fitted(g, menu.gear() == 1 ? tr("drive.governor_idle") : tr("drive.governor", menu.gear(), menu.governorDebit()),
                        270, 171, 107, .85f, menu.gear() == 1 ? IDLE : ACCENT);
            else fitted(g, tr("drive.buffer_only"), 270, 171, 107, .85f, IDLE);
        }
    }
}
