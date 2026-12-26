package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.entity.ManualDynamoBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.client.gui.RotaryConversionScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.MachineBoosts;
import br.com.quantumindustries.production.MillworkBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.ChamberRig.ORIGIN;

/** One motor turns a sawmill and a stone mill. A second one feeds a dynamo, which must never return the FE it cost. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class GovernorPreview extends FactoryScene<GovernorPreview.View> {
    enum View { BUILD, NORMAL, FITTED, TERMINAL, FAST, PANEL, NETWORK, FLOW, LOOP, REMOVED, ITEM }
    private static final GovernorPreview RUN = "governor".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new GovernorPreview() : null;
    private static final BlockPos MOTOR = ORIGIN.offset(-12, -1, 2), SAW = MOTOR.east(2), MILL = MOTOR.east(4);
    private static final BlockPos TEST = MOTOR.south(3), DYNAMO = TEST.east(2), ALTERNATOR = TEST.east(4);
    private static final int SPAN = 200;
    private ChamberRig rig;
    private int slowLogs, slowMeal, fastLogs, fastMeal, logs, meal, clicks;
    private long paid, extra, made, loopPaid;
    private View clientView;

    private GovernorPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int timeoutTicks() { return 1200; }
    @Override protected int duration(View view) { return switch (view) {
        case BUILD -> 170;
        case NORMAL, FAST, LOOP -> 61 + SPAN;
        case REMOVED -> 60;
        default -> 25;
    }; }
    @Override protected boolean screen(View view) {
        return view == View.TERMINAL || view == View.PANEL || view == View.NETWORK || view == View.FLOW || view == View.ITEM;
    }
    @Override protected String result() {
        return "Per " + SPAN + " ticks: 1x " + slowLogs + " logs and " + slowMeal + " meals, 4x " + fastLogs + " logs and "
                + fastMeal + " meals. Loop paid " + loopPaid + " FE and returned " + made + " FE.";
    }

    private static RotaryConversionBlockEntity rotor(ServerLevel level, BlockPos pos) {
        return (RotaryConversionBlockEntity) level.getBlockEntity(pos);
    }
    private static MechanicalSawmillBlockEntity saw(ServerLevel level) { return (MechanicalSawmillBlockEntity) level.getBlockEntity(SAW); }
    private static MillworkBlockEntity mill(ServerLevel level) { return (MillworkBlockEntity) level.getBlockEntity(MILL); }
    private static void put(ServerLevel level, BlockPos pos, Block block, Direction front) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, front);
        if (state.hasProperty(BlockStateProperties.AXIS)) state = state.setValue(BlockStateProperties.AXIS, front.getAxis());
        level.setBlockAndUpdate(pos, state);
    }
    private MachineBoosts.Entry entry(ServerPlayer user, BlockPos pos) {
        return rig.desk().boosts().report(user).stream().filter(e -> e.pos().equals(pos)).findFirst().orElse(null);
    }
    /** Creative users keep the parts they install, so the counts need a survival player. */
    private static void survival(ServerPlayer player, BlockPos site) {
        CabinetPreview.stand(player, site);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
    }
    /** A spectating owner suspends the computer, so the camera hovers in creative mode. */
    private static void film(ServerPlayer player, BlockPos site, double distance, float yaw, float pitch, double height) {
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        SupplyLinePreview.camera(player, site, distance, yaw, pitch, height);
    }
    private static Item motor() { return ModItems.ELECTRIC_MOTOR.get(); }
    private void feed(ServerPlayer user, ServerLevel level) {
        var mill = mill(level);
        var saw = saw(level);
        if (!mill.product().isEmpty()) meal += mill.takeProduct(64).getCount();
        if (mill.input().getCount() < 32) mill.supply(new ItemStack(Items.PUMPKIN_SEEDS, 32));
        logs += saw.extractOutput(64).getCount();
        if (saw.input().getCount() < 8) saw.insertAutomated(new ItemStack(Items.OAK_LOG));
    }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        switch (view) {
            case BUILD -> {
                rig = ChamberRig.install(player, level);
                rig.fill();
                CabinetPreview.stand(player, MOTOR);
                put(level, MOTOR, ModBlocks.ELECTRIC_MOTOR.get(), Direction.NORTH);
                put(level, MOTOR.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get(), Direction.EAST);
                put(level, SAW, ModBlocks.MECHANICAL_SAWMILL.get(), Direction.SOUTH);
                put(level, SAW.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get(), Direction.EAST);
                put(level, MILL, ModBlocks.STONE_MILL.get(), Direction.EAST);
                put(level, TEST, ModBlocks.ELECTRIC_MOTOR.get(), Direction.NORTH);
                put(level, TEST.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get(), Direction.EAST);
                put(level, DYNAMO, ModBlocks.MANUAL_DYNAMO.get(), Direction.SOUTH);
                put(level, ALTERNATOR, ModBlocks.ELECTROMAGNETIC_GENERATOR.get(), Direction.SOUTH);
                check(rotor(level, MOTOR).bind(player) && rotor(level, TEST).bind(player)
                        && rotor(level, ALTERNATOR).bind(player) && saw(level).bindAutomation(player), "owner");
                close(player);
                film(player, MOTOR.east(2), 4.6, 180, 24, .6);
            }
            case NORMAL -> {
                check(rig.desk().workAllowed(), "chamber");
                survival(player, rig.rack().getBlockPos());
                ReceiverChecks.module(rig, player);
                close(player);
                film(player, MOTOR.east(2), 4.6, 180, 24, .6);
                check(entry(player, MOTOR) == null, "plain motor on the network");
            }
            case FITTED -> {
                survival(player, MOTOR);
                var stack = new ItemStack(ModItems.ROTATION_GOVERNOR.get(), 3);
                ReceiverChecks.use(player, SAW, stack);
                ReceiverChecks.use(player, ALTERNATOR, stack);
                check(stack.getCount() == 3 && !level.getBlockState(ALTERNATOR).getValue(IndustrialConversionBlock.GOVERNED), "wrong machine");
                player.closeContainer();
                ReceiverChecks.use(player, MOTOR, stack);
                ReceiverChecks.use(player, MOTOR, stack);
                check(stack.getCount() == 2, "one governor per motor, left " + stack.getCount());
                ReceiverChecks.use(player, TEST, stack);
                check(stack.getCount() == 1 && rotor(level, MOTOR).governed() && rotor(level, TEST).governed(), "fitted");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                close(player);
                film(player, MOTOR, 1.9, 18, 16, .55);
            }
            case TERMINAL -> {
                menu(player);
                check(entry(player, MOTOR) != null && entry(player, TEST) != null, "governed motors not listed");
                check(!rig.desk().boosts().configure(player, MOTOR, motor(), 3), "8x without the Matrioshka");
                check(!rig.desk().boosts().configure(player, MOTOR, motor(), 4), "16x shaft");
                rig.open(player);
            }
            case FAST -> {
                close(player);
                film(player, MOTOR.east(2), 4.6, 180, 24, .6);
            }
            case PANEL -> {
                CabinetPreview.stand(player, MOTOR);
                click(player, MOTOR);
            }
            case NETWORK, FLOW -> { player.closeContainer(); menu(player); rig.open(player); }
            case LOOP -> {
                check(rig.desk().boosts().configure(player, MOTOR, motor(), 0)
                        && rig.desk().boosts().configure(player, TEST, motor(), 2), "switch");
                close(player);
                film(player, TEST.east(), 2.7, 12, 22, .55);
            }
            case REMOVED -> {
                survival(player, TEST);
                player.getInventory().clearContent();
                player.setShiftKeyDown(true);
                ReceiverChecks.use(player, TEST, new ItemStack(ModItems.CONFIGURATION_WRENCH.get()));
                player.setShiftKeyDown(false);
                check(!rotor(level, TEST).governed() && player.getInventory().countItem(ModItems.ROTATION_GOVERNOR.get()) == 1, "removal");
                Block.dropResources(level.getBlockState(MOTOR), level, MOTOR.above(3), null);
                int drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(MOTOR.above(3)).inflate(2), e -> e.getItem().is(ModItems.ROTATION_GOVERNOR.get())).size();
                check(drops == 1, "loot " + drops);
                close(player);
                film(player, TEST, 1.9, 18, 16, .55);
            }
            case ITEM -> {
                survival(player, MOTOR);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(ModItems.ROTATION_GOVERNOR.get()));
                player.getInventory().setItem(1, new ItemStack(ModItems.WIRELESS_RECEIVER.get()));
                player.getInventory().setItem(2, new ItemStack(motor()));
                click(player, MOTOR);
            }
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        rig.battery().receiveEnergy(96);
        var motor = rotor(level, MOTOR);
        var test = rotor(level, TEST);
        motor.receiveEnergy(32);
        test.receiveEnergy(32);
        if (view == View.BUILD) return;
        feed(player, level);
        if (view == View.NORMAL || view == View.FAST) {
            if (age == 60) { logs = meal = 0; paid = extra = 0; }
            if (age > 60 && age <= 60 + SPAN) { paid += motor.lastMotorDebit(); extra += motor.governorDebit(); }
            if (age == 60 + SPAN) {
                double rpm = Math.abs(motor.rpm());
                System.out.printf("GOVERNOR %s rpm=%.1f planks=%d meal=%d motor=%d desk=%d buffer=%d%n",
                        view, rpm, logs, meal, paid, extra, rig.desk().energy());
                if (view == View.NORMAL) {
                    slowLogs = logs; slowMeal = meal;
                    check(rpm > 60 && rpm <= 115 && extra == 0 && logs > 0 && meal > 0, "rated line " + rpm);
                } else {
                    fastLogs = logs; fastMeal = meal;
                    check(rpm > 400 && rpm <= 459 && extra > 0 && logs >= slowLogs * 3 && meal >= slowMeal * 3, "4x line " + rpm);
                }
            }
        }
        if (view == View.LOOP) {
            if (age == 60) { made = loopPaid = 0; }
            if (age > 60 && age <= 60 + SPAN) {
                loopPaid += test.lastMotorDebit() + test.governorDebit();
            }
            // The dynamo works at any speed, unlike the alternator. Keep it empty so a full battery cannot hide a gain.
            int taken = ((ManualDynamoBlockEntity) level.getBlockEntity(DYNAMO)).extractEnergy(1000);
            if (age > 60 && age <= 60 + SPAN) made += taken;
            if (age == 60 + SPAN) {
                System.out.printf("GOVERNOR loop rpm=%.1f paid=%d made=%d idle=%.1f%n", test.rpm(), loopPaid, made, motor.rpm());
                check(made > 0 && made < loopPaid, "free energy " + made + "/" + loopPaid);
                check(Math.abs(motor.rpm()) <= 115 && motor.gear() == 1, "1x did not slow the line");
            }
        }
        if (view == View.REMOVED && age == 50) check(Math.abs(test.rpm()) <= 115 && test.gear() == 1, "still fast " + test.rpm());
    }

    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (view == View.PANEL || view == View.ITEM) return game.screen instanceof RotaryConversionScreen;
        if (clientView != view) { clientView = view; clicks = 0; }
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu menu)
                || menu.catalog() == null || menu.link() == null || menu.report() == null) return false;
        TerminalHand.park(game);
        if (clicks == 0) { BiofuelPanelPreview.press(game, "cpu.network"); clicks++; return false; }
        if (view == View.FLOW) return true;
        if (menu.upgrades().size() != 2) return false;
        if (clicks == 1) { TerminalHand.find(game, motor()); clicks++; return false; }
        if (clicks == 2) {
            // Both rows carry the same machine. The coordinates decide which one drives the workshop.
            var rows = menu.upgrades();
            TerminalHand.device(game, rows.get(0).pos().equals(MOTOR) ? 0 : 1);
            clicks++;
            return false;
        }
        if (view == View.TERMINAL && clicks == 3) { TerminalHand.click(game, 288, 194, TerminalHand.LEFT, 0); clicks++; return false; }
        return menu.upgrades().stream().anyMatch(e -> e.pos().equals(MOTOR) && e.tier() == 2 && e.state() == MachineBoosts.State.WORKING);
    }
}
