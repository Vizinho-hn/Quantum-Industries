package br.com.quantumindustries.orders;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.BlockHitResult;

/** Full inventories are the worst case for parallel returns. These run with real containers and no other mods. */
public final class LineStockChecks {
    private LineStockChecks() {}

    public static void verify(ServerLevel level, ServerPlayer owner, QuantumComputer desk, BiConsumer<Boolean, String> check) {
        var base = desk.getBlockPos().above(30);
        for (int x = 1; x <= 3; x++) level.setBlockAndUpdate(base.east(x), ModBlocks.DATA_BUS.get().defaultBlockState());
        var first = barrel(level, base.east().above(), "QI");
        var second = barrel(level, base.east(2).above(), "qi");
        var ignored = barrel(level, base.east(3).above(), null);
        var side = barrel(level, base.east(3).south(), "QI");
        var line = WorkshopNetwork.wired(level, base);
        check.accept(line.supply().size() == 3 && !line.supply().contains(side.getBlockPos()), "top of cable only");
        for (var barrel : List.of(first, second))
            for (int slot = 0; slot < barrel.getContainerSize(); slot++)
                barrel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        first.setItem(0, new ItemStack(Items.EMERALD, 62));
        second.setItem(0, new ItemStack(Items.EMERALD, 63));

        var marked = new ItemStack(Items.EMERALD, 1);
        marked.set(DataComponents.CUSTOM_NAME, Component.literal("separate"));
        check.accept(LineStock.overflow(level, owner, line, marked) == null, "incompatible components");
        check.accept(LineStock.overflow(level, null, line, new ItemStack(Items.EMERALD)) == null, "no owner");
        check.accept(LineStock.overflow(level, owner, line, new ItemStack(Items.EMERALD, 4)) == null, "partial return refused");
        var deposit = LineStock.overflow(level, owner, line, new ItemStack(Items.EMERALD, 3));
        check.accept(deposit != null && first.getItem(0).getCount() == 62 && second.getItem(0).getCount() == 63,
                "planning must not insert");
        deposit.run();
        check.accept(first.getItem(0).getCount() == 64 && second.getItem(0).getCount() == 64, "return split across barrels");
        check.accept(ignored.isEmpty() && side.isEmpty(), "unlinked storage not used");

        ignored.setItem(0, new ItemStack(Items.EMERALD));
        side.setItem(0, marked.copy());
        var stock = new LineStock(level, owner, desk, line);
        var batch = List.of(new ItemStack(Items.EMERALD, 64), new ItemStack(Items.EMERALD, 64));
        check.accept(!stock.submit(List.of(batch.getFirst(), batch.getLast(), new ItemStack(Items.EMERALD)),
                LineStockChecks::unexpected), "one item short");
        check.accept(!stock.submit(List.of(marked), LineStockChecks::unexpected), "named item on side");
        check.accept(!stock.submit(batch, () -> false) && first.getItem(0).getCount() == 64
                && second.getItem(0).getCount() == 64, "machine refused without charging");
        check.accept(stock.submit(batch, () -> true) && first.getItem(0).isEmpty() && second.getItem(0).isEmpty(),
                "commit once");
        check.accept(!stock.submit(batch, LineStockChecks::unexpected), "same stock cannot be spent twice");
        check.accept(ignored.getItem(0).getCount() == 1 && ItemStack.matches(side.getItem(0), marked), "other barrels preserved");

        for (var barrel : List.of(first, second, ignored, side)) {
            barrel.clearContent();
            level.removeBlock(barrel.getBlockPos(), false);
        }
        for (int x = 1; x <= 3; x++) level.removeBlock(base.east(x), false);
    }
    public static void verifyCatalog(ServerLevel level, BiConsumer<Boolean, String> check) {
        var flags = new LinkedHashMap<net.minecraft.world.item.Item, Integer>();
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (item != Items.AIR) flags.put(item, 1 + flags.size() % 15);
        }
        var expected = new CatalogReport(7, flags, Map.of(Items.OAK_LOG, 64, Items.ENDER_PEARL, 1));
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            CatalogReport.CODEC.encode(buf, expected);
            check.accept(expected.equals(CatalogReport.CODEC.decode(buf)) && !buf.isReadable(), "terminal flags and reserves");
            buf.clear();
            buf.writeVarInt(7);
            buf.writeVarInt(CatalogReport.LIMIT + 1);
            try {
                CatalogReport.CODEC.decode(buf);
                throw new AssertionError("oversize catalog accepted");
            } catch (IllegalArgumentException expectedFailure) {
                check.accept(!buf.isReadable(), "bounded catalog");
            }
        } finally {
            buf.release();
        }
    }
    public static void radio(ServerLevel level, ServerPlayer owner, ServerPlayer visitor, QuantumComputer desk,
                             boolean resumed, BiConsumer<Boolean, String> check) {
        var pos = desk.getBlockPos().above(16);
        var edge = desk.getBlockPos().above(64);
        if (!resumed) {
            placeSupply(level, owner, pos);
            var near = level.getBlockEntity(pos);
            check.accept(MachineReceiver.reachable(near, owner, 256)
                    && !MachineReceiver.reachable(near, owner, 257), "placing owner proximity");
            check.accept(!MachineReceiver.reachable(near, visitor, 1), "neighbor cannot dial another player's storage");
            var spare = new ItemStack(ModItems.WIRELESS_RECEIVER.get());
            interact(level, visitor, pos, spare);
            check.accept(spare.getCount() == 1 && !MachineReceiver.reachable(near, visitor, 1), "foreign pairing refused");
            var far = barrel(level, edge, "QI");
            check.accept(!MachineReceiver.reachable(far, owner, 1), "legacy device on a shared server");
            var pair = new ItemStack(ModItems.WIRELESS_RECEIVER.get(), 2);
            interact(level, owner, edge, pair);
            interact(level, owner, edge, pair);
            check.accept(pair.getCount() == 1, "only one receiver installed");
            far.setItem(0, new ItemStack(Items.SLIME_BALL, 9));
        }
        var device = (BarrelBlockEntity) level.getBlockEntity(edge);
        check.accept(MachineReceiver.reachable(level.getBlockEntity(pos), owner, 256), "placement retained");
        check.accept(device != null && MachineReceiver.reachable(device, owner, 4096)
                && !MachineReceiver.reachable(device, owner, 4097), "receiver boundary and persistence");
        check.accept(!MachineReceiver.reachable(device, visitor, 1)
                && device.countItem(Items.SLIME_BALL) == 9, "stored contents and binding");
    }
    private static void placeSupply(ServerLevel level, ServerPlayer owner, BlockPos pos) {
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var named = new ItemStack(Blocks.BARREL);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("QI"));
        interact(level, owner, pos.below(), named);
    }
    private static void interact(ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack held) {
        var before = player.position();
        var previous = player.getMainHandItem();
        player.setPos(pos.east(2).getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        try {
            player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND,
                    new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false));
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setPos(before);
        }
    }

    private static boolean unexpected() { throw new AssertionError("attempt to start with missing items"); }
    private static BarrelBlockEntity barrel(ServerLevel level, BlockPos pos, String name) {
        level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        var barrel = (BarrelBlockEntity)level.getBlockEntity(pos);
        if (name != null) {
            var named = new ItemStack(Blocks.BARREL);
            named.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            barrel.applyComponentsFromItemStack(named);
        }
        return barrel;
    }
}
