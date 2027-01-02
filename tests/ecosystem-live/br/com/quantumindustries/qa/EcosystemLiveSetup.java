package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.GasTransporterBlock;
import br.com.quantumindustries.block.entity.CoolingTowerBlockEntity;
import br.com.quantumindustries.block.entity.DeepCoreMinerBlockEntity;
import br.com.quantumindustries.block.entity.HydroponicChamberBlockEntity;
import br.com.quantumindustries.block.entity.PressurizedGasTankBlockEntity;
import br.com.quantumindustries.block.entity.SlagReprocessorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.HatchBlock;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.gas.IndustrialGas;
import br.com.quantumindustries.item.HydrogenJetpackItem;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.origin.SkyArray;
import br.com.quantumindustries.production.MillworkBlockEntity;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.relay.ReturnStation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Builds a complete, live, self-sustaining 5-zone Quantum Industries showcase campus
 * covering Era I (QKS), Era II (Power/Processing/Logistics), Farms/QPS/QTS/SCRAM,
 * Era III (Atmospheric/Cryo/Atomic Bank/Quantum Computer), and Era IV Endgame Multiblocks.
 */
@EventBusSubscriber(modid = "quantumindustries")
public final class EcosystemLiveSetup {
    private static boolean built;
    private static final List<ServiceHatch> FE_INLETS = new ArrayList<>();
    private static final List<ServiceHatch> FE_OUTLETS = new ArrayList<>();
    private static final List<PlantBlockEntity> POWERED_PLANTS = new ArrayList<>();

