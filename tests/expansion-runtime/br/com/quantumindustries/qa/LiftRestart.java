package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.MechanicalShaftBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ItemRouting;
import br.com.quantumindustries.production.FreightLiftBlockEntity;
import br.com.quantumindustries.production.FreightLiftBlockEntity.Trip;
import br.com.quantumindustries.production.MillworkBlockEntity;
import br.com.quantumindustries.production.WorkshopFeederBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Interrupt a loaded ascent, make a partial delivery, break the track, then run a mill-to-press line. */
final class LiftRestart extends RestartScene {
    private static final BlockPos BASE = ORIGIN, TOP = BASE.above(3).south(), MILL = BASE.north(),
            PRESS = BASE.south(), SCALE = PRESS.above(), BELT = PRESS.east(), STORE = BELT.east();
    private final List<MechanicalShaftBlockEntity> shafts = new ArrayList<>();
    private FakePlayer user;
    private FreightLiftBlockEntity lift;
    private int phase, mark;
    private double parked;

    LiftRestart(ServerLevel world) { super(world); }
    private void drive(BlockPos pos, Direction.Axis axis) {
        level.setBlockAndUpdate(pos, ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, axis));
        var shaft = (MechanicalShaftBlockEntity) level.getBlockEntity(pos);
        check(shaft.installCrank(user, new ItemStack(ModItems.HAND_CRANK.get())), "mount crank " + pos);
        shafts.add(shaft);
    }
    private Container bin(BlockPos pos) { return (Container) level.getBlockEntity(pos); }
    private static ItemStack named(int count) {
        var stack = new ItemStack(Items.COPPER_INGOT, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Bobina 12"));
        return stack;
    }

    @Override protected void start() {
        user = player("Operador");
        if (!resumed) place(BASE, ModBlocks.FREIGHT_LIFT.get());
        lift = (FreightLiftBlockEntity) level.getBlockEntity(BASE);
        if (resumed) {
            shafts.add((MechanicalShaftBlockEntity) level.getBlockEntity(BASE.west()));
            parked = lift.height();
            check(parked > .6 && parked < 3 && lift.trip() == Trip.ASCEND && lift.brake(), "midair brake retained");
            check(ItemStack.matches(lift.cargo(), named(4)), "named cargo restored");
            return;
        }
        var source = named(6);
        check(!lift.supply(source) && lift.canRotate(), "requires guides");
        for (int i = 1; i <= 3; i++) place(BASE.above(i), ModBlocks.LIFT_GUIDE.get());
        check(!lift.canRotate(), "guides lock direction");
        check(!ItemRouting.insert(level, BASE, source, Direction.SOUTH), "front closed");
        check(lift.port(Direction.DOWN) == null && lift.port(Direction.SOUTH) == null, "no pull through");
        try (var tx = Transaction.openRoot()) {
            check(lift.port(Direction.NORTH).insert(ItemResource.of(source), 6, tx) == 4, "capacity four");
        }
        check(lift.cargo().isEmpty() && lift.trip() == Trip.IDLE, "rolled back trip");
        check(ItemRouting.insert(level, BASE, source, Direction.NORTH) && source.getCount() == 2, "single stock");
        check(!lift.supply(source) && lift.requestedLoad() == 6, "no top up");
        check(ItemRouting.extract(level, BASE, 4).isEmpty(), "cargo not exposed");
        place(TOP, Blocks.BARREL);
        bin(TOP).setItem(0, named(63));
        for (int i = 1; i < bin(TOP).getContainerSize(); i++) bin(TOP).setItem(i, new ItemStack(Items.DIRT, 64));
    }

    @Override protected boolean tick() {
        if (ticks > 1600) throw new AssertionError("lift " + phase + " " + lift.trip() + " y=" + lift.height()
                + " rpm=" + lift.rpm() + " load=" + lift.requestedLoad() + " cargo=" + lift.cargo());
        if (ticks % 11 == 0) for (var shaft : shafts) shaft.turn(user);
        if (!resumed) {
            if (ticks == 18) {
                check(lift.height() == 0 && lift.trip() == Trip.ASCEND, "no unpaid movement");
                drive(BASE.west(), Direction.Axis.X);
            }
            if (mark == 0 && lift.height() > .6) {
                place(BASE.below(), Blocks.REDSTONE_BLOCK);
                mark = ticks;
                parked = lift.height();
            }
            if (mark == 0 || ticks < mark + 10) return false;
            check(lift.height() == parked && lift.requestedLoad() == 0, "redstone holds loaded platform");
            return true;
        }
        switch (phase) {
            case 0 -> {
                if (ticks < 12) return false;
                check(lift.height() == parked && lift.cargo().getCount() == 4, "no drift on load");
                level.removeBlock(BASE.below(), false);
                phase++;
            }
            case 1 -> {
                if (!lift.blocked()) return false;
                check(lift.trip() == Trip.DOCK && lift.height() == 3, "top floor");
                check(lift.cargo().getCount() == 3 && bin(TOP).getItem(0).getCount() == 64, "one item fit");
                check(!lift.canSupply(named(1)), "exclusive dock");
                level.removeBlock(BASE.above(2), false);
                phase++;
            }
            case 2 -> {
                if (lift.trip() != Trip.RECLAIM) return false;
                check(lift.height() == 0 && ItemStack.matches(lift.recover(), named(3)), "safe loaded return");
                check(lift.recover().isEmpty(), "no repeated return");
                level.removeBlock(BASE.above(3), false);
                check(lift.supply(named(1)) && lift.requestedLoad() == 3, "smaller load");
                phase++;
            }
            case 3 -> {
                if (lift.height() < .2) return false;
                check(lift.recall() && lift.recover().isEmpty(), "recall cannot teleport stock");
                phase++;
            }
            case 4 -> {
                if (lift.trip() != Trip.RECLAIM) return false;
                check(ItemStack.matches(lift.recover(), named(1)), "manual recovery");
                place(MILL, ModBlocks.STONE_MILL.get());
                place(SCALE, ModBlocks.BATCH_SCALE.get());
                level.setBlockAndUpdate(PRESS, ModBlocks.SCREW_PRESS.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
                level.setBlockAndUpdate(BELT, ModBlocks.MECHANICAL_CONVEYOR.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
                place(STORE, Blocks.BARREL);
                drive(MILL.north(), Direction.Axis.Z);
                drive(PRESS.west(), Direction.Axis.X);
                drive(BELT.south(), Direction.Axis.Z);
                var seeds = new ItemStack(Items.PUMPKIN_SEEDS, 6);
                check(((MillworkBlockEntity) level.getBlockEntity(MILL)).supply(seeds) && seeds.isEmpty(), "input");
                phase++;
            }
            case 5 -> {
                var grease = bin(STORE).getItem(0);
                if (grease.getCount() < 2) return false;
                check(grease.is(ModItems.PLANT_GREASE.get()) && grease.getCount() == 2, "six seeds yielded two grease");
                for (var pos : List.of(MILL, PRESS)) {
                    var work = (MillworkBlockEntity) level.getBlockEntity(pos);
                    check(work.input().isEmpty() && work.product().isEmpty(), "machine drained");
                }
                check(!((WorkshopFeederBlockEntity) level.getBlockEntity(SCALE)).occupied(), "empty scale");
                check(lift.cargo().isEmpty(), "empty platform");
                phase++;
            }
            case 6 -> {
                if (lift.trip() != Trip.IDLE) return false;
                check(lift.supply(named(4)), "last load");
                phase++;
            }
            case 7 -> {
                if (lift.height() < .2) return false;
                level.destroyBlock(BASE, true);
                int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(BASE).inflate(.8)).stream()
                        .filter(e -> e.getItem().is(Items.COPPER_INGOT)).mapToInt(e -> e.getItem().getCount()).sum();
                check(drops == 4, "break drops once");
                return true;
            }
        }
        return false;
    }
}
