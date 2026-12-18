package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.StationScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.StationMenu;
import br.com.quantumindustries.relay.ArrivalArchive;
import br.com.quantumindustries.relay.OrbitalPlanItem;
import br.com.quantumindustries.relay.ReturnStation;
import br.com.quantumindustries.relay.ReturnStation.Phase;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;
import static br.com.quantumindustries.relay.ReturnStation.Command.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class RelayPreview extends FactoryScene<RelayPreview.View> {
    enum View { ROOFTOP, RECEIVER, TUNE, SEND, REELS, WAVES, MESSAGE, REPLY, RESPONSE, RECEIPT, PRINT, PLAN }
    private static final RelayPreview RUN = "relay".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new RelayPreview() : null;
    private BlockPos center = ORIGIN.above(26), a, b;
    private volatile boolean shot;
    private ReturnStation tx, rx;
    private RelayPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View view) { return shot ? 11 : 2000; }
    @Override protected boolean screen(View view) {
        return switch (view) {
            case TUNE, SEND, MESSAGE, REPLY, RECEIPT, PRINT -> true;
            default -> false;
        };
    }
    @Override protected boolean clip(View view) { return view == View.REELS || view == View.WAVES || view == View.RESPONSE; }
    @Override protected String result() { return "Return verified on both posts. Solo GUI, 3,840 FE, one signed plan."; }

    private void roof(ServerLevel level) {
        for (int x = -7; x <= 7; x++) for (int z = -9; z <= 9; z++) {
            int i = Math.abs(x), j = Math.abs(z);
            BlockPos p = center.offset(x, -1, z);
            boolean podium = i <= 1 && j > 2 && j < 6;
            place(level, p, podium ? Blocks.POLISHED_BLACKSTONE : i == 2 || j == 6 ?
                    Blocks.WAXED_WEATHERED_CUT_COPPER : i <= 1 || j == 0 ? Blocks.POLISHED_ANDESITE : Blocks.DEEPSLATE_TILES);
            if (i == 7 || j == 9) {
                boolean pillar = i == 7 && j % 5 == 0 || j == 9 && i % 5 == 0;
                place(level, p.above(), pillar ? Blocks.STONE_BRICKS : Blocks.STONE_BRICK_WALL);
                if (pillar) place(level, p.above(2), Blocks.LANTERN);
            }
        }
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 12600");
    }
    private ReturnStation mast(ServerLevel level, ServerPlayer player, BlockPos pos, Direction look) {
        level.setBlockAndUpdate(pos, ModBlocks.RETURN_STATION.get().defaultBlockState().setValue(HORIZONTAL_FACING, look));
        level.setBlockAndUpdate(pos.above(), ModBlocks.RETURN_ANTENNA.get().defaultBlockState().setValue(HORIZONTAL_FACING, look));
        var base = (ReturnStation) level.getBlockEntity(pos);
        check(base.bind(player) && base.control(player, MODE), "radio permissions");
        return base;
    }
    private void stand(ServerPlayer player, BlockPos p) {
        player.setGameMode(GameType.SURVIVAL);
        player.connection.teleport(p.getX() + .5, p.getY(), p.getZ() + (p == b ? -2.5 : 3.5), p == b ? 0 : 180, 12);
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (view) {
            case ROOFTOP -> {
                br.com.quantumindustries.engineering.TechnologyCatalog.validate();
                var site = ArrivalArchive.get(level).impact();
                if (site != null) center = site.above(9).south(3);
                a = center.north(4);
                b = center.south(4);
                roof(level);
                stand(player, a);
                tx = mast(level, player, a, Direction.SOUTH);
                rx = mast(level, player, b, Direction.NORTH);
                check(rx.control(player, MODE), "receiver mode");
                var data = ArrivalArchive.get(level);
                if (data.impact() == null) data.locate(level, a.east(2));
                check(data.near(level, a), "origin in fixture " + data.impact());
                player.getInventory().add(new ItemStack(Items.PAPER));
                close(player);
                camera(player, center, 7.2, 110, 24, 1);
            }
            case RECEIVER -> camera(player, a, 2.98, 149, 14, 1);
            case TUNE, RECEIPT -> stand(player, a);
            case REELS -> {
                close(player);
                camera(player, a, 2.19, 164, 10, 1);
            }
            case WAVES -> camera(player, center, 6.2, 104, 11, .87);
            case MESSAGE -> {
                check(rx.phase() == Phase.READ, "record missing");
                stand(player, b);
            }
            case RESPONSE -> {
                close(player);
                camera(player, center, 6.1, 72, 23, .82);
            }
            case PLAN -> {
                check(player.getInventory().getNonEquipmentItems().stream().anyMatch(s -> OrbitalPlanItem.valid(level, s)), "plan");
                check(tx.energy() == 1280 && rx.energy() == 1280, "energy");
                close(player);
                camera(player, b, 3.2, 32, 17, 1);
            }
            default -> {}
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        if (view == View.ROOFTOP || view == View.RECEIVER) {
            tx.receiveEnergy(3200 - tx.energy());
            rx.receiveEnergy(3200 - rx.energy());
        }
        if (age == 6 && (view == View.TUNE || view == View.MESSAGE || view == View.RECEIPT))
            click(player, view == View.MESSAGE ? b : a);
        shot = switch (view) {
            case ROOFTOP -> age >= 45;
            case SEND -> tx.phase() == Phase.OUT && tx.elapsed() >= 14;
            case REELS -> tx.elapsed() >= 63;
            case WAVES -> tx.phase() == Phase.READ && age >= 53;
            case REPLY -> rx.phase() == Phase.BACK && rx.elapsed() >= 14;
            case RESPONSE -> tx.phase() == Phase.DONE && age >= 100;
            default -> age >= 33;
        };
        check(age < 200, "stalled " + tx.signal() + " " + tx.phase());
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (!(game.screen instanceof StationScreen) || !(game.player.containerMenu instanceof StationMenu)) return false;
        switch (view) {
            case SEND -> BiofuelPanelPreview.press(game, "relay.transmit");
            case REPLY -> BiofuelPanelPreview.press(game, "relay.reply");
            case PRINT -> BiofuelPanelPreview.press(game, "relay.print");
            default -> {}
        }
        return true;
    }
}
