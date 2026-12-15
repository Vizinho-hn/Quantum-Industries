package br.com.quantumindustries.energy;

import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.logistics.MachineFaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.function.Predicate;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;

/** Cable and adjacent paths share exactly the same per-tick extraction allowance. */
public final class ConversionPower {
    private ConversionPower() {}
    public static void distribute(ServerLevel level, BlockPos pos, IntSupplier energy, IntUnaryOperator extract, TransferBudget budget) {
        distributeMeasured(level,pos,energy,extract,budget);
    }

    /** Returns FE accepted by adjacent machines and cable routes during this tick. */
    public static int distributeMeasured(ServerLevel level, BlockPos pos, IntSupplier energy,
                                         IntUnaryOperator extract, TransferBudget budget) {
        return distributeMeasured(level, pos, energy, extract, budget, target -> true);
    }

    public static int distributeMeasured(ServerLevel level, BlockPos pos, IntSupplier energy,
            IntUnaryOperator extract, TransferBudget budget, Predicate<EnergyInspectable> acceptsTarget) {
        long now=level.getGameTime();
        int delivered=CableNetwork.transfer(level,pos,energy,extract,budget.extractRemaining(now),acceptsTarget);
        BlockEntity source = level.getBlockEntity(pos);
        for (Direction side:Direction.values()) {
            int offer=Math.min(energy.getAsInt(),budget.extractRemaining(now));
            if (offer<=0) break;
            if (!EnergyPorts.connects(level.getBlockState(pos),side)
                    || !MachineFaces.effective(source, MachineFaces.Medium.ENERGY, side).allowsOutput()) continue;
            BlockPos next=pos.relative(side);
            if (!level.hasChunkAt(next) || !EnergyPorts.connects(level.getBlockState(next),side.getOpposite())) continue;
            BlockEntity neighbor = level.getBlockEntity(next);
            if (neighbor instanceof EnergyInspectable target && acceptsTarget.test(target)
                    && MachineFaces.effective(neighbor, MachineFaces.Medium.ENERGY, side.getOpposite()).allowsInput()) {
                int accepted=target.receiveEnergy(offer);
                if (accepted>0) {
                    if (extract.applyAsInt(accepted)!=accepted)
                        throw new IllegalStateException("Conversion output violated extraction contract");
                    delivered+=accepted;
                }
            }
        }
        return delivered;
    }
}
