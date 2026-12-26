package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactorySurvey;
import br.com.quantumindustries.orders.WorkshopNetwork;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import static br.com.quantumindustries.qa.ChamberRig.ORIGIN;
import static br.com.quantumindustries.qa.FactoryScene.place;

/** Uses the server interaction path on a disposable world. Vertical offsets keep every probe in one loaded chunk. */
final class ReceiverChecks {
    private static final BlockPos NEAR = ORIGIN.above(16), FAR = ORIGIN.above(17), EDGE = ORIGIN.above(64),
            OUT = ORIGIN.above(65), PLAIN = ORIGIN.above(12), BOTH = ChamberRig.REAR.above();
    private static final List<BlockPos> PROBES = List.of(NEAR, FAR, EDGE, OUT, PLAIN, BOTH);
    private static void require(boolean ok, String why) {
        if (!ok) throw new AssertionError("Wi-Fi " + why);
    }

    static void use(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
    }
    static void fit(ServerPlayer player, BlockPos pos) {
        var chip = new ItemStack(ModItems.WIRELESS_RECEIVER.get(), 2);
        use(player, pos, chip);
        require(chip.getCount() == 1, "installation at " + pos + " count=" + chip.getCount());
        use(player, pos, chip);
        require(chip.getCount() == 1, "duplicate payment");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
    static void module(ChamberRig rig, ServerPlayer player) {
        var stack = new ItemStack(ModItems.WIRELESS_MODULE.get());
        use(player, rig.rack().getBlockPos(), stack);
        require(stack.isEmpty() && rig.desk().wireless(), "module left=" + stack.getCount()
                + " fitted=" + rig.rack().wireless() + " ready=" + rig.rack().ready() + " fe=" + rig.desk().energy());
    }
    private static void barrel(ServerLevel level, BlockPos pos) {
        place(level, pos, Blocks.BARREL);
        if (pos.equals(PLAIN)) return;
        var named = new ItemStack(Blocks.BARREL);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("QI"));
        ((BarrelBlockEntity)level.getBlockEntity(pos)).applyComponentsFromItemStack(named);
    }
    static void test(ChamberRig rig, ServerLevel level, ServerPlayer player) {
        for (var pos : PROBES) barrel(level, pos);
        var receiver = ModItems.WIRELESS_RECEIVER.get();
        var unused = new ItemStack(receiver);
        use(player, PLAIN, unused);
        require(unused.getCount() == 1, "ordinary barrel accepted a receiver");
        fit(player, EDGE);
        fit(player, OUT);
        var before = WorkshopNetwork.scan(level, ORIGIN);
        require(!before.reaches(NEAR) && !before.reaches(EDGE), "unpowered detection");
        var data = level.getBlockEntity(EDGE).saveWithoutMetadata(level.registryAccess());
        place(level, EDGE, Blocks.AIR);
        barrel(level, EDGE);
        level.getBlockEntity(EDGE).loadWithComponents(TagValueInput.create(
                ProblemReporter.DISCARDING, level.registryAccess(), data));
        place(level, ChamberRig.REAR, ModBlocks.DATA_BUS.get());
        module(rig, player);
        var bus = WorkshopNetwork.scan(level, ORIGIN);
        require(bus.reaches(NEAR) && !bus.reaches(FAR), "16/17 boundary");
        require(bus.reaches(EDGE) && !bus.reaches(OUT), "64/65 boundary or save data");
        require(!bus.reaches(PLAIN), "unmarked barrel discovered");
        var links = FactorySurvey.read(1, player, rig.desk()).links().stream()
                .filter(link -> link.pos().equals(BOTH)).toList();
        require(links.size() == 1 && links.getFirst().kind() == FactoryReport.Kind.SUPPLY
                && links.getFirst().parent().equals(ChamberRig.REAR), "wired route must win exactly once");
        place(level, ChamberRig.REAR, Blocks.AIR);
        require(WorkshopNetwork.scan(level, ORIGIN).reaches(BOTH), "radio fallback");
        var other = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        other.setShiftKeyDown(true);
        use(other, EDGE, ItemStack.EMPTY);
        other.setShiftKeyDown(false);
        other.closeContainer();
        require(WorkshopNetwork.scan(level, ORIGIN).reaches(EDGE), "foreign removal");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        int count = player.getInventory().countItem(receiver);
        player.setShiftKeyDown(true);
        use(player, EDGE, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        require(!WorkshopNetwork.scan(level, ORIGIN).reaches(EDGE)
                && player.getInventory().countItem(receiver) == count + 1, "removal/refund");
        fit(player, EDGE);
        require(WorkshopNetwork.scan(level, ORIGIN).reaches(EDGE), "reconnection");
        require(level.destroyBlock(EDGE, true, player), "harvest");
        int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(EDGE).inflate(1))
                .stream().map(ItemEntity::getItem).filter(s -> s.is(receiver)).mapToInt(ItemStack::getCount).sum();
        require(drops == 1, "harvest refund=" + drops);
        barrel(level, EDGE);
        require(!WorkshopNetwork.scan(level, ORIGIN).reaches(EDGE), "replacement inherited receiver");
        for (var pos : PROBES) place(level, pos, Blocks.AIR);
        System.out.println("QI_WIFI PASS limits=16,17,64,65 named-only no-module save=1 duplicate=0 foreign=denied "
                + "wired-priority fallback removal refund=1 harvest=1 replacement=clean");
    }
}
