package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.logistics.MachineItemSlot;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.material.FormingMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Era II FE-powered forming press: stamps ingots into metal sheets using 60 FE over 20 ticks without hammer wear. */
public final class ElectromechanicalPressBlockEntity extends BlockEntity implements EnergyInspectable, MachineStatusInspectable, br.com.quantumindustries.logistics.MachineFaces.Owner {
    private final br.com.quantumindustries.logistics.MachineFaces faces=new br.com.quantumindustries.logistics.MachineFaces();
    public br.com.quantumindustries.logistics.MachineFaces faces(){return faces;}
    /** Worlds saved before the ports could be hidden only learn which sides to draw here. */
    private boolean portsShown;
    private String automationOperator = "";
    public boolean automationAuthorized() {
        return ProcessingAuthorization.permitted(level, automationOperator, "electromechanical_forming");
    }
    public boolean bindAutomation(net.minecraft.world.entity.player.Player player) {
        if (!ProcessingAuthorization.canBind(level, worldPosition, player, "electromechanical_forming")) return false;
        if (!automationAuthorized()) {
            automationOperator = player.getUUID().toString();
            changed();
        }
        return automationAuthorized();
    }

    public static final int CAPACITY = 480;
    public static final int MAX_RECEIVE = 48;
    public static final int WORK_TICKS = 20;
    public static final int ENERGY_PER_TICK = 3;
    public static final int ENERGY_PER_OPERATION = WORK_TICKS * ENERGY_PER_TICK;

    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, MAX_RECEIVE, ENERGY_PER_TICK);
    private final net.minecraft.world.SimpleContainer inventory = new net.minecraft.world.SimpleContainer(2) {
        @Override public void setChanged() {
            super.setChanged();
            if (progress > 0 && !ItemStack.isSameItemSameComponents(workMaterial, getItem(0))) {
                progress = 0;
                running = false;
            }
            ElectromechanicalPressBlockEntity.this.setChanged();
        }
    };
    public net.minecraft.world.SimpleContainer menuInventory() { return inventory; }
    public void menuChanged() { if (level instanceof ServerLevel && !isRemoved()) changed(); }
    public boolean mayConfigure(net.minecraft.world.entity.player.Player player) {
        return ProcessingAuthorization.canBind(level, worldPosition, player, "electromechanical_forming");
    }
    private int progress;
    private ItemStack workMaterial = ItemStack.EMPTY;
    private boolean running;
    private int syncedDuration = WORK_TICKS;

    private final TransferBudget transferBudget = new TransferBudget(MAX_RECEIVE);
    private final MachineEnergyPort energyPort =
        new MachineEnergyPort(this, battery, () -> true, () -> false, transferBudget, this::changed);

    public net.neoforged.neoforge.transfer.energy.EnergyHandler energyPort() { return energyPort; }

    private final ResourceHandler<ItemResource> itemPort = new CombinedResourceHandler<>(
            new MachineItemSlot(this, () -> input(), stack -> inventory.setItem(0, stack),
                    stack -> automationAuthorized() && !FormingMaterials.pressResult(stack).isEmpty(), 64, before -> changed()),
            new MachineItemSlot(this, () -> output(), stack -> inventory.setItem(1, stack),
                    null, 64, before -> changed()));

    public ResourceHandler<ItemResource> itemPort() { return itemPort; }

    public ElectromechanicalPressBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ELECTROMECHANICAL_PRESS_ENTITY.get(), pos, state);
    }

    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle() {
        return Component.translatable("block.quantumindustries.electromechanical_press");
    }

    @Override public Component statusTitle() { return inspectTitle(); }
    @Override public Component statusDetail() { return inspectDetail(); }
    @Override public State statusState() {
        if (running) return State.WORKING;
        if (progress > 0) return State.BLOCKED;
        if (!input().isEmpty() && !canProcess(FormingMaterials.pressResult(input()))) return State.BLOCKED;
        if (!output().isEmpty()) return State.READY;
        if (!input().isEmpty()) return State.BLOCKED;
        return State.IDLE;
    }
    @Override public float statusProgress() {
        if (progress > 0 && !input().isEmpty()) return Math.min(1.0f, (float) progress / duration());
        return !output().isEmpty() ? 1.0f : 0.0f;
    }

    @Override public Component inspectDetail() {
        if (progress > 0) {
            return Component.translatable(running ? "gui.quantumindustries.press.progress" : "gui.quantumindustries.press.paused",
                    Math.min(100, progress * 100 / duration()));
        }
        if (!output().isEmpty()) {
            return Component.translatable("gui.quantumindustries.press.output_ready", output().getCount(), output().getHoverName());
        }
        if (!input().isEmpty()) {
            return Component.translatable("gui.quantumindustries.press.waiting_energy");
        }
        return Component.translatable("gui.quantumindustries.press.idle");
    }

    public ItemStack input() { return inventory.getItem(0); }
    public ItemStack output() { return inventory.getItem(1); }
    public int duration() {
        if (level != null && level.isClientSide()) return syncedDuration;
        return level instanceof ServerLevel server && br.com.quantumindustries.material.HeatTreatment.isHot(input(), server)
                ? WORK_TICKS / 2 : WORK_TICKS;
    }
    public int progress() { return progress; }
    public boolean running() { return running; }
    public float strokePhase(float partialTick) {
        return Math.clamp((progress + (running && progress > 0 ? partialTick : 0)) / duration(), 0f, 1f);
    }

    @Override public int receiveEnergy(int amount) {
        return energyPort.receiveNow(amount);
    }

    public boolean canInsert(ItemStack stack) {
        return level instanceof ServerLevel && automationAuthorized() && !FormingMaterials.pressResult(stack).isEmpty()
                && (input().isEmpty() || ItemStack.isSameItemSameComponents(input(), stack)
                && input().getCount() < input().getMaxStackSize());
    }

    public boolean insertIngot(ItemStack stack) {
        if (!canInsert(stack)) return false;
        if (input().isEmpty()) inventory.setItem(0, stack.copyWithCount(1));
        else input().grow(1);
        stack.shrink(1);
        changed();
        return true;
    }

    /** Automation may extract completed sheets, never unfinished ingots. */
    public ItemStack extractOutput(int maximum) {
        if (!(level instanceof ServerLevel) || output().isEmpty() || maximum <= 0) return ItemStack.EMPTY;
        ItemStack result = output().split(Math.min(maximum, output().getCount()));
        if (output().isEmpty()) inventory.setItem(1, ItemStack.EMPTY);
        changed();
        return result;
    }

    public ItemStack extractResult(boolean allowInput) {
        if (!(level instanceof ServerLevel)) return ItemStack.EMPTY;
        if (!output().isEmpty()) {
            ItemStack taken = output().copy();
            inventory.setItem(1, ItemStack.EMPTY);
            changed();
            return taken;
        }
        if (allowInput && !input().isEmpty()) {
            ItemStack taken = input().copy();
            inventory.setItem(0, ItemStack.EMPTY);
            progress = 0;
            changed();
            return taken;
        }
        return ItemStack.EMPTY;
    }

    private boolean canProcess(ItemStack result) {
        if (result.isEmpty()) return false;
        if (output().isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(output(), result)
                && output().getCount() + result.getCount() <= output().getMaxStackSize();
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (!portsShown) {
            br.com.quantumindustries.logistics.MachineFaces.show(server, this);
            portsShown = true;
        }
        if (!automationAuthorized() || isRemoved()) return;
        ItemStack result = FormingMaterials.pressResult(input());
        if (!canProcess(result)) {
            if (progress != 0 || running) {
                progress = 0;
                running = false;
                changed();
            }
            return;
        }
        int requiredTicks = duration();
        if (energy() < ENERGY_PER_TICK) {
            if (running) {
                running = false;
                changed();
            }
            return;
        }
        try (var transaction = Transaction.openRoot()) {
            if (battery.extract(ENERGY_PER_TICK, transaction) < ENERGY_PER_TICK) return;
            transaction.commit();
        }
        if (progress == 0) workMaterial = input().copyWithCount(1);
        running = true;
        progress++;
        if (progress % 4 == 0) {
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.52, worldPosition.getZ() + 0.5,
                    2, 0.14, 0.04, 0.14, 0.01);
        }
        if (progress == Math.max(1, requiredTicks / 2)) {
            server.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.35f, 0.9f);
        }
        if (progress >= requiredTicks) {
            progress = 0;
            server.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3f, 1.15f);
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, input().getItem()),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.3, worldPosition.getZ() + 0.5,
                    6, 0.08, 0.04, 0.08, 0.02);
            input().shrink(1);
            if (output().isEmpty()) inventory.setItem(1, result);
            else output().grow(result.getCount());
        }
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out); faces.save(out); out.putString("automation_operator", automationOperator);
        out.putInt("stored_fe", energy());
        out.putInt("progress", progress);
        if (!input().isEmpty()) out.store("input", ItemStack.CODEC, input());
        if (!output().isEmpty()) out.store("output", ItemStack.CODEC, output());
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in); faces.load(in); portsShown = false; automationOperator = in.getStringOr("automation_operator", "");
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        progress = 0;
        inventory.setItem(0, in.read("input", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        inventory.setItem(1, in.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        progress = input().isEmpty() ? 0 : Math.clamp(in.getIntOr("progress", 0), 0, WORK_TICKS - 1);
        workMaterial = progress > 0 ? input().copyWithCount(1) : ItemStack.EMPTY;
        running = in.getBooleanOr("press_running", false);
        syncedDuration = in.getIntOr("press_duration", WORK_TICKS) == WORK_TICKS / 2 ? WORK_TICKS / 2 : WORK_TICKS;
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            if (!input().isEmpty()) {
                Block.popResource(server, pos, input().copy());
                inventory.setItem(0, ItemStack.EMPTY);
            }
            if (!output().isEmpty()) {
                Block.popResource(server, pos, output().copy());
                inventory.setItem(1, ItemStack.EMPTY);
            }
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveCustomOnly(registries);
        tag.putBoolean("press_running", running);
        tag.putInt("press_duration", duration());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
