package br.com.quantumindustries.energy;

import java.util.Objects;
import java.util.function.IntSupplier;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.transfer.energy.DelegatingEnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Exposes a real machine battery with the same rate budget used by internal transfers. */
public final class MachineEnergyPort extends DelegatingEnergyHandler {
    private final BlockEntity machine;
    private final BooleanSupplier receives;
    private final BooleanSupplier supplies;
    private final TransferBudget budget;
    private final IntSupplier capacity;
    private final IntSupplier rate;
    private final SnapshotJournal<TransferBudget.State> journal;

    public MachineEnergyPort(BlockEntity machine, EnergyHandler battery, BooleanSupplier receives,
            BooleanSupplier supplies, TransferBudget budget, Runnable changed) {
        this(machine, battery, receives, supplies, budget,
                () -> (int) battery.getCapacityAsLong(), () -> Integer.MAX_VALUE, changed);
    }

    public MachineEnergyPort(BlockEntity machine, EnergyHandler battery, BooleanSupplier receives,
            BooleanSupplier supplies, TransferBudget budget, IntSupplier capacity, IntSupplier rate, Runnable changed) {
        super(battery);
        this.machine = machine;
        this.receives = receives;
        this.supplies = supplies;
        this.budget = Objects.requireNonNull(budget);
        this.capacity = Objects.requireNonNull(capacity);
        this.rate = Objects.requireNonNull(rate);
        journal = new SnapshotJournal<>() {
            @Override protected TransferBudget.State createSnapshot() {
                return budget.snapshot();
            }

            @Override protected void revertToSnapshot(TransferBudget.State state) {
                budget.restore(state);
            }

            @Override protected void onRootCommit(TransferBudget.State state) {
                if (!machine.isRemoved()) changed.run();
            }
        };
    }

    /** Internal transfers use the same journal and commit callback as NeoForge capabilities. */
    public int receiveNow(int amount) {
        if (amount <= 0) return 0;
        try (var tx = Transaction.openRoot()) {
            int received = insert(amount, tx);
            if (received > 0) tx.commit();
            return received;
        }
    }

    public int extractNow(int amount) {
        if (amount <= 0) return 0;
        try (var tx = Transaction.openRoot()) {
            int extracted = extract(amount, tx);
            if (extracted > 0) tx.commit();
            return extracted;
        }
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        if (!(machine.getLevel() instanceof ServerLevel level) || machine.isRemoved() || !receives.getAsBoolean()) return 0;
        long tick = level.getGameTime();
        int room = Math.max(0, capacity.getAsInt() - (int) super.getAmountAsLong());
        int limit = Math.min(amount, Math.min(room, Math.min(rate.getAsInt(), budget.receiveRemaining(tick))));
        if (limit <= 0) return 0;
        int inserted = super.insert(limit, transaction);
        if (inserted > 0) {
            journal.updateSnapshots(transaction);
            budget.recordReceive(tick, inserted);
        }
        return inserted;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        if (!(machine.getLevel() instanceof ServerLevel level) || machine.isRemoved() || !supplies.getAsBoolean()) return 0;
        long tick = level.getGameTime();
        int limit = Math.min(amount, budget.extractRemaining(tick));
        if (limit <= 0) return 0;
        int extracted = super.extract(limit, transaction);
        if (extracted > 0) {
            journal.updateSnapshots(transaction);
            budget.recordExtract(tick, extracted);
        }
        return extracted;
    }
}
