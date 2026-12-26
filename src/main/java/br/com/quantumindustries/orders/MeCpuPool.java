package br.com.quantumindustries.orders;

import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import java.util.ArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Real AE2 crafting logic with the computer as its persistent host and the interface as its ME node. */
public final class MeCpuPool implements IActionHost {
    public interface Registry {
        void qiRegister(CraftingCPUCluster cpu);
        void qiUnregister(CraftingCPUCluster cpu);
    }
    public interface Virtual {
        void qiBind(MeCpuPool host, Component name);
    }
    private final QuantumComputer desk;
    private final CraftingCPUCluster[] cpus = new CraftingCPUCluster[IndustrialController.MAX_CPUS];
    private IGridNode node;
    private Registry registry;
    private int published;
    private boolean suspended;

    public boolean enabled(Object cluster) {
        if (suspended || desk.isRemoved()) return false;
        for (int i = 0; i < published; i++) if (cpus[i] == cluster) return true;
        return false;
    }

    boolean busyFrom(int first) {
        return occupied() > first;
    }

    /** Slots up to the last job, or up to a canceled job whose ingredients have not returned to storage. */
    int occupied() {
        for (int i = cpus.length; i > 0; i--) {
            var cpu = cpus[i - 1];
            if (cpu != null && (cpu.isBusy() || !cpu.craftingLogic.getInventory().list.isEmpty())) return i;
        }
        return 0;
    }

    // Keep the native return path for ingredients already sent to an assembler.
    void suspend() {
        if (!busyFrom(0) || getActionableNode() == null || node.getGrid().getCraftingService() != registry) detach();
        else suspended = true;
    }

    MeCpuPool(QuantumComputer desk) { this.desk = desk; }
    public QuantumComputer desk() { return desk; }
    @Override public IGridNode getActionableNode() {
        return node != null && node.getOwner() instanceof IActionHost host && host.getActionableNode() == node ? node : null;
    }

    private CraftingCPUCluster cpu(int slot) {
        if (cpus[slot] == null) {
            var pos = desk.getBlockPos();
            var cpu = new CraftingCPUCluster(pos, pos);
            ((Virtual)(Object)cpu).qiBind(this, Component.literal("Quantum " + (slot + 1) + " · " + pos.toShortString()));
            cpus[slot] = cpu;
        }
        return cpus[slot];
    }

    void publish(IGridNode port, int count) {
        var service = (Registry) port.getGrid().getCraftingService();
        if (node != port || registry != service) detach();
        node = port;
        suspended = false;
        registry = service;
        while (published > count) registry.qiUnregister(cpus[--published]);
        while (published < count) {
            registry.qiRegister(cpu(published));
            published++;
        }
    }

    void detach() {
        while (published > 0) registry.qiUnregister(cpus[--published]);
        node = null;
        registry = null;
    }

    void save(ValueOutput out) {
        for (int i = 0; i < cpus.length; i++)
            if (cpus[i] != null) cpus[i].writeToNBT(out.child("cpu_" + i));
    }
    void load(ValueInput in) {
        for (int i = 0; i < cpus.length; i++) {
            var data = in.child("cpu_" + i);
            if (data.isPresent()) cpu(i).readFromNBT(data.get());
        }
    }

    void remove() {
        var drops = new ArrayList<ItemStack>();
        for (var cpu : cpus) {
            if (cpu == null) continue;
            cpu.cancelJob();
            var inventory = cpu.craftingLogic.getInventory();
            for (var stack : inventory.list)
                stack.getKey().addDrops(stack.getLongValue(), drops, desk.getLevel(), desk.getBlockPos());
            inventory.clear();
        }
        detach();
        for (var item : drops) Block.popResource(desk.getLevel(), desk.getBlockPos(), item);
    }
}
