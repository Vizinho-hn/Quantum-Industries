package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.ConstructionCrew;
import br.com.quantumindustries.facility.ConstructionDock;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.menu.FacilityMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** A connected survival player launches the crew, changes stock in flight and clears the site. */
final class ConstructionPreview extends FactoryScene<ConstructionPreview.View> {
    enum View { PLAN, WAITING, BILL, SUPPLIED, RETURN, CARGO, DISPATCH, PAUSED, OBSTRUCTION, FIRST, FINAL, BUILT }
    private Facility machine;
    private ConstructionDock bay;
    private int total;
    private volatile boolean ready;
    private ItemStack withdrawn;
    private boolean missed, refilled;
    ConstructionPreview() { super(View.values()); }
    @Override protected int duration(View v) { return ready ? 0 : 1000; }
    @Override protected boolean screen(View v) {
        return switch (v) { case PLAN, WAITING, BILL, SUPPLIED, RETURN, CARGO, DISPATCH, PAUSED, OBSTRUCTION -> true; default -> false; };
    }
    @Override protected boolean clip(View v) { return !screen(v); }
    @Override protected String result() { return "Survival, UI, mid-flight withdrawal, pause, obstruction, " + total + " deliveries"; }
    private int count() {
        int n = 0;
        for (int i = 0; i < bay.getContainerSize(); i++) n += bay.getItem(i).getCount();
        return n;
    }

    static void stock(Facility core, net.minecraft.world.Container dock) {
        int s = 0;
        for (var entry : core.plan().materials().entrySet()) {
            int n = entry.getValue();
            while (n > 0) {
                var part = new ItemStack(entry.getKey());
                int batch = Math.min(part.getMaxStackSize(), n);
                if (s >= dock.getContainerSize()) throw new AssertionError("dock overflow");
                dock.setItem(s++, part.copyWithCount(batch));
                n -= batch;
            }
        }
    }

    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        ready = false;
        switch (v) {
            case PLAN -> {
                menu(p);
                place(level, ORIGIN.below(), ModBlocks.CONSTRUCTION_DOCK.get());
                place(level, ORIGIN, ModBlocks.CALIBRATION_CHAMBER.get());
                machine = (Facility) level.getBlockEntity(ORIGIN);
                bay = (ConstructionDock) level.getBlockEntity(ORIGIN.below());
                total = machine.plan().required();
                check(p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && machine.bind(p), "operator");
                p.getInventory().setItem(0, new ItemStack(machine.plan().cells().getFirst().block(), 7));
            }
            case BILL -> {
                check(machine.crew().state() == ConstructionCrew.State.RESTOCK && count() == 0, "empty dock");
                check(machine.command(p, PAUSE), "hold for loading");
                stock(machine, p.getInventory());
                p.getInventory().getItem(0).grow(7);
            }
            case RETURN -> {
                check(count() == total && p.getInventory().getItem(0).getCount() == 7, "only deficits transferred");
                check(!machine.command(p, SUPPLY) && count() == total, "no overstock");
            }
            case DISPATCH -> {
                check(p.containerMenu instanceof ChestMenu, "dock shortcut");
                p.closeContainer();
                click(p, ORIGIN);
            }
            case PAUSED -> {
                check(!machine.crew().active() && machine.matched() == 0, "nothing placed during pause");
                bay.setItem(0, withdrawn);
            }
            case OBSTRUCTION -> {
                place(level, machine.plan().cells().getFirst().pos(), Blocks.GOLD_BLOCK);
                check(machine.command(p, DEPLOY), "restart");
            }
            case FIRST -> {
                p.closeContainer();
                var pos = machine.plan().cells().getFirst().pos();
                check(level.getBlockState(pos).is(Blocks.GOLD_BLOCK) && count() == total, "obstruction preserved");
                level.removeBlock(pos, false);
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        var crew = machine.crew();
        if (v == View.PLAN && age == 8) click(p, ORIGIN);
        if (v == View.DISPATCH && crew.size() == 2 && withdrawn == null) {
            check(!machine.command(p, BUILD) && !machine.command(p, LARGER) && !machine.command(p, START), "busy");
            withdrawn = bay.removeItem(0, 1);
            check(!withdrawn.isEmpty(), "in-flight withdrawal");
            check(machine.command(p, PAUSE), "pause in flight");
        }
        if (v == View.FIRST && crew.size() > 0 && !missed) {
            check(crew.target(1).block().asItem() == bay.getItem(0).getItem(), "inlet dispatched");
            withdrawn = bay.removeItem(0, 1);
            missed = true;
        }
        if (missed && !refilled && crew.state() == ConstructionCrew.State.RESTOCK) {
            check(level.isEmptyBlock(machine.plan().cells().getFirst().pos()), "no unpaid delivery");
            bay.setItem(0, withdrawn);
            refilled = true;
        }
        if (v == View.BUILT && age == 93) {
            check(machine.complete() && !machine.enabled() && !machine.crew().active(), "automatic stop");
            check(machine.plan().scan(level, p.getUUID()).ready() && bay.isEmpty(), "every part at its destination");
            check(p.getInventory().getItem(0).getCount() == 7, "personal inventory untouched");
            check(!machine.command(p, DEPLOY), "no duplicate job");
        }
        if (!screen(v)) {
            check(count() + machine.matched() + (missed && !refilled ? 1 : 0) == total, "material balance");
            int t = Math.min(90, age);
            camera(p, ORIGIN.north(), v == View.BUILT ? 4.2 : 5.2, v == View.FIRST ? 144 + .35f*t : 157 + .28f*t,
                    15, v == View.BUILT ? 1.5 : 1.65);
        }
        ready = switch (v) {
            case PLAN -> age >= 27 && p.containerMenu instanceof FacilityMenu;
            case WAITING -> age >= 32 && crew.state() == ConstructionCrew.State.RESTOCK;
            case BILL, RETURN -> age >= 16;
            case SUPPLIED -> age >= 24 && count() == total;
            case CARGO -> age >= 20 && p.containerMenu instanceof ChestMenu;
            case DISPATCH -> age >= 22 && withdrawn != null;
            case PAUSED -> age >= 24 && !crew.active() && count() == total;
            case OBSTRUCTION -> age >= 26 && crew.state() == ConstructionCrew.State.CLEAR;
            case FIRST -> missed && !refilled && machine.matched() >= 1 && crew.size() > 0 && crew.fraction(0) > .5f;
            case FINAL -> refilled && machine.matched() >= 8 && crew.size() > 0 && crew.fraction(0) > .63f;
            case BUILT -> age > 95 && machine.complete();
        };
        check(age < 260, "stalled " + machine.matched() + " " + crew.state());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return game.screen == null;
        if (v == View.CARGO && game.screen instanceof ContainerScreen) return true;
        if (!(game.screen instanceof FacilityScreen)) return false;
        if (v == View.WAITING || v == View.DISPATCH) press(game, "facility.deploy");
        if (v == View.BILL) press(game, "facility.bill");
        if (v == View.SUPPLIED) press(game, "facility.supply");
        if (v == View.RETURN) press(game, "facility.drawing");
        if (v == View.CARGO) press(game, "facility.dock");
        return true;
    }
}