    private static BlockState facing(Block block, Direction dir) {
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, dir);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.setValue(BlockStateProperties.FACING, dir);
        }
        return state;
    }

    private static void place(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, facing(block, Direction.SOUTH), Block.UPDATE_ALL);
    }

    private static void placeDir(ServerLevel level, BlockPos pos, Block block, Direction dir) {
        level.setBlock(pos, facing(block, dir), Block.UPDATE_ALL);
    }

    private static void placeHv(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, CopperCableBlock.computeState(level, pos, ModBlocks.HIGH_VOLTAGE_CABLE.get().defaultBlockState()), Block.UPDATE_ALL);
    }

    private static void placeInsulated(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, CopperCableBlock.computeState(level, pos, ModBlocks.INSULATED_CONDUIT.get().defaultBlockState()), Block.UPDATE_ALL);
    }

    private static void placeCopper(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, CopperCableBlock.computeState(level, pos, ModBlocks.COPPER_BUSBAR.get().defaultBlockState()), Block.UPDATE_ALL);
    }

    private static void placeGasPipe(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, GasTransporterBlock.connected(level, pos, ModBlocks.GAS_TRANSPORTER.get().defaultBlockState()), Block.UPDATE_ALL);
    }

    private static Facility assembleFacility(ServerPlayer player, ServerLevel level, BlockPos pos, Block consoleBlock) {
        placeDir(level, pos, consoleBlock, Direction.SOUTH);
        if (!(level.getBlockEntity(pos) instanceof Facility site)) return null;
        player.connection.teleport(pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.0, 180f, 15f);
        if (!site.bind(player)) return site;
        for (int y = 0; y < site.plan().height(); y++) {
            site.plan().build(player, y, false, 256);
            site.plan().build(player, y, true, 256);
        }
        return site;
    }

    private static void fillWater(ServiceHatch hatch, int mb) {
        if (hatch == null) return;
        try (var tx = Transaction.openRoot()) {
            hatch.fluid(hatch.face()).insert(FluidResource.of(Fluids.WATER), mb, tx);
            tx.commit();
        } catch (Throwable ignored) {}
    }

    private static void registerHatches(Facility site, ServerLevel level, ServerPlayer player) {
        if (site == null) return;
        var scan = site.plan().scan(level, player.getUUID());
        for (var h : scan.all(HatchBlock.Type.FE_INLET)) FE_INLETS.add(h);
        for (var h : scan.all(HatchBlock.Type.FE_OUTLET)) FE_OUTLETS.add(h);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.ecosystemLive")) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        if (built) {
            for (var in : FE_INLETS) {
                if (!in.isRemoved()) in.receiveEnergy(4096);
            }
            for (var out : FE_OUTLETS) {
                if (!out.isRemoved()) out.extractEnergy(2048);
            }
            for (var plant : POWERED_PLANTS) {
                if (!plant.isRemoved()) plant.receiveEnergy(512);
            }
            return;
        }

        built = true;
        FE_INLETS.clear();
        FE_OUTLETS.clear();
        POWERED_PLANTS.clear();

        ServerLevel level = player.level();
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");

        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);

        int ox = player.blockPosition().getX() - 42;
        int oy = 120;
        int oz = player.blockPosition().getZ() - 21;

        // 0. Campus Platform (X = -2..88, Z = -2..66)
        for (int x = -2; x <= 88; x++) {
            for (int z = -2; z <= 66; z++) {
                BlockPos floor = new BlockPos(ox + x, oy - 1, oz + z);
                boolean border = (x == -2 || x == 88 || z == -2 || z == 66);
                boolean walkway = (z == 20 || z == 21 || z == 41 || z == 42 || x == 28 || x == 29 || x == 56 || x == 57);
                Block fBlock = border ? Blocks.POLISHED_DEEPSLATE
                        : walkway ? Blocks.WAXED_CUT_COPPER
                        : (Math.floorMod(x, 8) == 0 && Math.floorMod(z, 8) == 0) ? Blocks.SEA_LANTERN
                        : Blocks.SMOOTH_STONE;
                level.setBlock(floor, fBlock.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 10; y++) {
                    BlockPos airPos = new BlockPos(ox + x, oy + y, oz + z);
                    if (!level.getBlockState(airPos).isAir()) {
                        level.setBlock(airPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        buildZone1EraI(player, level, ox, oy, oz);
        buildZone2EraII(level, ox, oy, oz);
        buildZone3FarmsQpsQts(player, level, ox, oy, oz);
        buildZone4EraIII(player, level, ox, oy, oz);
        buildZone5EraIV(player, level, ox, oy, oz);

        // Equip player with charged Hydrogen Jetpack + MK3 Visor + handy testing gear
        ItemStack jetpack = new ItemStack(ModItems.HYDROGEN_JETPACK.get());
        HydrogenJetpackItem.setHydrogen(jetpack, HydrogenJetpackItem.MAX_HYDROGEN);
        player.setItemSlot(EquipmentSlot.CHEST, jetpack);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.ENERGY_INSPECTION_GOGGLES.get()));

        player.getInventory().setItem(0, new ItemStack(ModItems.HYDROGEN_CYLINDER.get(), 8));
        player.getInventory().setItem(1, new ItemStack(ModItems.CONFIGURATION_WRENCH.get()));
        player.getInventory().setItem(2, new ItemStack(ModItems.QUANTUM_GUIDEBOOK.get()));
        player.getInventory().setItem(3, new ItemStack(ModItems.HIGH_VOLTAGE_CABLE.get(), 16));
        player.getInventory().setItem(4, new ItemStack(ModItems.PRESSURIZED_GAS_TANK.get(), 4));
        player.getInventory().setItem(5, new ItemStack(ModItems.THERMAL_CONDUIT.get(), 8));
        player.getInventory().setItem(6, new ItemStack(ModItems.EMERGENCY_SCRAM.get(), 2));
        player.getInventory().setItem(7, new ItemStack(ModItems.INDUSTRIAL_SENSOR.get(), 2));

        // Teleport player to central overlook facing the 5-zone campus
        player.connection.teleport(ox + 42.5, oy + 14.0, oz + 21.5, 180f, 24f);
        player.sendSystemMessage(Component.literal("§b[Quantum Industries] §fCampus completo do mod montado (5 Zonas · Era I a IV)!"));
        player.sendSystemMessage(Component.literal("§7Z1 (W, Norte): Era I QKS/Rodas d'Água · Z2 (Centro, Norte): Era II Energia/Vapor/Biofuel · Z3 (E, Norte): Hidropônicas/Miners/QTS/QPS/Reciclagem"));
        player.sendSystemMessage(Component.literal("§7Z4 (Centro-Sul): Criogenia/Banco Atômico/Computador Quântico/Calibration/Cabinet/Yard · Z5 (Sul): Core, Fission, Fusion, Plasma, Acelerador, Origin e Retorno."));
    }

    /** Zone 1 — Era I: Oficina Mecânica (QKS) (X = 0..26, Z = 0..18). */
    private static void buildZone1EraI(ServerPlayer player, ServerLevel level, int ox, int oy, int oz) {
        // Water channel at Z = 2..4, X = 1..11
        for (int x = 1; x <= 11; x++) {
            level.setBlock(new BlockPos(ox + x, oy - 1, oz + 1), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(ox + x, oy - 1, oz + 5), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(ox + x, oy - 1, oz + 3), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        }
        placeDir(level, new BlockPos(ox + 2, oy, oz + 3), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.SOUTH);
        placeDir(level, new BlockPos(ox + 6, oy, oz + 3), ModBlocks.MEDIUM_WATER_WHEEL.get(), Direction.SOUTH);
        placeDir(level, new BlockPos(ox + 10, oy, oz + 3), ModBlocks.LARGE_WATER_WHEEL.get(), Direction.SOUTH);

        // Shafts, gears, flywheel & Era I kinetic machines along Z = 7..9
        for (int x = 2; x <= 16; x++) {
            placeDir(level, new BlockPos(ox + x, oy, oz + 7), ModBlocks.MECHANICAL_SHAFT_BLOCK.get(), Direction.EAST);
        }
        placeDir(level, new BlockPos(ox + 4, oy, oz + 7), ModBlocks.SMALL_COGWHEEL.get(), Direction.EAST);
        placeDir(level, new BlockPos(ox + 6, oy, oz + 7), ModBlocks.LARGE_COGWHEEL.get(), Direction.EAST);
        placeDir(level, new BlockPos(ox + 8, oy, oz + 7), ModBlocks.IRON_FLYWHEEL.get(), Direction.EAST);
        placeDir(level, new BlockPos(ox + 10, oy, oz + 7), ModBlocks.COMPACT_GEARBOX.get(), Direction.SOUTH);
        placeDir(level, new BlockPos(ox + 12, oy, oz + 7), ModBlocks.MECHANICAL_PULLEY.get(), Direction.EAST);

        placeDir(level, new BlockPos(ox + 4, oy, oz + 9), ModBlocks.MECHANICAL_SAWMILL.get(), Direction.SOUTH);
        placeDir(level, new BlockPos(ox + 7, oy, oz + 9), ModBlocks.STONE_MILL.get(), Direction.SOUTH);
        if (level.getBlockEntity(new BlockPos(ox + 7, oy, oz + 9)) instanceof MillworkBlockEntity mill) {
            mill.supply(new ItemStack(Items.PUMPKIN_SEEDS, 16));
        }
        placeDir(level, new BlockPos(ox + 10, oy, oz + 9), ModBlocks.SCREW_PRESS.get(), Direction.SOUTH);
        if (level.getBlockEntity(new BlockPos(ox + 10, oy, oz + 9)) instanceof MillworkBlockEntity press) {
            press.supply(new ItemStack(ModItems.OILSEED_MEAL.get(), 16));
        }
        placeDir(level, new BlockPos(ox + 13, oy, oz + 9), ModBlocks.JAW_CRUSHER.get(), Direction.SOUTH);

        // Early workshop & research row at Z = 13..16
        Block[] workshop = {
                ModBlocks.MANUAL_DYNAMO.get(),
                ModBlocks.MANUAL_GRAIN_MILL.get(),
                ModBlocks.FORMING_BENCH.get(),
                ModBlocks.BELLOWS_BRAZIER.get(),
                ModBlocks.BELLOWS_ALLOY_KILN.get(),
                ModBlocks.GRAVITY_WINCH.get(),
                ModBlocks.MAINSPRING_DRUM.get(),
                ModBlocks.RESEARCH_TABLE_TIER_1.get(),
                ModBlocks.EMPIRICAL_ASSAY_BENCH.get(),
                ModBlocks.VOLTAIC_PILE.get()
        };
        for (int i = 0; i < workshop.length; i++) {
            place(level, new BlockPos(ox + 2 + i * 2, oy, oz + 14), workshop[i]);
        }
        for (int x = 2; x <= 6; x++) {
            placeDir(level, new BlockPos(ox + x, oy, oz + 17), ModBlocks.MECHANICAL_CONVEYOR.get(), Direction.EAST);
        }
    }

    /** Zone 2 — Era II: Energia, Processamento & Logística (X = 31..54, Z = 0..18). */
    private static void buildZone2EraII(ServerLevel level, int ox, int oy, int oz) {
        // Power spine Z = 2
        place(level, new BlockPos(ox + 32, oy, oz + 2), ModBlocks.CREATIVE_ENERGY_SOURCE.get());
        for (int x = 33; x <= 53; x++) {
            if (x == 39) place(level, new BlockPos(ox + x, oy, oz + 2), ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH.get());
            else if (x < 42) placeCopper(level, new BlockPos(ox + x, oy, oz + 2));
            else placeInsulated(level, new BlockPos(ox + x, oy, oz + 2));
        }

        // Generators & storage Z = 4..5
        place(level, new BlockPos(ox + 32, oy, oz + 4), ModBlocks.SOLAR_PANEL.get());
        place(level, new BlockPos(ox + 34, oy, oz + 4), ModBlocks.SOLAR_PANEL.get());
        level.setBlock(new BlockPos(ox + 36, oy, oz + 4), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(ox + 36, oy + 1, oz + 4), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_ALL);
        place(level, new BlockPos(ox + 36, oy + 2, oz + 4), ModBlocks.WIND_TURBINE.get());

        place(level, new BlockPos(ox + 38, oy, oz + 4), ModBlocks.THERMAL_GENERATOR.get());
        place(level, new BlockPos(ox + 40, oy, oz + 4), ModBlocks.COMBUSTION_GENERATOR.get());
        level.setBlock(new BlockPos(ox + 42, oy - 1, oz + 4), Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        place(level, new BlockPos(ox + 42, oy, oz + 4), ModBlocks.THERMOELECTRIC_GENERATOR.get());
        level.setBlock(new BlockPos(ox + 42, oy + 1, oz + 4), Blocks.BLUE_ICE.defaultBlockState(), Block.UPDATE_ALL);
        place(level, new BlockPos(ox + 44, oy, oz + 4), ModBlocks.LEAD_ACID_ACCUMULATOR.get());
        place(level, new BlockPos(ox + 46, oy, oz + 4), ModBlocks.LEAD_ACID_ACCUMULATOR.get());
        place(level, new BlockPos(ox + 48, oy, oz + 4), ModBlocks.ELECTRICAL_NETWORK_ANALYZER.get());
        place(level, new BlockPos(ox + 50, oy, oz + 4), ModBlocks.LOAD_RELAY.get());
        place(level, new BlockPos(ox + 52, oy, oz + 4), ModBlocks.PIEZO_SWITCH.get());

        // Steam & Biofuel Z = 8..10
        placeDir(level, new BlockPos(ox + 32, oy, oz + 8), ModBlocks.STEAM_BOILER.get(), Direction.EAST);
        placeGasPipe(level, new BlockPos(ox + 33, oy, oz + 8));
        placeDir(level, new BlockPos(ox + 34, oy, oz + 8), ModBlocks.STEAM_ENGINE.get(), Direction.EAST);
        placeDir(level, new BlockPos(ox + 35, oy, oz + 8), ModBlocks.ELECTROMAGNETIC_GENERATOR.get(), Direction.EAST);

        placeDir(level, new BlockPos(ox + 38, oy, oz + 8), ModBlocks.BIOMASS_VAT.get(), Direction.EAST);
        placeDir(level, new BlockPos(ox + 39, oy, oz + 8), ModBlocks.GLASS_PIPE.get(), Direction.EAST);
        placeDir(level, new BlockPos(ox + 40, oy, oz + 8), ModBlocks.BIOFUEL_GENERATOR.get(), Direction.EAST);

        placeDir(level, new BlockPos(ox + 44, oy, oz + 8), ModBlocks.PERISTALTIC_PUMP.get(), Direction.EAST);
        placeDir(level, new BlockPos(ox + 45, oy, oz + 8), ModBlocks.FLUID_PIPE.get(), Direction.EAST);
        placeDir(level, new BlockPos(ox + 46, oy, oz + 8), ModBlocks.SETTLING_VAT.get(), Direction.SOUTH);

        // Electric machines & pneumatics Z = 13..16
        Block[] era2Machines = {
                ModBlocks.ELECTROMECHANICAL_PRESS.get(),
                ModBlocks.WIRE_DRAWING_BENCH.get(),
                ModBlocks.ELECTRIC_ALLOY_SMELTER.get(),
                ModBlocks.ELECTRIC_FURNACE.get(),
                ModBlocks.ELECTRIC_SAWMILL.get(),
                ModBlocks.ELECTRIC_MOTOR.get(),
                ModBlocks.RESEARCH_TABLE.get(),
                ModBlocks.QUANTUM_VAULT.get()
        };
        for (int i = 0; i < era2Machines.length; i++) {
            BlockPos mp = new BlockPos(ox + 32 + i * 2, oy, oz + 13);
            placeInsulated(level, mp.north());
            place(level, mp, era2Machines[i]);
        }
        placeDir(level, new BlockPos(ox + 32, oy, oz + 16), ModBlocks.BELLOWS_EJECTOR.get(), Direction.EAST);
        place(level, new BlockPos(ox + 33, oy, oz + 16), ModBlocks.PNEUMATIC_TUBE.get());
        place(level, new BlockPos(ox + 34, oy, oz + 16), ModBlocks.PNEUMATIC_TUBE.get());
        place(level, new BlockPos(ox + 35, oy, oz + 16), ModBlocks.PNEUMATIC_TUBE.get());
        placeDir(level, new BlockPos(ox + 36, oy, oz + 16), ModBlocks.GRAVITATIONAL_SORTER.get(), Direction.EAST);
    }

    /** Zone 3 — Fazendas Autossustentáveis, Gases (QPS), Termodinâmica (QTS) & Reciclagem (X = 59..86, Z = 0..18). */
    private static void buildZone3FarmsQpsQts(ServerPlayer player, ServerLevel level, int ox, int oy, int oz) {
        place(level, new BlockPos(ox + 60, oy, oz + 2), ModBlocks.CREATIVE_ENERGY_SOURCE.get());
        for (int x = 61; x <= 84; x++) {
            placeHv(level, new BlockPos(ox + x, oy, oz + 2));
        }

        // 3 Hydroponic Chambers + 2 Deep Core Miners at Z = 5
        ItemStack[] seeds = {
                new ItemStack(Items.WHEAT_SEEDS),
                new ItemStack(Items.SUNFLOWER),
                new ItemStack(Items.OAK_SAPLING)
        };
        for (int i = 0; i < 3; i++) {
            BlockPos p = new BlockPos(ox + 62 + i * 2, oy, oz + 5);
            placeHv(level, p.north());
            placeHv(level, p.north(2));
            place(level, p, ModBlocks.HYDROPONIC_CHAMBER.get());
            if (level.getBlockEntity(p) instanceof HydroponicChamberBlockEntity hydro) {
                hydro.receiveEnergy(4800);
                hydro.addWaterBucket();
                hydro.addWaterBucket();
                hydro.addWaterBucket();
                hydro.touch(player, seeds[i], InteractionHand.MAIN_HAND);
                hydro.touch(player, new ItemStack(ModItems.PHOSPHATE_FERTILIZER.get(), 16), InteractionHand.MAIN_HAND);
            }
        }
        for (int i = 0; i < 2; i++) {
            BlockPos p = new BlockPos(ox + 70 + i * 3, oy, oz + 5);
            placeHv(level, p.north());
            placeHv(level, p.north(2));
            place(level, p, ModBlocks.DEEP_CORE_MINER.get());
            if (level.getBlockEntity(p) instanceof DeepCoreMinerBlockEntity miner) {
                miner.receiveEnergy(16000);
                miner.addWaterBucket();
                miner.addWaterBucket();
                miner.addWaterBucket();
                miner.addWaterBucket();
            }
        }

        // QTS Line + Industrial Sensor + SCRAM at Z = 9
        BlockPos furn = new BlockPos(ox + 62, oy, oz + 9);
        placeHv(level, furn.north());
        place(level, furn, ModBlocks.ELECTRIC_FURNACE.get());
        place(level, new BlockPos(ox + 63, oy, oz + 9), ModBlocks.THERMAL_CONDUIT.get());
        place(level, new BlockPos(ox + 64, oy, oz + 9), ModBlocks.THERMAL_CONDUIT.get());
        BlockPos towerPos = new BlockPos(ox + 65, oy, oz + 9);
        place(level, towerPos, ModBlocks.COOLING_TOWER.get());
        if (level.getBlockEntity(towerPos) instanceof CoolingTowerBlockEntity tower) {
            tower.addWaterBucket();
            tower.addWaterBucket();
            tower.addWaterBucket();
            tower.thermalBody().addHeat(48000);
        }
        placeDir(level, new BlockPos(ox + 66, oy, oz + 9), ModBlocks.INDUSTRIAL_SENSOR.get(), Direction.EAST);
        place(level, new BlockPos(ox + 68, oy, oz + 9), ModBlocks.EMERGENCY_SCRAM.get());

        // Circular Economy (Slag Reprocessors) + Pressurized Gas Tanks at Z = 14
        BlockPos rep1 = new BlockPos(ox + 62, oy, oz + 14);
        BlockPos rep2 = new BlockPos(ox + 65, oy, oz + 14);
        placeHv(level, rep1.north());
        placeHv(level, rep2.north());
        place(level, rep1, ModBlocks.SLAG_REPROCESSOR.get());
        place(level, rep2, ModBlocks.SLAG_REPROCESSOR.get());
        if (level.getBlockEntity(rep1) instanceof SlagReprocessorBlockEntity r1) {
            r1.receiveEnergy(6400);
            r1.touch(player, new ItemStack(ModItems.SPENT_MATRIX.get(), 16), InteractionHand.MAIN_HAND);
        }
        if (level.getBlockEntity(rep2) instanceof SlagReprocessorBlockEntity r2) {
            r2.receiveEnergy(6400);
            r2.touch(player, new ItemStack(ModItems.ORGANIC_RESIDUE.get(), 16), InteractionHand.MAIN_HAND);
        }

        IndustrialGas[] gases = { IndustrialGas.NITROGEN, IndustrialGas.HYDROGEN, IndustrialGas.OXYGEN };
        int[] amounts = { 8000, 10000, 8000 };
        for (int i = 0; i < gases.length; i++) {
            BlockPos tPos = new BlockPos(ox + 72 + i * 2, oy, oz + 14);
            place(level, tPos, ModBlocks.PRESSURIZED_GAS_TANK.get());
            if (level.getBlockEntity(tPos) instanceof PressurizedGasTankBlockEntity tank) {
                tank.receiveGas(gases[i], amounts[i], Direction.WEST, 320);
            }
            if (i < gases.length - 1) {
                placeGasPipe(level, new BlockPos(ox + 73 + i * 2, oy, oz + 14));
            }
        }
    }

    /** Zone 4 — Era III: Linha Criogênica, Banco Atômico & Computação Quântica (X = 0..54, Z = 23..40). */
    private static void buildZone4EraIII(ServerPlayer player, ServerLevel level, int ox, int oy, int oz) {
        // HV spine for Era III plants at Z = 24
        place(level, new BlockPos(ox + 2, oy, oz + 24), ModBlocks.CREATIVE_ENERGY_SOURCE.get());
        for (int x = 3; x <= 26; x++) {
            placeHv(level, new BlockPos(ox + x, oy, oz + 24));
        }

        Block[] era3Plants = {
                ModBlocks.ATMOSPHERIC_COLLECTOR.get(),
                ModBlocks.AIR_COMPRESSOR.get(),
                ModBlocks.HEAT_EXCHANGER.get(),
                ModBlocks.CRYOGENIC_COLUMN.get(),
                ModBlocks.ELECTROLYTIC_CELL.get(),
                ModBlocks.PRECISION_LATHE.get(),
                ModBlocks.INDUCTION_CRUCIBLE.get(),
                ModBlocks.CIRCUIT_ENGRAVER.get(),
                ModBlocks.MATERIAL_ANALYZER.get()
        };
        for (int i = 0; i < era3Plants.length; i++) {
            BlockPos p = new BlockPos(ox + 4 + i * 2, oy, oz + 26);
            placeHv(level, p.north());
            if (era3Plants[i] == ModBlocks.HEAT_EXCHANGER.get()) {
                level.setBlock(p.below(), Blocks.BLUE_ICE.defaultBlockState(), Block.UPDATE_ALL);
            }
            place(level, p, era3Plants[i]);
            if (era3Plants[i] == ModBlocks.CRYOGENIC_COLUMN.get()) {
                level.setBlock(p.above(), ModBlocks.REFLUX_HEAD.get().defaultBlockState(), Block.UPDATE_ALL);
            }
            if (level.getBlockEntity(p) instanceof PlantBlockEntity plant) {
                plant.receiveEnergy(4000);
                POWERED_PLANTS.add(plant);
            }
        }

        // Atomic Bank + Matter Decomposer + Matter Assembler at (6, oy, oz + 34)
        BlockPos bankPos = new BlockPos(ox + 6, oy, oz + 34);
        place(level, bankPos, ModBlocks.ATOMIC_BANK.get());
        place(level, bankPos.north(), ModBlocks.CREATIVE_ENERGY_SOURCE.get());
        if (level.getBlockEntity(bankPos) instanceof AtomicBank bank) {
            place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
            place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
        }

        // Quantum Computer + Data Bus + Calibration Chamber + Cabinet + Dispatch Yard
        BlockPos cpuPos = new BlockPos(ox + 16, oy, oz + 34);
        place(level, cpuPos, ModBlocks.QUANTUM_COMPUTER.get());
        for (int x = 16; x <= 46; x++) {
            place(level, new BlockPos(ox + x, oy - 1, oz + 34), ModBlocks.DATA_BUS.get());
        }

        BlockPos calPos = new BlockPos(ox + 24, oy, oz + 35);
        Facility cal = assembleFacility(player, level, calPos, ModBlocks.CALIBRATION_CHAMBER.get());
        if (cal != null) {
            registerHatches(cal, level, player);
            var scan = cal.plan().scan(level, player.getUUID());
            if (scan.port(HatchBlock.Type.CRYOGENIC_INLET) != null) {
                scan.port(HatchBlock.Type.CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4));
            }
            cal.command(player, Facility.Action.START);
        }

        BlockPos cabPos = new BlockPos(ox + 34, oy, oz + 35);
        Facility cab = assembleFacility(player, level, cabPos, ModBlocks.CABINET_CONSOLE.get());
        if (cab != null) {
            registerHatches(cab, level, player);
            cab.command(player, Facility.Action.START);
        }

        BlockPos yardPos = new BlockPos(ox + 46, oy, oz + 35);
        Facility yard = assembleFacility(player, level, yardPos, ModBlocks.DISPATCH_YARD.get());
        if (yard != null) {
            registerHatches(yard, level, player);
        }
    }

    /** Zone 5 — Era IV: Complexo de Multiblocos Endgame (X = 0..86, Z = 43..62). */
    private static void buildZone5EraIV(ServerPlayer player, ServerLevel level, int ox, int oy, int oz) {
        // 1. Core Reactor
        BlockPos corePos = new BlockPos(ox + 8, oy, oz + 58);
        Facility core = assembleFacility(player, level, corePos, ModBlocks.CORE_REACTOR.get());
        if (core != null) {
            registerHatches(core, level, player);
            var scan = core.plan().scan(level, player.getUUID());
            if (scan.port(HatchBlock.Type.MATERIAL_INLET) != null) {
                scan.port(HatchBlock.Type.MATERIAL_INLET).supply(new ItemStack(ModItems.CORE_CHARGE.get(), 4));
            }
            fillWater(scan.port(HatchBlock.Type.WATER_INLET), 6000);
            core.command(player, Facility.Action.START);
        }

        // 2. Fission Plant
        BlockPos fissionPos = new BlockPos(ox + 22, oy, oz + 58);
        Facility fission = assembleFacility(player, level, fissionPos, ModBlocks.FISSION_PLANT.get());
        if (fission != null) {
            registerHatches(fission, level, player);
            var scan = fission.plan().scan(level, player.getUUID());
            fillWater(scan.port(HatchBlock.Type.WATER_INLET), 10000);
            fission.command(player, Facility.Action.START);
        }

        // 3. Fusion Plant
        BlockPos fusionPos = new BlockPos(ox + 36, oy, oz + 58);
        Facility fusion = assembleFacility(player, level, fusionPos, ModBlocks.FUSION_PLANT.get());
        if (fusion != null) {
            registerHatches(fusion, level, player);
            var scan = fusion.plan().scan(level, player.getUUID());
            if (scan.port(HatchBlock.Type.CRYOGENIC_INLET) != null) {
                scan.port(HatchBlock.Type.CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 6));
            }
            fusion.command(player, Facility.Action.START);
        }

        // 4. Geothermal Plant & Grid Battery
        BlockPos geoPos = new BlockPos(ox + 48, oy, oz + 58);
        Facility geo = assembleFacility(player, level, geoPos, ModBlocks.GEOTHERMAL_PLANT.get());
        if (geo != null) {
            registerHatches(geo, level, player);
            var scan = geo.plan().scan(level, player.getUUID());
            fillWater(scan.port(HatchBlock.Type.WATER_INLET), 8000);
            geo.command(player, Facility.Action.START);
        }
        place(level, new BlockPos(ox + 52, oy, oz + 52), ModBlocks.GRID_BATTERY.get());

        // 5. Synchrotron
        BlockPos accPos = new BlockPos(ox + 66, oy, oz + 60);
        Facility acc = assembleFacility(player, level, accPos, ModBlocks.SYNCHROTRON.get());
        if (acc != null) {
            registerHatches(acc, level, player);
            var scan = acc.plan().scan(level, player.getUUID());
            if (scan.port(HatchBlock.Type.CRYOGENIC_INLET) != null) {
                scan.port(HatchBlock.Type.CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4));
            }
            acc.command(player, Facility.Action.START);
        }

        // 6. Origin Beacon + 4 Resonance Pylons
        BlockPos beaconPos = new BlockPos(ox + 80, oy, oz + 48);
        place(level, beaconPos, ModBlocks.ORIGIN_BEACON.get());
        for (int i = 0; i < 4; i++) {
            BlockPos pylonPos = SkyArray.corner(beaconPos, i);
            place(level, pylonPos, ModBlocks.RESONANCE_PYLON.get());
            ItemStack tone = SkyArray.Tone.ALL.get(i).icon();
            level.getBlockState(pylonPos).useItemOn(tone, level, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(pylonPos.getCenter(), Direction.UP, pylonPos, false));
        }

        // 7. Return Station TX / RX pair
        BlockPos txPos = new BlockPos(ox + 78, oy, oz + 58);
        BlockPos rxPos = new BlockPos(ox + 84, oy, oz + 58);
        placeDir(level, txPos, ModBlocks.RETURN_STATION.get(), Direction.EAST);
        placeDir(level, txPos.above(), ModBlocks.RETURN_ANTENNA.get(), Direction.EAST);
        placeDir(level, rxPos, ModBlocks.RETURN_STATION.get(), Direction.WEST);
        placeDir(level, rxPos.above(), ModBlocks.RETURN_ANTENNA.get(), Direction.WEST);
        if (level.getBlockEntity(txPos) instanceof ReturnStation tx) {
            player.connection.teleport(txPos.getX() + 0.5, txPos.getY(), txPos.getZ() + 2.0, 180f, 15f);
            tx.bind(player);
            tx.control(player, ReturnStation.Command.MODE);
        }
        if (level.getBlockEntity(rxPos) instanceof ReturnStation rx) {
            player.connection.teleport(rxPos.getX() + 0.5, rxPos.getY(), rxPos.getZ() + 2.0, 180f, 15f);
            rx.bind(player);
            rx.control(player, ReturnStation.Command.MODE);
        }
    }
}
