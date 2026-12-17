package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.BellowsBrazierBlockEntity;
import br.com.quantumindustries.block.entity.BellowsEjectorBlockEntity;
import br.com.quantumindustries.block.entity.GravitationalSorterBlockEntity;
import br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity;
import br.com.quantumindustries.block.entity.SettlingVatBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** Compare the same manual and pneumatic operations on a fresh, disposable client world. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class WorkshopStationsPreview {
    private enum View {
        BRAZIER, HEATING, GLOW, DECANTER, WATER, SETTLING, PRODUCTS,
        EJECTOR, SORTER, SORTER_B, TRANSPORT, EJECT, CHECK_PATH, ROUTED, REVERSE, FINISHED
    }
    private static volatile View requested = View.values()[0], applied;
    private static volatile boolean ready, captured;
    private static boolean saving;
    private static int ticks, frames, age, count;
    private static volatile int sceneAge;

    private static ChestBlockEntity chest(ServerLevel level, BlockPos pos) {
        return (ChestBlockEntity) level.getBlockEntity(pos);
    }

    private static void plumbing(ServerLevel level) {
        level.setBlockAndUpdate(ORIGIN, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(ORIGIN, ModBlocks.GRAVITATIONAL_SORTER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        level.setBlockAndUpdate(ORIGIN.east(2), ModBlocks.BELLOWS_EJECTOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        for (BlockPos box : new BlockPos[]{ORIGIN.east(3), ORIGIN.west(), ORIGIN.north()})
            level.setBlockAndUpdate(box, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(ORIGIN.east(), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState());
        var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(ORIGIN.east());
        for (Direction side : Direction.values()) tube.connectionModes().set(side, ConnectionMode.NONE);
        tube.connectionModes().set(Direction.EAST, ConnectionMode.PULL);
        tube.connectionModes().set(Direction.WEST, ConnectionMode.PUSH);
        tube.connectionChanged();
        chest(level, ORIGIN.east(3)).setItem(0, new ItemStack(Items.REDSTONE, 8));
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.workshopStations")) return;
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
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
                case BRAZIER -> {
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.BELLOWS_BRAZIER.get().defaultBlockState());
                    camera(player, ORIGIN, 1.52, 26, 30);
                }
                case HEATING -> {
                    level.setBlockAndUpdate(ORIGIN.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
                    var fire = (BellowsBrazierBlockEntity) level.getBlockEntity(ORIGIN);
                    if (!fire.insert(new ItemStack(Items.COPPER_INGOT))) throw new AssertionError("Insert copper");
                }
                case GLOW -> camera(player, ORIGIN, 1.48, -35, 22);
                case DECANTER -> {
                    var fire = (BellowsBrazierBlockEntity) level.getBlockEntity(ORIGIN);
                    if (!fire.take(false).is(ModItems.HEATED_COPPER_INGOT.get())) throw new AssertionError("Heat treatment");
                    level.setBlockAndUpdate(ORIGIN.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.SETTLING_VAT.get().defaultBlockState());
                    camera(player, ORIGIN, 1.6, 29, 24);
                }
                case WATER -> {
                    var vat = (SettlingVatBlockEntity) level.getBlockEntity(ORIGIN);
                    try (var tx = Transaction.openRoot()) {
                        if (vat.tank().insert(FluidResource.of(Fluids.WATER), 5000, tx) != 5000)
                            throw new AssertionError("Water fill");
                        tx.commit();
                    }
                }
                case SETTLING -> {
                    var vat = (SettlingVatBlockEntity) level.getBlockEntity(ORIGIN);
                    if (!vat.addIngredient(new ItemStack(Items.LAPIS_LAZULI))
                            || !vat.addIngredient(new ItemStack(Items.GLASS_BOTTLE))) throw new AssertionError("Vat inputs");
                    camera(player, ORIGIN, 1.48, -31, 27);
                }
                case PRODUCTS -> camera(player, ORIGIN, 1.48, 26, 17);
                case EJECTOR -> {
                    var vat = (SettlingVatBlockEntity) level.getBlockEntity(ORIGIN);
                    if (vat.storedFluid() != 4000 || !vat.collect().is(ModItems.GALVANIC_ELECTROLYTE.get())
                            || !vat.collect().is(ModItems.PIGMENT_SEDIMENT.get()) || !vat.collect().isEmpty())
                        throw new AssertionError("Vat balance or output order");
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.BELLOWS_EJECTOR.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                    camera(player, ORIGIN, 1.6, 131, 21);
                }
                case SORTER -> {
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.GRAVITATIONAL_SORTER.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                    camera(player, ORIGIN, 1.63, 216, 25);
                }
                case SORTER_B -> ((GravitationalSorterBlockEntity) level.getBlockEntity(ORIGIN)).toggleSieve();
                case TRANSPORT -> {
                    plumbing(level);
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(ORIGIN).inflate(6)).forEach(ItemEntity::discard);
                    camera(player, ORIGIN.east(), 3.35, 180, 24);
                }
                case EJECT -> camera(player, ORIGIN.east(2), 1.48, 164, 18);
                case CHECK_PATH -> {
                    camera(player, ORIGIN, 1.68, 213, 19);
                }
                case ROUTED -> {
                    if (chest(level, ORIGIN.north()).getItem(0).getCount() != 3
                            || !chest(level, ORIGIN.west()).getItem(0).isEmpty()) throw new AssertionError("First route");
                }
                case REVERSE -> ((GravitationalSorterBlockEntity) level.getBlockEntity(ORIGIN)).toggleSieve();
                case FINISHED -> {
                    camera(player, ORIGIN.east(), 3.31, 177, 28);
                    if (chest(level, ORIGIN.north()).getItem(0).getCount() != 3
                            || chest(level, ORIGIN.west()).getItem(0).getCount() != 2
                            || chest(level, ORIGIN.east(3)).getItem(0).getCount() != 3)
                        throw new AssertionError("Second route or lost items");
                }
            }
            sceneAge = 0;
            applied = view;
        }
        if (view == View.HEATING && age == 12) {
            var fire = (BellowsBrazierBlockEntity) level.getBlockEntity(ORIGIN);
            if (!fire.puff() || fire.puff()) throw new AssertionError("Air blast and cooldown");
        }
        if ((view == View.EJECT || view == View.REVERSE) && age == 14) {
            var blower = (BellowsEjectorBlockEntity) level.getBlockEntity(ORIGIN.east(2));
            if (blower.receiveEnergy(10) != 10 || !blower.pulse(view == View.EJECT ? 3 : 2, true)
                    || blower.energy() != 0) throw new AssertionError("Cost of ejection");
        }
        sceneAge = ++age;
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.workshopStations")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (count++ != view.ordinal()) throw new AssertionError("Missing scene before " + view);
            if (count == View.values().length) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + count + " views. Hot ingot, 1000 mB per batch, both products, two routes, 20 FE, 8 items.");
                game.stop();
            } else requested = View.values()[count];
            return;
        }
        game.options.hideGui = true;
        if (++frames > 300) throw new AssertionError("Timeout at " + view);
        int delay = switch (view) {
            case BRAZIER -> 68;
            case HEATING -> 16;
            case GLOW -> 68;
            case SETTLING -> 70;
            case PRODUCTS -> 72;
            case CHECK_PATH -> 28;
            case EJECT -> 18;
            case REVERSE -> 48;
            default -> 28;
        };
        if (saving || frames < 6 || sceneAge < delay) return;
        saving = true;
        System.out.println("STATION_VIEW " + view);
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, result -> captured = true);
    }
}
