package br.com.quantumindustries.logistics;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.FluidPipeBlock;
import br.com.quantumindustries.block.PneumaticTubeBlock;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.Biofuel;
import br.com.quantumindustries.fluid.FluidTransfer;
import br.com.quantumindustries.menu.BiofuelMenu;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity.*;

/** Runs before the connection tests and again after a real world save and process restart. */
final class BiofuelVerification {
    /** What stays in the tank once the 418 mB received have filled the energy reserve. */
    private static final int FUEL_LEFT = 418 - ENERGY_CAPACITY / FE_PER_MB;
    private static final BlockPos VAT = new BlockPos(5, 190, 6);
    private static final BlockPos ENGINE = VAT.east(4);
    private static int checks;

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Biofuel: " + what);
        checks++;
    }

    private static BiofuelMachineBlockEntity machine(ServerLevel level, BlockPos position) {
        return (BiofuelMachineBlockEntity) level.getBlockEntity(position);
    }

    private static void faces(ServerLevel level, BlockPos pos, Block block, boolean generator) {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front));
            for (Direction face : Direction.values()) {
                boolean item = !generator && (face == front || face == Direction.UP);
                boolean liquid = face == front.getClockWise() || !generator && face == front.getCounterClockWise();
                boolean electrical = generator && face == front.getCounterClockWise();
                String label = block + " facing " + front + " on " + face;
                check((level.getCapability(Capabilities.Item.BLOCK, pos, face) != null) == item, label + " item port");
                check((level.getCapability(Capabilities.Fluid.BLOCK, pos, face) != null) == liquid, label + " liquid port");
                check((level.getCapability(Capabilities.Energy.BLOCK, pos, face) != null) == electrical, label + " FE terminal");
                var beside = pos.relative(face);
                var tube = PneumaticTubeBlock.computeState(level, beside, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState());
                var pipe = FluidPipeBlock.computeState(level, beside, ModBlocks.GLASS_PIPE.get().defaultBlockState());
                check(tube.getValue(PneumaticTubeBlock.PROPERTY_BY_DIRECTION.get(face.getOpposite())) == item, label + " tube arm");
                check((FluidPipeBlock.end(pipe, face.getOpposite()) != FluidPipeBlock.End.CLOSED) == liquid, label + " glass arm");
                check(ItemRouting.canExtractFrom(level, pos, face) == (!generator && face == front), label + " residue routing");
            }
        }
        level.setBlockAndUpdate(pos, block.defaultBlockState());
    }

    static int verify(ServerLevel level) {
        checks = 0;
        faces(level, VAT, ModBlocks.BIOMASS_VAT.get(), false);
        faces(level, ENGINE, ModBlocks.BIOFUEL_GENERATOR.get(), true);
        var vat = machine(level, VAT);
        var engine = machine(level, ENGINE);
        var player = new FakePlayer(level, new GameProfile(UUID.fromString("0a026414-efba-4ec8-a933-184f2269c81d"), "BiofuelQA"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(VAT.getX() + .5, VAT.getY(), VAT.getZ() + 2.5);
        BiofuelMenu menu = new BiofuelMenu(8, player.getInventory(), VAT, false);
        check(!menu.clickMenuButton(player, BiofuelMenu.PAUSE), "unopened menu cannot control a station");
        player.containerMenu = menu;
        check(menu.stillValid(player) && menu.slots.size() == 38, "two real item slots");
        check(!menu.getSlot(1).mayPlace(new ItemStack(ModItems.ORGANIC_RESIDUE.get()))
                && !menu.getSlot(0).mayPlace(new ItemStack(Items.COAL)), "no forged ingredients");
        player.getInventory().setItem(9, new ItemStack(ModItems.WOOD_PULP.get(), 4));
        check(menu.clickMenuButton(player, BiofuelMenu.HIDE_MACHINE_SLOTS)
                && menu.clickMenuButton(player, BiofuelMenu.HIDE_MACHINE_SLOTS), "hide slots idempotently");
        check(!menu.getSlot(0).isActive() && !menu.canDragTo(menu.getSlot(0))
                && !menu.canTakeItemForPickAll(ItemStack.EMPTY, menu.getSlot(1)), "hidden slots reject drag and double-click");
        check(menu.quickMoveStack(player, 2).getCount() == 4 && menu.getSlot(29).hasItem()
                && vat.biomassCount() == 0 && menu.quickMoveStack(player, 29).getCount() == 4,
                "hidden shift-click only moves between inventory and hotbar");
        check(menu.clickMenuButton(player, BiofuelMenu.SHOW_MACHINE_SLOTS) && menu.getSlot(0).isActive(), "input visible again");
        check(menu.quickMoveStack(player, 2).getCount() == 4 && vat.biomassCount() == 4, "shift-click into vat");
        var inlet = vat.fluidPort(Direction.WEST);
        var outlet = vat.fluidPort(Direction.EAST);
        var fuel = engine.fluidPort(Direction.WEST);
        var water = FluidResource.of(Fluids.WATER);
        var bio = FluidResource.of(Biofuel.SOURCE.get());
        try (var tx = Transaction.openRoot()) {
            check(fuel.insert(water, 100, tx) == 0 && inlet.insert(bio, 100, tx) == 0
                    && outlet.insert(bio, 100, tx) == 0, "wrong fluid and reverse output are rejected");
            check(inlet.insert(water, 1000, tx) == 1000 && inlet.extract(water, 1, tx) == 0, "water is input only");
            tx.commit();
        }
        for (int tick = 0; tick < 31; tick++) vat.tick();
        check(vat.progress() == 31 && menu.progress() == 31 && vat.working(), "menu tracks real mixing");
        try (var tx = Transaction.openRoot()) {
            check(vat.itemPort(Direction.UP).insert(ItemResource.of(ModItems.WOOD_PULP.get()), 7, tx) == 7, "simulated insertion");
        }
        check(vat.biomassCount() == 4 && vat.progress() == 31, "simulation preserves items and progress");
        check(menu.clickMenuButton(player, BiofuelMenu.PAUSE) && menu.clickMenuButton(player, BiofuelMenu.PAUSE),
                "pause can be safely replayed");
        float angle = vat.turns(0);
        for (int tick = 0; tick < 120; tick++) vat.tick();
        check(vat.paused() && !vat.working() && vat.turns(.8f) == angle && vat.progress() == 31 && vat.waterAmount() == 1000,
                "paused mixer consumes nothing and holds its angle");
        player.setPos(40, 190, 40);
        check(!menu.clickMenuButton(player, BiofuelMenu.RESUME) && vat.paused(), "remote control rejected");
        player.setPos(7, 190, 8);
        check(menu.clickMenuButton(player, BiofuelMenu.RESUME), "local resume");
        for (int tick = 31; tick < BATCH_TICKS; tick++) vat.tick();
        check(vat.waterAmount() == 750 && vat.storedFluid() == BATCH_MB && vat.biomassCount() == 3
                && menu.getSlot(1).getItem().getCount() == 1, "exact batch cost and live residue slot");
        check(menu.quickMoveStack(player, 1).is(ModItems.ORGANIC_RESIDUE.get()) && vat.residue().isEmpty(),
                "collecting through menu empties the automation slot");
        vat.tick();
        check(menu.quickMoveStack(player, 0).getCount() == 3 && vat.progress() == 0 && !vat.working(), "removing feed cancels work");
        check(vat.insertBiomass(new ItemStack(Items.PUMPKIN_SEEDS, 4)), "seed intake");
        for (int tick = 0; tick < BATCH_TICKS + 37; tick++) vat.tick();
        check(vat.progress() == 37 && vat.waterAmount() == 500 && vat.storedFluid() == 500, "second ingredient batch");
        check(FluidTransfer.move(outlet, fuel, 418) == 418 && vat.storedFluid() == 82 && engine.storedFluid() == 418,
                "partial transport conserves both tanks");
        for (int tick = 0; tick < 420; tick++) engine.tick();
        check(engine.energy() == ENERGY_CAPACITY && engine.storedFluid() == FUEL_LEFT && !engine.working(), "full buffer stops consumption");
        check(engine.extractEnergy(50) == TRANSFER && engine.extractEnergy(1) == 0, "shared output limit");
        engine.tick();
        check(engine.energy() == ENERGY_CAPACITY - TRANSFER + FE_PER_MB && engine.storedFluid() == FUEL_LEFT - 1 && engine.working(),
                "demand restarts generator");
        check(menu.clickMenuButton(player, BiofuelMenu.PAUSE), "save vat paused");
        var engineMenu = new BiofuelMenu(9, player.getInventory(), ENGINE, true);
        player.containerMenu = engineMenu;
        check(engineMenu.slots.size() == 36 && engineMenu.clickMenuButton(player, BiofuelMenu.PAUSE), "generator has no fake slots");
        engine.tick();
        check(engine.storedFluid() == FUEL_LEFT - 1 && engineMenu.paused() && !engineMenu.working(), "paused engine stops fuel use");
        var scratch = VAT.south(4);
        level.setBlockAndUpdate(scratch, ModBlocks.BIOMASS_VAT.get().defaultBlockState());
        var stale = new BiofuelMenu(10, player.getInventory(), scratch, false);
        player.containerMenu = stale;
        var oldPort = machine(level, scratch).fluidPort(Direction.WEST);
        level.setBlockAndUpdate(scratch, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(scratch, ModBlocks.BIOMASS_VAT.get().defaultBlockState());
        check(!stale.stillValid(player) && !stale.clickMenuButton(player, BiofuelMenu.PAUSE)
                && stale.quickMoveStack(player, 0).isEmpty() && !machine(level, scratch).paused(), "stale menu cannot operate replacement");
        try (var tx = Transaction.openRoot()) {
            check(oldPort.insert(water, 100, tx) == 0, "a stale water capability must not consume fluid");
        }
        player.containerMenu = player.inventoryMenu;
        manualRecovery(level, player, scratch);
        return checks;
    }

    private static void manualRecovery(ServerLevel level, FakePlayer player, BlockPos pos) {
        var unit = machine(level, pos);
        var storage = unit.menuInventory();
        try (var tx = Transaction.openRoot()) {
            check(unit.fluidPort(Direction.WEST).insert(FluidResource.of(Fluids.WATER), BATCH_MB, tx) == BATCH_MB,
                    "manual recovery water");
            tx.commit();
        }
        storage.setItem(0, new ItemStack(Items.DIRT));
        unit.tick();
        check(unit.progress() == 0 && storage.getItem(0).is(Items.DIRT), "unrecognized legacy item stays recoverable");
        storage.setItem(0, new ItemStack(Items.BEETROOT_SEEDS, 3));
        storage.setItem(1, new ItemStack(ModItems.ORGANIC_RESIDUE.get(), 64));
        for (int i = 0; i <= BATCH_TICKS; i++) unit.tick();
        check(unit.progress() == 0 && !unit.working() && unit.waterAmount() == BATCH_MB
                && unit.biomassCount() == 3 && unit.residue().getCount() == 64, "full drawer stops the batch");
        var special = new ItemStack(ModItems.ORGANIC_RESIDUE.get(), 2);
        special.set(DataComponents.CUSTOM_NAME, Component.literal("Sample"));
        storage.setItem(1, special);
        for (int i = 0; i <= BATCH_TICKS; i++) unit.tick();
        check(unit.progress() == 0 && unit.residue().getCount() == 2 && unit.waterAmount() == BATCH_MB,
                "custom residue cannot be multiplied");
        player.getInventory().clearContent();
        player.setShiftKeyDown(true);
        var state = level.getBlockState(pos);
        state.useWithoutItem(level, player, new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false));
        check(unit.residue().getCount() == 2 && unit.biomassCount() == 3, "closed side leaves both stacks intact");
        state.useWithoutItem(level, player, new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
        check(player.getInventory().countItem(ModItems.ORGANIC_RESIDUE.get()) == 2
                && unit.residue().isEmpty() && unit.biomassCount() == 3, "shift at front retrieves residue");
        unit.tick();
        check(unit.progress() == 1 && unit.working(), "free drawer allows work");
        player.getInventory().setSelectedSlot(8);
        state.useWithoutItem(level, player, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        player.setShiftKeyDown(false);
        check(unit.biomassCount() == 0 && player.getInventory().countItem(Items.BEETROOT_SEEDS) == 3
                && !unit.working() && unit.progress() == 0 && unit.waterAmount() == BATCH_MB, "shift at top returns feed");
    }

    static int verifyRestart(ServerLevel level) {
        checks = 0;
        var vat = machine(level, VAT);
        var engine = machine(level, ENGINE);
        check(vat.paused() && vat.progress() == 37 && vat.biomassCount() == 3 && vat.residue().getCount() == 1,
                "paused batch and both slots persisted");
        check(vat.waterAmount() == 500 && vat.storedFluid() == 82, "both fluids persisted");
        check(engine.paused() && engine.storedFluid() == FUEL_LEFT - 1 && engine.energy() == ENERGY_CAPACITY - TRANSFER + FE_PER_MB,
                "paused engine persisted with charge");
        vat.setPaused(false);
        for (int tick = 37; tick < BATCH_TICKS; tick++) vat.tick();
        check(vat.progress() == 0 && vat.biomassCount() == 2 && vat.waterAmount() == 250 && vat.storedFluid() == 332
                && vat.residue().getCount() == 2, "remaining ticks produce one batch after restart");
        engine.setPaused(false);
        engine.tick();
        check(engine.storedFluid() == FUEL_LEFT - 1, "no fuel is burned while its energy does not fit");
        check(engine.extractEnergy(FE_PER_MB) == FE_PER_MB, "engine output after restart");
        engine.tick();
        check(engine.storedFluid() == FUEL_LEFT - 2 && engine.working(), "engine restarts");
        return checks;
    }
}
