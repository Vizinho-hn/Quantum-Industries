package br.com.quantumindustries.hydro;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.menu.PortConfigurationMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Rates and heights travel in tenths. Each slot carries 16 bits, so the stored energy takes two. */
public final class HydroMenu extends PortConfigurationMenu {
    public static final int AUTOMATIC = 130, GATE = 131, PUMP = 142;
    private static final int COUNT = 18;
    private final HydroTurbineBlockEntity turbine;
    private final ContainerData data;

    public HydroMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.HYDRO.get(), id, pos);
        var level = inventory.player.level();
        turbine = !level.isClientSide() && level.getBlockEntity(pos) instanceof HydroTurbineBlockEntity entity ? entity : null;
        data = turbine == null ? new SimpleContainerData(COUNT) : new ContainerData() {
            @Override public int get(int index) {
                var lake = turbine.lake();
                return switch (index) {
                    case 0 -> turbine.condition().ordinal();
                    case 1 -> turbine.pumping() ? -tenths(turbine.spent()) : tenths(turbine.power());
                    case 2 -> tenths(turbine.flow());
                    case 3 -> tenths(turbine.head());
                    case 4 -> turbine.gate();
                    case 5 -> turbine.automatic() ? 1 : 0;
                    case 6 -> lake == null ? 0 : (int) Math.round(1000 * lake.fill());
                    case 7 -> lake == null ? 0 : tenths(lake.inflow() + lake.raised());
                    case 8 -> lake == null ? 0 : tenths(lake.outflow());
                    case 9 -> lake == null ? 0 : lake.area();
                    case 10 -> lake == null ? 0 : lake.cells();
                    case 11 -> lake == null ? 0 : lake.depth();
                    case 12 -> lake == null ? 0 : lake.turbines();
                    case 13 -> generator() == null ? 0 : generator().energy() & 0xffff;
                    case 14 -> generator() == null ? 0 : generator().sent();
                    case 15 -> turbine.pipes();
                    case 16 -> turbine.pumping() ? 1 : 0;
                    case 17 -> generator() == null ? 0 : generator().energy() >> 16;
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return COUNT; }
        };
        addDataSlots(data);
        for (int i = 0; i < 36; i++)
            addSlot(new Slot(inventory, (i + 9) % 36, 12 + i % 9 * 18, i < 27 ? 138 + i / 9 * 18 : 196));
    }

    private static int tenths(double value) { return (int) Math.min(Integer.MAX_VALUE, Math.round(10 * value)); }
    private HydroGeneratorBlockEntity generator() {
        return turbine.getLevel().getBlockEntity(position.above()) instanceof HydroGeneratorBlockEntity generator ? generator : null;
    }

    public HydroTurbineBlockEntity.Condition condition() {
        var values = HydroTurbineBlockEntity.Condition.values();
        return values[Math.clamp(data.get(0), 0, values.length - 1)];
    }
    /** Negative while the turbine pumps. */
    public double power() { return data.get(1) / 10d; }
    public double flow() { return data.get(2) / 10d; }
    public double head() { return data.get(3) / 10d; }
    public int gate() { return data.get(4); }
    public boolean automatic() { return data.get(5) != 0; }
    public double fill() { return data.get(6) / 1000d; }
    public double inflow() { return data.get(7) / 10d; }
    public double outflow() { return data.get(8) / 10d; }
    public int area() { return data.get(9); }
    public int cells() { return data.get(10); }
    public int depth() { return data.get(11); }
    public int turbines() { return data.get(12); }
    public int energy() { return data.get(13) & 0xffff | data.get(17) << 16; }
    public int sent() { return data.get(14); }
    public int pipes() { return data.get(15); }
    public boolean pumping() { return data.get(16) != 0; }

    @Override public boolean stillValid(Player player) { return canUseMachine(player, turbine); }
    @Override public boolean clickMenuButton(Player player, int action) {
        if (action < AUTOMATIC || action > PUMP) return super.clickMenuButton(player, action);
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)) return false;
        if (action == AUTOMATIC) turbine.setAutomatic();
        else if (action == PUMP) turbine.togglePump();
        else turbine.setGate(action - GATE);
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return moveWithinInventory(player, index); }
}
