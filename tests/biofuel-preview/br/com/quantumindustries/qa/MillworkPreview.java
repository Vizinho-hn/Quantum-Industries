package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.production.MillworkBlockEntity;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class MillworkPreview {
    private enum View { STONE, TURN, MEAL, SCREW, SQUEEZE, GREASE, PAIR, AXLE, INVENTORY }
    private static final boolean RUN = "millwork".equals(System.getProperty("quantumindustries.productionPreview"));
    private static final boolean CLIPS = Boolean.getBoolean("quantumindustries.captureFrames");
    private static volatile View requested = View.STONE, applied;
    private static volatile boolean ready, captured;
    private static volatile int sceneAge;
    private static int ticks, age, frames, movieFrame;
    private static boolean saving;
    private static final BlockPos PRESS = ORIGIN.east(2);

    private static MillworkBlockEntity machine(ServerLevel level, BlockPos pos) {
        return (MillworkBlockEntity) level.getBlockEntity(pos);
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!RUN || !ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.level();
        if (++ticks == 1) {
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            camera(player, ORIGIN, 2, 145, 21);
            SupplyLinePreview.shop(level);
        }
        if (ticks < 35) return;
        View view = requested;
        if (view != applied) {
            age = 0;
            switch (view) {
                case STONE -> {
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.STONE_MILL.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                    camera(player, ORIGIN, 1.65, 145, 29);
                }
                case TURN -> {
                    var mill = machine(level, ORIGIN);
                    ItemStack seeds = new ItemStack(Items.PUMPKIN_SEEDS, 3);
                    if (!mill.supply(seeds) || !seeds.isEmpty() || mill.supply(new ItemStack(Items.BONE)))
                        throw new AssertionError("Feed quantity or mixing");
                    camera(player, ORIGIN, 1.53, 212, 35);
                }
                case MEAL -> {
                    var mill = machine(level, ORIGIN);
                    if (!mill.input().isEmpty() || !mill.product().is(ModItems.OILSEED_MEAL.get())
                            || mill.product().getCount() != 3) throw new AssertionError("Meal yield");
                    camera(player, ORIGIN, 1.59, 157, 16);
                }
                case SCREW -> {
                    level.setBlockAndUpdate(PRESS, ModBlocks.SCREW_PRESS.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                    var press = machine(level, PRESS);
                    if (!press.supply(machine(level, ORIGIN).takeProduct(2)) || press.stroke())
                        throw new AssertionError("Incomplete batch");
                    camera(player, PRESS, 1.67, 148, 23);
                }
                case SQUEEZE -> {
                    if (!machine(level, PRESS).supply(machine(level, ORIGIN).takeProduct(1)))
                        throw new AssertionError("Remaining meal");
                    camera(player, PRESS, 1.61, 199, 16);
                }
                case GREASE -> {
                    var press = machine(level, PRESS);
                    if (!press.input().isEmpty() || !press.product().is(ModItems.PLANT_GREASE.get())
                            || press.product().getCount() != 1) throw new AssertionError("Grease yield");
                    camera(player, PRESS, 1.61, 158, 14);
                }
                case PAIR -> {
                    level.setBlockAndUpdate(ORIGIN.east(), Blocks.BARREL.defaultBlockState());
                    level.setBlockAndUpdate(ORIGIN.east().above(), Blocks.LANTERN.defaultBlockState());
                    machine(level, ORIGIN).supply(new ItemStack(Items.WHEAT));
                    camera(player, ORIGIN.east(), 2.64, 171, 24);
                }
                case AXLE -> camera(player, ORIGIN.east(), 2.65, 13, 18);
                case INVENTORY -> {
                    player.setGameMode(GameType.CREATIVE);
                    int i = 0;
                    for (var item : new net.minecraft.world.level.ItemLike[] {ModItems.STONE_MILL, ModItems.SCREW_PRESS,
                            Items.PUMPKIN_SEEDS, ModItems.OILSEED_MEAL, ModItems.PLANT_GREASE, ModItems.FIBER_FILTER,
                            ModItems.QUARTZ_GRIT, Items.QUARTZ, Items.WHEAT})
                        player.getInventory().setItem(i++, new ItemStack(item));
                    camera(player, ORIGIN.east(), 2.85, 174, 23);
                }
            }
            sceneAge = 0;
            applied = requested;
        }
        int stroke = MillworkBlockEntity.STROKE;
        if (view == View.TURN && age >= 10 && age < 10 + 12 * stroke && (age - 10) % stroke == 0
                || view == View.SQUEEZE && age >= 10 && age < 10 + 4 * stroke && (age - 10) % stroke == 0) {
            MillworkBlockEntity target = machine(level, view == View.TURN ? ORIGIN : PRESS);
            if (!target.stroke() || target.stroke()) throw new AssertionError("Stroke " + age);
        }
        sceneAge = ++age;
    }

    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) {
        if (!RUN || !CLIPS || !ready || requested != applied || captured || sceneAge < 6) return;
        if (applied != View.TURN && applied != View.SQUEEZE) return;
        var game = Minecraft.getInstance();
        String name = String.format(Locale.ROOT, "clip-%s-%05d.png", applied.name().toLowerCase(Locale.ROOT), ++movieFrame);
        Screenshot.grab(game.gameDirectory, name, game.getMainRenderTarget(), 1, result -> {});
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!RUN) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (view == View.INVENTORY) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS 3 seeds → 3 meal → 1 plant grease. 16 strokes, no early presses. 9 views.");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        game.options.hideGui = view != View.INVENTORY;
        if (++frames > 300) throw new AssertionError("Timeout at " + view);
        int delay = switch (view) {
            case STONE -> 57;
            case TURN -> 113;
            case SQUEEZE -> 48;
            default -> 26;
        };
        if (saving || frames < 6 || sceneAge < delay) return;
        saving = true;
        System.out.println("MILLWORK_VIEW " + view);
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, result -> captured = true);
    }
}
