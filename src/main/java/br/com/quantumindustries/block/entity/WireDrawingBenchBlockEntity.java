package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.logistics.MachineFaces;
import net.minecraft.world.SimpleContainer;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Wire drawing: four wires per sheet, either hand-cranked or powered by FE. */
public final class WireDrawingBenchBlockEntity extends BlockEntity implements EnergyInspectable, MachineStatusInspectable, MachineFaces.Owner {
    private final MachineFaces faces = new MachineFaces();
    @Override public MachineFaces faces() { return faces; }
    private String automationOperator = "";
    public boolean automationAuthorized() {
        return !isRemoved() && ProcessingAuthorization.permitted(level, automationOperator, "wire_drawing");
    }
    public boolean bindAutomation(net.minecraft.world.entity.player.Player player) {
        if (!ProcessingAuthorization.canBind(level, worldPosition, player, "wire_drawing")) return false;
        if (!automationAuthorized()) {
            automationOperator = player.getUUID().toString();
            changed();
        }
        return automationAuthorized();
    }

    public static final int CAPACITY = 240, MAX_RECEIVE = 32, WORK_TICKS = 20, FE_PER_TICK = 3;
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, MAX_RECEIVE, FE_PER_TICK);
    public static final int STROKE_TICKS = 10, STROKE_WORK = 7;
    private ItemStack workMaterial = ItemStack.EMPTY;
    private final SimpleContainer inventory = new SimpleContainer(2) {
        @Override public void setChanged() {
            super.setChanged();
            if (progress > 0 && !ItemStack.isSameItemSameComponents(workMaterial, getItem(0))) {
                progress = 0;
                lastStep = 0;
            }
            WireDrawingBenchBlockEntity.this.setChanged();
        }
    };
    public SimpleContainer menuInventory() { return inventory; }
    private int lastStep;
    private boolean portsShown;
    private int progress;
    private long lastStroke = -10;

    private final TransferBudget transferBudget = new TransferBudget(MAX_RECEIVE);
    private final MachineEnergyPort energyPort =
        new MachineEnergyPort(this, battery, () -> true, () -> false, transferBudget, this::changed);

    public net.neoforged.neoforge.transfer.energy.EnergyHandler energyPort() { return energyPort; }

    private final ResourceHandler<ItemResource> itemPort = new CombinedResourceHandler<>(
            new MachineItemSlot(this, this::input, stack -> inventory.setItem(0, stack),
                    stack -> automationAuthorized() && !resultFor(stack).isEmpty(), 64, before -> changed()),
            new MachineItemSlot(this, this::output, stack -> inventory.setItem(1, stack),
                    null, 64, before -> changed()));

    public ResourceHandler<ItemResource> itemPort() { return itemPort; }

    public WireDrawingBenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WIRE_DRAWING_BENCH_ENTITY.get(), pos, state);
    }
    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle() {
        return Component.translatable("block.quantumindustries.wire_drawing_bench");
    }
    @Override public Component inspectDetail() {
        if (progress > 0 && !input().isEmpty()) {
            return Component.translatable("gui.quantumindustries.wire.progress", progress * 100 / WORK_TICKS);
        }
        if (!output().isEmpty()) {
            return Component.translatable("gui.quantumindustries.press.output_ready", output().getCount(), output().getHoverName());
        }
        if (!input().isEmpty()) {
            return Component.translatable("gui.quantumindustries.wire.waiting_power");
        }
        return Component.translatable("gui.quantumindustries.wire.idle");
    }
    @Override public Component statusTitle() { return inspectTitle(); }
    @Override public Component statusDetail() { return inspectDetail(); }
    @Override public State statusState() {
        if (getBlockState().getValueOrElse(BlockStateProperties.LIT, false)) return State.WORKING;
        if (!input().isEmpty() && !canRun()) return State.BLOCKED;
        if (!output().isEmpty()) return State.READY;
        if (!input().isEmpty()) return State.BLOCKED;
        return State.IDLE;
    }
    @Override public float statusProgress() {
        if (progress > 0 && !input().isEmpty()) return Math.min(1.0f, (float) progress / WORK_TICKS);
        return !output().isEmpty() ? 1.0f : 0.0f;
    }
    public ItemStack input() { return inventory.getItem(0); }
    public int progress() { return progress; }
    @Override public int receiveEnergy(int amount) {
        return energyPort.receiveNow(amount);
    }
    public static boolean isDrawableSheet(ItemStack item) {
        return !resultForSheet(item).isEmpty();
    }
    public static ItemStack resultForSheet(ItemStack item) {
        if (item.is(ModItems.COPPER_SHEET.get())) return new ItemStack(ModItems.COPPER_WIRE.get(), 4);
        if (item.is(ModItems.GOLD_SHEET.get())) return new ItemStack(ModItems.GOLD_WIRE.get(), 4);
        if (ModItems.ALLOY_SHEETS.containsKey("electrum") && item.is(ModItems.ALLOY_SHEETS.get("electrum").get()))
            return new ItemStack(ModItems.ELECTRUM_WIRE.get(), 4);
        if (ModItems.ALLOY_SHEETS.containsKey("constantan") && item.is(ModItems.ALLOY_SHEETS.get("constantan").get()))
            return new ItemStack(ModItems.CONSTANTAN_WIRE.get(), 4);
        return ItemStack.EMPTY;
    }
    private ItemStack resultFor(ItemStack item) {
        return resultForSheet(item);
    }
    private boolean canRun() {
        ItemStack result = resultFor(input());
        return !result.isEmpty() && (output().isEmpty()
                || ItemStack.isSameItemSameComponents(output(), result)
                && output().getCount() + result.getCount() <= output().getMaxStackSize());
    }
    public boolean canInsert(ItemStack stack) {
        if (!automationAuthorized()) return false;
        if (!(level instanceof ServerLevel) || resultFor(stack).isEmpty()) return false;
        if (!input().isEmpty() && (!ItemStack.isSameItemSameComponents(input(), stack)
                || input().getCount() >= input().getMaxStackSize())) return false;
        return true;
    }

    public boolean insert(ItemStack stack) {
        if (!canInsert(stack)) return false;
        if (input().isEmpty()) inventory.setItem(0, stack.copyWithCount(1));
        else input().grow(1);
        stack.shrink(1);
        changed();
        return true;
    }
    public boolean manualStroke() {
        if (!automationAuthorized()) return false;
        if (!(level instanceof ServerLevel server) || !canRun() || server.getGameTime() - lastStroke < STROKE_TICKS) return false;
        lastStroke = server.getGameTime();
        if (progress == 0) workMaterial = input().copyWithCount(1);
        lastStep = Math.min(WORK_TICKS - progress, STROKE_WORK);
        progress += lastStep;
        finishIfReady();
        changed();
        return true;
    }
    public int cooldown() {
        return level == null ? 0 : Math.clamp(STROKE_TICKS - (level.getGameTime() - lastStroke), 0, STROKE_TICKS);
    }
    /** Unwind only the work that this accepted crank stroke actually contributed. */
    public float reelPhase(float partial) {
        if (level == null) return 0;
        boolean powered = getBlockState().getValueOrElse(BlockStateProperties.LIT, false);
        float age = Math.clamp((level.getGameTime() - lastStroke + partial) / 6f, 0f, 1f);
        float easing = age * age * (3 - 2 * age);
        return (progress + (powered ? partial : 0) - lastStep * (1 - easing)) / WORK_TICKS;
    }
    public void menuChanged() {
        if (level instanceof ServerLevel && !isRemoved()) changed();
    }

    public ItemStack output() { return inventory.getItem(1); }

    public ItemStack extractOutput(int maximum) {
        if (!(level instanceof ServerLevel) || output().isEmpty() || maximum <= 0) return ItemStack.EMPTY;
        ItemStack result = output().split(Math.min(maximum, output().getCount()));
        if (output().isEmpty()) inventory.setItem(1, ItemStack.EMPTY);
        changed();
        return result;
    }

    public ItemStack take(boolean takeInput) {
        if (!(level instanceof ServerLevel)) return ItemStack.EMPTY;
        ItemStack result = ItemStack.EMPTY;
        if (!output().isEmpty()) { result = output().copy(); inventory.setItem(1, ItemStack.EMPTY); }
        else if (takeInput && !input().isEmpty()) {
            result = input().copy(); inventory.setItem(0, ItemStack.EMPTY); progress = 0;
        }
        if (!result.isEmpty()) changed();
        return result;
    }
    private void setLit(ServerLevel server, boolean lit) {
        BlockState state = getBlockState();
        if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT) != lit) {
            server.setBlock(worldPosition, state.setValue(BlockStateProperties.LIT, lit), Block.UPDATE_ALL);
        }
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (!portsShown) {
            MachineFaces.show(server, this);
            portsShown = true;
        }
        if (!automationAuthorized() || !canRun() || energy() < FE_PER_TICK) {
            setLit(server, false);
            return;
        }
        try (var tx = Transaction.openRoot()) {
            if (battery.extract(FE_PER_TICK, tx) < FE_PER_TICK) {
                setLit(server, false);
                return;
            }
            tx.commit();
        }
        setLit(server, true);
        if (progress == 0) workMaterial = input().copyWithCount(1);
        progress++;
        if (progress % 5 == 0) {
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.78, worldPosition.getZ() + 0.5,
                    2, 0.16, 0.04, 0.16, 0.01);
        }
        if (progress == WORK_TICKS / 2) {
            server.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25f, 1.4f);
        }
        finishIfReady();
        if (progress == 0) {
            setLit(server, canRun() && energy() >= FE_PER_TICK);
            server.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.25f, 1.5f);
        }
        changed();
    }
    private void finishIfReady() {
        if (progress < WORK_TICKS || !canRun()) return;
        ItemStack result = resultFor(input());
        input().shrink(1);
        if (output().isEmpty()) inventory.setItem(1, result);
        else output().grow(result.getCount());
        progress = 0;
    }
    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out); faces.save(out); out.putString("automation_operator", automationOperator);
        out.putInt("stored_fe", energy());
        out.putInt("progress", progress);
        out.putLong("last_stroke", lastStroke);
        if (!input().isEmpty()) out.store("input", ItemStack.CODEC, input());
        if (!output().isEmpty()) out.store("output", ItemStack.CODEC, output());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in); faces.load(in); automationOperator = in.getStringOr("automation_operator", "");
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        progress = 0;
        lastStroke = in.getLongOr("last_stroke", -10);
        inventory.setItem(0, in.read("input", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        inventory.setItem(1, in.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        progress = input().isEmpty() ? 0 : Math.clamp(in.getIntOr("progress", 0), 0, WORK_TICKS - 1);
        workMaterial = progress > 0 ? input().copyWithCount(1) : ItemStack.EMPTY;
        lastStep = Math.clamp(in.getIntOr("stroke_work", 0), 0, STROKE_WORK);
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            if (!input().isEmpty()) { Block.popResource(server, pos, input().copy()); inventory.setItem(0, ItemStack.EMPTY); }
            if (!output().isEmpty()) { Block.popResource(server, pos, output().copy()); inventory.setItem(1, ItemStack.EMPTY); }
        }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveCustomOnly(registries);
        tag.putInt("stroke_work", lastStep);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
