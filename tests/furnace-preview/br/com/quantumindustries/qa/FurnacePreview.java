package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.OperatingState;
import br.com.quantumindustries.client.gui.PanelScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.menu.ElectricFurnaceMenu;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The Electric Furnace in the world, in its screen and through the goggles. A disposable flat world, one shot per view. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class FurnacePreview {
    static final BlockPos POS = new BlockPos(8, 100, 8);
    private static final BlockPos RAISED = POS.above(2);

    private enum View {
        CLOSED, OPENED, SHUT, FRONT, RIGHT, BACK, LEFT, LIT, CHAMBER, TOP, FAMILY, CABLES, ITEM,
        IDLE, SEALED, NO_ENERGY, HEATING, PROCESSING, OUTPUT_FULL, PORTS, TURNED, DETAILS, RECIPES, BENCH,
        GOGGLES, GOGGLES_SHIFT;

        boolean screen() { return compareTo(IDLE) >= 0 && compareTo(DETAILS) <= 0; }

        /** The state the machine has to be in when the picture is taken. */
        OperatingState state() {
            return switch (this) {
                case IDLE -> OperatingState.IDLE;
                case SEALED, NO_ENERGY -> OperatingState.NO_ENERGY;
                case HEATING -> OperatingState.HEATING;
                case PROCESSING, LIT, CHAMBER, TOP, GOGGLES, GOGGLES_SHIFT -> OperatingState.PROCESSING;
                case OUTPUT_FULL -> OperatingState.OUTPUT_FULL;
                default -> null;
            };
        }
    }

    private static volatile boolean ready, captured;
    /** Only the pages of the panel, for the runs that change the language or the window. */
    private static final boolean PANEL_ONLY = Boolean.getBoolean("quantumindustries.furnacePanelOnly");
    /** Only the block, for the runs that change the model. */
    private static final boolean BLOCK_ONLY = Boolean.getBoolean("quantumindustries.furnaceBlockOnly");
    private static final boolean GOGGLES_ONLY = Boolean.getBoolean("quantumindustries.furnaceGogglesOnly");
    private static final boolean BENCH_ONLY = Boolean.getBoolean("quantumindustries.furnaceBenchOnly");
    private static final boolean PORTS_ONLY = Boolean.getBoolean("quantumindustries.furnacePortsOnly");
    private static final View FIRST = BENCH_ONLY ? View.BENCH : GOGGLES_ONLY ? View.GOGGLES : PANEL_ONLY ? View.IDLE : View.CLOSED,
            LAST = PORTS_ONLY ? View.SHUT : BENCH_ONLY ? View.BENCH : PANEL_ONLY ? View.RECIPES : BLOCK_ONLY ? View.ITEM : View.GOGGLES_SHIFT;
    private static volatile View requested = FIRST, applied;
    private static int age, ticks, frames, steady;
    private static float aimed;
    private static boolean saving;

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) {
            var server = level.getServer();
            for (var line : new String[] { "time set noon", "weather clear" })
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line);
            player.setGameMode(GameType.SPECTATOR);
            clear(level);
        }
        if (ticks < 30) return;
        View view = requested;
        if (applied != view) {
            age = 0;
            apply(view, level, player);
            applied = view;
        }
        // Asked for again, because a stray click may open the Codex.
        if (view.screen() && age % 60 == 12 && !(player.containerMenu instanceof ElectricFurnaceMenu))
            level.getBlockState(POS).useWithoutItem(level, player, new BlockHitResult(POS.getCenter(), Direction.NORTH, POS, false));
        var bench = POS.west(2);
        if (view == View.BENCH && age % 60 == 12 && !(player.containerMenu instanceof br.com.quantumindustries.engineering.EngineeringMenu))
            level.getBlockState(bench).useWithoutItem(level, player, new BlockHitResult(bench.getCenter(), Direction.NORTH, bench, false));
        // Sneaking lowers the eyes, so the aim follows the pose. The keyboard of the desktop may also walk away.
        if (view.compareTo(View.GOGGLES) >= 0 && (aimed != player.getEyeHeight()
                || Math.hypot(player.getX() - 9.1, player.getZ() - 5.6) > .05)) look(player, POS, 9.1, 101.72, 5.6);
        if (view == View.LIT || view == View.CHAMBER || view == View.TOP || view == View.HEATING || view == View.PROCESSING || view.compareTo(View.PORTS) >= 0) {
            var furnace = furnace(level);
            furnace.receiveEnergy(24);
            if (furnace.input().getCount() < 8) furnace.menuInventory().setItem(0, new ItemStack(Items.RAW_IRON, 24));
        }
        age++;
    }

    private static void apply(View view, ServerLevel level, ServerPlayer player) {
        switch (view) {
            case CLOSED -> {
                clear(level);
                // Flying, because the low cameras of the next views would fall through the floor.
                stand(player);
                look(player, POS, 9.9, 101.9, 6.1);
                // Placed by hand, because a machine set by a command keeps the old habit of opening every side.
                use(level, player, new ItemStack(ModBlocks.ELECTRIC_FURNACE.get()), POS.below(), Direction.UP);
                level.setBlock(POS.east(), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.above(), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), Block.UPDATE_ALL);
                expect(level);
            }
            case OPENED -> {
                for (var side : new Direction[] { Direction.EAST, Direction.UP }) wrench(level, player, side, ConnectionMode.AUTO);
                wrench(level, player, Direction.NORTH, ConnectionMode.NONE);
                expect(level, Direction.EAST, Direction.UP);
            }
            case SHUT -> {
                for (var mode : new ConnectionMode[] { ConnectionMode.PULL, ConnectionMode.PUSH, ConnectionMode.NONE }) wrench(level, player, Direction.UP, mode);
                expect(level, Direction.EAST);
                // The open side stays where it is when the machine turns.
                player.setShiftKeyDown(true);
                var front = level.getBlockState(POS).getValue(BlockStateProperties.HORIZONTAL_FACING);
                use(level, player, new ItemStack(ModItems.CONFIGURATION_WRENCH.get()), POS, Direction.NORTH);
                player.setShiftKeyDown(false);
                if (level.getBlockState(POS).getValue(BlockStateProperties.HORIZONTAL_FACING) == front) throw new AssertionError("The wrench did not turn the machine");
                expect(level, Direction.EAST);
            }
            case FRONT, RIGHT, BACK, LEFT -> {
                // The camera stays north of the block and the machine turns.
                var facing = switch (view) {
                    case RIGHT -> Direction.EAST;
                    case BACK -> Direction.SOUTH;
                    case LEFT -> Direction.WEST;
                    default -> Direction.NORTH;
                };
                place(level, POS, ModBlocks.ELECTRIC_FURNACE.get(), facing);
                look(player, POS, 9.7, 101.45, 6.3);
            }
            case LIT -> {
                fresh(level);
                furnace(level).menuInventory().setItem(0, new ItemStack(Items.RAW_IRON, 24));
                furnace(level).menuInventory().setItem(2, new ItemStack(ModItems.COPPER_COIL.get()));
            }
            case CHAMBER -> look(player, POS, 8.35, 100.85, 6.7);
            case TOP -> look(player, POS, 9.1, 102.2, 7.1);
            case FAMILY -> {
                fresh(level);
                place(level, POS.east(), ModBlocks.ELECTROMECHANICAL_PRESS.get(), Direction.NORTH);
                place(level, POS.west(), ModBlocks.ELECTRIC_ALLOY_SMELTER.get(), Direction.NORTH);
                look(player, POS, 10.1, 101.9, 5.0);
            }
            case CABLES -> {
                clear(level);
                place(level, RAISED, ModBlocks.ELECTRIC_FURNACE.get(), Direction.NORTH);
                for (var side : Direction.values())
                    level.setBlock(RAISED.relative(side), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), Block.UPDATE_ALL);
                look(player, RAISED, 10.4, 103.7, 5.8);
            }
            case ITEM -> {
                clear(level);
                stand(player);
                var hotbar = new ItemStack[] {
                        new ItemStack(ModBlocks.ELECTRIC_FURNACE.get()), new ItemStack(ModBlocks.ELECTROMECHANICAL_PRESS.get()),
                        new ItemStack(ModBlocks.ELECTRIC_ALLOY_SMELTER.get()), new ItemStack(Items.FURNACE), new ItemStack(Items.BLAST_FURNACE) };
                player.getInventory().setSelectedSlot(0);
                for (int i = 0; i < hotbar.length; i++) player.getInventory().setItem(i, hotbar[i]);
            }
            case IDLE -> {
                stand(player);
                player.getInventory().clearContent();
                fresh(level);
            }
            case SEALED -> {
                player.closeContainer();
                clear(level);
                use(level, player, new ItemStack(ModBlocks.ELECTRIC_FURNACE.get()), POS.below(), Direction.UP);
                level.setBlock(POS.east(), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), Block.UPDATE_ALL);
                furnace(level).menuInventory().setItem(0, new ItemStack(Items.RAW_IRON, 24));
            }
            case TURNED -> {
                for (var medium : MachineFaces.Medium.values()) for (var side : Direction.values())
                    if (player.containerMenu.clickMenuButton(player, MachineFaces.button(medium, side, ConnectionMode.NONE, false)) == (side == Direction.NORTH))
                        throw new AssertionError("The panel is wrong about " + side);
                expect(level);
            }
            case NO_ENERGY -> {
                player.closeContainer();
                fresh(level);
                furnace(level).menuInventory().setItem(0, new ItemStack(Items.RAW_IRON, 24));
            }
            case PROCESSING -> furnace(level).menuInventory().setItem(2, new ItemStack(ModItems.COPPER_COIL.get()));
            case OUTPUT_FULL -> furnace(level).menuInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 64));
            case PORTS -> {
                furnace(level).menuInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 5));
                level.setBlock(POS.east(), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.west(), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.above(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.below(), Blocks.HOPPER.defaultBlockState(), Block.UPDATE_ALL);
            }
            case RECIPES -> {
                for (var side : new Direction[] { Direction.EAST, Direction.WEST, Direction.UP }) level.removeBlock(POS.relative(side), false);
                level.setBlock(POS.below(), Blocks.POLISHED_ANDESITE.defaultBlockState(), Block.UPDATE_ALL);
            }
            case BENCH -> {
                stand(player);
                fresh(level);
                var bench = POS.west(2);
                level.setBlock(bench, ModBlocks.RESEARCH_TABLE.get().defaultBlockState(), Block.UPDATE_ALL);
            }
            case GOGGLES -> {
                player.closeContainer();
                stand(player);
                fresh(level);
                furnace(level).menuInventory().setItem(2, new ItemStack(ModItems.COPPER_COIL.get()));
                player.setItemSlot(EquipmentSlot.HEAD, ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance());
                aimed = 0;
            }
            default -> {}
        }
    }

    /** Goes through the same steps as a click, so an open panel would show up here. */
    static void use(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos pos, Direction side) {
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(pos.getCenter().add(side.getUnitVec3().scale(.5)), side, pos, false);
        var result = player.gameMode.useItemOn(player, level, stack, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        if (!result.consumesAction() || player.containerMenu != player.inventoryMenu)
            throw new AssertionError(stack + " on " + side + " gave " + result + " and " + player.containerMenu);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    static void wrench(ServerLevel level, ServerPlayer player, Direction side, ConnectionMode expected) {
        use(level, player, new ItemStack(ModItems.CONFIGURATION_WRENCH.get()), POS, side);
        var mode = MachineFaces.effective(level.getBlockEntity(POS), MachineFaces.Medium.ITEMS, side);
        if (mode != expected) throw new AssertionError(side + " is " + mode + " instead of " + expected);
    }

    /** The drawing, the saved modes, the power and the cables must agree about which sides are open. */
    static void expect(ServerLevel level, Direction... open) {
        var sides = java.util.Set.of(open);
        for (var side : Direction.values()) {
            boolean shown = level.getBlockState(POS).getValue(br.com.quantumindustries.logistics.PortedMachine.PORTS.get(side));
            boolean power = MachineFaces.effective(level.getBlockEntity(POS), MachineFaces.Medium.ENERGY, side).allowsInput();
            if (shown != sides.contains(side) || power != shown || MachineFaces.open(level.getBlockEntity(POS), side) != shown)
                throw new AssertionError(side + " drawn=" + shown + " power=" + power + " expected=" + sides);
            var beside = level.getBlockState(POS.relative(side));
            if (beside.is(ModBlocks.COPPER_BUSBAR.get()) && beside.getValue(net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite())) != shown)
                throw new AssertionError("The cable on " + side + " disagrees: " + beside);
        }
    }

    /** Within reach of the machine, or its menu closes at once. */
    static void stand(ServerPlayer player) {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        look(player, POS, 9.7, 101.72, 5.8);
    }

    private static void fresh(ServerLevel level) {
        clear(level);
        place(level, POS, ModBlocks.ELECTRIC_FURNACE.get(), Direction.NORTH);
    }

    private static void place(ServerLevel level, BlockPos pos, Block block, Direction facing) {
        level.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing), Block.UPDATE_ALL);
    }

    static void clear(ServerLevel level) {
        for (int x = 0; x <= 16; x++) for (int z = 0; z <= 16; z++) {
            var tile = ((x + z) & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE;
            level.setBlock(new BlockPos(x, 99, z), tile.defaultBlockState(), Block.UPDATE_ALL);
            for (int y = 100; y <= 104; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(12)).forEach(ItemEntity::discard);
    }

    private static ElectricFurnaceBlockEntity furnace(ServerLevel level) {
        return (ElectricFurnaceBlockEntity) level.getBlockEntity(POS);
    }

    /** Puts the eyes at the given point, turned to the middle of the block. */
    static void look(ServerPlayer player, BlockPos target, double x, double eyes, double z) {
        aimed = player.getEyeHeight();
        double dx = target.getX() + .5 - x, dy = target.getY() + .5 - eyes, dz = target.getZ() + .5 - z;
        player.connection.teleport(x, eyes - aimed, z, (float) Math.toDegrees(Math.atan2(-dx, dz)),
                (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz))));
    }

    /** Holds the aim, because the mouse of the desktop also turns the head. */
    static void aim(net.minecraft.world.entity.player.Player player, BlockPos target) {
        var way = target.getCenter().subtract(player.getEyePosition());
        player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        player.setXRot((float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance())));
    }

    private static PanelScreen.Page page(View view) {
        return switch (view) {
            case PORTS, TURNED -> PanelScreen.Page.PORTS;
            case DETAILS -> PanelScreen.Page.DETAILS;
            default -> PanelScreen.Page.MAIN;
        };
    }

    /** Finds a button by its name, whatever the screen looks like. */
    private static Button button(Minecraft game, String key) {
        Component label = Component.translatable("gui.quantumindustries.qui." + key);
        if (game.screen != null) for (var child : game.screen.children())
            if (child instanceof Button button && button.active && button.visible && button.getMessage().equals(label)) return button;
        return null;
    }

    static void press(Minecraft game, String key) {
        var button = button(game, key);
        if (button == null) throw new AssertionError("No enabled button " + key + " on " + game.screen);
        click(game, button.getX() + button.getWidth() / 2, button.getY() + button.getHeight() / 2);
    }

    /** One line at a glance and a short card with Shift, or the goggles cover the machine they describe. */
    static void readings(net.minecraft.world.level.block.entity.BlockEntity machine, BlockHitResult hit, boolean shift) throws ReflectiveOperationException {
        var type = Class.forName("br.com.quantumindustries.client.render.GogglesReadings");
        var read = type.getDeclaredMethod("read", net.minecraft.world.level.block.entity.BlockEntity.class, BlockHitResult.class,
                br.com.quantumindustries.inspection.InspectionSnapshot.class, boolean.class);
        read.setAccessible(true);
        var rows = (java.util.List<?>) read.invoke(null, machine, hit, snapshot(), shift);
        // A battery only has its reserve and its limit to tell.
        boolean battery = machine instanceof br.com.quantumindustries.block.entity.VoltaicPileBlockEntity
                || machine instanceof br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
        if (shift ? rows.size() < (battery ? 2 : 3) || rows.size() > 5 : rows.size() != 1)
            throw new AssertionError("The goggles show " + rows.size() + " lines, shift=" + shift + ": " + rows);
    }

    static br.com.quantumindustries.inspection.InspectionSnapshot snapshot() {
        return br.com.quantumindustries.client.inspection.ClientInspectionCache.forPos(POS);
    }

    /** The bench draws its projects with the renderer of the connection page. */
    private static void project(Minecraft game) throws ReflectiveOperationException {
        var menu = (br.com.quantumindustries.engineering.EngineeringMenu) game.player.containerMenu;
        var cells = new java.util.ArrayList<br.com.quantumindustries.engineering.IndustrialProject.Element>();
        String[] row = { "copper_busbar", "electric_furnace", "copper_busbar", "electric_alloy_smelter", "glass_pipe", "electromechanical_press" };
        for (int i = 0; i < row.length; i++) {
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("quantumindustries", row[i]);
            if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id)) continue;
            cells.add(new br.com.quantumindustries.engineering.IndustrialProject.Element(new BlockPos(1 + i, 0, 2), id, java.util.Map.of(), java.util.Map.of()));
        }
        var self = game.player.getUUID();
        var receive = menu.getClass().getDeclaredMethod("receive", br.com.quantumindustries.engineering.EngineeringProtocol.Reply.class);
        receive.setAccessible(true);
        receive.invoke(menu, new br.com.quantumindustries.engineering.EngineeringProtocol.Reply(menu.containerId, "", java.util.List.of(),
                new br.com.quantumindustries.engineering.IndustrialProject(java.util.UUID.randomUUID(), self, "QA", 1, 0, 0, new BlockPos(8, 3, 5),
                        cells, java.util.Set.of(), java.util.Map.of(), java.util.Map.of(), java.util.Optional.empty())));
    }

    static ConnectionMode faced;

    static void point(Minecraft game, String axis, double at) throws ReflectiveOperationException {
        var field = net.minecraft.client.MouseHandler.class.getDeclaredField(axis);
        field.setAccessible(true);
        field.setDouble(game.mouseHandler, at * game.getWindow().getScreenWidth() / game.getWindow().getGuiScaledWidth());
    }

    /** Turns the machine with the mouse, then clicks on one side. Only the click may change it. */
    static void changeSide(Minecraft game, PanelScreen<?> panel) {
        var furnace = game.level.getBlockEntity(POS);
        press(game, "items");
        var before = panel.sideOnScreen(Direction.NORTH);
        faced = MachineFaces.next(furnace, MachineFaces.Medium.ITEMS, Direction.EAST);
        var start = new MouseButtonEvent(before.x, before.y, new MouseButtonInfo(0, 0));
        var end = new MouseButtonEvent(before.x + 40, before.y, new MouseButtonInfo(0, 0));
        if (!panel.mouseClicked(start, false) || !panel.mouseDragged(end, 40, 0) || !panel.mouseReleased(end))
            throw new AssertionError("The machine did not turn");
        var side = panel.sideOnScreen(Direction.EAST);
        if (side == null || panel.sideOnScreen(Direction.WEST) != null) throw new AssertionError("The east side is not in sight");
        click(game, (int) side.x, (int) side.y);
    }

    private static void click(Minecraft game, int x, int y) {
        var event = new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0));
        if (!game.screen.mouseClicked(event, false)) throw new AssertionError("Nothing took the click at " + x + ", " + y);
        if (game.screen != null) game.screen.mouseReleased(event);
    }

    /** These events come only from the desktop. The clicks of the preview go straight to the screen. */
    private static void refuse(net.neoforged.bus.api.ICancellableEvent event) {
        System.out.println("DESKTOP MOUSE " + requested + " " + event.getClass().getSimpleName());
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void pressed(ScreenEvent.MouseButtonPressed.Pre event) { refuse(event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void released(ScreenEvent.MouseButtonReleased.Pre event) { refuse(event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void dragged(ScreenEvent.MouseDragged.Pre event) { refuse(event); }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.furnacePreview")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (view.compareTo(View.ITEM) < 0 || view.compareTo(View.GOGGLES) >= 0) aim(game.player, view == View.CABLES ? RAISED : POS);
        if (captured) {
            saving = captured = false;
            frames = steady = 0;
            if (view == View.ITEM || view == View.RECIPES || view == View.BENCH) game.setScreen(null);
            if (view == LAST) {
                game.options.keyShift.setDown(false);
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + (LAST.ordinal() - FIRST.ordinal() + 1) + " views");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        if (frames == 0) switch (view) {
            case ITEM -> game.setScreen(new CreativeModeInventoryScreen(game.player, game.player.connection.enabledFeatures(), false));
            case GOGGLES_SHIFT -> game.options.keyShift.setDown(true);
            default -> {}
        }
        // A stray click on the window may leave the page, so it is asked for again until it stays.
        if ((view.screen() || view == View.RECIPES) && frames % 20 == 0 && game.screen instanceof PanelScreen<?> panel && panel.page() != page(view))
            press(game, page(view) == PanelScreen.Page.MAIN ? panel.page() == PanelScreen.Page.PORTS ? "connections" : "information"
                    : page(view) == PanelScreen.Page.PORTS ? "connections" : "information");
        if (view == View.TURNED && frames == 10 && game.screen instanceof PanelScreen<?> panel) changeSide(game, panel);
        // The mouse of the game, not the one of the desktop, rests on the side that changed.
        if (view == View.TURNED && frames > 10 && game.screen instanceof PanelScreen<?> panel && panel.sideOnScreen(Direction.EAST) != null) {
            var side = panel.sideOnScreen(Direction.EAST);
            point(game, "xpos", side.x + 11);
            point(game, "ypos", side.y);
        } else if (view == View.DETAILS) point(game, "xpos", 0);
        if (view == View.RECIPES && frames % 20 == 10 && game.screen instanceof PanelScreen<?> panel && panel.page() == PanelScreen.Page.MAIN)
            click(game, (game.screen.width - ElectricFurnaceMenu.Layout.WIDTH) / 2 + ElectricFurnaceMenu.Layout.PROGRESS_X + 25,
                    (game.screen.height - ElectricFurnaceMenu.Layout.HEIGHT) / 2 + ElectricFurnaceMenu.Layout.PROGRESS_Y + 9);
        if (view == View.BENCH && game.screen instanceof br.com.quantumindustries.client.engineering.EngineeringScreen && ++steady == 30) project(game);
        game.options.hideGui = view.compareTo(View.CABLES) <= 0;
        var menu = game.player.containerMenu instanceof ElectricFurnaceMenu open ? open : null;
        var entity = game.level.getBlockEntity(POS) instanceof ElectricFurnaceBlockEntity furnace ? furnace : null;
        if (++frames > 900) throw new AssertionError("Timed out at " + view + " with " + game.screen
                + (menu == null ? "" : " state=" + menu.operatingState() + " temperature=" + menu.temperatureC()
                + " progress=" + menu.progress() + " energy=" + menu.energy()));
        if (saving || frames < (view == FIRST ? 100 : 40)) return;
        if (view == View.BENCH && steady < 60) return;
        if (view.screen()) {
            if (menu == null) return;
            if (view.state() != null && menu.operatingState() != view.state()) return;
            if (view == View.HEATING && menu.temperatureC() < 60) return;
            if (view == View.PROCESSING && (menu.progress() < 40 || menu.progress() > 50)) return;
            steady = game.screen instanceof PanelScreen<?> panel && panel.page() == page(view)
                    && menu.showingFaces == (page(view) != PanelScreen.Page.MAIN) ? steady + 1 : 0;
            if (steady < 5) return;
            if (view == View.TURNED) {
                var server = game.getSingleplayerServer();
                for (var side : Direction.values()) {
                    var expected = side == Direction.EAST ? faced : ConnectionMode.NONE;
                    var mode = MachineFaces.effective(entity, MachineFaces.Medium.ITEMS, side);
                    if (mode != expected) throw new AssertionError(side + " is " + mode + " instead of " + expected);
                }
                var saved = server.submit(() -> MachineFaces.effective(server.overworld().getBlockEntity(POS), MachineFaces.Medium.ITEMS, Direction.EAST)).join();
                if (saved != faced) throw new AssertionError("The server kept " + saved);
                if (!game.level.getBlockState(POS).getValue(br.com.quantumindustries.logistics.PortedMachine.PORTS.get(Direction.EAST))) return;
            }
        } else if (view == View.RECIPES) {
            if (game.screen == null || game.screen instanceof PanelScreen<?>) return;
            if (++steady < 10) return;
        } else if (view.state() != null && (entity == null || !entity.isProcessing() || entity.progress() < 30)) return;
        if (view.compareTo(View.GOGGLES) >= 0 && (!(game.player.pick(6, 0, false) instanceof BlockHitResult hit)
                || !hit.getBlockPos().equals(POS) || game.player.isShiftKeyDown() != (view == View.GOGGLES_SHIFT)
                || snapshot() == null || !snapshot().hasThermal())) return;
        if (view.compareTo(View.GOGGLES) >= 0) readings(entity, (BlockHitResult) game.player.pick(6, 0, false), view == View.GOGGLES_SHIFT);
        saving = true;
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
