package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.GridBatteryBlockEntity;
import br.com.quantumindustries.client.gui.ReactorScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.GeothermalPlant;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** The three sizes over a lava lake, filled by bucket, with a battery of the overworld as home. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class GeothermalPreview extends FactoryScene<GeothermalPreview.View> {
    enum View { HOME, FLIGHT, SIZES, EMPTY, RUNNING, CONSOLE, WELL, WIDE, BATTERY }
    private static final GeothermalPreview RUN = "geothermal".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new GeothermalPreview() : null;
    private static final BlockPos BATTERY = ORIGIN.above(4);
    private static final BlockPos BASE = new BlockPos(360, 48, 8), HUB = BASE.east(11);
    private volatile boolean shot;
    private GeothermalPlant unit;
    private boolean built;
    private long arrived;

    private GeothermalPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }
    @Override protected int timeoutTicks() { return 1500; }
    @Override protected boolean screen(View v) { return v == View.EMPTY || v == View.RUNNING; }
    @Override protected boolean clip(View v) { return v == View.WELL; }
    @Override protected String result() { return "Geothermal plant. 71680 FE/t over the lake and the surplus reached a battery in the overworld."; }

    private static void use(ServerPlayer player, BlockPos pos, Direction face) {
        var hit = new BlockHitResult(pos.getCenter().relative(face, .5), face, pos, false);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }
    private static GridBatteryBlockEntity battery(ServerLevel level) {
        return (GridBatteryBlockEntity) level.getServer().overworld().getBlockEntity(BATTERY);
    }
    private void setup(ServerPlayer player, ServerLevel level) {
        var center = BASE.north(4);
        for (var pos : BlockPos.betweenClosed(center.offset(-25, -7, -16), center.offset(25, 17, 22))) {
            int depth = pos.getY() - BASE.getY();
            boolean wall = Math.abs(pos.getX() - center.getX()) == 25 || pos.getZ() - center.getZ() == -16 || pos.getZ() - center.getZ() == 22 || depth == -7;
            level.setBlock(pos, (depth < 0 ? wall ? Blocks.BASALT : Blocks.LAVA : wall && depth < 3 ? Blocks.BLACKSTONE : Blocks.AIR)
                    .defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
        }
        for (int tier = 0; tier < 3; tier++) {
            var origin = HUB.west(tier == 2 ? 0 : tier == 1 ? 11 : 20);
            for (int z = 1; z < 7; z++) for (int x = -1; x <= 1; x++)
                place(level, origin.offset(x, -1, z), Blocks.POLISHED_BLACKSTONE_BRICKS);
            unit = LabScene.plant(player, origin, ModBlocks.GEOTHERMAL_PLANT.get(), GeothermalPlant.class, tier, true);
            if (tier < 2) fill(player, level);
        }
        close(player);
        camera(player, BASE.north(4), 21, 160, 24, 2);
    }
    /** By hand, one bucket at a time, as in a first visit. */
    private void fill(ServerPlayer player, ServerLevel level) {
        var port = unit.plan().scan(level, player.getUUID()).port(WATER_INLET);
        var pos = port.getBlockPos();
        player.setGameMode(GameType.CREATIVE);
        player.connection.teleport(pos.getX() - 1.5, pos.getY(), pos.getZ() + .5, -90, 20);
        for (int i = 0; i < unit.fluidCost() / 1000; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            use(player, pos, Direction.WEST);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(port.water() == unit.fluidCost(), "buckets " + port.water());
    }
    private void travel(ServerPlayer player, ServerLevel level, net.minecraft.resources.ResourceKey<Level> to, Vec3 spot) {
        player.setGameMode(GameType.SPECTATOR);
        player.teleport(new TeleportTransition(level.getServer().getLevel(to), spot, Vec3.ZERO, 180, 25, TeleportTransition.DO_NOTHING));
    }
    @Override protected void enter(View v, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (v) {
            case HOME -> {
                br.com.quantumindustries.engineering.TechnologyCatalog.validate();
                place(level, BATTERY.below(), Blocks.SMOOTH_STONE);
                place(level, BATTERY, ModBlocks.GRID_BATTERY.get());
                stand(player, BATTERY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setShiftKeyDown(true);
                use(player, BATTERY, Direction.SOUTH);
                player.setShiftKeyDown(false);
                camera(player, BATTERY, 4, 150, 18);
            }
            case FLIGHT -> travel(player, level, Level.NETHER, BASE.getCenter().add(0, 6, 4));
            case SIZES -> camera(player, BASE.north(4), 22, 158, 22, 2.5);
            case EMPTY -> stand(player, HUB);
            case RUNNING -> {
                close(player);
                fill(player, level);
                stand(player, HUB);
            }
            case CONSOLE -> {
                close(player);
                camera(player, HUB, 2.4, 158, 16);
            }
            case WELL -> camera(player, HUB.north(4), 9.4, 146, 16, 3);
            case WIDE -> camera(player, HUB.north(4), 15, 205, 26, 2.5);
            case BATTERY -> travel(player, level, Level.OVERWORLD, BATTERY.getCenter().add(0, 1, 4));
        }
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        if (v == View.HOME) {
            shot = age > 40;
            return;
        }
        if (!built && level.dimension().equals(Level.NETHER) && age >= 3) {
            int first = BASE.getX() - 25 >> 4, last = BASE.getX() + 25 >> 4;
            for (int x = first; x <= last; x++) for (int z = -2; z <= 1; z++) level.setChunkForced(x, z, true);
            check(age < 1200, "Nether loading");
            if (age < 60 || !level.isPositionEntityTicking(HUB.west(20)) || !level.isPositionEntityTicking(HUB)) return;
            setup(player, level);
            built = true;
            for (int x = first; x <= last; x++) for (int z = -2; z <= 1; z++) level.setChunkForced(x, z, false);
        }
        if (!built) return;
        if (age == 8 && (v == View.EMPTY || v == View.RUNNING)) click(player, HUB);
        if (v == View.BATTERY && age == 5) {
            camera(player, BATTERY, 4, 150, 18);
            arrived = battery(level).energy();
        }
        shot = switch (v) {
            case FLIGHT -> age > 90;
            case EMPTY -> age > 31 && unit.condition() == Facility.Condition.WATER;
            case RUNNING -> age > 130 && unit.running() && unit.homed()
                    && unit.ratedPower() == 280 * ServiceHatch.REACTOR_SCALE && battery(level).energy() > 0;
            case WELL -> age > 57;
            // The Nether goes on with nobody there.
            case BATTERY -> age > 80 && battery(level).energy() > arrived;
            default -> age > 45;
        };
        check(age < 1300, "stalled " + unit.condition() + " " + unit.lava() + " " + unit.homed());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        boolean nether = game.level.dimension().equals(Level.NETHER);
        return (v == View.HOME || v == View.BATTERY ? !nether : nether) && (!screen(v) || game.screen instanceof ReactorScreen);
    }
}
