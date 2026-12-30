package br.com.quantumindustries.qa;

import br.com.quantumindustries.facility.ConsoleBlock;
import br.com.quantumindustries.facility.ConstructionCrew;
import br.com.quantumindustries.facility.ConstructionDock;
import br.com.quantumindustries.facility.Facility;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import static br.com.quantumindustries.core.ModBlocks.CONSTRUCTION_DOCK;
import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.qa.RestartScene.ORIGIN;

/** Isolated parallel survival sites on five floors. Only this disposable scenario forces their chunks. */
final class AssemblyFleet {
    private record Site(Facility core, ConstructionDock dock, ArrayDeque<ItemStack> supplies) {
        void fill() {
            for (int i = 0; i < dock.getContainerSize() && !supplies.isEmpty(); i++)
                if (dock.getItem(i).isEmpty()) dock.setItem(i, supplies.removeFirst());
        }
    }
    private final List<Site> sites = new ArrayList<>();
    private final RestartScene scene;
    private final ServerPlayer owner;

    AssemblyFleet(RestartScene scene, ServerPlayer owner) {
        this.scene = scene;
        this.owner = owner;
        ServerLevel level = scene.level;
        var blocks = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof ConsoleBlock).toList();
        scene.check(blocks.size() == ConsoleBlock.Type.values().length, "all consoles");
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            BlockPos pos = ORIGIN.offset((i % 3 - 1) * 28, (i / 3 - 2) * 26, -5);
            scene.place(pos, block);
            scene.place(pos.below(), CONSTRUCTION_DOCK.get());
            var core = (Facility) level.getBlockEntity(pos);
            var dock = (ConstructionDock) level.getBlockEntity(pos.below());
            owner.setPos(pos.south(3).getCenter());
            scene.check(core.bind(owner), "bind " + block);
            for (int n = 1; n < core.tiers(); n++) scene.check(core.command(owner, LARGER), "tier " + block);
            for (var cell : core.plan().cells()) level.setChunkForced(cell.pos().getX() >> 4, cell.pos().getZ() >> 4, true);
            var site = new Site(core, dock, new ArrayDeque<>());
            for (var row : core.plan().materials().entrySet()) {
                var item = new ItemStack(row.getKey());
                scene.check(!item.isEmpty(), "material " + row.getKey());
                int n = row.getValue();
                while (n > 0) {
                    int batch = Math.min(n, item.getMaxStackSize());
                    site.supplies.add(item.copyWithCount(batch));
                    n -= batch;
                }
            }
            int stacks = 0;
            while (!site.supplies.isEmpty() && stacks < ConstructionDock.SIZE)
                owner.getInventory().setItem(stacks++, site.supplies.removeFirst());
            scene.check(core.command(owner, SUPPLY) && owner.getInventory().isEmpty(), "manifest " + core.id());
            scene.check(!core.command(owner, SUPPLY), "stocked");
            scene.check(core.command(owner, DEPLOY), "deploy " + block);
            scene.check(!core.command(owner, SMALLER), "cannot resize while assembling");
            System.out.println("ASSEMBLY_SITE " + core.id() + " " + core.plan().required());
            sites.add(site);
        }
        owner.setPos(ORIGIN.south(3).getCenter());
        level.getServer().tickRateManager().setTickRate(160);
    }

    boolean done() {
        var iterator = sites.iterator();
        while (iterator.hasNext()) {
            var site = iterator.next();
            var core = site.core;
            site.fill();
            if (!core.complete()) {
                if (core.crew().state() == ConstructionCrew.State.DENIED || scene.ticks >= scene.timeout())
                    throw new AssertionError(core.id() + " " + core.crew().state() + " " + core.matched()
                            + "/" + core.plan().required() + " " + core.statusDetail().getString());
                continue;
            }
            scene.check(!core.crew().active() && !core.enabled(), "halted " + core.id());
            scene.check(core.plan().scan(scene.level, owner.getUUID()).ready(), "physical survey " + core.id());
            scene.check(core.fins() == core.plan().cells().stream().filter(c -> !c.optional()
                    && c.block() == br.com.quantumindustries.core.ModBlocks.COOLING_FIN.get()).count(), "optional " + core.id());
            scene.check(site.dock.isEmpty() && site.supplies.isEmpty(), "paid " + core.id());
            System.out.println("ASSEMBLY_COMPLETE " + core.id() + " " + scene.ticks);
            iterator.remove();
        }
        return sites.isEmpty();
    }
}
