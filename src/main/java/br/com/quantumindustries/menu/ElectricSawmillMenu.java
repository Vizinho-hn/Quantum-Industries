package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.core.*;
import br.com.quantumindustries.recipe.MechanicalProcesses;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class ElectricSawmillMenu extends PortConfigurationMenu {
  /** Places of the panel, shared by the slots and the drawing. Inputs and outputs are squares of four slots. */
  public static final class Layout {
    public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
    public static final int INPUT_X = 33, INPUT_Y = 35, OUTPUT_X = 127, OUTPUT_Y = 35;
    public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
    public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
    public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;
    public static final int PROGRESS_X = 73, PROGRESS_Y = 43, PROGRESS_W = 50, PROGRESS_H = 18;
    public static final int RESULT_X = 30, RESULT_Y = 23, RESULT_W = 136;
    public static final int ENERGY_X = 9, ENERGY_Y = 22, ENERGY_W = 11, ENERGY_H = 44;
    public static final int RATE_X = 9, RATE_Y = 72, RATE_W = 60;

    private Layout() {}
  }

  private final ContainerLevelAccess access;
  private final ContainerData data;
  private final ElectricSawmillBlockEntity bound;

  public ElectricSawmillMenu(int id, Inventory inv, BlockPos pos) {
    super(ModMenuTypes.ELECTRIC_SAWMILL_MENU.get(), id, pos);
    access = ContainerLevelAccess.create(inv.player.level(), pos);
    var be = inv.player.level().getBlockEntity(pos);
    var saw =
        be instanceof ElectricSawmillBlockEntity s && !inv.player.level().isClientSide() ? s : null;
    bound = saw;
    Container items = saw == null ? new SimpleContainer(8) : saw.inventory();
    data =
        saw == null
            ? new SimpleContainerData(5)
            : new ContainerData() {
              public int get(int i) {
                return switch (i) {
                  case 0 -> saw.energy();
                  case 1 -> saw.progress();
                  case 2 -> saw.activeSlot();
                  case 3 -> saw.working() ? 1 : 0;
                  default -> saw.stateCode();
                };
              }

              public void set(int i, int v) {}

              public int getCount() {
                return 5;
              }
            };
    for (int i = 0; i < 8; i++) {
      final int slot = i;
      addSlot(
          new Slot(
              items,
              i,
              (i < 4 ? Layout.INPUT_X : Layout.OUTPUT_X) + i % 2 * 18,
              Layout.INPUT_Y + i % 4 / 2 * 18) {
                @Override public boolean isActive() { return !showingFaces; }

            public boolean mayPlace(ItemStack stack) {
              if (slot >= 4) return false;
              if (!(inv.player.level() instanceof ServerLevel l)) return true;
              return MechanicalProcesses.find(l, stack) != null;
            }

            public int getMaxStackSize() {
              return 64;
            }
          });
    }
    for (int i = 0; i < 36; i++)
      addSlot(
          carried(
              inv,
              (i + 9) % 36,
              Layout.INVENTORY_X + i % 9 * 18,
              i < 27 ? Layout.INVENTORY_Y + i / 9 * 18 : Layout.HOTBAR_Y));
    addDataSlots(data);
  }

  public int stateCode() {
    return data.get(4);
  }

  public int activeSlot() {
    return data.get(2);
  }

  public int energy() {
    return data.get(0);
  }

  public int progress() {
    return data.get(1);
  }

  public boolean working() {
    return data.get(3) != 0;
  }

  public boolean stillValid(Player p) {
    return canUseMachine(p, bound) && stillValid(access, p, ModBlocks.ELECTRIC_SAWMILL.get());
  }

  public ItemStack quickMoveStack(Player p, int index) {
    if (index < 0 || index >= slots.size() || !stillValid(p) || !slots.get(index).hasItem()) return ItemStack.EMPTY;
    if (showingFaces) return moveWithinInventory(p, index);
    var slot = slots.get(index);
    var stack = slot.getItem();
    var copy = stack.copy();
    if (index < 8) {
      if (!moveItemStackTo(stack, 8, slots.size(), true)) return ItemStack.EMPTY;
    } else {
      if (!getSlot(0).mayPlace(stack) || !moveItemStackTo(stack, 0, 4, false))
        return ItemStack.EMPTY;
    }
    if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
    else slot.setChanged();
    slot.onTake(p, stack);
    if (index < 4)
      access.execute(
          (level, pos) -> {
            if (level.getBlockEntity(pos) instanceof ElectricSawmillBlockEntity saw)
              saw.invalidateActive(index);
          });
    return copy;
  }
}
