package br.com.quantumindustries.production;

import br.com.quantumindustries.block.entity.JawCrusherBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import br.com.quantumindustries.logistics.ItemRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/** Physical hand-offs only. A blocked receiver cannot redirect a packet or force a chunk to load. */
final class WorkshopTransfer {
    private WorkshopTransfer() {}

    private static boolean store(BlockEntity entity) {
        return entity instanceof BarrelBlockEntity || entity instanceof ChestBlockEntity || entity instanceof HopperBlockEntity;
    }

    static ItemStack load(ServerLevel level, BlockPos source, Direction towardsLift, int limit) {
        if (!level.hasChunkAt(source) || !ItemRouting.canExtractFrom(level, source, towardsLift)) return ItemStack.EMPTY;
        var target = ItemRouting.endpointEntity(level, source);
        if (!store(target) && !(target instanceof MillworkBlockEntity || target instanceof MechanicalSawmillBlockEntity
                || target instanceof JawCrusherBlockEntity)) return ItemStack.EMPTY;
        return ItemRouting.extract(level, source, limit);
    }

    static boolean sendOne(ServerLevel level, BlockPos source, Direction exit, ItemStack stock, boolean poweredLift) {
        var pos = source.relative(exit);
        if (stock.isEmpty() || !level.hasChunkAt(pos)) return false;
        var target = ItemRouting.endpointEntity(level, pos);
        // A table may feed a scale or a powered lift, but cannot relay goods through a line of passive tables.
        boolean accepted = store(target) || target instanceof MillworkBlockEntity
                || target instanceof MechanicalSawmillBlockEntity || target instanceof JawCrusherBlockEntity
                || exit.getAxis().isHorizontal() && (target instanceof MechanicalConveyorBlockEntity
                || target instanceof FreightLiftBlockEntity
                || target instanceof WorkshopFeederBlockEntity feeder && (poweredLift || feeder.scale()));
        if (!accepted) return false;
        var unit = stock.copyWithCount(1);
        if (!ItemRouting.insert(level, pos, unit, exit.getOpposite()) || !unit.isEmpty()) return false;
        stock.shrink(1);
        return true;
    }
}
