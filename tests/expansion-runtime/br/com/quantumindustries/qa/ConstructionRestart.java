package br.com.quantumindustries.qa;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.ConstructionCrew;
import br.com.quantumindustries.facility.ConstructionDock;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.HatchBlock;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

import static br.com.quantumindustries.facility.Facility.Action.*;

@EventBusSubscriber(modid = "quantumindustries")
public final class ConstructionRestart extends RestartScene {
    private static boolean claim;
    private static int denied;
    @SubscribeEvent public static void protection(BlockEvent.EntityPlaceEvent event) {
        if (claim) {
            denied++;
            event.setCanceled(true);
        }
    }

    private AssemblyFleet fleet;
    private FakePlayer owner;
    private Facility core;
    private ConstructionDock dock;
    private int phase, total;

    ConstructionRestart(ServerLevel level) { super(level); }
    @Override protected int timeout() { return 3000; }
    private int count() {
        int n = 0;
        for (int i = 0; i < dock.getContainerSize(); i++) n += dock.getItem(i).getCount();
        return n;
    }
    @Override protected void start() {
        owner = player("Builder");
        if (!resumed) {
            place(ORIGIN, ModBlocks.CALIBRATION_CHAMBER.get());
            place(ORIGIN.below(), ModBlocks.CONSTRUCTION_DOCK.get());
        }
        core = (Facility) level.getBlockEntity(ORIGIN);
        dock = (ConstructionDock) level.getBlockEntity(ORIGIN.below());
        total = core.plan().required();
        if (resumed) {
            check(core.crew().active() && core.crew().size() == 0, "resume by survey, not saved positions");
            check(count() == total - 2 && core.ownedBy(owner.getUUID()), "saved inventory and owner");
            return;
        }
        check(core.bind(owner) && !core.command(player("Guest"), DEPLOY), "owner");
        int slot = 0;
        for (var row : core.plan().materials().entrySet()) dock.setItem(slot++, new ItemStack(row.getKey(), row.getValue()));
        check(count() == total, "materials");
        check(!dock.canTakeItemThroughFace(0, dock.getItem(0), Direction.DOWN), "no siphon");
        level.addNewPlayer(owner);
        claim = true;
        check(core.command(owner, DEPLOY), "start work");
        check(!dock.stillValid(player("Guest")) && dock.stillValid(owner), "private stock");
        check(!core.command(owner, DEPLOY) && !core.command(owner, BUILD) && !core.command(owner, FINS), "no racing edits");
    }

    @Override protected boolean tick() {
        if (fleet != null) return fleet.done();
        var crew = core.crew();
        if (!resumed) {
            if (phase == 0 && ticks >= 22) {
                check(denied == 1 && crew.state() == ConstructionCrew.State.DENIED, "protection " + crew.state());
                claim = false;
                check(core.matched() == 0 && count() == total && level.isEmptyBlock(ORIGIN.east()), "cancel restored snapshot");
                check(core.command(owner, DEPLOY), "retry");
                phase = 1;
            } else if (phase == 1 && core.matched() == 2) {
                check(count() == total - 2 && crew.size() == 2, "save while carrying two parts");
                return true;
            }
            check(ticks < 95, "start stalled " + crew.state());
            return false;
        }
        if (ticks == 32) {
            check(crew.state() == ConstructionCrew.State.OWNER && count() == total - 2, "offline pause");
            owner.setPos(ORIGIN.south(72).getCenter());
            level.addNewPlayer(owner);
        }
        if (ticks == 59) {
            check(crew.state() == ConstructionCrew.State.OWNER && count() == total - 2, "out of range");
            owner.setPos(ORIGIN.south(3).getCenter());
            owner.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
        }
        if (ticks == 86) {
            check(crew.state() == ConstructionCrew.State.OWNER && count() == total - 2, "spectator cannot build");
            owner.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        }
        if (ticks > 90 && core.complete()) {
            check(!crew.active() && !core.enabled() && dock.isEmpty(), "stop before power on");
            var survey = core.plan().scan(level, owner.getUUID());
            check(survey.ready() && survey.matched() == total, "no missing parts");
            check(survey.port(HatchBlock.Type.MATERIAL_INLET).ownedBy(owner.getUUID()), "hatch owner");
            check(!core.command(owner, DEPLOY), "complete");
            check(!core.command(player("Guest"), START), "private even after reload");
            var hole = ORIGIN.west();
            level.removeBlock(hole, false);
            check(core.command(owner, DEPLOY) && crew.state() == ConstructionCrew.State.RESTOCK, "repair");
            check(core.command(owner, PAUSE), "manual pause");
            place(hole, Blocks.GOLD_BLOCK);
            check(core.command(owner, DEPLOY) && crew.state() == ConstructionCrew.State.CLEAR, "obstacle");
            check(level.getBlockState(hole).is(Blocks.GOLD_BLOCK), "gold preserved");
            check(core.command(owner, PAUSE), "release work site");
            fleet = new AssemblyFleet(this, owner);
            return false;
        }
        check(ticks < 330, "resume stalled " + crew.state());
        return false;
    }
}
