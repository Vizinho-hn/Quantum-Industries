package br.com.quantumindustries.qa;

import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.CabinetModule;
import br.com.quantumindustries.orders.Commission;
import br.com.quantumindustries.orders.QuantumComputer;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

final class EndgameExpansionChecks {
    private static final BlockHitResult CABINET_TOP = new BlockHitResult(Vec3.ZERO, Direction.UP, BlockPos.ZERO, false);

    private EndgameExpansionChecks() {}

    static void verifyLegacyQuantumValues(BiConsumer<Boolean, String> check) {
        check.accept(Commission.WIDTH == 16 && Commission.SPEED == 16 && Commission.GROUP_LOAD == 3,
                "base Quantum limits remain 16x with group load 3");
        var legacy = new Commission(BlockPos.ZERO, java.util.UUID.randomUUID(), 16);
        check.accept(legacy.speed() == Commission.SPEED && legacy.ticks(160) == 10 && legacy.batches() == 16,
                "legacy commission keeps base speed and width");
        check.accept(Commission.groupLoad(Commission.OVERCLOCK_WIDTH) == 9, "overclock cooling load is 9");
        check.accept(QuantumComputer.MAX_ORDER == 1024 && QuantumComputer.QUEUE == 512,
                "large rack order and queue limits are available in save format");
    }

    static ItemStack diskSample() {
        var disk = new ItemStack(CabinetModule.FACTORY.item());
        var data = new CompoundTag();
        data.putString("sample", "preserve-components");
        disk.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return disk;
    }

    static void exerciseCartridges(Cabinet cabinet, FakePlayer user, BiConsumer<Boolean, String> check) {
        for (var module : CabinetModule.values()) {
            ItemStack sample = module == CabinetModule.FACTORY ? diskSample() : new ItemStack(module.item());
            user.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sample.copy());
            cabinet.installModule(user, user.getMainHandItem());
            check.accept(ItemStack.isSameItemSameComponents(cabinet.module(module), sample), module + " installs full stack data");
            user.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
            check.accept(!cabinet.removeModule(user, CABINET_TOP), module + " removal requires empty main hand");
            user.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            check.accept(cabinet.removeModule(user, CABINET_TOP), module + " removes from cabinet top");
            check.accept(cabinet.module(module).isEmpty(), module + " slot clears on removal");
        }
        var disk = diskSample();
        user.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, disk.copy());
        cabinet.installModule(user, user.getMainHandItem());
    }

    static void checkSavedDisk(Cabinet cabinet, BiConsumer<Boolean, String> check) {
        check.accept(ItemStack.isSameItemSameComponents(cabinet.module(CabinetModule.FACTORY), diskSample()),
                "factory disk custom data survives cabinet save reload");
    }
}
