package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.RadioTowerBlock;
import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.block.entity.GridBatteryBlockEntity;
import br.com.quantumindustries.block.entity.LoadRelayBlockEntity;
import br.com.quantumindustries.block.entity.RadioTowerBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.menu.ElectricalNetworkAnalyzerMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Eight reactor outlets, the size of a tokamak, charge a block of eight batteries that feeds four machine inlets. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class BatteryPreview extends FactoryScene<BatteryPreview.View> {
    enum View { BUILD, CHARGE, CLOSE, READING, FULL, SAVE, CARRY, NETWORK, LAMPS, RELAY, GOGGLES, DETAIL, ITEM }
    private static final BatteryPreview RUN = "battery".equals(System.getProperty("quantumindustries.productionPreview")) ? new BatteryPreview() : null;
    private static final BlockPos SITE = SupplyLinePreview.ORIGIN.above(80), DOOR = SITE.offset(4, 0, 3), SHELF = SITE.offset(0, 0, 14), WATCHED = SITE.offset(4, 0, 10);
    private static final int CAPACITY = GridBatteryBlockEntity.CAPACITY, RATE = GridBatteryBlockEntity.RATE;
    private long before, stored;
    private String summary = "";

    private BatteryPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View view) { return view == View.CHARGE ? 125 : 60; }
    @Override protected boolean screen(View view) { return view == View.READING || view == View.ITEM || view == View.GOGGLES || view == View.NETWORK || view == View.DETAIL; }
    @Override protected String result() { return summary; }

    private static List<BlockPos> outlets() { return line(SITE, 8); }
    private static List<BlockPos> inlets() { return line(SITE.offset(7, 0, 2), 4); }
    private static List<BlockPos> line(BlockPos from, int length) {
        var all = new ArrayList<BlockPos>();
        for (int z = 0; z < length; z++) all.add(from.offset(0, 0, z));
        return all;
    }
    private static List<BlockPos> bank() {
        var all = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(DOOR, DOOR.offset(1, 1, 1))) all.add(pos.immutable());
        return all;
    }
    private static GridBatteryBlockEntity cell(ServerLevel level, BlockPos pos) { return (GridBatteryBlockEntity) level.getBlockEntity(pos); }
    private static long sum(ServerLevel level, List<BlockPos> all) {
        long total = 0;
        for (var pos : all) total += ((EnergyInspectable) level.getBlockEntity(pos)).energy();
        return total;
    }
    private static long everything(ServerLevel level) { return sum(level, outlets()) + sum(level, bank()) + sum(level, inlets()); }
    private static void put(ServerLevel level, BlockPos pos, Block block, Direction front) {
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front));
    }
    private static void wire(ServerLevel level, List<BlockPos> line) {
        for (var pos : line) level.setBlockAndUpdate(pos, ModBlocks.HIGH_VOLTAGE_CABLE.get().defaultBlockState());
        for (var pos : line) level.setBlock(pos, CopperCableBlock.computeState(level, pos, level.getBlockState(pos)), 3);
    }
    private static void fill(ServerLevel level) {
        for (var pos : outlets()) {
            var hatch = level.getBlockEntity(pos);
            var tag = hatch.saveWithFullMetadata(level.registryAccess());
            tag.putInt("energy", ServiceHatch.OUTLET_CAPACITY);
            hatch.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        }
    }
    private static void film(ServerPlayer player, BlockPos site, double distance, float yaw, float pitch) {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        SupplyLinePreview.camera(player, site, distance, yaw, pitch, .5);
    }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        switch (view) {
            case BUILD -> {
                for (var pos : BlockPos.betweenClosed(SITE.offset(-2, -1, -3), SITE.offset(12, -1, 18)))
                    level.setBlock(pos, Blocks.POLISHED_ANDESITE.defaultBlockState(), 2);
                for (var pos : outlets()) put(level, pos, ModBlocks.FE_OUTLET.get(), Direction.EAST);
                for (var pos : inlets()) put(level, pos, ModBlocks.FE_INLET.get(), Direction.WEST);
                for (var pos : bank()) level.setBlockAndUpdate(pos, ModBlocks.GRID_BATTERY.get().defaultBlockState());
                var input = line(SITE.east(), 8);
                input.add(SITE.offset(2, 0, 3));
                input.add(SITE.offset(3, 0, 3));
                wire(level, input);
                wire(level, line(SITE.offset(6, 0, 2), 4));
                film(player, SITE.offset(4, 0, 3), 9, 35, 32);
            }
            case CHARGE -> {
                fill(level);
                before = everything(level);
                stored = sum(level, bank());
                check(sum(level, outlets()) == 8L * ServiceHatch.OUTLET_CAPACITY, "outlets hold " + sum(level, outlets()));
            }
            case CLOSE -> film(player, DOOR.offset(1, 0, 0), 4.2, 30, 24);
            case READING -> {
                player.setGameMode(GameType.SURVIVAL);
                CabinetPreview.stand(player, DOOR.offset(0, 0, 1));
                click(player, DOOR.offset(0, 0, 1));
            }
            case FULL -> {
                for (var pos : bank()) cell(level, pos).restore(CAPACITY);
                for (var pos : inlets()) level.getBlockEntity(pos);
                fill(level);
                film(player, DOOR.offset(1, 0, 0), 4.2, 30, 24);
            }
            case SAVE -> {
                for (var pos : bank()) cell(level, pos).restore(1_234_567_890);
                var tag = level.getBlockEntity(DOOR).saveWithFullMetadata(level.registryAccess());
                level.removeBlockEntity(DOOR);
                level.setBlockEntity(BlockEntity.loadStatic(DOOR, level.getBlockState(DOOR), tag, level.registryAccess()));
                check(cell(level, DOOR).energy() == 1_234_567_890, "saved " + cell(level, DOOR).energy());
            }
            case CARRY -> carry(player, level);
            case NETWORK -> {
                // The meter hangs on the cable that enters the bank.
                var meter = SITE.offset(3, 1, 3);
                level.setBlockAndUpdate(meter, ModBlocks.ELECTRICAL_NETWORK_ANALYZER.get().defaultBlockState()
                        .setValue(BlockStateProperties.FACING, Direction.UP));
                for (var pos : bank()) if (level.getBlockEntity(pos) instanceof GridBatteryBlockEntity cell) cell.restore(CAPACITY / 4 * 3);
                CabinetPreview.stand(player, meter);
                player.setGameMode(GameType.SURVIVAL);
            }
            case LAMPS -> {
                player.closeContainer();
                int[] charge = { 0, CAPACITY / 5, CAPACITY / 5 * 2, CAPACITY / 10 * 7, CAPACITY };
                for (int i = 0; i < charge.length; i++) {
                    var pos = SHELF.east(2 * i);
                    level.setBlockAndUpdate(pos, ModBlocks.GRID_BATTERY.get().defaultBlockState());
                    cell(level, pos).restore(charge[i]);
                }
                film(player, SHELF.east(4), 8, 0, 18);
            }
            case RELAY -> {
                level.setBlockAndUpdate(WATCHED, ModBlocks.GRID_BATTERY.get().defaultBlockState());
                level.setBlockAndUpdate(WATCHED.east(), ModBlocks.LOAD_RELAY.get().defaultBlockState());
                var tower = ModBlocks.RADIO_TOWER.get().defaultBlockState();
                level.setBlockAndUpdate(WATCHED.west(), tower.setValue(RadioTowerBlock.AZIMUTH, 8));
                level.setBlockAndUpdate(WATCHED.offset(-1, 0, 7), tower);
                ((RadioTowerBlockEntity) level.getBlockEntity(WATCHED.west())).configure(0);
                cell(level, WATCHED).restore(1_700_000_000);
                film(player, WATCHED, 4.5, 30, 24);
            }
            case GOGGLES, DETAIL -> {
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.ENERGY_INSPECTION_GOGGLES.get()));
                cell(level, WATCHED).restore(1_500_000_000);
                CabinetPreview.stand(player, WATCHED);
            }
            case ITEM -> {
                player.getInventory().clearContent();
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().setItem(0, new ItemStack(ModItems.GRID_BATTERY.get()));
                player.getInventory().setItem(1, new ItemStack(ModItems.HIGH_VOLTAGE_CABLE.get()));
                player.getInventory().setItem(2, new ItemStack(ModItems.LEAD_ACID_ACCUMULATOR.get()));
                player.getInventory().setItem(8, new ItemStack(ModItems.ORGANIC_RESIDUE.get()));
                // The refined metals side by side, one form per row.
                String[] metals = { "silver", "aluminum", "tin", "titanium", "zinc", "invar", "steel", "platinum", "nickel" };
                for (int i = 0; i < metals.length; i++) for (int row = 0; row < 3; row++) {
                    var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("quantumindustries", metals[i] + new String[] { "_ingot", "_nugget", "_dust" }[row]);
                    player.getInventory().setItem(9 + 9 * row + i, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id)));
                }
            }
            default -> {}
        }
    }

    private void carry(ServerPlayer player, ServerLevel level) {
        player.setGameMode(GameType.SURVIVAL);
        var pos = SHELF.east(4);
        level.setBlockAndUpdate(pos, ModBlocks.GRID_BATTERY.get().defaultBlockState());
        var empty = pickUp(level, pos);
        check(ItemStack.isSameItemSameComponents(empty, new ItemStack(ModItems.GRID_BATTERY.get())), "an empty battery must stack");
        level.setBlockAndUpdate(pos, ModBlocks.GRID_BATTERY.get().defaultBlockState());
        cell(level, pos).restore(1_500_000_001);
        var charged = pickUp(level, pos);
        check(charged.getMaxStackSize() == 1 && charged.has(DataComponents.LORE), "the charge is not shown on the item");
        player.setItemInHand(InteractionHand.MAIN_HAND, charged);
        var placed = ((net.minecraft.world.item.BlockItem) charged.getItem()).place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, charged,
                new BlockHitResult(pos.below().getCenter().add(0, .5, 0), Direction.UP, pos.below(), false)));
        check(placed.consumesAction() && cell(level, pos).energy() == 1_500_000_001, "placed with " + cell(level, pos).energy());
        check(player.getMainHandItem().isEmpty(), "the charged item was not consumed");
        film(player, pos, 4, 20, 22);
    }
    private ItemStack pickUp(ServerLevel level, BlockPos pos) {
        level.destroyBlock(pos, true);
        var found = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
        check(found.size() == 1, "drops " + found.size());
        var stack = found.getFirst().getItem().copy();
        found.getFirst().discard();
        return stack;
    }

    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        player.setHealth(player.getMaxHealth());
        if (view == View.CHARGE && age == 100) {
            long gained = sum(level, bank()) - stored + sum(level, inlets()), lost = before - everything(level);
            int low = Integer.MAX_VALUE, high = 0;
            for (var pos : bank()) {
                low = Math.min(low, cell(level, pos).energy());
                high = Math.max(high, cell(level, pos).energy());
            }
            System.out.printf("BATTERY gained=%d lost=%d low=%d high=%d inlets=%d%n", gained, lost, low, high, sum(level, inlets()));
            check(gained / 100 > RATE * 95L / 100, "only " + gained / 100 + " FE/t arrived");
            check(gained / 100 <= RATE * 102L / 100, "more than the limit arrived: " + gained / 100);
            check(lost >= 0 && lost < before / 1000, "the account is off by " + lost);
            check(high - low < 4 * RATE, "uneven " + low + " to " + high);
            check(sum(level, inlets()) > 4 * 512 * 90, "the machines received " + sum(level, inlets()));
            summary = "A tokamak worth of outlets charged the bank at " + gained / 100 + " FE/t, " + lost + " FE lost in the cables. ";
        }
        if (view == View.CHARGE && age == 101) {
            var cell = cell(level, bank().getLast());
            cell.restore(CAPACITY / 2);
            int first = cell.extractEnergy(RATE), second = cell.extractEnergy(RATE);
            check(first == RATE && second == 0, "gave " + first + " and " + second + " in one tick");
        }
        if (view == View.FULL) {
            if (age == 30) before = everything(level);
            if (age == 50) {
                check(everything(level) == before, "full batteries still moved " + (before - everything(level)));
                check(cell(level, DOOR).signal() == 15 && level.getBlockState(DOOR).getValue(br.com.quantumindustries.block.GridBatteryBlock.CHARGE) == 4, "full reading");
                summary += "Full, saved and carried charge kept.";
            }
        }
        if (view == View.NETWORK && age == 25) click(player, SITE.offset(3, 1, 3));
        if (view == View.NETWORK && age == 50) {
            check(player.containerMenu instanceof ElectricalNetworkAnalyzerMenu, "the meter did not open");
            var menu = (ElectricalNetworkAnalyzerMenu) player.containerMenu;
            System.out.println("BATTERY meter " + menu.stored() + " / " + menu.capacity() + " devices " + menu.value(3));
            check(menu.capacity() > 8L * CAPACITY && Math.abs(menu.stored() - sum(level, bank())) < 40L * RATE, "the meter shows " + menu.stored() + " of " + menu.capacity());
        }
        if (view == View.RELAY && (age == 20 || age == 50)) {
            var relay = (LoadRelayBlockEntity) level.getBlockEntity(WATCHED.east());
            boolean alarm = level.getBlockState(WATCHED.east()).getValue(BlockStateProperties.POWERED);
            check(alarm == (age == 20) && relay.outputPaused() == (age == 50), "relay alarm " + alarm + ", cut " + relay.outputPaused() + " at " + age);
            var tower = (RadioTowerBlockEntity) level.getBlockEntity(WATCHED.offset(-1, 0, 7));
            int heard = tower.value(6) << 16 | tower.value(5), room = tower.value(8) << 16 | tower.value(7);
            check(room == CAPACITY && Math.abs(heard - cell(level, WATCHED).energy()) < 10_000, "radio heard " + heard + " of " + room);
            if (age == 20) cell(level, WATCHED).restore(CAPACITY / 20);
            else summary += " The relay and the radio read it.";
        }
        if (view == View.LAMPS && age == 40) for (int i = 0; i < 5; i++) {
            int lamps = level.getBlockState(SHELF.east(2 * i)).getValue(br.com.quantumindustries.block.GridBatteryBlock.CHARGE);
            check(lamps == new int[] { 0, 1, 2, 3, 4 }[i], "lamps " + lamps + " at " + i);
        }
    }

    @Override protected boolean interact(View view, Minecraft game) {
        game.options.keyShift.setDown(view == View.DETAIL);
        if (view == View.ITEM && !(game.screen instanceof InventoryScreen)) game.setScreen(new InventoryScreen(game.player));
        return true;
    }
}
