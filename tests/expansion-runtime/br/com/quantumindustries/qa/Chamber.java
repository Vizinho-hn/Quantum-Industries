package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.orders.QuantumComputer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** The sealed 5 x 5 x 5 chamber that a computer needs before it accepts work. Its data socket is behind the rear wall. */
record Chamber(Cabinet hub, QuantumComputer desk, ServiceHatch power) {
    /** The block touching the rear socket of the chamber whose computer stands at this position. */
    static BlockPos outlet(BlockPos desk) { return desk.north(3); }
    static BlockPos console(BlockPos desk) { return desk.south(2).below(); }

    static Chamber build(RestartScene scene, FakePlayer owner, BlockPos desk) {
        var home = owner.position();
        var pos = console(desk);
        owner.setPos(pos.south(2).getCenter());
        scene.place(pos, ModBlocks.CABINET_CONSOLE.get());
        var hub = (Cabinet) scene.level.getBlockEntity(pos);
        compact(hub);
        scene.check(hub.bind(owner), "chamber owner");
        for (var part : hub.plan().materials().entrySet())
            for (int left = part.getValue(); left > 0; left -= 64)
                scene.check(owner.getInventory().add(new ItemStack(part.getKey(), Math.min(64, left))), "chamber parts");
        for (int i = 0; i < hub.plan().height(); i++) scene.check(hub.plan().build(owner, i, false, 256) > 0, "chamber layer " + i);
        assemble(scene, owner, hub);
        scene.place(outlet(desk), ModBlocks.DATA_BUS.get());
        scene.check(hub.plan().scan(scene.level, owner.getUUID()).port(CRYOGENIC_INLET)
                .supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "chamber nitrogen");
        scene.check(hub.command(owner, Facility.Action.START), "chamber start");
        owner.setPos(home);
        return find(scene.level, owner, desk);
    }
    /** Turns a fresh console into one saved before the roomy chamber, with its smaller footprint. */
    static void compact(Cabinet hub) {
        var registries = hub.getLevel().registryAccess();
        var tag = hub.saveWithoutMetadata(registries);
        tag.remove("margin");
        hub.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, registries, tag));
        if (hub.plan().width() != 5 + 2 * hub.tier() || hub.roomy()) throw new AssertionError("compact save");
    }
    static void assemble(RestartScene scene, FakePlayer owner, Cabinet hub) {
        var home = owner.position();
        var inside = hub.interior().getCenter();
        owner.setPos(inside.x, hub.getBlockPos().getY() + 1, inside.z);
        for (var part : br.com.quantumindustries.facility.CabinetPart.values()) {
            var stack = new ItemStack(part.item());
            scene.check(hub.fit(owner, stack) && stack.isEmpty(), "fit " + part);
        }
        owner.setPos(home);
    }
    static Chamber find(ServerLevel level, FakePlayer owner, BlockPos desk) {
        var hub = (Cabinet) level.getBlockEntity(console(desk));
        return new Chamber(hub, (QuantumComputer) level.getBlockEntity(desk),
                hub.plan().scan(level, owner.getUUID()).port(FE_INLET));
    }
    boolean ready() {
        power.receiveEnergy(512);
        return desk.workAllowed();
    }
}
