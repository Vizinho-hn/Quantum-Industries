package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.MechanicalShaftBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.production.LineSetting;
import br.com.quantumindustries.production.WorkshopFeederBlockEntity;
import com.mojang.authlib.GameProfile;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** A working workshop in the disposable client. No renderer or inventory overrides. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class WorkshopPreview extends FactoryScene<WorkshopPreview.View> {
    enum View { TABLE, SCALE, SPLIT, LOAD, PRESS, LINE, BACK, TONGS, GAUGE }
    private static final WorkshopPreview RUN = "workshop".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new WorkshopPreview() : null;
    private static final BlockPos TABLE = ORIGIN.above(), SCALE = TABLE.south(), PRESS = SCALE.below(),
            LOAD = TABLE.west(), FEED = LOAD.west(), OUT = PRESS.south(), STORE = OUT.south();
    private final boolean clips = Boolean.getBoolean("quantumindustries.captureFrames");
    private final StellarCapture recorder = new StellarCapture();
    private volatile View recording;
    private volatile int time;
    private int last, units;
    private FakePlayer user;
    private boolean finished;
    private WorkshopPreview() { super(View.values()); }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer))
            RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) {
        if (RUN == null || !RUN.clips) return;
        var view = RUN.recording;
        int tick = RUN.time;
        var game = Minecraft.getInstance();
        if (view == null || tick < 5 || tick == RUN.last || game.level == null || !game.options.hideGui) return;
        RUN.last = tick;
        RUN.recorder.grab(game, view.name().toLowerCase(Locale.ROOT), tick);
    }

    private static WorkshopFeederBlockEntity feeder(ServerLevel level, BlockPos pos) {
        return (WorkshopFeederBlockEntity) level.getBlockEntity(pos);
    }
    private static Container bin(ServerLevel level, BlockPos pos) { return (Container) level.getBlockEntity(pos); }
    private void axle(ServerLevel level, BlockPos pos, Direction.Axis axis) {
        level.setBlockAndUpdate(pos, ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, axis));
        var shaft = (MechanicalShaftBlockEntity) level.getBlockEntity(pos);
        check(shaft.installCrank(user, new ItemStack(ModItems.HAND_CRANK.get())), "crank at " + pos);
    }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        recording = null;
        time = 0;
        switch (view) {
            case TABLE -> {
                place(level, ORIGIN, ModBlocks.SORTING_TURNTABLE.get());
                var table = feeder(level, ORIGIN);
                check(table.configure(LineSetting.STRAIGHT_SPLIT.marked(new ItemStack(Items.SUGAR_CANE))), "mark");
                camera(player, ORIGIN, 1.48, 138, 27, .46);
            }
            case SCALE -> {
                place(level, ORIGIN, ModBlocks.BATCH_SCALE.get());
                var scale = feeder(level, ORIGIN);
                check(scale.insert(new ItemStack(Items.SUGAR_CANE, 2), 2), "weigh two");
                camera(player, ORIGIN, 1.56, 153, 23);
            }
            case SPLIT -> {
                feeder(level, ORIGIN).recover();
                level.removeBlock(ORIGIN, false);
                user = new FakePlayer(level, new GameProfile(UUID.nameUUIDFromBytes(new byte[]{2, 7}), "WorkshopQA"));
                user.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                user.setPos(ORIGIN.getCenter().add(1, 0, 1));
                for (var at : new BlockPos[]{FEED, LOAD, TABLE.east()}) place(level, at.below(), Blocks.STRIPPED_SPRUCE_LOG);
                place(level, FEED, Blocks.BARREL);
                place(level, TABLE.east(), Blocks.BARREL);
                level.setBlockAndUpdate(LOAD, ModBlocks.MECHANICAL_CONVEYOR.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
                level.setBlockAndUpdate(TABLE, ModBlocks.SORTING_TURNTABLE.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
                check(feeder(level, TABLE).configure(LineSetting.STRAIGHT_SPLIT.marked(new ItemStack(Items.SUGAR_CANE))), "cane rule");
                place(level, PRESS, ModBlocks.SCREW_PRESS.get());
                place(level, SCALE, ModBlocks.BATCH_SCALE.get());
                place(level, OUT, ModBlocks.MECHANICAL_CONVEYOR.get());
                place(level, STORE, Blocks.BARREL);
                axle(level, LOAD.north(), Direction.Axis.Z);
                axle(level, ORIGIN, Direction.Axis.Z);
                axle(level, OUT.west(), Direction.Axis.X);
                for (int i = 0; i < 24; i++)
                    bin(level, FEED).setItem(i, new ItemStack(i % 3 == 1 ? Items.COPPER_INGOT : Items.SUGAR_CANE, i % 3 == 2 ? 2 : 1));
                camera(player, TABLE, 1.9, 49, 38, .64);
            }
            case LOAD -> camera(player, SCALE, 1.79, 155, 32, .53);
            case PRESS -> camera(player, PRESS, 2.18, 133, 17, .92);
            case LINE -> camera(player, ORIGIN.south(), 3.75, 131, 25, .95);
            case BACK -> camera(player, ORIGIN.south(), 3.9, -41, 26, .9);
            case TONGS -> {
                units = bin(level, STORE).getItem(0).getCount();
                check(units > 0 && bin(level, STORE).getItem(0).is(Items.PAPER), "no paper");
                check(bin(level, TABLE.east()).getItem(0).is(Items.COPPER_INGOT), "copper reached wrong outlet");
                player.setGameMode(GameType.CREATIVE);
                player.connection.teleport(10.8, 148, 12.2, 142, 12);
                int slot = 0;
                for (var item : new net.minecraft.world.level.ItemLike[]{ModItems.WORKSHOP_TONGS, ModItems.SETTING_GAUGE,
                        ModItems.SORTING_TURNTABLE, ModItems.BATCH_SCALE, ModItems.MECHANICAL_CONVEYOR,
                        ModItems.SCREW_PRESS, Items.COPPER_INGOT, Items.SUGAR_CANE, Items.PAPER})
                    player.getInventory().setItem(slot++, new ItemStack(item));
            }
            case GAUGE -> player.getInventory().setSelectedSlot(1);
        }
        if (clips && !screen(view)) recording = view;
    }

    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        time = age;
        if (view.ordinal() >= View.SPLIT.ordinal() && age % 12 == 0) {
            for (var pos : new BlockPos[]{LOAD.north(), ORIGIN, OUT.west()})
                ((MechanicalShaftBlockEntity) level.getBlockEntity(pos)).turn(user);
        }
        if (view == View.TONGS && !finished) finished = !clips || recorder.finished();
    }

    @Override protected int duration(View view) {
        return switch (view) {
            case TABLE -> 45;
            case SCALE -> 29;
            case SPLIT -> clips ? 180 : 104;
            case LOAD, PRESS, LINE -> clips ? 132 : 85;
            case BACK -> clips ? 65 : 25;
            case TONGS -> finished ? 28 : 600;
            case GAUGE -> 30;
        };
    }
    @Override protected boolean screen(View view) { return view == View.TONGS || view == View.GAUGE; }
    @Override protected String result() { return "Workshop sorted copper and sent " + units + " sheets of paper to storage."; }
}
