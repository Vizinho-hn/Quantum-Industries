package br.com.quantumindustries.energy;

import br.com.quantumindustries.item.VoltaicPileItem;
import java.util.stream.IntStream;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** One charge action, in hotbar, equipment and inventory order. */
public final class PortableCharging {
    private static final int[] SLOTS = IntStream.concat(
            IntStream.range(0, Inventory.SELECTION_SIZE),
            IntStream.concat(
                    IntStream.rangeClosed(Inventory.INVENTORY_SIZE, Inventory.SLOT_OFFHAND),
                    IntStream.range(Inventory.SELECTION_SIZE, Inventory.INVENTORY_SIZE)))
            .toArray();

    private PortableCharging() {}

    public record Result(int energy, int equipment, boolean compatible, boolean needsEnergy) {}

    public static Result charge(ServerPlayer player, int available) {
        int remaining = available;
        int equipment = 0;
        boolean compatible = false;
        boolean needsEnergy = false;
        try (var transaction = Transaction.openRoot()) {
            for (int slot : SLOTS) {
                if (remaining == 0) break;
                var stack = player.getInventory().getItem(slot);
                if (stack.isEmpty() || stack.getItem() instanceof VoltaicPileItem) continue;
                var access = ItemAccess.forPlayerSlot(player, slot).oneByOne();
                var target = access.getCapability(Capabilities.Energy.ITEM);
                if (target == null || target.getCapacityAsLong() <= 0) continue;
                compatible = true;
                long room = target.getCapacityAsLong() - target.getAmountAsLong();
                if (room <= 0) continue;
                needsEnergy = true;
                int inserted = target.insert((int) Math.min(remaining, room), transaction);
                if (inserted > 0) {
                    remaining -= inserted;
                    equipment++;
                }
            }
            if (equipment > 0) transaction.commit();
        }
        return new Result(available - remaining, equipment, compatible, needsEnergy);
    }
}
