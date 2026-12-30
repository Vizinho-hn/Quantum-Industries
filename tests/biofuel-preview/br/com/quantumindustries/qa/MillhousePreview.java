package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.PrimitiveWaterWheelBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.MechanicalNetwork;
import br.com.quantumindustries.production.FreightLiftBlockEntity;
import br.com.quantumindustries.production.MillworkBlockEntity;
import br.com.quantumindustries.production.WorkshopFeederBlockEntity;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** A single falling water stream drives all four loads. Only the hopper is seeded. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class MillhousePreview extends FactoryScene<MillhousePreview.View> {
    enum View { WATER, MILL, RISE, SCALE, PRESS, STOCK, HOUSE, SHAFT, TOWER, TOP }
    private static final MillhousePreview RUN = "millhouse".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new MillhousePreview() : null;
    private static final BlockPos WHEEL = ORIGIN.west(4), MILL = ORIGIN.north(), PRESS = ORIGIN.south(),
            SCALE = PRESS.above(), BELT = PRESS.east(), STORE = BELT.east(), SOURCE = MILL.above();
    private final StellarCapture video = new StellarCapture();
    private final boolean clips = Boolean.getBoolean("quantumindustries.captureFrames");
    private volatile View recording;
    private volatile int time;
    private volatile boolean captured;
    private int last, count, turns;
    private boolean lifted;
    private FreightLiftBlockEntity lift;
    private MillworkBlockEntity mill, press;
    private WorkshopFeederBlockEntity scale;

    private MillhousePreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) {
        if (RUN == null || !RUN.clips) return;
        var view = RUN.recording;
        int tick = RUN.time;
        var game = Minecraft.getInstance();
        if (view == null || tick < 5 || tick == RUN.last || game.level == null || !game.options.hideGui) return;
        RUN.last = tick;
        RUN.video.grab(game, view.name().toLowerCase(Locale.ROOT), tick);
    }

    private static void gearbox(ServerLevel level, int x, int z) {
        level.setBlockAndUpdate(ORIGIN.offset(x, 0, z), ModBlocks.COMPACT_GEARBOX.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
    }
    private static void shaft(ServerLevel level, int x, int z, Direction.Axis axis) {
        level.setBlockAndUpdate(ORIGIN.offset(x, 0, z), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, axis));
    }
    private static Container bin(ServerLevel level, BlockPos pos) { return (Container) level.getBlockEntity(pos); }

    private void build(ServerLevel level) {
        // Viewed from above, the shaft run forms an open comb. No closed transmission loop.
        for (int z : new int[]{-2, 0, 1}) {
            gearbox(level, -2, z);
            shaft(level, -1, z, Direction.Axis.X);
        }
        shaft(level, -2, -1, Direction.Axis.Z);
        shaft(level, -3, 0, Direction.Axis.X);
        gearbox(level, 0, -2);
        gearbox(level, 1, 0);
        place(level, MILL, ModBlocks.STONE_MILL.get());
        place(level, SOURCE, Blocks.HOPPER);
        place(level, ORIGIN, ModBlocks.FREIGHT_LIFT.get());
        place(level, ORIGIN.above(), ModBlocks.LIFT_GUIDE.get());
        place(level, SCALE, ModBlocks.BATCH_SCALE.get());
        level.setBlockAndUpdate(PRESS, ModBlocks.SCREW_PRESS.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        level.setBlockAndUpdate(BELT, ModBlocks.MECHANICAL_CONVEYOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        place(level, STORE, Blocks.BARREL);
        lift = (FreightLiftBlockEntity) level.getBlockEntity(ORIGIN);
        mill = (MillworkBlockEntity) level.getBlockEntity(MILL);
        press = (MillworkBlockEntity) level.getBlockEntity(PRESS);
        scale = (WorkshopFeederBlockEntity) level.getBlockEntity(SCALE);
        level.setBlockAndUpdate(WHEEL, ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        BlockPos fall = WHEEL.north();
        for (int h = 0; h < 3; h++) {
            place(level, fall.above(h).west(), Blocks.STONE_BRICKS);
            place(level, fall.above(h).north(), Blocks.STONE_BRICKS);
            place(level, fall.above(h).east(), Blocks.GLASS);
            if (h > 0) place(level, WHEEL.above(h), h == 1 ? Blocks.GLASS : Blocks.SPRUCE_PLANKS);
        }
        place(level, fall.above(2), Blocks.WATER);
        for (int i = 0; i <= 1; i++)
            level.setBlockAndUpdate(fall.above(i), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
        MechanicalNetwork.invalidate(level);
        bin(level, SOURCE).setItem(0, new ItemStack(Items.PUMPKIN_SEEDS, 6));
    }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        captured = false;
        recording = null;
        time = 0;
        switch (view) {
            case WATER -> {
                build(level);
                camera(player, WHEEL, 2.3, 127, 18, .88);
            }
            case MILL -> camera(player, MILL, 2.1, 34, 24, .82);
            case RISE -> camera(player, ORIGIN, 1.68, 71, 21, 1.26);
            case SCALE -> camera(player, SCALE, 1.83, 144, 28, .38);
            case PRESS -> camera(player, PRESS, 1.93, 126, 17, .8);
            case STOCK -> camera(player, BELT, 1.97, 156, 29, .69);
            case HOUSE -> camera(player, ORIGIN.west(), 4.9, 146, 26, .87);
            case SHAFT -> camera(player, ORIGIN.west(), 4.75, -35, 37, .69);
            case TOWER -> {
                check(count == 2 && mill.product().isEmpty() && press.product().isEmpty() && lift.cargo().isEmpty()
                        && !scale.occupied() && turns > 0, "line did not drain");
                for (int h = 2; h <= 4; h++) place(level, ORIGIN.above(h), ModBlocks.LIFT_GUIDE.get());
                place(level, ORIGIN.above(4).south(), Blocks.BARREL);
                check(lift.supply(new ItemStack(Items.COPPER_INGOT, 4)) && lift.rise() == 4, "raise lift");
                camera(player, ORIGIN, 4.38, 67, 10, 2.45);
            }
            case TOP -> camera(player, ORIGIN.above(4), 2.28, 64, 27, .54);
        }
        if (clips && view != View.TOP) recording = view;
    }

    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        time = age;
        var wheel = (PrimitiveWaterWheelBlockEntity) level.getBlockEntity(WHEEL);
        var belt = (MechanicalConveyorBlockEntity) level.getBlockEntity(BELT);
        var grease = bin(level, STORE).getItem(0);
        if (!grease.isEmpty()) {
            check(grease.is(ModItems.PLANT_GREASE.get()) && grease.getCount() <= 2, "unexpected stock");
            count = grease.getCount();
        }
        if (!lifted && lift.height() > .5) { turns++; lifted = true; }
        if (lift.height() == 0) lifted = false;
        if (age % 90 == 30) System.out.println("MILLHOUSE " + view + " age=" + age + " water=" + wheel.rpm()
                + " hopper=" + bin(level, SOURCE).getItem(0) + " mill=" + mill.input() + "/" + mill.product()
                + " tray=" + lift.height() + "/" + lift.trip() + " scale=" + scale.stock() + " press="
                + press.input() + "/" + press.product() + " belt=" + belt.rpm() + " stock=" + count);
        if (captured) return;
        check(age < 1250, "stalled in " + view);
        captured = switch (view) {
            case WATER -> age >= 67 && wheel.rpm() != 0 && !mill.input().isEmpty();
            case MILL -> age >= 24 && lift.trip() == FreightLiftBlockEntity.Trip.ASCEND;
            case RISE -> age >= 32 && (lift.height() > .55 || scale.occupied());
            case SCALE -> age >= 62 && scale.stock().getCount() >= 2;
            case PRESS -> age >= 66 && (press.statusProgress() > .14 || count > 0);
            case STOCK -> age >= 30 && !belt.packet().isEmpty();
            case HOUSE -> age >= 95 && count == 2 && lift.trip() == FreightLiftBlockEntity.Trip.IDLE;
            case SHAFT -> age > 30;
            case TOWER -> age >= 20 && lift.height() > 3.35;
            case TOP -> {
                var ingot = bin(level, ORIGIN.above(4).south()).getItem(0);
                yield age > 25 && ingot.is(Items.COPPER_INGOT) && ingot.getCount() == 4 && (!clips || video.finished());
            }
        };
    }

    @Override protected int duration(View view) { return captured ? 4 : 2000; }
    @Override protected int timeoutTicks() { return 1800; }
    @Override protected String result() { return "Waterwheel alone powered the mill, lift, press and belt. Six seeds yielded "
            + count + " plant grease. A four-storey lift delivered four ingots."; }
}
