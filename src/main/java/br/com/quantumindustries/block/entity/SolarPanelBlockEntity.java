package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class SolarPanelBlockEntity extends BlockEntity {
    private static final int MAX_FE_PER_TICK = 24;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SOLAR_PANEL_ENTITY.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity panel) {
        BlockPos surface = pos.above();
        if (!level.dimensionType().hasSkyLight() || !level.canSeeSky(surface)) return;

        float sunAngle = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, surface);
        double exposure = Math.max(0, Math.cos(Math.toRadians(sunAngle)));
        int offered = (int) Math.round(MAX_FE_PER_TICK * exposure * level.getEffectiveSkyBrightness(surface) / 15.0);
        if (offered == 0) return;

        // The lower terminal delivers only the FE accepted in this tick.
        var receiver = level.getCapability(Capabilities.Energy.BLOCK, pos.below(), Direction.UP);
        if (receiver == null) return;
        try (var tx = Transaction.openRoot()) {
            if (receiver.insert(offered, tx) > 0) tx.commit();
        }
    }
}
