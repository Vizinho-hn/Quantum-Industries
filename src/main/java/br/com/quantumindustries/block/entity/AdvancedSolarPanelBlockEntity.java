package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Large 3x3 sun-tracking photovoltaic array mounted on a brushed-aluminum pedestal mast.
 * Tilts smoothly east-to-west following the real Minecraft sun arc and outputs power from
 * the bottom and rear faces (never the clean front face).
 */
public final class AdvancedSolarPanelBlockEntity extends BlockEntity {
    public static final int MAX_FE_PER_TICK = 144;
    private int lastOutput;
    private int exposedCells;

    public AdvancedSolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ADVANCED_SOLAR_PANEL_ENTITY.get(), pos, state);
    }

    public Direction facing() {
        return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    public int lastOutput() { return lastOutput; }
    public int exposedCells() { return exposedCells; }

    /**
     * Real East-West tilt angle in degrees based on Minecraft's sun angle (0 = noon,
     * negative = morning/East, positive = afternoon/West). Parks flat at night.
     */
    public static float sunTiltDegrees(Level level, BlockPos pos) {
        if (!level.dimensionType().hasSkyLight()) return 0.0f;
        float sunAngle = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, pos.above(2));
        float wrapped = Mth.wrapDegrees(sunAngle);
        if (Math.abs(wrapped) >= 90.0f) return 0.0f;
        return Math.clamp(wrapped * 0.5f, -42.0f, 42.0f);
    }

    public static boolean hasClearance(Level level, BlockPos base) {
        if (!open(level, base.above())) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!open(level, base.offset(dx, 2, dz))) return false;
            }
        }
        return true;
    }

    private static boolean open(Level level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos) && level.getBlockState(pos).isAir();
    }

    public Component statusDetail() {
        float tilt = level == null ? 0.0f : sunTiltDegrees(level, worldPosition);
        return Component.translatable("message.quantumindustries.advanced_solar_panel.status",
                lastOutput, Math.round(tilt), exposedCells);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AdvancedSolarPanelBlockEntity panel) {
        if (!level.dimensionType().hasSkyLight()) {
            panel.lastOutput = 0;
            panel.exposedCells = 0;
            return;
        }
        int exposed = 0;
        int skySum = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos cell = pos.offset(dx, 2, dz);
                if (level.canSeeSky(cell)) {
                    exposed++;
                    skySum += level.getEffectiveSkyBrightness(cell);
                }
            }
        }
        panel.exposedCells = exposed;
        if (exposed == 0) {
            panel.lastOutput = 0;
            return;
        }

        float sunAngle = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, pos.above(2));
        double cos = Math.max(0.0, Math.cos(Math.toRadians(sunAngle)));
        if (cos <= 0.01) {
            panel.lastOutput = 0;
            return;
        }
        double avgSky = (skySum / (double) exposed) / 15.0;
        int offered = (int) Math.round(MAX_FE_PER_TICK * (exposed / 9.0) * Math.pow(cos, 0.45) * avgSky);
        if (offered <= 0) {
            panel.lastOutput = 0;
            return;
        }

        int remaining = offered;
        // Output strictly from bottom (DOWN) and rear (facing().getOpposite()) — never front.
        remaining = deliver(level, pos.below(), Direction.UP, remaining);
        if (remaining > 0) {
            Direction front = panel.facing();
            remaining = deliver(level, pos.relative(front.getOpposite()), front, remaining);
        }
        panel.lastOutput = offered - remaining;
    }

    private static int deliver(Level level, BlockPos targetPos, Direction targetFace, int amount) {
        var receiver = level.getCapability(Capabilities.Energy.BLOCK, targetPos, targetFace);
        if (receiver == null) return amount;
        try (var tx = Transaction.openRoot()) {
            int accepted = receiver.insert(amount, tx);
            if (accepted > 0) {
                tx.commit();
                return amount - accepted;
            }
        }
        return amount;
    }
}
