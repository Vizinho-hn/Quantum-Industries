package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.SteamHeadBlock;
import br.com.quantumindustries.block.entity.*;
import br.com.quantumindustries.client.gui.PanelScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.VoltaicCharge;
import br.com.quantumindustries.gas.IndustrialGas;
import br.com.quantumindustries.item.VoltaicPileItem;
import br.com.quantumindustries.logistics.PortedMachine;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The same round of pictures for each machine of a lot. The machines really work during it. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class LotPreview {
    private static final BlockPos POS = FurnacePreview.POS;
    private static final String LOT = System.getProperty("quantumindustries.lotPreview", "");

    private enum Machine {
        CRUSHER(ModBlocks.JAW_CRUSHER.get()), DRAWBENCH(ModBlocks.WIRE_DRAWING_BENCH.get()),
        THERMAL(ModBlocks.THERMAL_GENERATOR.get()), COMBUSTION(ModBlocks.COMBUSTION_GENERATOR.get()),
        THERMOELECTRIC(ModBlocks.THERMOELECTRIC_GENERATOR.get()), BOILER(ModBlocks.STEAM_BOILER.get()),
        PILE(ModBlocks.VOLTAIC_PILE.get()), ACCUMULATOR(ModBlocks.LEAD_ACID_ACCUMULATOR.get()),
        ENGINE(ModBlocks.STEAM_ENGINE.get()), MOTOR(ModBlocks.ELECTRIC_MOTOR.get()), ALTERNATOR(ModBlocks.ELECTROMAGNETIC_GENERATOR.get());

        final Block block;
        Machine(Block block) { this.block = block; }
        boolean panel() { return this != PILE && this != ACCUMULATOR; }
        boolean driven() { return this == CRUSHER || this == ALTERNATOR; }
    }

    private enum View { OFF, ON, BACK, MAIN, PORTS, DETAILS, GOGGLES, GOGGLES_SHIFT, FAMILY, ITEM;
        boolean panel() { return this == MAIN || this == PORTS || this == DETAILS; }
        boolean goggles() { return this == GOGGLES || this == GOGGLES_SHIFT; }
        PanelScreen.Page page() {
            return this == PORTS ? PanelScreen.Page.PORTS : this == DETAILS ? PanelScreen.Page.DETAILS : PanelScreen.Page.MAIN;
        }
    }

    private record Shot(Machine machine, View view) {
        String name() { return (machine == null ? "" : machine.name() + "-") + view; }
    }

    private static final class Plan {
        static final List<Machine> MACHINES = new ArrayList<>();
        static final List<Shot> SHOTS = new ArrayList<>();
        static {
            for (var name : LOT.split(",")) MACHINES.add(Machine.valueOf(name.trim().toUpperCase(Locale.ROOT)));
            boolean panelOnly = Boolean.getBoolean("quantumindustries.furnacePanelOnly"), blockOnly = Boolean.getBoolean("quantumindustries.furnaceBlockOnly");
            for (var machine : MACHINES) for (var view : View.values()) {
                if (view.compareTo(View.FAMILY) >= 0 || view.panel() && !machine.panel()) continue;
                boolean panel = view.panel() || view.goggles();
                if (panelOnly && !panel && view != View.OFF || blockOnly && panel) continue;
                SHOTS.add(new Shot(machine, view));
            }
            SHOTS.add(new Shot(null, View.FAMILY));
            SHOTS.add(new Shot(null, View.ITEM));
        }
    }

    private static volatile boolean ready, captured, settled;
    private static volatile int requested, applied = -1;
    private static int age, ticks, frames, steady;
    private static boolean saving;
    private static float eyes;

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) {
            var server = level.getServer();
            for (var line : new String[] { "time set noon", "weather clear" })
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line);
            FurnacePreview.stand(player);
            FurnacePreview.clear(level);
        }
        if (ticks < 30) return;
        int index = requested;
        var shot = Plan.SHOTS.get(index);
        if (applied != index) {
            settled = false;
            age = 0;
            apply(shot, level, player);
            applied = index;
        }
        age++;
        if (shot.machine != null && shot.view != View.OFF) work(shot.machine, level, player);
        if (shot.view.panel()) {
            if (age % 60 == 12 && player.containerMenu == player.inventoryMenu)
                level.getBlockState(POS).useWithoutItem(level, player, new BlockHitResult(POS.getCenter(), Direction.NORTH, POS, false));
        } else if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        if (shot.view.goggles() && eyes != player.getEyeHeight()) {
            eyes = player.getEyeHeight();
            FurnacePreview.look(player, POS, 9.1, 101.72, 5.6);
        }
        settled = age > (shot.view == View.ON ? 110 : 25);
    }

    private static void apply(Shot shot, ServerLevel level, ServerPlayer player) {
        switch (shot.view) {
            case OFF -> {
                player.closeContainer();
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                FurnacePreview.clear(level);
                near(player);
                // A sneaking player spends the pile instead of placing it.
                player.setShiftKeyDown(false);
                FurnacePreview.use(level, player, shot.machine == Machine.PILE ? VoltaicPileItem.withEnergy(VoltaicCharge.CAPACITY)
                        : new ItemStack(shot.machine.block), POS.below(), Direction.UP);
                raise(shot.machine, level, player, false);
                var front = level.getBlockState(POS).getValue(BlockStateProperties.HORIZONTAL_FACING);
                boolean outlet = IndustrialConversionBlock.outletBehind(level.getBlockState(POS));
                if (front != (outlet ? Direction.SOUTH : Direction.NORTH)) throw new AssertionError(shot.machine + " faces " + front);
            }
            case ON -> {
                if (level.getBlockState(POS).getBlock() instanceof PortedMachine) {
                    for (var side : Direction.values())
                        FurnacePreview.use(level, player, new ItemStack(ModItems.CONFIGURATION_WRENCH.get()), POS, side);
                    for (var side : Direction.values())
                        if (level.getBlockState(POS).getValue(PortedMachine.PORTS.get(side)) != (side != Direction.NORTH))
                            throw new AssertionError(shot.machine + " did not agree about " + side);
                }
                start(shot.machine, level, player);
            }
            case BACK -> {
                if (level.getBlockEntity(POS) instanceof VoltaicPileBlockEntity pile) pile.setStoredEnergy(0);
                FurnacePreview.look(player, POS, 6.9, 101.6, 10.5);
            }
            case MAIN, GOGGLES -> {
                player.closeContainer();
                FurnacePreview.stand(player);
                if (shot.view == View.GOGGLES) player.setItemSlot(EquipmentSlot.HEAD, ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance());
                eyes = 0;
            }
            case FAMILY -> {
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                FurnacePreview.clear(level);
                FurnacePreview.stand(player);
                int count = Plan.MACHINES.size();
                for (int i = 0; i < count; i++)
                    FurnacePreview.use(level, player, new ItemStack(Plan.MACHINES.get(i).block), POS.offset(count / 2 - i, -1, 0), Direction.UP);
                FurnacePreview.look(player, POS, 9.2, 102, 8 - Math.max(3, count * .8));
            }
            case ITEM -> {
                FurnacePreview.clear(level);
                player.getInventory().clearContent();
                player.getInventory().setSelectedSlot(0);
                for (int i = 0; i < Math.min(9, Plan.MACHINES.size()); i++)
                    player.getInventory().setItem(i, new ItemStack(Plan.MACHINES.get(i).block));
            }
            default -> {}
        }
    }

    private static void near(ServerPlayer player) {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        // The shaft comes from the left of the picture, so the camera stays on the right.
        FurnacePreview.look(player, POS, 7.55, 101.5, 6.4);
    }

    private static void start(Machine machine, ServerLevel level, ServerPlayer player) {
        var entity = level.getBlockEntity(POS);
        if (machine.driven()) {
            level.setBlock(POS.east(), ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_ALL);
            engage((RotaryConversionBlockEntity) level.getBlockEntity(POS.east()), player);
        }
        if (entity instanceof RotaryConversionBlockEntity rotor) engage(rotor, player);
        if (entity instanceof JawCrusherBlockEntity crusher) crusher.bindAutomation(player);
        if (entity instanceof SteamBoilerBlockEntity boiler) boiler.bind(player);
        if (entity instanceof CombustionGeneratorBlockEntity burner) burner.bind(player);
        if (entity instanceof ThermoelectricGeneratorBlockEntity unit) {
            unit.bind(player);
            level.setBlock(POS.below(), Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(POS.above(), Blocks.BLUE_ICE.defaultBlockState(), Block.UPDATE_ALL);
            unit.modules().setItem(0, new ItemStack(ModItems.COPPER_HEATSINK.get()));
            unit.modules().setItem(1, new ItemStack(ModItems.ALUMINUM_HEATSINK.get()));
        }
        if (entity instanceof VoltaicPileBlockEntity pile) pile.setStoredEnergy(VoltaicCharge.CAPACITY / 2);
        raise(machine, level, player, true);
    }

    /** The dome and the governor belong to machines two blocks high. */
    private static void raise(Machine machine, ServerLevel level, ServerPlayer player, boolean tall) {
        if (machine != Machine.BOILER && machine != Machine.ENGINE) return;
        if (SteamHeadBlock.hasHead(level, POS) != tall && !SteamHeadBlock.setExtended(level, POS, player, tall))
            throw new AssertionError(machine + " kept its height");
        if (tall) FurnacePreview.look(player, POS.above(), 7.2, 103.2, 5);
    }

    private static void engage(RotaryConversionBlockEntity rotor, ServerPlayer player) {
        if (!rotor.bind(player)) throw new AssertionError("Not the owner of " + rotor.getBlockPos());
        if (!rotor.isEnabled()) rotor.toggle(player);
    }

    /** Feeds the machine as cables, tubes and pipes would do. */
    private static void work(Machine machine, ServerLevel level, ServerPlayer player) {
        var entity = level.getBlockEntity(POS);
        if (machine.driven() && level.getBlockEntity(POS.east()) instanceof RotaryConversionBlockEntity motor) charge(motor.energyPort());
        switch (entity) {
            case JawCrusherBlockEntity crusher -> {
                var ore = new ItemStack(Items.RAW_COPPER);
                while (crusher.input().getCount() < 12 && crusher.canInsert(ore)) crusher.insert(ore.copy());
                if (crusher.output().getCount() > 24) crusher.extractOutput(12);
            }
            case WireDrawingBenchBlockEntity bench -> {
                charge(bench.energyPort());
                if (bench.menuInventory().getItem(0).getCount() < 8) bench.menuInventory().setItem(0, new ItemStack(ModItems.COPPER_SHEET.get(), 12));
                // A click collects the finished wire first, and only then opens the panel.
                if (age % 60 == 12) bench.extractOutput(64);
            }
            case ThermalGeneratorBlockEntity burner -> {
                if (burner.inventory().getItem(0).getCount() < 4) burner.insertCoal(new ItemStack(Items.COAL));
                drain(burner.energyPort());
            }
            case CombustionGeneratorBlockEntity burner -> {
                if (burner.solidFuel().getCount() < 4) burner.insertFuel(new ItemStack(Items.COAL));
                fill(burner.tank(), Fluids.LAVA, 6000);
                drain(burner.energyPort());
            }
            case SteamBoilerBlockEntity boiler -> {
                fill(boiler.tank(), Fluids.WATER, boiler.fluidCapacity() * 3 / 4);
                if (boiler.fuelCount() < 4) boiler.addFuel(new ItemStack(Items.COAL));
                if (boiler.steam() > 1000) boiler.takeSteam(400, boiler.outlet());
            }
            case ThermoelectricGeneratorBlockEntity unit -> drain(unit.energyPort());
            case LeadAcidAccumulatorBlockEntity cell -> cell.setStoredEnergy(cell.capacity() * 3 / 5);
            case RotaryConversionBlockEntity rotor -> {
                if (rotor.isMotor()) charge(rotor.energyPort());
                else if (rotor.needsExcitation()) rotor.receiveEnergy(400);
                else if (rotor.isGenerator()) drain(rotor.energyPort());
                else rotor.receiveGas(IndustrialGas.STEAM, 200, IndustrialConversionBlock.facing(rotor.getBlockState()).getOpposite(), 200);
            }
            case null, default -> {}
        }
    }

    private static void charge(EnergyHandler port) {
        try (var tx = Transaction.openRoot()) { port.insert(400, tx); tx.commit(); }
    }

    private static void drain(EnergyHandler port) {
        try (var tx = Transaction.openRoot()) { port.extract(400, tx); tx.commit(); }
    }

    private static void fill(net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler tank, net.minecraft.world.level.material.Fluid fluid, int amount) {
        int missing = amount - tank.getAmountAsInt(0);
        if (missing > 0) try (var tx = Transaction.openRoot()) { tank.insert(FluidResource.of(fluid), missing, tx); tx.commit(); }
    }

    private static boolean panelReady(Minecraft game, Shot shot) throws ReflectiveOperationException {
        if (shot.view.goggles()) {
            boolean shift = shot.view == View.GOGGLES_SHIFT;
            if (!(game.player.pick(6, 0, false) instanceof BlockHitResult hit) || !hit.getBlockPos().equals(POS)
                    || game.player.isShiftKeyDown() != shift || FurnacePreview.snapshot() == null || ++steady < 30) return false;
            // The alternator keeps the instrument that hangs beside it.
            if (shot.machine != Machine.ALTERNATOR) FurnacePreview.readings(game.level.getBlockEntity(POS), hit, shift);
            return true;
        }
        if (!(game.screen instanceof PanelScreen<?> panel)) {
            if (game.screen != null && frames > 200) throw new AssertionError(shot.name() + " opened " + game.screen);
            return false;
        }
        if (panel.page() != shot.view.page()) {
            var other = shot.view == View.MAIN ? panel.page() : shot.view.page();
            if (frames % 20 == 0) FurnacePreview.press(game, other == PanelScreen.Page.PORTS ? "connections" : "information");
            steady = 0;
            return false;
        }
        FurnacePreview.point(game, "xpos", 0);
        return ++steady >= 25;
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (LOT.isEmpty()) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        var shot = Plan.SHOTS.get(requested);
        var view = shot.view;
        if (!view.panel() && view != View.ITEM) FurnacePreview.aim(game.player, POS);
        if (captured) {
            saving = captured = false;
            frames = steady = 0;
            if (view == View.ITEM) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS " + Plan.SHOTS.size() + " views");
                game.stop();
            } else {
                game.options.keyShift.setDown(false);
                requested++;
            }
            return;
        }
        if (view == View.ITEM && frames == 0)
            game.setScreen(new CreativeModeInventoryScreen(game.player, game.player.connection.enabledFeatures(), false));
        if (view == View.GOGGLES_SHIFT && frames == 0) game.options.keyShift.setDown(true);
        game.options.hideGui = !view.panel() && !view.goggles() && view != View.ITEM;
        if (++frames > 900) throw new AssertionError("Timed out at " + shot.name() + " with " + game.screen);
        if (saving || !settled || frames < (requested == 0 ? 100 : 30)) return;
        if ((view.panel() || view.goggles()) && !panelReady(game, shot)) return;
        if (!view.panel() && view != View.ITEM && game.screen != null) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, shot.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
