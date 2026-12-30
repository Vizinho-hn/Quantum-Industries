package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalShaftBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.item.WorkshopToolItem;
import br.com.quantumindustries.logistics.ItemRouting;
import br.com.quantumindustries.production.LineSetting;
import br.com.quantumindustries.production.MillworkBlockEntity;
import br.com.quantumindustries.production.WorkshopFeederBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class WorkshopRestart extends RestartScene {
    private static final BlockPos TABLE = ORIGIN, SCALE = TABLE.west(), PRESS = SCALE.below(),
            SPLIT = ORIGIN.east(4), BIN = SPLIT.west(), LOAD = TABLE.north(), UNLOAD = PRESS.south(),
            SPARE = ORIGIN.south(4);
    private FakePlayer user;
    private WorkshopFeederBlockEntity table, scale, split;
    private MillworkBlockEntity press;
    private int freed;

    WorkshopRestart(ServerLevel level) { super(level); }

    private WorkshopFeederBlockEntity feeder(BlockPos pos) {
        return (WorkshopFeederBlockEntity) level.getBlockEntity(pos);
    }
    private Container bin(BlockPos pos) { return (Container) level.getBlockEntity(pos); }
    private void tool(BlockPos pos, ItemStack hand, boolean sneak) {
        user.setShiftKeyDown(sneak);
        user.setItemInHand(InteractionHand.MAIN_HAND, hand);
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        check(hand.useOn(new UseOnContext(user, InteractionHand.MAIN_HAND, hit)).consumesAction(), "tool " + hand);
        user.setShiftKeyDown(false);
    }
    private void crank(BlockPos pos) {
        level.setBlockAndUpdate(pos, ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        check(shaft(pos).installCrank(user, new ItemStack(ModItems.HAND_CRANK.get())), "crank installed");
    }
    private MechanicalShaftBlockEntity shaft(BlockPos pos) {
        return (MechanicalShaftBlockEntity) level.getBlockEntity(pos);
    }

    @Override protected void start() {
        user = player("Oficina");
        if (!resumed) {
            place(TABLE, ModBlocks.SORTING_TURNTABLE.get());
            place(TABLE.south(), Blocks.BARREL);
            place(SPLIT, ModBlocks.SORTING_TURNTABLE.get());
            place(BIN, Blocks.BARREL);
            place(SPLIT.south(), Blocks.BARREL);
            place(PRESS, ModBlocks.SCREW_PRESS.get());
            level.setBlockAndUpdate(SCALE, ModBlocks.BATCH_SCALE.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
            place(SPARE, ModBlocks.BATCH_SCALE.get());
        }
        table = feeder(TABLE);
        scale = feeder(SCALE);
        split = feeder(SPLIT);
        press = (MillworkBlockEntity) level.getBlockEntity(PRESS);
        if (resumed) {
            check(scale.releasing() && scale.occupied() && scale.paused() && scale.stock().getCount() == 2,
                    "paused gate and remaining units restored");
            check(press.input().getCount() == 1 && !scale.canSupply(new ItemStack(Items.SUGAR_CANE)), "no refilling mid-lot");
            check(split.blocked() && split.turning() && split.stock().getHoverName().getString().equals("Lote A"),
                    "jam, direction and component restored");
            check(table.setting().sample() == Items.SUGAR_CANE, "sample restored");
            check(feeder(SPARE).stock().getCount() == 2 && !feeder(SPARE).releasing(), "uncommitted lot retained");
            bin(BIN).setItem(0, ItemStack.EMPTY);
            level.removeBlock(SCALE.above(), false);
            return;
        }
        verifyPortsAndTools();
        for (int i = 0; i < bin(BIN).getContainerSize(); i++) bin(BIN).setItem(i, new ItemStack(Items.DIRT, 64));
        var named = new ItemStack(Items.IRON_INGOT, 2);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Lote A"));
        check(ItemRouting.insert(level, SPLIT, named, Direction.NORTH) && named.getCount() == 1, "single owner");
        check(!ItemRouting.insert(level, SPLIT, named, Direction.NORTH) && named.getCount() == 1, "busy table");
        check(!split.configure(LineSetting.STRAIGHT_SPLIT.adjust(false)), "occupied interlock");
        check(!ItemRouting.canExtractFrom(level, SPLIT, Direction.SOUTH)
                && ItemRouting.extract(level, SPLIT, 1).isEmpty(), "no pull-through");
        var cane = new ItemStack(Items.SUGAR_CANE, 5);
        check(scale.supply(cane) && cane.getCount() == 2 && scale.signal() == 15, "limit to complete lot");
    }

    private void verifyPortsAndTools() {
        var gauge = new ItemStack(ModItems.SETTING_GAUGE.get());
        var tongs = new ItemStack(ModItems.WORKSHOP_TONGS.get());
        var sample = new ItemStack(Items.SUGAR_CANE, 6);
        var hit = new BlockHitResult(TABLE.getCenter(), Direction.UP, TABLE, false);
        level.getBlockState(TABLE).useItemOn(sample, level, user, InteractionHand.MAIN_HAND, hit);
        check(sample.getCount() == 6 && table.setting().sample() == Items.SUGAR_CANE, "sample is a mark");
        tool(TABLE, gauge, true);
        tool(SPLIT, gauge, false);
        check(split.setting().equals(table.setting()) && !split.occupied(), "copy routing, no inventory");
        check(split.configure(LineSetting.STRAIGHT_SPLIT), "reset");
        tool(SCALE, gauge, false);
        check(scale.setting().batch() == 3, "cross-machine mark ignored");

        user.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.WOOD_PULP.get(), 3));
        tool(PRESS, gauge, true);
        check(WorkshopToolItem.read(gauge).batch() == 2, "read real pulp recipe");
        tool(SCALE, gauge, false);
        check(scale.setting().batch() == 2, "apply measure");
        tool(SCALE, tongs, true);
        check(scale.stock().getCount() == 1 && user.getOffhandItem().getCount() == 2, "tongs take exactly one");
        tool(SCALE, tongs, false);
        check(!scale.occupied() && user.getInventory().countItem(ModItems.WOOD_PULP.get()) == 3, "tongs recovery");
        user.setItemInHand(InteractionHand.OFF_HAND, sample);
        tool(PRESS, gauge, true);
        tool(SCALE, gauge, false);
        check(scale.setting().batch() == 3 && sample.getCount() == 6 && press.input().isEmpty(), "cane recipe");
        var spare = feeder(SPARE);
        var inlet = spare.port(Direction.NORTH);
        check(inlet != null && spare.port(Direction.DOWN) == null && spare.port(Direction.SOUTH) == null, "physical inputs");
        var resource = ItemResource.of(new ItemStack(Items.WHEAT));
        try (var tx = Transaction.openRoot()) {
            check(inlet.insert(resource, 7, tx) == 3, "transaction capacity");
        }
        check(!spare.occupied() && !spare.releasing() && spare.signal() == 0, "rolled back");
        tool(SPARE, new ItemStack(ModItems.CONFIGURATION_WRENCH.get()), false);
        try (var tx = Transaction.openRoot()) {
            check(inlet.insert(resource, 1, tx) == 0, "cached port after rotation");
            check(spare.port(Direction.UP).insert(resource, 2, tx) == 2, "top feed");
            tx.commit();
        }
        check(spare.occupied() && spare.signal() > 0 && spare.signal() < 15, "comparator");
        var named = new ItemStack(Items.WHEAT);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Especial"));
        check(!spare.supply(named) && !spare.supply(sample) && named.getCount() == 1, "no component mixing");
        check(!ItemRouting.insert(level, TABLE, sample, Direction.WEST), "side input rejected");
        check(!scale.canSupply(new ItemStack(Items.IRON_PICKAXE)), "unstackable item cannot fill a lot of three");
        check(!ItemRouting.insert(level, PRESS, sample, Direction.NORTH), "millwork rear remains mechanical");
    }

    @Override protected boolean tick() {
        if (!resumed) {
            if (scale.stock().getCount() == 2 && level.isEmptyBlock(SCALE.above())) place(SCALE.above(), Blocks.REDSTONE_BLOCK);
            if (ticks < 28) return false;
            check(scale.paused() && press.input().getCount() == 1 && scale.stock().getCount() == 2, "braked after one");
            check(split.blocked() && split.turning() && bin(SPLIT.south()).isEmpty(), "full barrel cannot change route");
            return true;
        }
        if (ticks == 16) {
            check(bin(BIN).getItem(0).getHoverName().getString().equals("Lote A"), "jam recovered with name");
            check(!split.turning() && !split.occupied(), "alternate only on success");
            check(split.supply(new ItemStack(Items.DIAMOND)), "second split");
            check(!scale.occupied() && press.input().getCount() == 3, "remaining two reached press");
            place(LOAD, ModBlocks.MECHANICAL_CONVEYOR.get());
            place(LOAD.north(), Blocks.BARREL);
            place(UNLOAD, ModBlocks.MECHANICAL_CONVEYOR.get());
            place(UNLOAD.south(), Blocks.BARREL);
            crank(LOAD.east());
            crank(UNLOAD.west());
            bin(LOAD.north()).setItem(0, new ItemStack(Items.IRON_INGOT));
            bin(LOAD.north()).setItem(1, new ItemStack(Items.SUGAR_CANE, 3));
            level.destroyBlock(SPARE, true);
            int count = level.getEntitiesOfClass(ItemEntity.class, new AABB(SPARE).inflate(.8)).stream()
                    .filter(e -> e.getItem().is(Items.WHEAT)).mapToInt(e -> e.getItem().getCount()).sum();
            check(count == 2, "break releases only held stock " + count);
        }
        if (ticks < 16) return false;
        if ((ticks - 16) % 12 == 0) {
            shaft(LOAD.east()).turn(user);
            shaft(UNLOAD.west()).turn(user);
        }
        if (ticks % 8 == 0) press.stroke();
        if (ticks == 40) check(bin(SPLIT.south()).getItem(0).is(Items.DIAMOND) && split.turning(), "alternate straight");
        if (ticks > 500) throw new AssertionError("line stopped " + table.statusDetail().getString() + " "
                + scale.statusDetail().getString() + " " + press.statusDetail().getString()
                + " load " + ((MechanicalConveyorBlockEntity) level.getBlockEntity(LOAD)).status().getString()
                + " output " + bin(UNLOAD.south()).getItem(0));
        var out = bin(UNLOAD.south()).getItem(0);
        if (!out.is(Items.PAPER) || out.getCount() < 8) return false;
        if (++freed < 30) return false;
        check(bin(TABLE.south()).getItem(0).is(Items.IRON_INGOT), "unmatched item left straight");
        check(bin(LOAD.north()).isEmpty() && !table.occupied() && !scale.occupied(), "line drained");
        check(out.getCount() == 8 && press.input().isEmpty() && press.product().isEmpty(), "two exact recipes");
        return true;
    }
}
