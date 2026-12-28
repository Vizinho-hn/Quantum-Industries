package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.logistics.ItemRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class BellowsEjectorBlockEntity extends BlockEntity implements EnergyInspectable {
    public static final int CAPACITY = 100, PULSE_FE = 10;
    public static final int MAX_RECEIVE = 32;
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, MAX_RECEIVE, PULSE_FE);
    private long lastPulse = -10;
    /** Time the item is seen in the glass barrel. The tube only shows it afterwards. */
    public static final int PASSAGE_TICKS = 3;
    /** Item of the last puff. Only sent to the clients, never saved. */
    private ItemStack blown = ItemStack.EMPTY;
    private final TransferBudget transferBudget = new TransferBudget(MAX_RECEIVE);
    private final MachineEnergyPort energyPort =
        new MachineEnergyPort(this, battery, () -> true, () -> false, transferBudget, this::changed);

    public net.neoforged.neoforge.transfer.energy.EnergyHandler energyPort() { return energyPort; }

    public BellowsEjectorBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.BELLOWS_EJECTOR_ENTITY.get(),pos,state); }
    @Override public int energy() { return (int)battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle() { return Component.translatable("block.quantumindustries.bellows_ejector"); }
    @Override public Component inspectDetail() {
        return Component.translatable("message.quantumindustries.pneumatic.status",energy(),CAPACITY);
    }
    @Override public int receiveEnergy(int amount) {
        return energyPort.receiveNow(amount);
    }
    /** Quick discharge followed by a slower intake. A rejected transfer never starts a stroke. */
    public float compression(float partialTick) {
        if (level == null) return 0;
        float age = level.getGameTime() - lastPulse + partialTick;
        if (age <= 0 || age >= 9) return 0;
        float t = age < 3 ? age / 3 : (9 - age) / 6;
        return t * t * (3 - 2 * t);
    }

    public ItemStack blown() { return blown; }

    /** Way of the item through the glass, from 0 at the inlet to 1 at the nozzle. */
    public float passage(float partialTick) {
        return level == null ? 1 : Math.clamp((level.getGameTime() - lastPulse + partialTick) / PASSAGE_TICKS, 0f, 1f);
    }

    public boolean pulse(int count, boolean powered) {
        if (!(level instanceof ServerLevel server) || server.getGameTime()-lastPulse<10
                || (powered && energy()<PULSE_FE)) return false;
        Direction output=getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockPos from=worldPosition.relative(output.getOpposite()), to=worldPosition.relative(output);
        if (!server.hasChunkAt(from) || !server.hasChunkAt(to)
                || !(server.getBlockEntity(to) instanceof PneumaticTubeBlockEntity tube)
                || !tube.canAccept(output.getOpposite()) || !ItemRouting.canExtractFrom(server, from, output)) return false;
        ItemStack extracted = ItemRouting.extractMatching(server, from, count,
                candidate -> !ItemRouting.route(server, to, output.getOpposite(), candidate, 0).rejected());
        if (extracted.isEmpty()) return false;
        ItemStack shown = extracted.copyWithCount(1);
        if (!tube.accept(extracted, output.getOpposite())) {
            ItemRouting.restoreExtraction(server, from, output, worldPosition, extracted);
            return false;
        }
        if(powered) {
            try(var tx=Transaction.openRoot()){battery.extract(PULSE_FE,tx);tx.commit();}
        }
        lastPulse=server.getGameTime();
        blown=shown;
        changed();
        return true;
    }
    public void tick() {
        if(level instanceof ServerLevel && energy()>=PULSE_FE) pulse(1,true);
    }
    private void changed(){
        setChanged();if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
    }
    @Override protected void saveAdditional(ValueOutput out){
        super.saveAdditional(out);out.putInt("stored_fe",energy());out.putLong("last_pulse",lastPulse);
    }
    @Override protected void loadAdditional(ValueInput in){
        super.loadAdditional(in);battery.set(Math.clamp(in.getIntOr("stored_fe",0),0,CAPACITY));
        lastPulse=in.getLongOr("last_pulse",-10);
        blown=in.read("blown",ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry){
        var tag=saveCustomOnly(registry);
        if(!blown.isEmpty())tag.store("blown",ItemStack.CODEC,registry.createSerializationContext(NbtOps.INSTANCE),blown);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
