package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.OrbitalPanel;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** Survival. One blank, a sealed eight-panel cassette, and a reload with a partial exposure. */
final class PanelRestart extends PlantRestart {
    private Calibration chamber;
    private ServiceHatch input, power, output, tank;
    private int phase, lot;
    private long sent;

    PanelRestart(ServerLevel level) { super(level); }
    @Override protected void start() {
        user = player("Polarizer");
        chamber = resumed ? (Calibration) level.getBlockEntity(ORIGIN)
                : build(ORIGIN, ModBlocks.CALIBRATION_CHAMBER.get(), Calibration.class, 0, false);
        var ports = chamber.plan().scan(level, user.getUUID());
        power = ports.port(FE_INLET);
        tank = ports.port(CRYOGENIC_INLET);
        input = ports.port(MATERIAL_INLET);
        output = ports.port(MATERIAL_OUTLET);
        if (!resumed) {
            check(chamber.efficiency() == 65, "default exposure");
            check(chamber.configure(user, 6) && chamber.efficiency() == 91, "parallel axes");
            check(chamber.configure(user, chamber.settings()) && chamber.efficiency() == 100, "cold sensor");
            check(chamber.configure(user, 12) && chamber.efficiency() == 72, "past alignment");
            check(Calibration.intensity(-90, true) == 0 && Calibration.intensity(90, false) == 0, "crossed axes");
            for (int i = 0; i <= 90; i++) {
                check(Calibration.intensity(i, true) == Calibration.intensity(-i, true)
                        && Calibration.intensity(i, true) >= Calibration.intensity(i + 1, true), "physical limits " + i);
            }
            check(!chamber.configure(user, 14) && !chamber.configure(player("Visitor"), 3), "setting authority");
            check(chamber.configure(user, 0) && chamber.configure(user, chamber.settings()), "original settings");
            check(input.supply(new ItemStack(ModItems.PANEL_BLANK.get())), "one blank");
            check(tank.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 3)), "three cylinders");
        } else {
            lot = OrbitalPanel.lot(output.product());
            check(lot >= 100000 && lot == chamber.lot(), "uncollected lot");
            check(output.product().getCount() == 1 && chamber.specimen().is(ModItems.PANEL_PACK.get()), "custody");
            check(chamber.efficiency() == 100 && chamber.coolingEnabled(), "saved analyzer");
            check(chamber.cost() == 1200 + chamber.readings() * 210L && chamber.used() == 500 + chamber.readings() * 100L,
                    "saved debits");
            check(chamber.progress() % 20 > 0 && chamber.readings() == 4, "partial light exposure");
            sent = chamber.cost() + power.energy();
        }
    }
    @Override protected boolean tick() {
        sent += power.receiveEnergy(300);
        if (!resumed) {
            if (phase == 0 && chamber.cycles() == 1) {
                check(chamber.cost() == 1200 && chamber.used() == 500 && chamber.readings() == 10, "one panel tariff");
                check(output.product().getCount() == 1 && OrbitalPanel.lot(output.product()) == chamber.lot(), "lot stamp");
                check(chamber.configure(user, 6) && chamber.configure(user, chamber.settings()), "align cassette");
                check(input.supply(new ItemStack(ModItems.PANEL_PACK.get())), "cassette");
                phase = 1;
            }
            if (phase == 1 && chamber.panels() == 8 && chamber.readings() == 4 && chamber.progress() % 20 > 0) {
                check(input.stock().isEmpty() && chamber.pauses() == 0, "one cassette, no pauses");
                return true;
            }
        } else if (phase == 0 && chamber.readings() == 6 && chamber.progress() % 20 > 0) {
            check(chamber.command(user, STOP), "pause");
            check(chamber.pauses() == 1 && chamber.progress() == 120, "discard only incomplete exposure");
            check(chamber.used() == 1100 && chamber.cost() == 2460, "payment boundary");
            check(chamber.command(user, START), "resume");
            phase = 1;
        } else if (phase == 1 && chamber.cycles() == 2) {
            check(output.product().getCount() == 9 && OrbitalPanel.lot(output.product()) == lot, "same trace, nine panels");
            check(chamber.specimen().isEmpty() && chamber.readings() == 16 && chamber.cost() == 4560 && chamber.used() == 2100,
                    "sixteen more paid frames");
            check(sent == power.energy() + 4560 && tank.coolant() == 900 && tank.product().getCount() == 3, "balance");
            check(output.takeProduct(64).getCount() == 9, "collect");
            check(input.supply(new ItemStack(ModItems.PANEL_BLANK.get())), "next blank");
            phase = 2;
        } else if (phase == 2 && !chamber.specimen().isEmpty()) {
            check(chamber.command(user, STOP) && chamber.command(user, CLEAR) && !chamber.command(user, CLEAR),
                    "return exactly once");
            check(user.getInventory().countItem(ModItems.PANEL_BLANK.get()) == 1 && chamber.workInProgress().getFirst().isEmpty(),
                    "returned raw blank");
            return true;
        }
        if (ticks >= 610) throw new AssertionError("calibration stalled " + phase + " " + chamber.condition());
        return false;
    }
}
