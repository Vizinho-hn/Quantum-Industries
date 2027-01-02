package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.gas.IndustrialGas;
import br.com.quantumindustries.orders.MachineBoosts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Inline gas pressure booster. Pulls low-pressure gas from its inlet side and compresses it to its outlet side. */
public final class GasCompressorBlockEntity extends BlockEntity implements MachineBoosts.Target {
    public static final int CAPACITY = 2000, PUMP_RATE = 40, MAX_KPA = GasTransporterBlockEntity.MAX_KPA;
    public static final int BOOST_KPA = 180;
    private IndustrialGas gas;
    private int inAmount;
    private int outAmount;
    private boolean enabled = true;
    private boolean active;
    private MachineBoosts.Channel qiChannel;

    public GasCompressorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GAS_COMPRESSOR_ENTITY.get(), pos, state);
    }

    public IndustrialGas gas() { return gas; }
    public int inAmount() { return inAmount; }
    public int outAmount() { return outAmount; }
    public boolean enabled() { return enabled; }
    public boolean active() { return active; }
    @Override public MachineBoosts.Channel qiChannel() { return qiChannel; }
    @Override public void qiChannel(MachineBoosts.Channel channel) { qiChannel = channel; }

    public Direction facing() {
        return getBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
    }

    public Direction inletSide() { return facing().getClockWise(); }
    public Direction outletSide() { return facing().getCounterClockWise(); }

    public int inPressureKpa() { return gas == null ? 0 : gas.pressureKpa(inAmount, CAPACITY); }

    public int outPressureKpa() {
        if (gas == null || outAmount <= 0) return 0;
        int base = gas.pressureKpa(outAmount, CAPACITY);
        return enabled ? Math.min(MAX_KPA, base + BOOST_KPA) : base;
    }

    public boolean acceptsSide(Direction side) {
        return side == inletSide() || side == outletSide();
    }

    public int insertGas(IndustrialGas resource, int offer, Direction face) {
        if (face != inletSide() || resource == null || offer <= 0) return 0;
        if (gas != null && gas != resource) return 0;
        int accepted = Math.min(offer, CAPACITY - inAmount);
        if (accepted <= 0) return 0;
        gas = resource;
        inAmount += accepted;
        sync();
        return accepted;
    }

    public int extractGas(IndustrialGas filter, int offer, Direction face) {
        if (face != outletSide()) return 0;
        return extractOutput(filter, offer);
    }

    public int extractOutput(IndustrialGas filter, int offer) {
        if (outAmount <= 0 || offer <= 0) return 0;
        if (filter != null && gas != filter) return 0;
        int taken = Math.min(offer, outAmount);
        outAmount -= taken;
        if (inAmount == 0 && outAmount == 0) gas = null;
        sync();
        return taken;
    }

    public void toggleEnabled() {
        enabled = !enabled;
        sync();
    }

    public Component status() {
        Component g = gas == null ? Component.translatable("gui.quantumindustries.gas.empty")
                : Component.translatable("gas.quantumindustries." + gas.id.getPath());
        return Component.translatable("message.quantumindustries.gas_compressor.status",
                g, inPressureKpa(), outPressureKpa(),
                Component.translatable(enabled ? "message.quantumindustries.gas_compressor.on"
                        : "message.quantumindustries.gas_compressor.off"));
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        int speed = qiChannel == null ? 1 : qiChannel.speed(null);
        boolean canCompress = enabled && gas != null && inAmount > 0 && outAmount < CAPACITY;
        if (!canCompress) speed = 1;
        int extraCost = (speed - 1) * PUMP_RATE;
        if (extraCost > 0 && qiChannel.drawExact(extraCost) != extraCost) speed = 1;
        int rate = PUMP_RATE * speed;
        boolean moved = false;
        if (enabled && gas != null && inAmount > 0 && outAmount < CAPACITY) {
            int transfer = Math.min(rate, Math.min(inAmount, CAPACITY - outAmount));
            inAmount -= transfer;
            outAmount += transfer;
            moved = transfer > 0;
        }
        // Push compressed gas out to directly adjacent GasTank/GasBottler/GasCompressor
        if (gas != null && outAmount > 0) {
            Direction outDir = outletSide();
            BlockPos next = worldPosition.relative(outDir);
            if (server.hasChunkAt(next)) {
                var neighbor = server.getBlockEntity(next);
                Direction face = outDir.getOpposite();
                int pushed = 0;
                if (neighbor instanceof GasTankBlockEntity tank && tank.acceptsFace(face) && outPressureKpa() > tank.pressureKpa()) {
                    pushed = tank.insertGas(gas, Math.min(outAmount, rate), face);
                } else if (neighbor instanceof GasBottlerBlockEntity bottler && bottler.acceptsFace(face) && outPressureKpa() > bottler.pressureKpa()) {
                    pushed = bottler.insertGas(gas, Math.min(outAmount, rate), face);
                }
                if (pushed > 0) {
                    outAmount -= pushed;
                    if (inAmount == 0 && outAmount == 0) gas = null;
                    moved = true;
                }
            }
        }
        // Pull gas from directly adjacent GasTank/GasBottler on inlet, or draw ambient AIR when inlet is open air
        if (inAmount < CAPACITY) {
            Direction inDir = inletSide();
            BlockPos prev = worldPosition.relative(inDir);
            if (server.hasChunkAt(prev)) {
                var neighbor = server.getBlockEntity(prev);
                Direction face = inDir.getOpposite();
                int room = Math.min(rate, CAPACITY - inAmount);
                if (neighbor instanceof GasTankBlockEntity tank && tank.acceptsFace(face) && tank.gas() != null
                        && (gas == null || gas == tank.gas())) {
                    IndustrialGas srcGas = tank.gas();
                    int taken = tank.extractGas(srcGas, room, face);
                    if (taken > 0) { gas = srcGas; inAmount += taken; moved = true; }
                } else if (neighbor instanceof GasBottlerBlockEntity bottler && bottler.acceptsFace(face) && bottler.gas() != null
                        && (gas == null || gas == bottler.gas())) {
                    IndustrialGas srcGas = bottler.gas();
                    int taken = bottler.extractGas(srcGas, room, face);
                    if (taken > 0) { gas = srcGas; inAmount += taken; moved = true; }
                } else if (enabled && server.isEmptyBlock(prev) && (gas == null || gas == IndustrialGas.AIR) && outAmount < CAPACITY) {
                    int drawn = Math.min(10, CAPACITY - inAmount);
                    if (drawn > 0) { gas = IndustrialGas.AIR; inAmount += drawn; moved = true; }
                }
            }
        }
        if (moved != active) {
            active = moved;
            sync();
        } else if (moved) {
            setChanged();
        }
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (gas != null) output.putString("gas", gas.id.toString());
        output.putInt("in_amount", inAmount);
        output.putInt("out_amount", outAmount);
        output.putBoolean("enabled", enabled);
        output.putBoolean("active", active);
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        gas = IndustrialGas.byId(input.getStringOr("gas", ""));
        inAmount = gas == null ? 0 : Math.clamp(input.getIntOr("in_amount", 0), 0, CAPACITY);
        outAmount = gas == null ? 0 : Math.clamp(input.getIntOr("out_amount", 0), 0, CAPACITY);
        if (inAmount == 0 && outAmount == 0) gas = null;
        enabled = input.getBooleanOr("enabled", true);
        active = input.getBooleanOr("active", false);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveCustomOnly(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
