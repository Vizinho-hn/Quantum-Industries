package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.mechanical.StopReason;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The motor and alternator have opposite power flows and the same two fixed connections. */
public final class RotaryConversionMenu extends PortConfigurationMenu {
    /** Places of the panel, shared by the slots and the drawing. */
    public static final class Layout {
        public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
        public static final int LEFT_X = 9, LEFT_Y = 20, LEFT_W = 50, LEFT_H = 44, RIGHT_X = 121, RIGHT_Y = 20, RIGHT_W = 50, RIGHT_H = 44;
        public static final int RATE_X = 62, RATE_Y = 24, RATE_W = 56;
        public static final int PROGRESS_X = 65, PROGRESS_Y = 35, PROGRESS_W = 50, PROGRESS_H = 18;
        public static final int SWITCH_X = 46, SWITCH_Y = 66, SWITCH_W = 88, SWITCH_H = 14;
        public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
        public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
        public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;

        private Layout() {}
    }

    public static final int ENABLE = 123, DISABLE = 124;
    private static final int COUNT = 15;
    private final RotaryConversionBlockEntity rotor;
    private final ContainerData data;
    public final boolean generator;

    public RotaryConversionMenu(int id, Inventory inv, BlockPos pos) {
        super(ModMenuTypes.ROTARY_CONVERSION.get(), id, pos);
        var level = inv.player.level();
        generator = level.getBlockState(pos).is(ModBlocks.ELECTROMAGNETIC_GENERATOR.get());
        rotor = !level.isClientSide() && level.getBlockEntity(pos) instanceof RotaryConversionBlockEntity entity
                && (entity.isGenerator() || entity.isMotor()) ? entity : null;
        data = rotor == null ? new SimpleContainerData(COUNT) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> rotor.energy();
                    case 1 -> rotor.capacity();
                    case 2 -> rotor.isEnabled() ? 1 : 0;
                    case 3 -> (int) Math.round(rotor.rpm() * 10);
                    case 4 -> rotor.isGenerator() ? rotor.requestedLoad() : rotor.sourceCapacity();
                    case 5 -> rotor.isGenerator() ? rotor.lastGenerated() : rotor.lastMotorDebit();
                    case 6 -> rotor.field();
                    case 7 -> rotor.excitation();
                    case 8 -> rotor.rotorHeat();
                    case 9 -> rotor.isThermalTrip() ? 1 : 0;
                    case 10 -> rotor.stopReason().ordinal();
                    case 11 -> (int) Math.round(rotor.effectiveRpmLimit() * 10);
                    case 12 -> rotor.gear();
                    case 13 -> rotor.governed() ? 1 : 0;
                    case 14 -> rotor.governorDebit();
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return COUNT; }
        };
        addDataSlots(data);
        for (int i = 0; i < 36; i++)
            addSlot(carried(inv, (i + 9) % 36, Layout.INVENTORY_X + i % 9 * 18,
                    i < 27 ? Layout.INVENTORY_Y + i / 9 * 18 : Layout.HOTBAR_Y));
    }

    public int energy() { return data.get(0); }
    public int capacity() { return data.get(1); }
    public boolean enabled() { return data.get(2) != 0; }
    public int rpmTenths() { return data.get(3); }
    public int mechanical() { return data.get(4); }
    public int power() { return data.get(5); }
    public int field() { return data.get(6); }
    public int excitation() { return data.get(7); }
    public int heat() { return data.get(8); }
    public boolean tripped() { return data.get(9) != 0; }
    public StopReason stopReason() {
        int reason = data.get(10);
        var reasons = StopReason.values();
        return reason >= 0 && reason < reasons.length ? reasons[reason] : StopReason.NONE;
    }
    public int limitTenths() { return data.get(11); }
    public int gear() { return Math.max(1, data.get(12)); }
    public boolean governed() { return data.get(13) != 0; }
    public int governorDebit() { return data.get(14); }

    @Override public boolean stillValid(Player player) {
        return canUseMachine(player, rotor) && (player.level().isClientSide()
                || rotor.getBlockState().is(generator ? ModBlocks.ELECTROMAGNETIC_GENERATOR.get() : ModBlocks.ELECTRIC_MOTOR.get()));
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (action != ENABLE && action != DISABLE) return super.clickMenuButton(player, action);
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)) return false;
        if (rotor.isEnabled() != (action == ENABLE)) rotor.toggle(player);
        return rotor.isEnabled() == (action == ENABLE);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
