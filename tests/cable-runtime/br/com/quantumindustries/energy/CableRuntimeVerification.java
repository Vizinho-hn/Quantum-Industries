package br.com.quantumindustries.energy;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.IndustrialCircuitSwitchBlock;
import br.com.quantumindustries.block.entity.CopperCableBlockEntity;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.ElectricalNetworkAnalyzerBlockEntity;
import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.inspection.CableLossPayload;
import br.com.quantumindustries.inspection.InspectionNetworking;
import br.com.quantumindustries.inspection.InspectionSnapshot;
import br.com.quantumindustries.inspection.InspectionSnapshotPayload;
import br.com.quantumindustries.inspection.RequestInspectionPayload;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.menu.ElectricalNetworkAnalyzerMenu;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class CableRuntimeVerification {
    private static final BlockPos POS = new BlockPos(8, 100, 8);
    private static boolean ran;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof CopperCableBlock) {
            state = CopperCableBlock.computeState(level, pos, state);
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }

    private static void clear(ServerLevel level) {
        for (BlockPos pos : BlockPos.betweenClosed(POS.offset(-2, -4, -2), POS.offset(2, 4, 2))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static void verifyMasks(ServerLevel level, CopperCableBlock cable) {
        Direction[] directions = Direction.values();
        for (int mask = 0; mask < 64; mask++) {
            clear(level);
            place(level, POS, cable.defaultBlockState());
            for (int i = 0; i < directions.length; i++) {
                if ((mask & (1 << i)) != 0) {
                    place(level, POS.relative(directions[i]), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
                }
            }
            BlockState state = level.getBlockState(POS);
            var bounds = state.getShape(level, POS).bounds();
            var collision = state.getCollisionShape(level, POS).bounds();
            check(bounds.equals(collision), "collision and selection agree");
            for (int i = 0; i < directions.length; i++) {
                Direction direction = directions[i];
                boolean expected = (mask & (1 << i)) != 0;
                check(state.getValue(CopperCableBlock.PROPERTY_BY_DIRECTION.get(direction)) == expected,
                        "neighbor update " + direction + " mask=" + mask);
                double edge = switch (direction) {
                    case UP -> bounds.maxY; case DOWN -> bounds.minY;
                    case EAST -> bounds.maxX; case WEST -> bounds.minX;
                    case SOUTH -> bounds.maxZ; case NORTH -> bounds.minZ;
                };
                boolean reachesFace = edge == 0 || edge == 1;
                check(reachesFace == expected, "shape arm " + direction + " mask=" + mask);
            }
        }
        clear(level);
        place(level, POS, cable.defaultBlockState());
        place(level, POS.above().north(), cable.defaultBlockState());
        for (var property : CopperCableBlock.PROPERTY_BY_DIRECTION.values()) {
            check(!level.getBlockState(POS).getValue(property), "diagonal must not connect");
        }
        place(level, POS.above(), cable.defaultBlockState());
        check(level.getBlockState(POS).getValue(CopperCableBlock.UP), "stack connects up");
        check(level.getBlockState(POS.above()).getValue(CopperCableBlock.DOWN), "stack connects down");
        level.setBlock(POS.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        check(!level.getBlockState(POS).getValue(CopperCableBlock.UP), "removal disconnects up");
        // Simulate a saved state with no connection properties populated yet.
        place(level, POS.below(), cable.defaultBlockState());
        level.setBlock(POS, cable.defaultBlockState(), Block.UPDATE_CLIENTS);
        ((CopperCableBlockEntity) level.getBlockEntity(POS)).onLoad();
        check(CopperCableBlock.computeState(level, POS, cable.defaultBlockState()) == level.getBlockState(POS),
                "load rebuilds saved connections");
    }

    /** One copper segment limits the whole route, and the fluid pump takes no more than its own budget. */
    private static void verifyHighVoltage(ServerLevel level) {
        for (boolean copper : new boolean[]{false, true}) {
            clear(level);
            var line = ModBlocks.HIGH_VOLTAGE_CABLE.get().defaultBlockState();
            place(level, POS.above(), line);
            place(level, POS.above(2), copper ? ModBlocks.INSULATED_CONDUIT.get().defaultBlockState() : line);
            place(level, POS.above(3), ModBlocks.FILLING_PUMP.get().defaultBlockState());
            place(level, POS.above(), line);
            place(level, POS.above(2), level.getBlockState(POS.above(2)));
            int[] stock = {5000};
            int sent = CableNetwork.transfer(level, POS, () -> stock[0], amount -> {
                int taken = Math.min(amount, stock[0]);
                stock[0] -= taken;
                return taken;
            }, 5000);
            int stored = ((EnergyInspectable) level.getBlockEntity(POS.above(3))).energy();
            check(stored == (copper ? 64 : 4096), "high voltage line, copper=" + copper + " delivered " + stored);
            check(5000 - stock[0] >= stored && 5000 - stock[0] - stored <= 1, "high voltage debit " + stock[0] + " sent " + sent);
        }
        clear(level);
    }

    private static void verifyEnergy(ServerLevel level, CopperCableBlock cable, Direction direction) {
        clear(level);
        BlockPos targetPos = POS.relative(direction, 3);
        place(level, POS, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        place(level, targetPos, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        place(level, POS.relative(direction), cable.defaultBlockState());
        place(level, POS.relative(direction, 2), cable.defaultBlockState());
        var source = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(POS);
        var target = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(targetPos);
        source.setStoredEnergy(100);
        CableNetwork.transfer(level, POS, source::energy, source::extractEnergy, 100);
        int delivered = cable.insulated() ? 64 : 32;
        check(source.energy() == 100 - delivered && target.energy() == delivered,
                "vertical FE conservation and rate " + direction);
        check(target.receiveEnergy(250 - delivered) == 250 - delivered,
                "prepare a receiver with 6 FE of input budget remaining");
        BlockPos secondCablePos = POS.relative(direction, 2);
        BlockPos firstCablePos = POS.relative(direction);
        level.setBlock(firstCablePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(secondCablePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        place(level, firstCablePos, cable.defaultBlockState());
        place(level, secondCablePos, cable.defaultBlockState());
        var secondCable = (CopperCableBlockEntity) level.getBlockEntity(secondCablePos);
        var firstCable = (CopperCableBlockEntity) level.getBlockEntity(firstCablePos);
        int sourceBefore = source.energy();
        CableNetwork.transfer(level, POS, source::energy, source::extractEnergy, 100);
        int loss = firstCable.loss() + secondCable.loss();
        check(target.energy() == 256 && sourceBefore - source.energy() == 6 + loss,
                "partial receipt debits only confirmed FE and route loss");
        sourceBefore = source.energy();
        CableNetwork.transfer(level, POS, source::energy, source::extractEnergy, 100);
        check(source.energy() == sourceBefore && target.energy() == 256
                        && firstCable.loss() + secondCable.loss() == loss,
                "receiver with zero tick budget neither debits FE nor records loss");
        var state = level.getBlockState(POS.relative(direction));
        check(state.getValue(CopperCableBlock.PROPERTY_BY_DIRECTION.get(direction.getOpposite())),
                "machine connection " + direction);
        level.setBlock(POS.relative(direction, 2), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        int before = target.energy();
        CableNetwork.transfer(level, POS, source::energy, source::extractEnergy, 100);
        check(target.energy() == before, "broken vertical network cannot transfer");
    }

    private static void verifyMaterialHeater(ServerLevel level) {
        clear(level);
        BlockPos cablePos = POS.east();
        BlockPos heaterPos = POS.east(2);
        place(level, POS, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        place(level, cablePos, ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
        place(level, heaterPos, ModBlocks.ELECTRIC_FURNACE.get().defaultBlockState());
        var source = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(POS);
        var heater = (br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity)
                level.getBlockEntity(heaterPos);
        source.setStoredEnergy(500);
        heater.menuInventory().setItem(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.INPUT_SLOT,
                new ItemStack(Items.RAW_COPPER));
        heater.menuInventory().setItem(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.HEATER_SLOT,
                new ItemStack(ModItems.COPPER_COIL.get()));
        int copperSourceBefore = source.energy();
        CableNetwork.transfer(level, POS, source::energy, source::extractEnergy, 100);
        // A cable fills the buffer. The coil draws from that buffer, not directly from the cable.
        int charged = heater.energy();
        check(charged == 64 && copperSourceBefore - source.energy() == charged,
                "one insulated segment fills the furnace within its tick allowance");
        heater.tick();
        int copperDebit = charged - heater.energy();
        var copperReading = heater.heaterCircuitReading();
        check(copperDebit > 0 && heater.heaterLastDebitFe() == copperDebit,
                "copper heater receives and consumes FE over the real cable network");
        check(copperReading != null && copperReading.status()
                        == br.com.quantumindustries.energy.qes.ElectricalNetworkState.NetworkStatus.CURRENT_LIMITED,
                "copper heater circuit reports source current limiting");
        check(copperReading.currentMa() <= br.com.quantumindustries.energy.qes.MaterialCircuitModel.SOURCE_MAX_CURRENT_MA,
                "overload remains inside the configured current ceiling");
        check(Math.abs(copperReading.network().extractedFePerTick()
                        - copperReading.network().deliveredFePerTick()
                        - copperReading.network().lossFePerTick()) < 0.01,
                "copper source draw balances resistor output and internal source losses");
        check(heater.heaterLastHeatFe() <= heater.heaterLastDebitFe(),
                "copper coil heat never exceeds the source FE debit");

        var savedCopper = heater.saveWithoutMetadata(level.registryAccess());
        var restoredCopper = new br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity(
                heaterPos, heater.getBlockState());
        restoredCopper.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), savedCopper));
        check("copper".equals(restoredCopper.heaterMaterialId())
                        && restoredCopper.heaterLastDebitFe() == heater.heaterLastDebitFe(),
                "installed copper heater and last FE debit survive save and reload");

        heater.menuInventory().setItem(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.HEATER_SLOT,
                new ItemStack(ModItems.CONSTANTAN_COIL.get()));
        int constantanBefore = heater.energy();
        check(constantanBefore >= heater.HEATING_FE_PER_TICK, "both coils run with the full power allowance");
        heater.tick();
        int constantanDebit = constantanBefore - heater.energy();
        check(constantanDebit == heater.heaterLastDebitFe()
                        && charged == heater.energy() + copperDebit + constantanDebit,
                "both coil debits agree with the buffer and its original charge");
        var constantanReading = heater.heaterCircuitReading();
        check(constantanDebit > 0 && constantanDebit < copperDebit,
                "constantan resistive load spends less stored FE than the overloaded copper coil");
        check(constantanReading != null && constantanReading.currentMa() < copperReading.currentMa()
                        && constantanReading.dissipatedFePerTick() < copperReading.dissipatedFePerTick(),
                "constantan resistance lowers the solved current and power at fixed voltage");
        check(Math.abs(constantanReading.network().extractedFePerTick()
                        - constantanReading.network().deliveredFePerTick()
                        - constantanReading.network().lossFePerTick()) < 0.01
                        && heater.heaterLastHeatFe() <= heater.heaterLastDebitFe(),
                "constantan source draw includes solver losses and heat remains conservative");
        var savedConstantan = heater.saveWithoutMetadata(level.registryAccess());
        var restoredConstantan = new br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity(
                heaterPos, heater.getBlockState());
        restoredConstantan.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), savedConstantan));
        check("constantan".equals(restoredConstantan.heaterMaterialId()),
                "constantan heater selection survives a second save and reload");
        heater.menuInventory().setItem(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.INPUT_SLOT,
                ItemStack.EMPTY);
        heater.tick();
        check(heater.heaterCircuitReading() == null && heater.heaterLastDebitFe() == 0
                        && heater.heaterLastHeatFe() == 0,
                "inactive heater clears the previous circuit point and debit");
        clear(level);
    }

    private static void verifySurvivalCoilCrafting(ServerLevel level) {
        clear(level);
        place(level, POS, Blocks.CRAFTING_TABLE.defaultBlockState());
        BlockPos furnacePos = POS.east();
        place(level, furnacePos, ModBlocks.ELECTRIC_FURNACE.get().defaultBlockState());
        var furnace = (br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity)
                level.getBlockEntity(furnacePos);
        FakePlayer unstudied = new FakePlayer(level, new GameProfile(java.util.UUID.randomUUID(), "UnstudiedHeater"));
        FakePlayer analyzed = new FakePlayer(level, new GameProfile(java.util.UUID.randomUUID(), "AnalyzedHeater"));
        unstudied.setPos(furnacePos.getX() + 0.5, furnacePos.getY(), furnacePos.getZ() + 0.5);
        analyzed.setPos(furnacePos.getX() + 0.5, furnacePos.getY(), furnacePos.getZ() + 0.5);
        check(!unstudied.getAbilities().instabuild && !analyzed.getAbilities().instabuild,
                "both material-circuit operators use survival inventories");
        var research = br.com.quantumindustries.research.WorldResearchData.get(level);
        check(br.com.quantumindustries.research.ResearchCatalog.STUDIES.stream()
                        .noneMatch(study -> research.knows(unstudied, study.id())),
                "first survival operator has no studies before coil crafting");
        var copperProfile = br.com.quantumindustries.assay.InstrumentalAnalysis.profile("copper");
        var constantanProfile = br.com.quantumindustries.assay.InstrumentalAnalysis.profile("constantan");
        check(br.com.quantumindustries.assay.InstrumentalAnalysis.record(analyzed, copperProfile)
                        && br.com.quantumindustries.assay.InstrumentalAnalysis.record(analyzed, constantanProfile),
                "second survival operator has individual instrumental results");

        int copperResistance = -1;
        int constantanResistance = -1;
        for (FakePlayer operator : new FakePlayer[]{unstudied, analyzed}) {
            int currentCopper = craftAndInstallHeater(level, operator, furnacePos, "copper_coil");
            if (copperResistance < 0) copperResistance = currentCopper;
            else check(copperResistance == currentCopper,
                    "analyzed history does not change the copper reference resistance");
            removeInstalledHeater(operator, furnacePos);

            int currentConstantan = craftAndInstallHeater(level, operator, furnacePos, "constantan_coil");
            if (constantanResistance < 0) constantanResistance = currentConstantan;
            else check(constantanResistance == currentConstantan,
                    "analyzed history does not change the constantan reference resistance");
            removeInstalledHeater(operator, furnacePos);
        }
        check(copperResistance == 1_720 && constantanResistance == 49_000,
                "both survival players craft both real coils with the same physical references");
        check(br.com.quantumindustries.research.ResearchCatalog.STUDIES.stream()
                        .noneMatch(study -> research.knows(unstudied, study.id())),
                "crafting and installing coils does not require scientific studies");
        clear(level);
    }

    /** The panel hides the machine slots on its other pages, turns the faces and keeps furnaces saved before it. */
    private static void verifyFurnacePanel(ServerLevel level) throws Exception {
        clear(level);
        place(level, POS, ModBlocks.ELECTRIC_FURNACE.get().defaultBlockState());
        var furnace = (ElectricFurnaceBlockEntity) level.getBlockEntity(POS);
        var player = new FakePlayer(level, new GameProfile(java.util.UUID.randomUUID(), "PanelOperator"));
        player.setPos(POS.getX() + 0.5, POS.getY(), POS.getZ() + 0.5);
        var menu = new br.com.quantumindustries.menu.ElectricFurnaceMenu(3, player.getInventory(), POS);
        player.containerMenu = menu;
        int hotbar = ElectricFurnaceBlockEntity.SLOT_COUNT + 27;

        check(menu.clickMenuButton(player, br.com.quantumindustries.menu.PortConfigurationMenu.HIDE_MACHINE_SLOTS), "the panel hides the machine slots");
        player.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 4));
        menu.clicked(hotbar, 0, ContainerInput.QUICK_MOVE, player);
        player.getInventory().setItem(1, new ItemStack(ModItems.COPPER_COIL.get()));
        menu.clicked(hotbar + 1, 0, ContainerInput.QUICK_MOVE, player);
        for (int slot = 0; slot < ElectricFurnaceBlockEntity.SLOT_COUNT; slot++)
            check(menu.getSlot(slot).getItem().isEmpty(), "hidden slot " + slot + " receives nothing");
        check(player.getInventory().countItem(Items.RAW_IRON) == 4 && player.getInventory().countItem(ModItems.COPPER_COIL.get()) == 1,
                "shift-click on a hidden page keeps the items with the player");
        check(menu.clickMenuButton(player, br.com.quantumindustries.menu.PortConfigurationMenu.SHOW_MACHINE_SLOTS), "the panel shows the machine slots");
        for (int slot = ElectricFurnaceBlockEntity.SLOT_COUNT; slot < menu.slots.size(); slot++)
            if (menu.getSlot(slot).getItem().is(Items.RAW_IRON)) menu.clicked(slot, 0, ContainerInput.QUICK_MOVE, player);
        check(menu.getSlot(ElectricFurnaceBlockEntity.INPUT_SLOT).getItem().getCount() == 4, "the visible input takes the same stack");

        for (var expected : new ConnectionMode[] { ConnectionMode.NONE, ConnectionMode.PULL }) {
            var next = MachineFaces.next(furnace, MachineFaces.Medium.ENERGY, Direction.EAST);
            check(next == expected, "an energy input only opens and closes, got " + next);
            check(menu.clickMenuButton(player, MachineFaces.button(MachineFaces.Medium.ENERGY, Direction.EAST, next, false)), "the server accepts the face");
            check(MachineFaces.effective(furnace, MachineFaces.Medium.ENERGY, Direction.EAST) == expected, "the face changed to " + expected);
        }
        check(MachineFaces.next(furnace, MachineFaces.Medium.ITEMS, Direction.EAST) == ConnectionMode.AUTO.next(), "an item face follows the whole cycle");
        menu.removed(player);
        player.containerMenu = player.inventoryMenu;

        var saved = net.minecraft.nbt.TagParser.parseCompoundFully(Files.readString(Path.of("../../../tests/cable-runtime/furnace-2026-12-25.snbt")));
        var old = new ElectricFurnaceBlockEntity(POS, furnace.getBlockState());
        old.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved));
        check(old.input().is(Items.RAW_IRON) && old.input().getCount() == 3, "an older furnace keeps its input");
        check("copper".equals(old.heaterMaterialId()), "an older furnace keeps its coil");
        check(old.progress() == 40 && old.thermalBody().temperatureC() >= 175, "an older furnace keeps its batch and its heat");
        check(MachineFaces.effective(old, MachineFaces.Medium.ENERGY, Direction.NORTH) == ConnectionMode.NONE, "an older furnace keeps its closed face");
        clear(level);
    }

    private static int craftAndInstallHeater(ServerLevel level, FakePlayer player, BlockPos furnacePos,
                                             String recipeId) {
        boolean copper = recipeId.equals("copper_coil");
        String study = copper ? "copper_winding" : "electric_alloy_smelting";
        var recipe = br.com.quantumindustries.recipe.FoundationRecipe.previews(
                        br.com.quantumindustries.research.ResearchCatalog.indexOf(study)).stream()
                .filter(preview -> preview.output().is(copper ? ModItems.COPPER_COIL.get()
                        : ModItems.CONSTANTAN_COIL.get())).findFirst().orElseThrow();
        var crafting = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(level, POS));
        player.containerMenu = crafting;
        var cells = crafting.getInputGridSlots();
        for (int index = 0; index < recipe.ingredients().size(); index++) {
            cells.get(index).set(recipe.ingredients().get(index).copy());
        }
        crafting.slotsChanged(cells.getFirst().container);
        ItemStack result = crafting.getResultSlot().getItem();
        check(result.is(copper ? ModItems.COPPER_COIL.get() : ModItems.CONSTANTAN_COIL.get()),
                "survival crafting menu assembles " + recipeId);
        crafting.clicked(0, 0, ContainerInput.PICKUP, player);
        check(crafting.getCarried().is(copper ? ModItems.COPPER_COIL.get() : ModItems.CONSTANTAN_COIL.get()),
                "survival operator takes the crafted " + recipeId);
        player.getInventory().setItem(0, crafting.getCarried().copy());
        crafting.setCarried(ItemStack.EMPTY);
        crafting.removed(player);
        player.containerMenu = player.inventoryMenu;

        var menu = new br.com.quantumindustries.menu.ElectricFurnaceMenu(2, player.getInventory(), furnacePos);
        player.containerMenu = menu;
        check(menu.getSlot(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.HEATER_SLOT)
                        .mayPlace(player.getInventory().getItem(0)),
                "normal furnace slot accepts crafted " + recipeId);
        menu.clicked(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.SLOT_COUNT + 27,
                0, ContainerInput.PICKUP, player);
        menu.clicked(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.HEATER_SLOT,
                0, ContainerInput.PICKUP, player);
        check(menu.getCarried().isEmpty(), "normal furnace slot installs " + recipeId);
        var furnace = (br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity)
                level.getBlockEntity(furnacePos);
        String expectedMaterial = copper ? "copper" : "constantan";
        check(expectedMaterial.equals(furnace.heaterMaterialId()), "installed coil resolves to " + expectedMaterial);
        return furnace.heaterResistanceMilliOhms();
    }

    private static void removeInstalledHeater(FakePlayer player, BlockPos furnacePos) {
        var menu = player.containerMenu;
        menu.clicked(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.HEATER_SLOT,
                0, ContainerInput.PICKUP, player);
        menu.clicked(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.SLOT_COUNT + 27,
                0, ContainerInput.PICKUP, player);
        check(menu.getCarried().isEmpty(), "survival operator removes the installed coil through its menu");
        menu.removed(player);
        player.containerMenu = player.inventoryMenu;
    }

    private static void verifyDynamoFaces(ServerLevel level) {
        Direction[] facings = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        Direction[] ports = {Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH};
        for (int i = 0; i < facings.length; i++) {
            for (Direction side : Direction.values()) {
                for (int distance : new int[]{1, 2}) {
                    clear(level);
                    place(level, POS, ModBlocks.MANUAL_DYNAMO.get().defaultBlockState().setValue(
                            net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facings[i]));
                    BlockPos targetPos = POS.relative(side, distance);
                    place(level, targetPos, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
                    if (distance == 2) {
                        BlockPos wire = POS.relative(side);
                        place(level, wire, ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
                        check(level.getBlockState(wire).getValue(CopperCableBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite()))
                                == (side == ports[i]), "dynamo visual port follows rotation");
                    }
                    var dynamo = (br.com.quantumindustries.block.entity.ManualDynamoBlockEntity) level.getBlockEntity(POS);
                    dynamo.install(true);
                    check(dynamo.turn(), "test dynamo generates a paid crank pulse");
                    dynamo.tick();
                    var target = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(targetPos);
                    check(target.energy() == (side == ports[i] ? 12 : 0), "dynamo FE face " + facings[i] + "/" + side + " distance=" + distance);
                    check(dynamo.energy() + target.energy() == 12, "port rejection preserves FE");
                }
            }
        }
    }

    private static void verifyIndustrialSwitch(ServerLevel level) {
        clear(level);
        var switchBlock = ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH.get();
        var closedProperty = br.com.quantumindustries.block.IndustrialCircuitSwitchBlock.CLOSED;
        var redstoneProperty = br.com.quantumindustries.block.IndustrialCircuitSwitchBlock.REDSTONE_CONTROLLED;
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        BlockPos sourcePos = POS.north(2), targetPos = POS.south(2), sidePos = POS.east();
        place(level, sourcePos, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        place(level, targetPos, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        place(level, sidePos, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        place(level, POS.north(), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
        place(level, POS.south(), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
        place(level, POS, switchBlock.defaultBlockState().setValue(facing, Direction.NORTH));
        var source = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(sourcePos);
        var target = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(targetPos);
        var side = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(sidePos);
        source.setStoredEnergy(300);
        CableNetwork.transfer(level, sourcePos, source::energy, source::extractEnergy, 100);
        check(target.energy() == 0 && source.energy() == 300, "open switch isolates circuit");
        level.setBlock(POS, level.getBlockState(POS).setValue(closedProperty, true), Block.UPDATE_ALL);
        CableNetwork.transfer(level, sourcePos, source::energy, source::extractEnergy, 100);
        check(target.energy() == 64 && source.energy() == 236, "closed switch transmits 64 FE");
        check(side.energy() == 0, "switch cannot deliver through a side without terminal");
        level.setBlock(POS, level.getBlockState(POS).setValue(closedProperty, false), Block.UPDATE_ALL);
        level.setBlock(sidePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (int z = -2; z <= 2; z++)
            place(level, POS.offset(1, 0, z), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
        CableNetwork.transfer(level, sourcePos, source::energy, source::extractEnergy, 100);
        check(target.energy() == 128 && source.energy() == 172, "alternative route survives open switch");
        level.setBlock(POS, level.getBlockState(POS).setValue(redstoneProperty, true), Block.UPDATE_ALL);
        level.setBlock(POS.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        br.com.quantumindustries.block.IndustrialCircuitSwitchBlock.refreshRedstone(level, POS, level.getBlockState(POS));
        check(level.getBlockState(POS).getValue(closedProperty), "redstone closes switch");
        level.setBlock(POS.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        br.com.quantumindustries.block.IndustrialCircuitSwitchBlock.refreshRedstone(level, POS, level.getBlockState(POS));
        check(!level.getBlockState(POS).getValue(closedProperty), "redstone removal opens switch");
    }

    private static void verifyAnalyzerTopology(ServerLevel level){
        clear(level);
        var wire=ModBlocks.INSULATED_CONDUIT.get().defaultBlockState();
        var battery=ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState();
        place(level,POS,wire);
        place(level,POS.north(),wire);
        place(level,POS.north().east(),wire);
        place(level,POS.east(),battery);
        place(level,POS.south(2),battery);
        place(level,POS.south(),ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
        place(level,POS.west().north(2),wire);
        BlockPos analyzer=POS.above();
        place(level,analyzer,ModBlocks.ELECTRICAL_NETWORK_ANALYZER.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.UP));
        check(level.getBlockState(POS).getValue(CopperCableBlock.UP),"passive probe has visual contact");
        ((LeadAcidAccumulatorBlockEntity)level.getBlockEntity(POS.east())).setStoredEnergy(123);
        ((LeadAcidAccumulatorBlockEntity)level.getBlockEntity(POS.south(2))).setStoredEnergy(456);
        var open=ElectricalNetworkTelemetry.scan(level,analyzer,POS);
        check(open.connected()&&open.cables()==3&&open.endpoints()==1,"open switch and isolated cable excluded");
        check(open.stored()==123&&open.capacity()==50000,"shared endpoint counted once, no analyzer buffer");
        level.setBlock(POS.south(),level.getBlockState(POS.south()).setValue(
                br.com.quantumindustries.block.IndustrialCircuitSwitchBlock.CLOSED,true),Block.UPDATE_ALL);
        var closed=ElectricalNetworkTelemetry.scan(level,analyzer,POS);
        check(closed.cables()==4&&closed.endpoints()==2&&closed.stored()==579,"closed switch expands measured scope");
        check(closed.nodes().size()==6,"map contains only reachable nodes");
        check(closed.busiest().size()==4,"bottlenecks are cable nodes only");
    }

    private static void verifyResistivePartialTransfer(ServerLevel level) {
        int segments = 16;
        BlockPos sourcePos = POS.above(8);
        BlockPos receiverPos = sourcePos.above(segments + 1);
        var battery = ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState();
        var wire = ModBlocks.COPPER_BUSBAR.get().defaultBlockState();
        place(level, sourcePos, battery);
        place(level, receiverPos, battery);
        for (int i = 1; i <= segments; i++) place(level, sourcePos.above(i), wire);
        var source = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(sourcePos);
        var receiver = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(receiverPos);
        source.setStoredEnergy(100);
        check(receiver.receiveEnergy(232) == 232, "prepare 24 FE of remaining receiver budget");
        CableNetwork.transfer(level, sourcePos, source::energy, source::extractEnergy, 32);
        int loss = 0;
        for (int i = 1; i <= segments; i++) {
            loss += ((CopperCableBlockEntity) level.getBlockEntity(sourcePos.above(i))).loss();
        }
        check(receiver.energy() == 256 && loss > 0 && 100 - source.energy() == 24 + loss,
                "resistive route records positive loss and debits only the accepted FE plus that loss");
        for (int i = 0; i <= segments + 1; i++) {
            level.setBlock(sourcePos.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static void verifyBatteryBudget(ServerLevel level) {
        clear(level);
        place(level, POS, ModBlocks.VOLTAIC_PILE.get().defaultBlockState());
        var pile = (br.com.quantumindustries.block.entity.VoltaicPileBlockEntity) level.getBlockEntity(POS);
        check(pile.receiveEnergy(30) == 0 && pile.energy() == 0, "primary pile cannot receive electrical energy");
        pile.setStoredEnergy(100);
        check(pile.extractEnergy(3) == 3 && pile.extractEnergy(30) == 1
                && pile.extractEnergy(1) == 0 && pile.energy() == 96, "pile output limit shared across calls");
        clear(level);
        place(level, POS, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        var accumulator = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(POS);
        check(accumulator.receiveEnergy(200) == 200 && accumulator.receiveEnergy(100) == 56
                && accumulator.receiveEnergy(1) == 0, "accumulator input limit shared across calls");
        accumulator.setStoredEnergy(500);
        check(accumulator.extractEnergy(200) == 200 && accumulator.extractEnergy(100) == 56
                && accumulator.extractEnergy(1) == 0 && accumulator.energy() == 244, "accumulator output limit shared across calls");
    }

    private static final class CableBenchmark {
        private static final int[] WIDTHS = {4, 8, 16};
        private static final BlockPos ORIGIN = new BlockPos(0, 132, 0);
        private static final int WARMUP_TICKS = 40;
        private static final int SAMPLE_TICKS = 100;
        private static final int OFFER_FE = 32;

        private final LeadAcidAccumulatorBlockEntity firstSource;
        private final LeadAcidAccumulatorBlockEntity secondSource;
        private final LeadAcidAccumulatorBlockEntity firstReceiver;
        private final LeadAcidAccumulatorBlockEntity secondReceiver;
        private final CopperCableBlockEntity[] cables;
        private final boolean cacheEnabled;
        private final boolean continuousEdit;
        private final BlockPos editCablePos;
        private boolean editClosed = true;
        private final long[] samples = new long[SAMPLE_TICKS];
        private int ticks;
        private long debited;
        private long firstCredit;
        private long secondCredit;
        private long lost;

        private CableBenchmark(ServerLevel level, int width, boolean cacheEnabled, boolean continuousEdit) {
            this.cacheEnabled = cacheEnabled;
            this.continuousEdit = continuousEdit;
            CableNetwork.setDiscoveryCacheEnabled(cacheEnabled);
            int depth = width / 2;
            // A rectangular mesh gives each scenario loops and branching within chunk (0, 0).
            cables = new CopperCableBlockEntity[width * depth];
            var cableState = ModBlocks.INSULATED_CONDUIT.get().defaultBlockState();
            for (int z = 0; z < depth; z++) {
                for (int x = 0; x < width; x++) {
                    BlockPos pos = ORIGIN.offset(x, 0, z);
                    place(level, pos, cableState);
                    cables[z * width + x] = (CopperCableBlockEntity) level.getBlockEntity(pos);
                }
            }
            editCablePos = ORIGIN.offset(width / 2, 0, depth / 2);
            firstSource = placeAccumulator(level, ORIGIN.above());
            secondSource = placeAccumulator(level, ORIGIN.offset(width - 1, 1, depth - 1));
            firstReceiver = placeAccumulator(level, ORIGIN.offset(width - 1, 1, 0));
            secondReceiver = placeAccumulator(level, ORIGIN.offset(0, 1, depth - 1));
        }

        private static LeadAcidAccumulatorBlockEntity placeAccumulator(ServerLevel level, BlockPos pos) {
            place(level, pos, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
            return (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(pos);
        }

        private boolean offer(ServerLevel level) {
            if (continuousEdit) {
                editClosed = !editClosed;
                var cable = (CopperCableBlockEntity) level.getBlockEntity(editCablePos);
                cable.connectionModes().set(Direction.NORTH, editClosed ? ConnectionMode.AUTO : ConnectionMode.NONE);
                cable.connectionChanged();
            }
            firstSource.setStoredEnergy(OFFER_FE);
            secondSource.setStoredEnergy(OFFER_FE);
            long started = System.nanoTime();
            CableNetwork.transfer(level, firstSource.getBlockPos(), firstSource::energy, firstSource::extractEnergy,
                    OFFER_FE, target -> target == firstReceiver || target == secondReceiver);
            CableNetwork.transfer(level, secondSource.getBlockPos(), secondSource::energy, secondSource::extractEnergy,
                    OFFER_FE, target -> target == firstReceiver || target == secondReceiver);
            long elapsed = System.nanoTime() - started;

            int firstDebit = OFFER_FE - firstSource.energy();
            int secondDebit = OFFER_FE - secondSource.energy();
            int firstReceived = firstReceiver.energy();
            int secondReceived = secondReceiver.energy();
            int tickLoss = 0;
            for (var cable : cables) {
                // An unused cable can still show the previous tick's inspection loss.
                if (cable.availableThisTick(level.getGameTime()) < cable.capacity()) tickLoss += cable.loss();
            }
            check(firstDebit > 0 && secondDebit > 0 && firstReceived + secondReceived > 0,
                    "benchmark transfers FE from both sources with " + cables.length + " cables");
            check(firstDebit + secondDebit == firstReceived + secondReceived + tickLoss,
                    "benchmark FE balance with " + cables.length + " cables at tick " + level.getGameTime());

            // Empty all four before the next world tick so only the two explicit offers run.
            firstSource.setStoredEnergy(0);
            secondSource.setStoredEnergy(0);
            firstReceiver.setStoredEnergy(0);
            secondReceiver.setStoredEnergy(0);

            int sample = ticks++ - WARMUP_TICKS;
            if (sample < 0) return false;
            samples[sample] = elapsed;
            debited += firstDebit + secondDebit;
            firstCredit += firstReceived;
            secondCredit += secondReceived;
            lost += tickLoss;
            return sample == samples.length - 1;
        }

        private String report() {
            check(firstCredit > 0 && secondCredit > 0, "benchmark delivers FE to both receivers");
            java.util.Arrays.sort(samples);
            long delivered = firstCredit + secondCredit;
            String tag = continuousEdit ? "BENCH_EDIT" : "BENCH";
            return ("%s cache=%s cables=%d warmup_ticks=%d sample_ticks=%d p50_ns=%d p95_ns=%d "
                    + "debited_fe=%d delivered_fe=%d loss_fe=%d balance_fe=%d%n")
                    .formatted(tag, cacheEnabled ? "on" : "off", cables.length, WARMUP_TICKS, SAMPLE_TICKS,
                            percentile(50), percentile(95), debited, delivered, lost, debited - delivered - lost);
        }

        private long percentile(int percent) {
            return samples[Math.ceilDiv(samples.length * percent, 100) - 1];
        }

        private void clear(ServerLevel level) {
            var air = Blocks.AIR.defaultBlockState();
            for (var accumulator : new LeadAcidAccumulatorBlockEntity[]{
                    firstSource, secondSource, firstReceiver, secondReceiver}) {
                level.setBlock(accumulator.getBlockPos(), air, Block.UPDATE_ALL);
            }
            for (var cable : cables) level.setBlock(cable.getBlockPos(), air, Block.UPDATE_ALL);
        }
    }

    private record BenchCase(int width, boolean cacheEnabled, boolean continuousEdit) {}
    private static final BenchCase[] BENCH_CASES = {
            new BenchCase(4, false, false), new BenchCase(4, true, false),
            new BenchCase(8, false, false), new BenchCase(8, true, false),
            new BenchCase(16, false, false), new BenchCase(16, true, false),
            new BenchCase(8, false, true), new BenchCase(8, true, true),
    };
    private static final java.util.Map<String, String> BASELINE_TOTALS = new java.util.HashMap<>();
    private static CableBenchmark benchmark;
    private static int benchmarkIndex;
    private static TelemetryPacketStage telemetryStage;
    private static String result;

    private static final class TelemetryPacketStage {
        private enum Phase { WAIT_ALIGN, ACTIVE_WINDOW, WAIT_ACTIVE_SYNC, WAIT_IDLE_WINDOW, PACKET_MEASURE }

        private static final int SEGMENTS = 6;
        private static final int MEASURE_TICKS = 100;
        private static final BlockPos BASE = POS.above(8);
        private static final BlockPos FIRST_CABLE = BASE.above();
        private static final BlockPos RECEIVER = BASE.above(SEGMENTS + 1);
        private static final BlockPos ANALYZER = FIRST_CABLE.east();

        private final LeadAcidAccumulatorBlockEntity source;
        private final LeadAcidAccumulatorBlockEntity receiver;
        private final ElectricalNetworkAnalyzerBlockEntity analyzer;
        private BlockPos inspectCable = FIRST_CABLE;
        private final FakePlayer playerA;
        private final FakePlayer playerB;
        private final FakePlayer netherPlayer;
        private final int analyzerPhase;
        private final int[] snapshotCounts = new int[4];
        private final int[] lossCounts = new int[4];

        private Phase phase = Phase.WAIT_ALIGN;
        private long bucket0;
        private long idleStartBucket;
        private int measureCase;
        private int measureTick;
        private ElectricalNetworkAnalyzerMenu menuA;
        private ElectricalNetworkAnalyzerMenu menuB;

        TelemetryPacketStage(ServerLevel level) {
            level.setChunkForced(0, 0, true);
            var battery = ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState();
            var busbar = ModBlocks.COPPER_BUSBAR.get().defaultBlockState();
            place(level, BASE, battery);
            for (int i = 1; i <= SEGMENTS; i++) place(level, BASE.above(i), busbar);
            place(level, RECEIVER, battery);
            place(level, ANALYZER, ModBlocks.ELECTRICAL_NETWORK_ANALYZER.get().defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.EAST));
            source = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(BASE);
            receiver = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(RECEIVER);
            analyzer = (ElectricalNetworkAnalyzerBlockEntity) level.getBlockEntity(ANALYZER);
            analyzerPhase = Math.floorMod(ANALYZER.asLong(), CableTelemetryWindow.TICKS);

            playerA = new FakePlayer(level, new GameProfile(
                    UUID.fromString("11111111-1111-4111-8111-111111111111"), "TelemetryViewerA"));
            playerB = new FakePlayer(level, new GameProfile(
                    UUID.fromString("22222222-2222-4222-8222-222222222222"), "TelemetryViewerB"));
            for (var player : new FakePlayer[]{playerA, playerB}) {
                player.setPos(ANALYZER.getX() + 1.5, ANALYZER.getY(), ANALYZER.getZ() + 0.5);
                player.setItemSlot(EquipmentSlot.HEAD, ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance());
            }
            var nether = level.getServer().getLevel(Level.NETHER);
            netherPlayer = new FakePlayer(nether != null ? nether : level, new GameProfile(
                    UUID.fromString("33333333-3333-4333-8333-333333333333"), "TelemetryWrongDim"));
        }

        boolean tick(ServerLevel level) {
            long time = level.getGameTime();
            long bucket = Math.floorDiv(time, CableTelemetryWindow.TICKS);
            switch (phase) {
                case WAIT_ALIGN -> {
                    if (Math.floorMod(time, CableTelemetryWindow.TICKS) != CableTelemetryWindow.TICKS - 1) return true;
                    bucket0 = bucket + 1;
                    phase = Phase.ACTIVE_WINDOW;
                    return true;
                }
                case ACTIVE_WINDOW -> {
                    if (bucket == bucket0) {
                        source.setStoredEnergy(500);
                        receiver.setStoredEnergy(0);
                        CableNetwork.transfer(level, BASE, source::energy, source::extractEnergy, 32);
                        if (Math.floorMod(time, CableTelemetryWindow.TICKS) == CableTelemetryWindow.TICKS - 1) {
                            source.setStoredEnergy(123);
                            receiver.setStoredEnergy(456);
                            phase = Phase.WAIT_ACTIVE_SYNC;
                        }
                    }
                    return true;
                }
                case WAIT_ACTIVE_SYNC -> {
                    if (bucket == bucket0 + 1 && Math.floorMod(time, CableTelemetryWindow.TICKS) == analyzerPhase) {
                        int bestLoss = 0;
                        for (int i = 1; i <= SEGMENTS; i++) {
                            BlockPos candidate = BASE.above(i);
                            var be = (CopperCableBlockEntity) level.getBlockEntity(candidate);
                            int candidateLoss = be.completedTelemetry(time).loss();
                            if (candidateLoss > bestLoss) {
                                bestLoss = candidateLoss;
                                inspectCable = candidate;
                            }
                        }
                        check(bestLoss > 0, "at least one busbar segment recorded positive completed loss");
                        verifyGuardsAndTwoViewersActive(level, time);
                        idleStartBucket = bucket0 + 2;
                        phase = Phase.WAIT_IDLE_WINDOW;
                    }
                    return true;
                }
                case WAIT_IDLE_WINDOW -> {
                    if (bucket >= idleStartBucket + 1 && Math.floorMod(time, CableTelemetryWindow.TICKS) == analyzerPhase) {
                        verifyTwoViewersIdle(level, time);
                        preparePacketMeasureCase(level);
                        phase = Phase.PACKET_MEASURE;
                    }
                    return true;
                }
                case PACKET_MEASURE -> {
                    return advancePacketMeasure(level);
                }
            }
            return false;
        }

        private void verifyGuardsAndTwoViewersActive(ServerLevel level, long time) {
            // 1. Guards: no goggles, out of range, unloaded chunk, wrong dimension.
            var packets = new ArrayList<CustomPacketPayload>();
            playerA.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            check(!InspectionNetworking.handleInspectionRequest(playerA, new RequestInspectionPayload(FIRST_CABLE, true),
                    packets::add, true) && packets.isEmpty(), "player without goggles receives no inspection packets");
            playerA.setItemSlot(EquipmentSlot.HEAD, ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance());

            playerA.setPos(ANALYZER.getX() + 12.5, ANALYZER.getY(), ANALYZER.getZ() + 0.5);
            check(!InspectionNetworking.handleInspectionRequest(playerA, new RequestInspectionPayload(FIRST_CABLE, true),
                    packets::add, true) && packets.isEmpty(), "out-of-range player receives no inspection packets");
            playerA.setPos(ANALYZER.getX() + 1.5, ANALYZER.getY(), ANALYZER.getZ() + 0.5);

            check(!InspectionNetworking.handleInspectionRequest(playerA,
                    new RequestInspectionPayload(new BlockPos(100_000, 100, 100_000), true),
                    packets::add, true) && packets.isEmpty(), "unloaded chunk pos receives no inspection packets");

            var badMenu = new ElectricalNetworkAnalyzerMenu(99, netherPlayer.getInventory(), ANALYZER);
            netherPlayer.containerMenu = badMenu;
            var menuPackets = new ArrayList<CableLossPayload>();
            check(!badMenu.syncCableLoss(netherPlayer, menuPackets::add, true) && menuPackets.isEmpty(),
                    "wrong-dimension player cannot sync analyzer cable loss");

            // 2. Two goggles players + two open analyzers see identical positive-loss sample on the same window.
            var packetsA = new ArrayList<CustomPacketPayload>();
            var packetsB = new ArrayList<CustomPacketPayload>();
            check(InspectionNetworking.handleInspectionRequest(playerA, new RequestInspectionPayload(inspectCable, false),
                    packetsA::add, true),
                    "playerA inspection accepted (goggles="
                            + playerA.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ENERGY_INSPECTION_GOGGLES.get())
                            + ", serverLevel=" + (playerA.level() instanceof ServerLevel)
                            + ", hasChunk=" + level.hasChunkAt(inspectCable)
                            + ", distSqr=" + playerA.distanceToSqr(
                                    inspectCable.getX() + 0.5, inspectCable.getY() + 0.5, inspectCable.getZ() + 0.5)
                            + ", pos=" + playerA.position() + ")");
            check(InspectionNetworking.handleInspectionRequest(playerB, new RequestInspectionPayload(inspectCable, false),
                    packetsB::add, true), "playerB inspection accepted");
            check(packetsA.size() == 2 && packetsB.size() == 2, "expected snapshot + cable loss payload for each player");

            var snapA = ((InspectionSnapshotPayload) packetsA.get(0)).snapshot();
            var snapB = ((InspectionSnapshotPayload) packetsB.get(0)).snapshot();
            var lossA = ((CableLossPayload) packetsA.get(1));
            var lossB = ((CableLossPayload) packetsB.get(1));
            check(snapA.equals(snapB), "two goggles players receive identical InspectionSnapshot");
            check(lossA.equals(lossB), "two goggles players receive identical CableLossPayload");

            var reading = lossA.readings().getFirst();
            long expectedEndTick = CableTelemetryWindow.completedEndTick(time);
            check(reading.pos().equals(inspectCable) && reading.endTick() == expectedEndTick && reading.lossFe() > 0,
                    "goggles publish completed positive loss reading for inspected cable");

            // Round-trip codecs on RegistryFriendlyByteBuf
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            try {
                InspectionSnapshot.STREAM_CODEC.encode(buf, snapA);
                check(snapA.equals(InspectionSnapshot.STREAM_CODEC.decode(buf)) && !buf.isReadable(),
                        "InspectionSnapshot STREAM_CODEC round-trip preserves fields");
                CableLossPayload.STREAM_CODEC.encode(buf, lossA);
                check(lossA.equals(CableLossPayload.STREAM_CODEC.decode(buf)) && !buf.isReadable(),
                        "CableLossPayload STREAM_CODEC round-trip preserves fields");
            } finally {
                buf.release();
            }

            // Equipment stored sum excludes cable flow; both open menus agree with goggles.
            var telemetrySnap = analyzer.snapshot();
            check(telemetrySnap.stored() == 579, "analyzer stored sum counts only equipment buffers: " + telemetrySnap.stored());

            menuA = new ElectricalNetworkAnalyzerMenu(1, playerA.getInventory(), ANALYZER);
            menuB = new ElectricalNetworkAnalyzerMenu(2, playerB.getInventory(), ANALYZER);
            playerA.containerMenu = menuA;
            playerB.containerMenu = menuB;
            var menuPacketsA = new ArrayList<CableLossPayload>();
            var menuPacketsB = new ArrayList<CableLossPayload>();
            check(menuA.syncCableLoss(playerA, menuPacketsA::add, true)
                    && menuB.syncCableLoss(playerB, menuPacketsB::add, true),
                    "both analyzer screens receive initial cable loss payload");
            check(menuPacketsA.getFirst().readings().equals(menuPacketsB.getFirst().readings()),
                    "both analyzer viewers receive identical cable loss readings");
            var stationReading = menuPacketsA.getFirst().readings().stream()
                    .filter(r -> r.pos().equals(inspectCable)).findFirst().orElse(null);
            check(reading.equals(stationReading),
                    "analyzer and goggles report identical CableLossReading: goggles=" + reading + " analyzer=" + stationReading);
            playerA.containerMenu = playerA.inventoryMenu;
            playerB.containerMenu = playerB.inventoryMenu;
        }

        private void verifyTwoViewersIdle(ServerLevel level, long time) {
            var packetsA = new ArrayList<CustomPacketPayload>();
            var packetsB = new ArrayList<CustomPacketPayload>();
            check(InspectionNetworking.handleInspectionRequest(playerA, new RequestInspectionPayload(inspectCable, true),
                    packetsA::add, true), "idle goggles query A accepted");
            check(InspectionNetworking.handleInspectionRequest(playerB, new RequestInspectionPayload(inspectCable, true),
                    packetsB::add, true), "idle goggles query B accepted");
            var snapA = ((InspectionSnapshotPayload) packetsA.get(0)).snapshot();
            var snapB = ((InspectionSnapshotPayload) packetsB.get(0)).snapshot();
            var readingA = ((CableLossPayload) packetsA.get(1)).readings().getFirst();
            var readingB = ((CableLossPayload) packetsB.get(1)).readings().getFirst();
            check(snapA.equals(snapB) && snapA.localCapacity() == 0 && snapA.powerFePerTick() == 0
                    && snapA.lossFePerTick() == 0 && !snapA.powered() && snapA.load() == 579,
                    "idle cable reports zero flow across both viewers and keeps equipment-only load");
            check(readingA.equals(readingB) && readingA.lossFe() == 0
                    && readingA.endTick() == CableTelemetryWindow.completedEndTick(time),
                    "idle window resets completed loss to zero on the same endTick for both viewers");

            playerA.containerMenu = menuA;
            playerB.containerMenu = menuB;
            var idleMenuA = new ArrayList<CableLossPayload>();
            var idleMenuB = new ArrayList<CableLossPayload>();
            check(menuA.syncCableLoss(playerA, idleMenuA::add, true)
                    && menuB.syncCableLoss(playerB, idleMenuB::add, true),
                    "idle analyzer refresh publishes zeroed loss window");
            var stationIdle = idleMenuA.getFirst().readings().stream()
                    .filter(r -> r.pos().equals(inspectCable)).findFirst().orElse(null);
            check(readingA.equals(stationIdle), "idle analyzer reading matches goggles zero-loss reading");
            playerA.containerMenu = playerA.inventoryMenu;
            playerB.containerMenu = playerB.inventoryMenu;
        }

        private void preparePacketMeasureCase(ServerLevel level) {
            measureTick = 0;
            boolean screensOpen = measureCase >= 2;
            boolean gogglesOn = (measureCase & 1) == 1;
            var goggleStack = gogglesOn
                    ? ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance() : ItemStack.EMPTY;
            playerA.setItemSlot(EquipmentSlot.HEAD, goggleStack.copy());
            playerB.setItemSlot(EquipmentSlot.HEAD, goggleStack.copy());
            if (screensOpen) {
                menuA = new ElectricalNetworkAnalyzerMenu(10 + measureCase * 2, playerA.getInventory(), ANALYZER);
                menuB = new ElectricalNetworkAnalyzerMenu(11 + measureCase * 2, playerB.getInventory(), ANALYZER);
                playerA.containerMenu = menuA;
                playerB.containerMenu = menuB;
                // Prime initial snapshot so the 100-tick window counts only steady-state refreshes (5 per viewer).
                menuA.syncCableLoss(playerA, p -> {}, true);
                menuB.syncCableLoss(playerB, p -> {}, true);
            } else {
                playerA.containerMenu = playerA.inventoryMenu;
                playerB.containerMenu = playerB.inventoryMenu;
            }
        }

        private boolean advancePacketMeasure(ServerLevel level) {
            source.setStoredEnergy(500);
            receiver.setStoredEnergy(0);
            CableNetwork.transfer(level, BASE, source::energy, source::extractEnergy, 32);

            boolean screensOpen = measureCase >= 2;
            boolean gogglesOn = (measureCase & 1) == 1;
            if (screensOpen) {
                menuA.syncCableLoss(playerA, p -> lossCounts[measureCase]++, true);
                menuB.syncCableLoss(playerB, p -> lossCounts[measureCase]++, true);
            }
            if (gogglesOn && measureTick % 5 == 0) {
                for (var player : new FakePlayer[]{playerA, playerB}) {
                    InspectionNetworking.handleInspectionRequest(player,
                            new RequestInspectionPayload(inspectCable, false),
                            pkt -> {
                                if (pkt instanceof InspectionSnapshotPayload) snapshotCounts[measureCase]++;
                                else if (pkt instanceof CableLossPayload) lossCounts[measureCase]++;
                            }, true);
                }
            }

            if (++measureTick < MEASURE_TICKS) return true;

            if (++measureCase < 4) {
                preparePacketMeasureCase(level);
                return true;
            }
            check(snapshotCounts[0] == 0 && lossCounts[0] == 0, "no screens/goggles emits zero packets");
            check(snapshotCounts[1] == 40 && lossCounts[1] == 40, "two goggles emit 40 snapshots + 40 loss in 100t");
            check(snapshotCounts[2] == 0 && lossCounts[2] == 10, "two analyzer screens dedup to 10 loss in 100t");
            check(snapshotCounts[3] == 40 && lossCounts[3] == 50, "two screens + two goggles emit 40 snapshots + 50 loss");
            cleanup(level);
            return false;
        }

        private void cleanup(ServerLevel level) {
            playerA.containerMenu = playerA.inventoryMenu;
            playerB.containerMenu = playerB.inventoryMenu;
            level.setBlock(ANALYZER, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (int i = SEGMENTS + 1; i >= 0; i--) {
                level.setBlock(BASE.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        String report() {
            return ("TELEMETRY_PACKETS viewers=2 windows=5 ticks=100 "
                    + "none=%d+%d goggles_only=%d+%d screens_only=%d+%d both=%d+%d%n")
                    .formatted(snapshotCounts[0], lossCounts[0], snapshotCounts[1], lossCounts[1],
                            snapshotCounts[2], lossCounts[2], snapshotCounts[3], lossCounts[3]);
        }
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.verifyCables")) return;
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() < 10) return;
        try {
            if (!ran) {
                ran = true;
                result = verifyContracts(level);
                if (result.startsWith("PASS:")) {
                    lights = new LightStage();
                    return;
                }
            } else if (lights != null) {
                if (lights.tick(level)) return;
                lights = null;
                result += "cable light: three cables light, hold and go out\n";
                {
                    var first = BENCH_CASES[benchmarkIndex];
                    benchmark = new CableBenchmark(level, first.width(), first.cacheEnabled(), first.continuousEdit());
                    return;
                }
            } else if (benchmark != null) {
                if (advanceBenchmark(level)) return;
            } else if (telemetryStage != null) {
                if (telemetryStage.tick(level)) return;
                result += telemetryStage.report();
                telemetryStage = null;
            }
        } catch (Throwable error) {
            error.printStackTrace();
            result = "FAIL: " + error + "\n" + (result == null ? "" : result);
        } finally {
            if ((lights == null && benchmark == null && telemetryStage == null) || result.startsWith("FAIL:")) {
                CableNetwork.setDiscoveryCacheEnabled(Boolean.parseBoolean(
                        System.getProperty("quantumindustries.cableDiscoveryCache", "true")));
            }
        }
        Files.writeString(Path.of("../result.txt"), result);
        event.getServer().halt(false);
    }

    private static LightStage lights;

    /** Cables light up with a real delivery, hold for a second and go out, without losing their connections. */
    private static final class LightStage {
        private final List<CopperCableBlock> cables = List.of((CopperCableBlock) ModBlocks.COPPER_BUSBAR.get(),
                (CopperCableBlock) ModBlocks.INSULATED_CONDUIT.get(), (CopperCableBlock) ModBlocks.HIGH_VOLTAGE_CABLE.get());
        private int current = -1;
        private long delivered;
        private BlockState connected;

        private void step(ServerLevel level) {
            for (int y = 1; y <= 2; y++) if (level.getBlockEntity(POS.above(y)) instanceof CopperCableBlockEntity cable) cable.tick();
        }

        private boolean lit(ServerLevel level) {
            boolean first = level.getBlockState(POS.above()).getValue(CopperCableBlock.LIT);
            check(first == level.getBlockState(POS.above(2)).getValue(CopperCableBlock.LIT), "the whole route agrees");
            check(level.getBlockState(POS.above()).setValue(CopperCableBlock.LIT, false) == connected, "the light keeps the connections");
            return first;
        }

        private boolean tick(ServerLevel level) {
            long elapsed = level.getGameTime() - delivered;
            if (current >= 0 && elapsed <= 24) {
                step(level);
                if (elapsed <= 20) check(lit(level), "light holds at tick " + elapsed);
                else check(!lit(level), "light goes out at tick " + elapsed);
                return true;
            }
            clear(level);
            if (++current == cables.size()) return false;
            var cable = cables.get(current).defaultBlockState();
            place(level, POS, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
            place(level, POS.above(3), ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
            // A world saved with the light on starts dark when nothing flows.
            place(level, POS.above(), cable.setValue(CopperCableBlock.LIT, true));
            place(level, POS.above(2), cable.setValue(CopperCableBlock.LIT, true));
            connected = level.getBlockState(POS.above()).setValue(CopperCableBlock.LIT, false);
            step(level);
            check(!lit(level), "a stale light goes out");
            var source = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(POS);
            CableNetwork.transfer(level, POS, source::energy, source::extractEnergy, 100);
            step(level);
            check(!lit(level), "an empty source lights nothing");
            source.setStoredEnergy(30);
            CableNetwork.transfer(level, POS, source::energy, source::extractEnergy, 100);
            check(((LeadAcidAccumulatorBlockEntity) level.getBlockEntity(POS.above(3))).energy() > 0, "energy arrives");
            source.setStoredEnergy(0);
            step(level);
            check(lit(level), "a delivery lights the route");
            delivered = level.getGameTime();
            return true;
        }
    }

    private static boolean advanceBenchmark(ServerLevel level) {
        if (!benchmark.offer(level)) return true;
        var snapshot = ElectricalNetworkTelemetry.scan(level, CableBenchmark.ORIGIN, CableBenchmark.ORIGIN);
        check(!snapshot.busiest().isEmpty(), "analyzer reports cable readings for the benchmark network");
        for (var cable : snapshot.busiest()) {
            var entity = (CopperCableBlockEntity) level.getBlockEntity(cable.pos());
            long tick = level.getGameTime();
            var inspectionLoss = CableLossReading.completed(cable.pos(), tick, entity.completedTelemetry(tick));
            check(inspectionLoss != null && inspectionLoss.equals(cable.loss()),
                    "analyzer and inspection agree on the completed loss and sample tick");
        }
        var current = BENCH_CASES[benchmarkIndex];
        String totals = benchmark.debited + ":" + (benchmark.firstCredit + benchmark.secondCredit) + ":" + benchmark.lost;
        String key = current.continuousEdit() + ":" + current.width();
        if (!current.cacheEnabled()) {
            BASELINE_TOTALS.put(key, totals);
        } else {
            check(totals.equals(BASELINE_TOTALS.get(key)),
                    "benchmark cache parity mismatch for " + key + ": off=" + BASELINE_TOTALS.get(key) + " on=" + totals);
        }
        result += benchmark.report();
        benchmark.clear(level);
        if (++benchmarkIndex == BENCH_CASES.length) {
            benchmark = null;
            telemetryStage = new TelemetryPacketStage(level);
            return true;
        }
        var next = BENCH_CASES[benchmarkIndex];
        benchmark = new CableBenchmark(level, next.width(), next.cacheEnabled(), next.continuousEdit());
        return true;
    }

    private record ParityTrace(List<BlockPos> predicates, int sourceAfter, int aAfter, int bAfter,
                               List<Integer> flows, List<Integer> losses) {}

    private static ParityTrace runParityScript(ServerLevel level, boolean cacheEnabled) {
        clear(level);
        for (BlockPos p : BlockPos.betweenClosed(POS.offset(-3, -2, -3), POS.offset(6, 2, 4))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        CableNetwork.setDiscoveryCacheEnabled(cacheEnabled);
        var cable = ModBlocks.INSULATED_CONDUIT.get().defaultBlockState();
        var busbar = ModBlocks.COPPER_BUSBAR.get().defaultBlockState();
        var battery = ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState();
        BlockPos srcPos = POS;
        BlockPos c1 = POS.east();
        BlockPos c2 = POS.east(2);
        BlockPos c3 = POS.east(3); // busbar bottleneck (32 FE/t)
        BlockPos recvA = POS.east(4); // reached from c3 (west) AND alt3 (north)
        BlockPos alt1 = c1.north();
        BlockPos alt2 = alt1.east(3);
        BlockPos altMid1 = alt1.east();
        BlockPos altMid2 = alt1.east(2);
        BlockPos alt3 = alt2.south(); // -> east/south? wait: alt2 is POS.east(4).north(), so alt2.south() IS recvA!
        BlockPos branch = c2.south();
        BlockPos recvB = branch.south();

        place(level, srcPos, battery);
        place(level, recvA, battery);
        place(level, recvB, battery);
        place(level, c1, cable);
        place(level, c2, cable);
        place(level, c3, busbar);
        place(level, alt1, cable);
        place(level, altMid1, cable);
        place(level, altMid2, cable);
        place(level, alt2, cable);
        place(level, branch, cable);

        var src = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(srcPos);
        var targetA = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(recvA);
        var targetB = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(recvB);
        var cablePositions = List.of(c1, c2, c3, alt1, altMid1, altMid2, alt2, branch);

        var predicates = new ArrayList<BlockPos>();
        if (cacheEnabled) {
            // Warm the adjacency cache without spending cable flow or accumulator tick budgets.
            src.setStoredEnergy(10);
            CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 10, target -> false);
            src.setStoredEnergy(0);
        }

        // Prepare partial capacity on targetB (10 FE remaining out of 256) and 200 FE on src.
        targetB.receiveEnergy(246);
        src.setStoredEnergy(200);
        final boolean[] allowB = {true};
        java.util.function.Predicate<EnergyInspectable> pred = target -> {
            if (target instanceof net.minecraft.world.level.block.entity.BlockEntity be) {
                predicates.add(be.getBlockPos().immutable());
            }
            return target != targetB || allowB[0];
        };

        // Offer 1 in tick: saturates c3 bottleneck or delivers partially, and tests predicate/encounter order.
        CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 50, pred);
        // Flip predicate and add demand between two same-tick offers.
        allowB[0] = false;
        CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 50, pred);

        var flows = new ArrayList<Integer>();
        var losses = new ArrayList<Integer>();
        for (BlockPos cp : cablePositions) {
            var ce = (CopperCableBlockEntity) level.getBlockEntity(cp);
            flows.add(ce.flow());
            losses.add(ce.loss());
        }
        return new ParityTrace(List.copyOf(predicates), src.energy(), targetA.energy(), targetB.energy(),
                List.copyOf(flows), List.copyOf(losses));
    }

    private static void verifyCacheParity(ServerLevel level) {
        ParityTrace off = runParityScript(level, false);
        ParityTrace on = runParityScript(level, true);
        check(off.equals(on), "cache parity failed:\n  off=" + off + "\n  on =" + on);
    }

    private static void verifyCacheInvalidation(ServerLevel level) {
        CableNetwork.setDiscoveryCacheEnabled(true);
        var wire = ModBlocks.INSULATED_CONDUIT.get().defaultBlockState();
        var busbar = ModBlocks.COPPER_BUSBAR.get().defaultBlockState();
        var battery = ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState();

        // 1. All 6 directions placement/removal & face-mode change.
        for (Direction dir : Direction.values()) {
            clear(level);
            BlockPos srcPos = POS;
            BlockPos cPos = POS.relative(dir);
            BlockPos dstPos = POS.relative(dir, 2);
            place(level, srcPos, battery);
            place(level, cPos, wire);
            var src = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(srcPos);
            src.setStoredEnergy(100);
            CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 32); // warm miss with no dst
            place(level, dstPos, battery); // place receiver after warm
            var dst = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(dstPos);
            CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 32);
            check(dst.energy() > 0, "invalidation places receiver on dir " + dir);

            var cable = (CopperCableBlockEntity) level.getBlockEntity(cPos);
            cable.connectionModes().set(dir, ConnectionMode.NONE);
            cable.connectionChanged();
            int before = dst.energy();
            CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 32);
            check(dst.energy() == before, "face mode NONE blocks warmed route on dir " + dir);
            cable.connectionModes().set(dir, ConnectionMode.AUTO);
            cable.connectionChanged();
            CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 32);
            check(dst.energy() > before, "face mode AUTO restores route on dir " + dir);

            // Replace cable with busbar (cap drops from 64 to 32 FE/t and resistance changes).
            place(level, cPos, busbar);
            src.setStoredEnergy(100);
            int srcBefore = src.energy();
            int dstBefore = dst.energy();
            CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 64);
            int got = dst.energy() - dstBefore;
            int spent = srcBefore - src.energy();
            int busbarLoss = ((CopperCableBlockEntity) level.getBlockEntity(cPos)).loss();
            check(got > 0 && got <= 32 && spent == got + busbarLoss,
                    "busbar replacement enforces 32 cap on " + dir + " got=" + got + " spent=" + spent);

            // Remove cable -> zero transfer on very next call.
            level.setBlock(cPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            int afterRemove = dst.energy();
            CableNetwork.transfer(level, srcPos, src::energy, src::extractEnergy, 32);
            check(dst.energy() == afterRemove, "cable removal invalidates warmed route on " + dir);
        }

        // 2. Switch direct setBlock, redstone, and axis rotation.
        clear(level);
        var swBlock = ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH.get();
        BlockPos sSrc = POS.north(2), sDst = POS.south(2);
        place(level, sSrc, battery);
        place(level, sDst, battery);
        place(level, POS.north(), wire);
        place(level, POS.south(), wire);
        place(level, POS, swBlock.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        var srcAcc = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(sSrc);
        var dstAcc = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(sDst);
        srcAcc.setStoredEnergy(300);
        CableNetwork.transfer(level, sSrc, srcAcc::energy, srcAcc::extractEnergy, 32);
        check(dstAcc.energy() == 0, "warm open switch blocks transfer");
        level.setBlock(POS, level.getBlockState(POS).setValue(IndustrialCircuitSwitchBlock.CLOSED, true), Block.UPDATE_ALL);
        CableNetwork.transfer(level, sSrc, srcAcc::energy, srcAcc::extractEnergy, 32);
        check(dstAcc.energy() > 0, "direct setBlock close invalidates warmed cache");
        int dNow = dstAcc.energy();
        level.setBlock(POS, level.getBlockState(POS).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), Block.UPDATE_ALL);
        CableNetwork.transfer(level, sSrc, srcAcc::energy, srcAcc::extractEnergy, 32);
        check(dstAcc.energy() == dNow, "switch axis rotation invalidates warmed cache");
        level.setBlock(POS, swBlock.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(IndustrialCircuitSwitchBlock.REDSTONE_CONTROLLED, true), Block.UPDATE_ALL);
        CableNetwork.transfer(level, sSrc, srcAcc::energy, srcAcc::extractEnergy, 32);
        check(dstAcc.energy() == dNow, "redstone switch open stays blocked");
        level.setBlock(POS.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        IndustrialCircuitSwitchBlock.refreshRedstone(level, POS, level.getBlockState(POS));
        CableNetwork.transfer(level, sSrc, srcAcc::energy, srcAcc::extractEnergy, 32);
        check(dstAcc.energy() > dNow, "redstone close invalidates warmed cache");

        // 3. Receiver rotation (ElectricMotor only connects on counter-clockwise face).
        clear(level);
        place(level, POS, battery);
        place(level, POS.east(), wire);
        BlockPos motorPos = POS.east(2);
        place(level, motorPos, ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)); // CCW = EAST (not WEST)
        var motorSrc = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(POS);
        var motor = (br.com.quantumindustries.block.entity.RotaryConversionBlockEntity) level.getBlockEntity(motorPos);
        motorSrc.setStoredEnergy(100);
        CableNetwork.transfer(level, POS, motorSrc::energy, motorSrc::extractEnergy, 32);
        check(motor.energy() == 0, "warmed cache respects non-matching motor port");
        level.setBlock(motorPos, ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), Block.UPDATE_ALL); // CCW = WEST
        CableNetwork.transfer(level, POS, motorSrc::energy, motorSrc::extractEnergy, 32);
        check(motor.energy() > 0, "rotated motor port receives on next warmed transfer");

        // 4. 128 vs 129 cable node boundary.
        clear(level);
        BlockPos lineSrcPos = new BlockPos(0, 110, 0);
        place(level, lineSrcPos, battery);
        for (int i = 1; i <= 128; i++) {
            BlockPos cp = lineSrcPos.east(i);
            level.setChunkForced(ChunkPos.containing(cp).x(), ChunkPos.containing(cp).z(), true);
            place(level, cp, wire);
        }
        BlockPos lineDstPos = lineSrcPos.east(2).south();
        place(level, lineDstPos, battery);
        var lSrc = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(lineSrcPos);
        var lDst = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(lineDstPos);
        lSrc.setStoredEnergy(200);
        CableNetwork.transfer(level, lineSrcPos, lSrc::energy, lSrc::extractEnergy, 32);
        check(lDst.energy() > 0, "128 cable nodes transfer");
        BlockPos node129 = lineSrcPos.east(129);
        level.setChunkForced(ChunkPos.containing(node129).x(), ChunkPos.containing(node129).z(), true);
        place(level, node129, wire);
        int before129 = lDst.energy();
        CableNetwork.transfer(level, lineSrcPos, lSrc::energy, lSrc::extractEnergy, 32);
        check(lDst.energy() == before129, "129th cable node overflows MAX_NODES even with warmed cache");
        level.setBlock(node129, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        CableNetwork.transfer(level, lineSrcPos, lSrc::energy, lSrc::extractEnergy, 32);
        check(lDst.energy() > before129, "removing 129th cable node restores transfer");
        for (int i = 0; i <= 129; i++) {
            BlockPos cp = lineSrcPos.east(i);
            level.setBlock(cp, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (i > 0) level.setChunkForced(ChunkPos.containing(cp).x(), ChunkPos.containing(cp).z(), false);
        }
        level.setBlock(lineDstPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

        // 5. Unloaded frontier chunk check (must never force-load neighbor chunk).
        int borderChunkX = -1;
        for (int cx = 0; cx < 32; cx++) {
            if (level.hasChunkAt(new BlockPos(cx * 16 + 15, 100, 8))
                    && !level.hasChunkAt(new BlockPos((cx + 1) * 16, 100, 8))) {
                borderChunkX = cx;
                break;
            }
        }
        check(borderChunkX >= 0, "found loaded/unloaded chunk border");
        BlockPos borderSrc = new BlockPos(borderChunkX * 16 + 14, 100, 8);
        BlockPos borderCable = new BlockPos(borderChunkX * 16 + 15, 100, 8);
        BlockPos unloadedNeighbor = new BlockPos((borderChunkX + 1) * 16, 100, 8);
        level.setBlock(borderSrc, battery, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        boolean loadedAfterSrc = level.hasChunkAt(unloadedNeighbor);
        BlockState borderCableState = CopperCableBlock.computeState(level, borderCable, wire);
        boolean loadedAfterCompute = level.hasChunkAt(unloadedNeighbor);
        level.setBlock(borderCable, borderCableState, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        boolean loadedAfterCable = level.hasChunkAt(unloadedNeighbor);
        check(!loadedAfterCable, "frontier chunk starts unloaded (borderChunkX=" + borderChunkX
                + ", afterSrc=" + loadedAfterSrc + ", afterCompute=" + loadedAfterCompute
                + ", afterCable=" + loadedAfterCable + ")");
        var bSrc = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(borderSrc);
        bSrc.setStoredEnergy(64);
        CableNetwork.transfer(level, borderSrc, bSrc::energy, bSrc::extractEnergy, 32);
        CableNetwork.transfer(level, borderSrc, bSrc::energy, bSrc::extractEnergy, 32);
        check(!level.hasChunkAt(unloadedNeighbor), "warmed cable cache must not force-load frontier chunk");
        place(level, unloadedNeighbor, battery);
        place(level, borderCable, wire);
        var bDst = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(unloadedNeighbor);
        CableNetwork.transfer(level, borderSrc, bSrc::energy, bSrc::extractEnergy, 32);
        check(bDst.energy() > 0, "loading frontier chunk and placing receiver invalidates warmed cache");
        level.setBlock(unloadedNeighbor, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(borderCable, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(borderSrc, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);

        // 6. MachineFaces.Owner energy face toggle with warmed discovery cache (QUI + Physics cache integration).
        clear(level);
        BlockPos faceSrcPos = POS;
        BlockPos faceCablePos = POS.east();
        BlockPos sawmillPos = POS.east(2);
        place(level, faceSrcPos, battery);
        place(level, faceCablePos, wire);
        place(level, sawmillPos, ModBlocks.ELECTRIC_SAWMILL.get().defaultBlockState());
        var faceSrc = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(faceSrcPos);
        var sawmill = (br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity) level.getBlockEntity(sawmillPos);
        faceSrc.setStoredEnergy(200);
        CableNetwork.transfer(level, faceSrcPos, faceSrc::energy, faceSrc::extractEnergy, 32);
        check(sawmill.energy() > 0, "warmed sawmill receives FE on default WEST face");

        FakePlayer faceOperator = new FakePlayer(level, new GameProfile(java.util.UUID.randomUUID(), "FaceOperator"));
        faceOperator.setPos(sawmillPos.getX() + 0.5, sawmillPos.getY(), sawmillPos.getZ() + 0.5);
        var sawmillMenu = new br.com.quantumindustries.menu.ElectricSawmillMenu(1, faceOperator.getInventory(), sawmillPos);
        faceOperator.containerMenu = sawmillMenu;
        check(br.com.quantumindustries.logistics.MachineFaces.apply(sawmillMenu, faceOperator, sawmillPos,
                br.com.quantumindustries.logistics.MachineFaces.button(
                        br.com.quantumindustries.logistics.MachineFaces.Medium.ENERGY,
                        Direction.WEST, ConnectionMode.NONE, false)),
                "MachineFaces disables WEST energy face without syncing adjacent cable");
        int sawmillBlocked = sawmill.energy();
        CableNetwork.transfer(level, faceSrcPos, faceSrc::energy, faceSrc::extractEnergy, 32);
        check(sawmill.energy() == sawmillBlocked, "MachineFaces NONE blocks transfer even with warmed cable cache");
        check(br.com.quantumindustries.logistics.MachineFaces.apply(sawmillMenu, faceOperator, sawmillPos,
                br.com.quantumindustries.logistics.MachineFaces.button(
                        br.com.quantumindustries.logistics.MachineFaces.Medium.ENERGY,
                        Direction.WEST, ConnectionMode.PULL, false)),
                "MachineFaces re-enables WEST energy face");
        CableNetwork.transfer(level, faceSrcPos, faceSrc::energy, faceSrc::extractEnergy, 32);
        check(sawmill.energy() > sawmillBlocked, "MachineFaces PULL restores transfer on warmed cable cache");
        clear(level);
    }

    private static String verifyContracts(ServerLevel level) {
        String result;
        try {
            level.setChunkForced(0, 0, true);
            verifyDynamoFaces(level);
            verifyMasks(level, ModBlocks.HIGH_VOLTAGE_CABLE.get());
            verifyHighVoltage(level);
            for (var cable : new CopperCableBlock[]{ModBlocks.COPPER_BUSBAR.get(), ModBlocks.INSULATED_CONDUIT.get()}) {
                verifyMasks(level, cable);
                verifyEnergy(level, cable, Direction.UP);
                verifyEnergy(level, cable, Direction.DOWN);
            }
            verifyIndustrialSwitch(level);
            verifyBatteryBudget(level);
            verifyResistivePartialTransfer(level);
            verifyAnalyzerTopology(level);
            verifySurvivalCoilCrafting(level);
            verifyFurnacePanel(level);
            verifyMaterialHeater(level);
            verifyCacheParity(level);
            verifyCacheInvalidation(level);
            result = "PASS: both cables, 128 masks, shapes, neighbor updates, diagonals, reload, vertical FE, switch, battery budgets, analyzer topology, copper/constantan heater circuit, cache parity and invalidation\n";
        } catch (Throwable error) {
            error.printStackTrace();
            result = "FAIL: " + error + "\n";
        } finally {
            CableNetwork.setDiscoveryCacheEnabled(Boolean.parseBoolean(
                    System.getProperty("quantumindustries.cableDiscoveryCache", "true")));
        }
        return result;
    }
}
