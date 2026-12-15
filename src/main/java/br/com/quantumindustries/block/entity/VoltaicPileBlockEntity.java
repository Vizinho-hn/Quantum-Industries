package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.VoltaicPileBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CableNetwork;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.energy.VoltaicCharge;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class VoltaicPileBlockEntity extends BlockEntity implements EnergyInspectable {
    private final TransferBudget transferBudget = new TransferBudget(VoltaicCharge.MAX_OUTPUT);
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(VoltaicCharge.CAPACITY, 0, VoltaicCharge.MAX_OUTPUT);
    private final MachineEnergyPort energyPort =
            new MachineEnergyPort(this, battery, () -> false, () -> true, transferBudget, this::changed);

    public VoltaicPileBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.VOLTAIC_PILE_ENTITY.get(), pos, state);
    }

    public EnergyHandler energyPort() { return energyPort; }
    @Override public int energy() { return battery.getAmountAsInt(); }
    @Override public int capacity() { return VoltaicCharge.CAPACITY; }

    @Override public Component inspectTitle() {
        return Component.translatable(energy() == 0
                ? "item.quantumindustries.depleted_voltaic_pile" : "block.quantumindustries.voltaic_pile");
    }

    @Override public int extractEnergy(int maxExtract) {
        if (maxExtract <= 0) return 0;
        try (var transaction = Transaction.openRoot()) {
            int extracted = energyPort.extract(maxExtract, transaction);
            if (extracted > 0) transaction.commit();
            return extracted;
        }
    }

    public void setStoredEnergy(int amount) {
        battery.set(VoltaicCharge.clamp(amount));
        changed();
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        updateStage(server);
        if (energy() == 0) return;

        CableNetwork.transfer(server, worldPosition, this::energy, this::extractEnergy,
                transferBudget.extractRemaining(server.getGameTime()));

        int available = Math.min(energy(), transferBudget.extractRemaining(server.getGameTime()));
        if (available <= 0) return;
        BlockPos next = worldPosition.below();
        if (!server.hasChunkAt(next)) return;
        var receiver = server.getCapability(Capabilities.Energy.BLOCK, next, Direction.UP);
        if (receiver == null) return;
        try (var transaction = Transaction.openRoot()) {
            int accepted = receiver.insert(available, transaction);
            if (accepted > 0 && energyPort.extract(accepted, transaction) == accepted) transaction.commit();
        }
    }

    private void changed() {
        setChanged();
        if (level instanceof ServerLevel server && !updateStage(server)) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private boolean updateStage(ServerLevel server) {
        var state = getBlockState();
        int stage = VoltaicCharge.stage(energy());
        if (state.getValue(VoltaicPileBlock.CHARGE_STAGE) == stage) return false;
        return server.setBlock(worldPosition, state.setValue(VoltaicPileBlock.CHARGE_STAGE, stage), Block.UPDATE_CLIENTS);
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt(VoltaicCharge.STORAGE_KEY, energy());
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        battery.set(VoltaicCharge.clamp(input.getIntOr(VoltaicCharge.STORAGE_KEY, 0)));
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
