package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@EventBusSubscriber(modid = "quantumindustries")
public final class BiofuelPreview {
    private static final BlockPos VAT = new BlockPos(5, 156, 5);
    private static final BlockPos PIPE = VAT.east();
    private static final BlockPos GENERATOR = PIPE.east();
    private static final BlockPos CABLE = GENERATOR.east();
    private static final BlockPos ACCUMULATOR = CABLE.east(2);
    private static final BlockPos SAWMILL = VAT.west(3);
    private static final BlockPos PRESS = VAT.above(25);
    private static final BlockPos COMBUSTION = PRESS.east(4);
    static volatile int stage;
    static volatile int tick;
    static final int DONE = 12;

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.biofuelPreview")
                || !(event.getEntity() instanceof ServerPlayer player) || stage == DONE) return;
        var level = player.level();
        tick++;
        if (tick == 1) {
            player.getInventory().clearContent();
            player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
            player.connection.teleport(6.6, 157.55, 11.25, 180f, 20f);
        }
        if (tick == 55) setup(level);
        if (tick < 55) return;

        var vat = (BiofuelMachineBlockEntity) level.getBlockEntity(VAT);
        var generator = (BiofuelMachineBlockEntity) level.getBlockEntity(GENERATOR);
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(PIPE);
        var hopper = (HopperBlockEntity) level.getBlockEntity(VAT.above(2));
        var accumulator = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(ACCUMULATOR);

        var sawmill = (ElectricSawmillBlockEntity) level.getBlockEntity(SAWMILL);
        if (tick >= 330 && tick < 340) sawmill.receiveEnergy(64);

        switch (tick) {
            case 70 -> {
                hopper.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 4));
                player.connection.teleport(5.52, 155.7, 8.15, 180f, 17f);
            }
            case 120 -> {
                require(hopper.getItem(0).isEmpty() && vat.biomassCount() == 4 && vat.storedFluid() == 0, "farm intake");
                show(player, 1, "Funil entregou 4 sementes de trigo | Visor: 0 mB");
            }
            case 227 -> {
                require(vat.storedFluid() == 250 && vat.residue().getCount() == 1, "first batch");
                show(player, 2, "Primeira batelada | Visor: 250 / 2000 mB");
            }
            case 308 -> player.connection.teleport(4.25, 156.9, 9.3, 180f, 19f);
            case 416 -> {
                require(sawmill.inventory().getItem(4).getCount() == 16 && sawmill.inventory().getItem(5).getCount() == 2,
                        "sawmill keeps both products until vat accepts pulp");
                show(player, 3, "Serraria em operação");
            }
            case 490 -> {
                require(vat.storedFluid() == 1000 && vat.biomassCount() == 0, "seed batches");
                require(sawmill.inventory().getItem(4).getCount() == 24, "planks remain at the sawmill");
            }
            case 550 -> {
                require(vat.biomassCount() == 3 && sawmill.inventory().getItem(5).isEmpty(), "pneumatic pulp transfer");
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.ENERGY_INSPECTION_GOGGLES.get()));
                player.connection.teleport(6.0, 155.7, 8.45, 170f, 15f);
            }
            case 650 -> show(player, 4, "Polpa entregue por tubos | " + vat.storedFluid() + " mB");
            case 770 -> {
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.connection.teleport(5.52, 155.7, 8.15, 180f, 17f);
            }
            case 825 -> {
                require(hopper.getItem(0).isEmpty() && vat.storedFluid() == 1750
                        && vat.waterAmount() == 250 && vat.residue().getCount() == 7, "sawmill batches");
                require(accumulator.energy() == 0 && generator.storedFluid() == 0, "isolated circuit");
                show(player, 5, "Sementes + polpa de madeira | Visor: 1750 / 2000 mB");
            }
            case 850 -> player.connection.teleport(8.15, 156.95, 10.25, 174f, 23f);
            case 865 -> {
                pipe.connectionModes().set(Direction.WEST, ConnectionMode.PULL);
                pipe.connectionChanged();
            }
            case 877 -> {
                require(pipe.visualFlow() != null && generator.storedFluid() > 0 && accumulator.energy() > 0,
                        "visible fuel transfer");
                show(player, 6, "Biocombustível no duto | Acumulador: " + accumulator.energy() + " FE");
            }
            case 911 -> {
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.ENERGY_INSPECTION_GOGGLES.get()));
                player.connection.teleport(7.6, 155.85, 8.55, 178f, 17f);
            }
            case 930 -> {
                int remaining = vat.storedFluid() + generator.storedFluid() + pipe.storedFluid();
                int fe = accumulator.energy();
                require(vat.storedFluid() < 1750 && generator.storedFluid() > 0 && fe > 0, "pipe and cable");
                require(fe + generator.energy() <= (1750 - remaining) * BiofuelMachineBlockEntity.FE_PER_MB,
                        "energy conservation");
                show(player, 7, "Gerador: " + generator.storedFluid() + " mB | Acumulador: " + fe + " FE pelo cabo");
            }
            case 972 -> player.connection.teleport(9.85, 155.9, 9.35, 171f, 14f);
            case 1000 -> {
                require(accumulator.energy() > 0, "accumulator stayed charged");
                System.out.println("BIOFUEL_ACCUMULATOR " + accumulator.energy() + " FE");
            }
            case 1040 -> {
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.connection.teleport(5.55, 180.65, 8.3, 180f, 15f);
                workshop(level, PRESS.getY());
                level.setBlockAndUpdate(PRESS, ModBlocks.ELECTROMECHANICAL_PRESS.get().defaultBlockState());
                var press = (ElectromechanicalPressBlockEntity) level.getBlockEntity(PRESS);
                require(press.insertIngot(new ItemStack(Items.IRON_INGOT)) && press.receiveEnergy(24) == 24, "press startup");
            }
            case 1100 -> {
                var press = (ElectromechanicalPressBlockEntity) level.getBlockEntity(PRESS);
                require(press.progress() == 8 && !press.running() && press.energy() == 0, "press pauses at 40 percent");
                show(player, 8, "Prensa pausada sem energia");
            }
            case 1130 -> ((ElectromechanicalPressBlockEntity) level.getBlockEntity(PRESS)).receiveEnergy(36);
            case 1170 -> {
                var press = (ElectromechanicalPressBlockEntity) level.getBlockEntity(PRESS);
                require(!press.output().isEmpty() && press.energy() == 0, "press resumes with exactly the remaining FE");
                player.connection.teleport(10.2, 180.46, 7.55, 161f, 15f);
                level.setBlockAndUpdate(COMBUSTION, ModBlocks.COMBUSTION_GENERATOR.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                require(((CombustionGeneratorBlockEntity) level.getBlockEntity(COMBUSTION)).insertFuel(new ItemStack(Items.COAL)), "combustion startup");
            }
            case 1230 -> {
                var engine = (CombustionGeneratorBlockEntity) level.getBlockEntity(COMBUSTION);
                require(engine.generating() && engine.storedFluid() == 0, "solid fuel runs with empty sight");
                show(player, 9, "Gerador a Combustão | carvão, visor vazio");
            }
            case 1260 -> {
                var engine = (CombustionGeneratorBlockEntity) level.getBlockEntity(COMBUSTION);
                try (var tx = Transaction.openRoot()) {
                    require(engine.tank().insert(FluidResource.of(Fluids.LAVA), 2500, tx) == 2500, "combustion tank");
                    tx.commit();
                }
            }
            case 1300 -> {
                var engine = (CombustionGeneratorBlockEntity) level.getBlockEntity(COMBUSTION);
                require(engine.generating() && engine.storedFluid() > 0 && engine.storedFluid() < 2500,
                        "pistons and lava consumption together");
                show(player, 10, "Gerador em funcionamento | " + engine.storedFluid() + " mB");
            }
            case 1520 -> {
                var engine = (CombustionGeneratorBlockEntity) level.getBlockEntity(COMBUSTION);
                require(!engine.generating() && engine.storedFluid() > 0 && engine.energy() >= engine.capacity() - 9,
                        "full buffer stops pistons with lava left in the tank");
                show(player, 11, "Gerador parado | " + engine.storedFluid() + " mB");
            }
            case 1560 -> {
                System.out.println("BIOFUEL_PREVIEW_PASS");
                stage = DONE;
            }
            default -> { }
        }
    }

    private static void show(ServerPlayer player, int next, String evidence) {
        System.out.println("BIOFUEL_PREVIEW " + next + ": " + evidence);
        stage = next;
    }

    private static void require(boolean condition, String step) {
        if (!condition) throw new IllegalStateException("BIOFUEL_PREVIEW: " + step);
    }

    private static void workshop(ServerLevel level, int floor) {
        for (int x = -4; x <= 17; x++) {
            for (int z = 2; z <= 13; z++) {
                var tile = z == 4 || z == 7 ? Blocks.POLISHED_DEEPSLATE : Blocks.POLISHED_ANDESITE;
                level.setBlockAndUpdate(new BlockPos(x, floor - 1, z), tile.defaultBlockState());
            }
            for (int y = 0; y <= 5; y++) {
                var wall = x % 4 == 0 || y == 5 ? Blocks.DEEPSLATE_BRICKS :
                        y >= 2 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.BRICKS;
                level.setBlockAndUpdate(new BlockPos(x, floor + y, 2), wall.defaultBlockState());
            }
            if (x % 4 == 0) {
                level.setBlockAndUpdate(new BlockPos(x, floor + 3, 3), Blocks.OXIDIZED_COPPER.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x, floor + 2, 3), Blocks.LANTERN.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HANGING, true));
            }
        }
    }

    private static void setup(ServerLevel level) {
        workshop(level, VAT.getY());
        for (BlockPos pos : new BlockPos[] { VAT, VAT.above(), VAT.above(2), GENERATOR, PIPE, CABLE, CABLE.east(), ACCUMULATOR, SAWMILL }) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(SAWMILL, ModBlocks.ELECTRIC_SAWMILL.get().defaultBlockState());
        var sawmill = (ElectricSawmillBlockEntity) level.getBlockEntity(SAWMILL);
        sawmill.inventory().setItem(0, new ItemStack(Items.OAK_LOG, 3));
        level.setBlockAndUpdate(VAT, ModBlocks.BIOMASS_VAT.get().defaultBlockState());
        level.setBlockAndUpdate(GENERATOR, ModBlocks.BIOFUEL_GENERATOR.get().defaultBlockState());
        level.setBlockAndUpdate(ACCUMULATOR, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        level.setBlockAndUpdate(VAT.above(2), Blocks.HOPPER.defaultBlockState());
        for (int i = 0; i <= 3; i++) {
            BlockPos segment = SAWMILL.above().east(i);
            level.setBlockAndUpdate(segment, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState());
            var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(segment);
            if (i == 0) tube.connectionModes().set(Direction.DOWN, ConnectionMode.PULL);
            if (i == 3) {
                tube.connectionModes().set(Direction.UP, ConnectionMode.PULL);
                tube.connectionModes().set(Direction.DOWN, ConnectionMode.PUSH);
            }
            tube.connectionChanged();
        }
        level.setBlockAndUpdate(PIPE, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        var cable = ModBlocks.COPPER_BUSBAR.get();
        for (BlockPos pos : new BlockPos[] { CABLE, CABLE.east() }) {
            level.setBlock(pos, CopperCableBlock.computeState(level, pos, cable.defaultBlockState()), Block.UPDATE_ALL);
        }
        var vat = (BiofuelMachineBlockEntity) level.getBlockEntity(VAT);
        try (var tx = Transaction.openRoot()) {
            require(vat.fluidPort(Direction.WEST).insert(FluidResource.of(Fluids.WATER), 2000, tx) == 2000, "water inlet");
            tx.commit();
        }
    }
}
