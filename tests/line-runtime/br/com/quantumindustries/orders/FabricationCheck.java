package br.com.quantumindustries.orders;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import br.com.quantumindustries.core.ModBlocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Dedicated server fixture. Never added to the production source set. */
@EventBusSubscriber(modid = "quantumindustries")
public final class FabricationCheck {
    private record Trial(BlockPos pos, LineRecipe path, int started) {}
    private static final List<Trial> active = new ArrayList<>();
    private static int age;

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private static void launch(ServerLevel level, BlockPos pos, String device, String product, ItemStack... parts) {
        var machine = BuiltInRegistries.BLOCK.getValue(Identifier.parse("energizedpower:" + device));
        level.setBlockAndUpdate(pos, machine.defaultBlockState());
        if (!device.equals("alloy_furnace")) level.setBlockAndUpdate(pos.above(), BuiltInRegistries.BLOCK
                .getValue(Identifier.parse("energizedpower:creative_battery_box")).defaultBlockState());
        var kind = LineRecipe.Kind.device(level.getBlockState(pos));
        var network = new WorkshopNetwork();
        network.workstations().put(pos, kind);
        var desk = new QuantumComputer(pos.below(), ModBlocks.QUANTUM_COMPUTER.get().defaultBlockState());
        for (int i = 0; i < parts.length; i++) desk.inventory().setItem(i, parts[i].copy());
        var stock = new LineStock(level, null, desk, network);
        var item = BuiltInRegistries.ITEM.getValue(Identifier.parse("energizedpower:" + product));
        var plan = new LinePlan(level, network).plan(stock, item, 1, "");
        check(plan != null && plan.tasks().size() == 1, "no plan for " + product + " " + LineRecipe.Book.of(level, network).roots(network, item));
        var task = plan.tasks().getFirst();
        var path = task.path();
        check(path.kind() == kind && PoweredFabrication.ready(level, pos, path), "not empty " + device);
        if (kind == LineRecipe.Kind.ALLOY) {
            check(PoweredFabrication.feed(level, pos, path, task.feed(), stock).isEmpty(), "no fuel");
            desk.inventory().setItem(8, new ItemStack(Items.COAL, 2));
            stock = new LineStock(level, null, desk, network);
        }
        var feed = kind == LineRecipe.Kind.ALLOY
                ? PoweredFabrication.feed(level, pos, path, task.feed(), stock) : task.feed();
        check(stock.submit(feed, () -> PoweredFabrication.start(level, pos, path, feed)), "dispatch " + device);
        check(!PoweredFabrication.ready(level, pos, path), "occupied slot");
        for (int i = 0; i < parts.length; i++) check(desk.inventory().getItem(i).isEmpty(), "input debit");
        check(PoweredFabrication.result(level, pos, kind, task.output(), false).isEmpty(), "early output");
        active.add(new Trial(pos, path, age));
        System.out.println("QI_TEST start " + product + " " + feed);
    }

    private static void disks(ServerLevel level, BlockPos pos) {
        var state = ModBlocks.STORAGE_RACK.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var rack = (StorageRack)level.getBlockEntity(pos);
        var ssd = br.com.quantumindustries.ModItems.STORAGE_SSD.get();
        for (int i = 0; i < 4; i++) {
            var disk = new ItemStack(ssd);
            check(rack.mount(disk) && disk.isEmpty(), "mount");
        }
        var fifth = new ItemStack(ssd);
        check(!rack.mount(fifth) && !fifth.isEmpty(), "capacity");
        var drive = rack.drives().getLast();
        var stack = new ItemStack(Items.IRON_INGOT);
        var named = stack.copy();
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("custom"));
        check(drive.room(named) == 0 && drive.room(fifth) == 0, "variant");
        drive.set(Items.IRON_INGOT, StorageRack.CAPACITY - 1);
        check(drive.room(stack) == 1, "unit limit");
        drive.set(Items.GOLD_INGOT, 1);
        check(drive.room(stack) == 0, "full");
        var reload = new StorageRack(pos, state);
        reload.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), rack.saveWithoutMetadata(level.registryAccess())));
        check(reload.used() == StorageRack.CAPACITY, "persistence");
        var other = new StorageRack(pos.east(), state);
        var moved = reload.eject();
        check(reload.used() == 0 && other.mount(moved) && moved.isEmpty(), "swap");
        check(other.drives().getFirst().count(Items.IRON_INGOT) == StorageRack.CAPACITY - 1
                && other.drives().getFirst().count(Items.GOLD_INGOT) == 1, "truncated contents");
        var broken = new ItemStack(ssd);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, broken, tag -> {
            var items = new net.minecraft.nbt.CompoundTag();
            items.putInt("missing:unknown", 12);
            tag.put("qi_items", items);
        });
        check(!other.mount(broken) && !broken.isEmpty(), "unknown id");
        System.out.println("QI_TEST SSD PASS capacity=1048576 bays=4 save/reload swap variants invalid");
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.fabricationCheck")) return;
        var level = event.getServer().overworld();
        try {
            if (++age == 1) {
                var pos = new BlockPos(8, 151, 8);
                level.setChunkForced(0, 0, true);
                disks(level, pos.north(5));
                launch(level, pos, "compressor", "energized_copper_plate", new ItemStack(BuiltInRegistries.ITEM
                        .getValue(Identifier.parse("energizedpower:energized_copper_ingot"))));
                launch(level, pos.east(2), "energizer", "energized_copper_ingot", new ItemStack(Items.COPPER_INGOT));
                launch(level, pos.west(2), "alloy_furnace", "advanced_alloy_ingot",
                        new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("energizedpower:steel_ingot")), 3),
                        new ItemStack(Items.COPPER_INGOT, 3),
                        new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("energizedpower:tin_ingot")), 3));
            }
            for (var iterator = active.iterator(); iterator.hasNext();) {
                var test = iterator.next();
                var expected = test.path().product();
                var kind = test.path().kind();
                if (PoweredFabrication.result(level, test.pos(), kind, expected, false).isEmpty()) continue;
                check(PoweredFabrication.result(level, test.pos(), kind, new ItemStack(Items.DIRT), true).isEmpty(), "wrong result");
                check(ItemStack.matches(expected, PoweredFabrication.result(level, test.pos(), kind, expected, true)), "result");
                check(PoweredFabrication.result(level, test.pos(), kind, expected, true).isEmpty(), "duplicate");
                System.out.println("QI_TEST done " + expected + " ticks=" + (age - test.started()));
                iterator.remove();
            }
            check(age < 3300, "timeout " + active);
            if (active.isEmpty()) {
                level.setChunkForced(0, 0, false);
                System.out.println("QI_TEST PASS");
                event.getServer().halt(false);
            }
        } catch (Throwable t) {
            System.out.println("QI_TEST FAIL " + t);
            t.printStackTrace();
            event.getServer().halt(false);
        }
    }
}
