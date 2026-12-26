package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.RadioTowerBlock;
import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class RadioTowerBlockEntity extends BlockEntity {
    private int channel, strength, output;
    private boolean transmit;
    private int remoteEnergy;
    private int remoteCapacity;

    public float antennaAngle() {
        return getBlockState().getValue(RadioTowerBlock.AZIMUTH) * 22.5f;
    }

    public RadioTowerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.RADIO_TOWER_ENTITY.get(), pos, state);
    }
    public int output() { return output; }
    public int value(int i) {
        return switch(i) {
            case 0 -> channel;
            case 1 -> transmit ? 1 : 0;
            case 2 -> strength;
            case 3 -> output;
            case 4 -> getBlockState().getValue(RadioTowerBlock.AZIMUTH);
            case 5 -> remoteEnergy & 0xffff;
            case 6 -> remoteEnergy >>> 16;
            case 7 -> remoteCapacity & 0xffff;
            case 8 -> remoteCapacity >>> 16;
            default -> 0;
        };
    }
    public void configure(int button) {
        if (!(level instanceof ServerLevel server)) return;
        switch (button) {
            case 0 -> transmit = !transmit;
            case 1 -> channel = Math.floorMod(channel - 1, 16);
            case 2 -> channel = Math.floorMod(channel + 1, 16);
            case 3, 4 -> {
                int step = getBlockState().getValue(RadioTowerBlock.AZIMUTH);
                int next = Math.floorMod(step + (button == 3 ? -1 : 1), RadioTowerBlock.AZIMUTH_STEPS);
                server.setBlock(worldPosition, getBlockState().setValue(RadioTowerBlock.AZIMUTH, next), Block.UPDATE_CLIENTS);
            }
            default -> { return; }
        }
        setChanged();
        sample(server);
    }
    public void tick() {
        if (level instanceof ServerLevel server && (server.getGameTime()+worldPosition.asLong())%10 == 0) sample(server);
    }
    private void sample(ServerLevel server) {
        int next = 0;
        strength = 0;
        remoteEnergy = remoteCapacity = 0;
        RadioTowerBlockEntity strongest = null;
        if (!transmit) {
            int cx = worldPosition.getX() >> 4, cz = worldPosition.getZ() >> 4;
            for (int x=cx-2; x<=cx+2; x++) for (int z=cz-2; z<=cz+2; z++) {
                var chunk = server.getChunkSource().getChunkNow(x,z);
                if (chunk == null) continue;
                for (var be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof RadioTowerBlockEntity source) || !source.transmit || source.channel != channel) continue;
                    double distance = Math.sqrt(worldPosition.distSqr(source.worldPosition));
                    if (distance > 32) continue;
                    int signal = (int) Math.round((100 - distance * 2)
                            * directionalGain(source.worldPosition) * source.directionalGain(worldPosition));
                    if (signal <= 0) continue;
                    if (signal > strength || signal == strength && strongest != null
                            && source.worldPosition.compareTo(strongest.worldPosition) < 0) {
                        strength = signal;
                        strongest = source;
                    }
                    next = Math.max(next, server.getBestNeighborSignal(source.worldPosition));
                }
            }
        }
        if (strongest != null) readAccumulator(server, strongest.worldPosition);
        if (next != output) {
            output = next;
            server.updateNeighborsAt(worldPosition,getBlockState().getBlock());
        }
    }
    private double directionalGain(BlockPos target) {
        int dx = target.getX() - worldPosition.getX();
        int dz = target.getZ() - worldPosition.getZ();
        if (dx == 0 && dz == 0) return 1;
        double bearing = Math.atan2(dx, -dz);
        return Math.max(0, Math.cos(bearing - Math.toRadians(antennaAngle())));
    }

    private void readAccumulator(ServerLevel server, BlockPos transmitter) {
        for (Direction side : Direction.values()) {
            BlockPos pos = transmitter.relative(side);
            if (!server.hasChunkAt(pos)) continue;
            var entity = server.getBlockEntity(pos);
            if (entity instanceof EnergyInspectable battery
                    && (entity instanceof LeadAcidAccumulatorBlockEntity || entity instanceof VoltaicPileBlockEntity
                    || entity instanceof GridBatteryBlockEntity)) {
                remoteEnergy = battery.energy();
                remoteCapacity = battery.capacity();
                return;
            }
        }
    }

    @Override protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data); data.putInt("channel",channel); data.putBoolean("transmit",transmit);
    }
    @Override protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data); channel=Math.clamp(data.getIntOr("channel",0),0,15); transmit=data.getBooleanOr("transmit",false);
    }
}
