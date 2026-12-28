package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.facility.AssemblyGuide;
import br.com.quantumindustries.client.gui.BlueprintProbe;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.ConstructionCrew;
import br.com.quantumindustries.facility.ConstructionDock;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.menu.FacilityMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.find;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** Drive a real client through a missing port, a blocked clearance and the final placement. */
final class AssemblyGuidePreview extends FactoryScene<AssemblyGuidePreview.View> {
    enum View { SELECT, PIN, WALK, TURN, RETURN, CHOOSE, FLY, BLOCKED, CLEARANCE, CLEAR, FREE, END }
    private Facility console;
    private ConstructionDock dock;
    private BlockPos gap;
    private Blueprint.Cell port;
    private Blueprint.Cell picked;
    private Blueprint drawing;
    private int stage;
    private volatile boolean ready;

    AssemblyGuidePreview() { super(View.values()); }
    @Override protected boolean screen(View view) { return true; }
    @Override protected boolean clip(View view) {
        return switch (view) {
            case WALK, CLEAR, FREE, END -> true;
            default -> false;
        };
    }
    @Override protected int duration(View view) { return ready ? 0 : 600; }
    @Override protected String result() {
        return "Local waypoint, preserved selection during deliveries, obstruction, automatic dismissal and untouched projector";
    }
    @Override protected void enter(View view, ServerPlayer p, ServerLevel level) {
        ready = false;
        stage = 0;
        switch (view) {
            case SELECT -> {
                menu(p);
                place(level, ORIGIN.below(), ModBlocks.CONSTRUCTION_DOCK.get());
                place(level, ORIGIN, ModBlocks.CALIBRATION_CHAMBER.get());
                console = (Facility)level.getBlockEntity(ORIGIN);
                dock = (ConstructionDock)level.getBlockEntity(ORIGIN.below());
                check(console.bind(p), "owner");
                ConstructionPreview.stock(console, dock);
                gap = console.plan().cells().stream().filter(c -> c.block() == Blocks.AIR).findFirst().orElseThrow().pos();
                level.setBlockAndUpdate(gap, Blocks.GOLD_BLOCK.defaultBlockState());
                port = console.plan().cells().getFirst();
                check(port.face() != null, "port orientation");
            }
            case WALK, CLEAR -> {
                p.closeContainer();
                p.setNoGravity(true);
                camera(p, ORIGIN.north(), 5, view == View.WALK ? 157 : 97, 16, 1.2);
            }
            case TURN -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), -36, 0);
            case RETURN -> menu(p);
            case FLY -> check(console.command(p, Facility.Action.DEPLOY), "launch");
            case FREE -> {
                check(level.getBlockState(gap).is(Blocks.GOLD_BLOCK), "protected obstruction");
                level.removeBlock(gap, false);
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        check(!console.projected() && !console.enabled(), "unwanted machine action");
        if ((v == View.SELECT || v == View.RETURN) && age == 10) click(p, ORIGIN);
        if (v == View.END && console.complete()) check(dock.isEmpty() && !console.crew().active(), "exact delivery");
        ready = switch (v) {
            case SELECT, RETURN -> age >= 25;
            case WALK -> age >= 82;
            case CLEAR -> age >= 70;
            case FLY -> console.matched() >= 2 && age > 25;
            case BLOCKED -> console.crew().state() == ConstructionCrew.State.CLEAR;
            case FREE -> age >= 10;
            case END -> age > 35 && console.complete() && !console.crew().active();
            default -> age >= 17;
        };
        check(age < 370, "did not advance " + console.crew().state());
    }

    @Override protected boolean interact(View v, Minecraft game) {
        if (!(game.level.getBlockEntity(ORIGIN) instanceof Facility machine)) return false;
        var mark = AssemblyGuide.target(machine);
        switch (v) {
            case WALK, TURN, CLEAR, FREE, END -> {
                if (game.screen != null) return false;
                if (v == View.END) return machine.complete() && mark == null;
                if (v == View.FREE) return game.level.isEmptyBlock(gap) && mark != null;
                check(v == View.CLEAR ? mark != null && mark.pos().equals(gap) : port.equals(mark), "wrong waypoint");
                return true;
            }
            default -> {}
        }
        if (game.screen == null || !(game.player.containerMenu instanceof FacilityMenu)) return false;
        switch (v) {
            case SELECT, RETURN -> {
                if (find(game, "model.open") == null) return false;
                press(game, "model.open");
            }
            case PIN, CLEARANCE -> {
                if (stage == 0) {
                    if (find(game, "model.focus") == null) return false;
                    press(game, "model.focus");
                    stage++;
                    return false;
                }
                if (find(game, "model.mark") == null) return false;
                press(game, "model.mark");
                var target = AssemblyGuide.target(machine);
                check(v == View.PIN ? port.equals(target) : target != null && target.pos().equals(gap), "focus");
            }
            case CHOOSE -> {
                if (stage++ == 0) {
                    press(game, "model.single");
                    return false;
                }
                if (stage < 5) return false;
                var aim = BlueprintProbe.aim(game, machine);
                BiofuelPanelPreview.click(game, aim.x(), aim.y(), false);
                drawing = machine.plan();
                picked = aim.expected();
                check(picked.equals(BlueprintProbe.selected(game)), "pin upper part");
            }
            case FLY, BLOCKED -> {
                if (machine.matched() < 2 || v == View.BLOCKED && machine.crew().state() != ConstructionCrew.State.CLEAR) return false;
                check(machine.plan() == drawing, "drawing rebuilt during delivery");
                check(picked.equals(BlueprintProbe.selected(game)) && BlueprintProbe.single(game), "lost view on update");
                if (v == View.BLOCKED) check(mark == null && machine.problem().pos().equals(gap), "completed target");
            }
            default -> {}
        }
        return true;
    }
}
