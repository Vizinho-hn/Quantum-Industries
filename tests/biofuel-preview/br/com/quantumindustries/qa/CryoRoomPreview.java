package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.CryoDoorBlock;
import br.com.quantumindustries.facility.CryoHeatExchangerBlock;
import br.com.quantumindustries.facility.CryoRoomScanner;
import br.com.quantumindustries.facility.CryoWallBlock;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** Free-form L room behind one large window, with an airlock to the west and a single door to the east. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CryoRoomPreview extends FactoryScene<CryoRoomPreview.View> {
    enum View { UNFORMED, EXTERIOR, REAR, CONSOLE, EXCHANGER, COIL, CRYOSTAT, SUBMERGED, RACKS, DOOR, DOOR_OPEN, AIRLOCK, PANEL }
    private static final CryoRoomPreview RUN = "cryoroom".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new CryoRoomPreview() : null;
    private static final BlockPos BASE = ORIGIN.offset(-6, 19, -6);
    private static final BlockPos HUB = at(7, 0, 7), CORE = at(7, 0, 3), COOLER = at(11, 2, 7), GAP = at(3, 2, 7);
    private static final BlockPos SINGLE = at(12, 0, 4), INNER = at(2, 0, 4), OUTER = at(-1, 0, 4);
    private volatile boolean shot;
    private Cabinet hub;
    /** Ticks in service, so that the client already shows the final lamps. */
    private int settled;
    private ServiceHatch power;

    private CryoRoomPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View view) { return shot ? 11 : 2000; }
    @Override protected boolean screen(View view) { return view == View.PANEL; }
    @Override protected String result() { return "Free room in service."; }

    private static BlockPos at(int x, int y, int z) { return BASE.offset(x, y, z); }
    private static BlockState turned(Block block, Direction face) {
        return block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face);
    }
    /** Floor, roof, edges and corners included. */
    private static void enclose(ServerLevel level, Set<BlockPos> cells) {
        for (var pos : CryoRoomScanner.casing(cells)) level.setBlockAndUpdate(pos, ModBlocks.CRYO_WALL.get().defaultBlockState());
    }
    private static void door(ServerLevel level, BlockPos pos, Direction face) {
        var state = turned(ModBlocks.CRYO_DOOR.get(), face);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlockAndUpdate(pos.above(), state.setValue(CryoDoorBlock.HALF, DoubleBlockHalf.UPPER));
    }
    private void build(ServerPlayer player, ServerLevel level) {
        CabinetPreview.platform(level, at(6, 0, 3), 16, 14);
        var cells = new HashSet<BlockPos>();
        var hall = new HashSet<BlockPos>();
        for (int y = 0; y < 5; y++) {
            for (int x = 3; x <= 11; x++) for (int z = 1; z <= 6; z++) cells.add(at(x, y, z));
            for (int x = 3; x <= 6; x++) for (int z = -3; z <= 0; z++) cells.add(at(x, y, z));
        }
        for (int y = 0; y < 3; y++) for (int x = 0; x <= 1; x++) for (int z = 3; z <= 4; z++) hall.add(at(x, y, z));
        enclose(level, cells);
        enclose(level, hall);
        for (var pos : cells) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        for (int x = 4; x <= 10; x++) for (int y = 1; y <= 3; y++) place(level, at(x, y, 7), ModBlocks.CRYO_GLASS.get());
        for (int z = 1; z <= 2; z++) for (int y = 2; y <= 3; y++) place(level, at(12, y, z), ModBlocks.CRYO_GLASS.get());
        place(level, HUB, ModBlocks.CABINET_CONSOLE.get());
        place(level, HUB.west(), ModBlocks.FE_INLET.get());
        place(level, HUB.east(), ModBlocks.CRYOGENIC_INLET.get());
        level.setBlockAndUpdate(COOLER, ModBlocks.CRYO_HEAT_EXCHANGER.get().defaultBlockState()
                .setValue(CryoHeatExchangerBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(at(9, 5, 4), ModBlocks.CRYO_HEAT_EXCHANGER.get().defaultBlockState()
                .setValue(CryoHeatExchangerBlock.FACING, Direction.UP));
        door(level, INNER, Direction.WEST);
        door(level, OUTER, Direction.WEST);
        door(level, SINGLE, Direction.EAST);
        place(level, CORE, ModBlocks.QUANTUM_COMPUTER.get());
        for (int y = 0; y < 4; y++) for (int x = 8; x <= 11; x++) place(level, at(x, y, 1), ModBlocks.MEMORY_RACK.get());
        for (int y = 0; y < 3; y++) place(level, at(3, y, 1), ModBlocks.MEMORY_RACK.get());
        place(level, at(11, 0, 6), Blocks.LANTERN);
        place(level, at(3, 0, 6), Blocks.LANTERN);
        hub = (Cabinet) level.getBlockEntity(HUB);
        power = (ServiceHatch) level.getBlockEntity(HUB.west());
        CabinetPreview.stand(player, HUB);
        check(hub.bind(player), "owner");
        check(((ServiceHatch) level.getBlockEntity(HUB.east())).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 6)), "gas");
        place(level, GAP, Blocks.AIR);
        check(!hub.command(player, Facility.Action.START), "an open wall must not start");
        close(player);
    }
    private void seal(ServerPlayer player, ServerLevel level) {
        place(level, GAP, ModBlocks.CRYO_WALL.get());
        CabinetPreview.stand(player, HUB);
        check(hub.command(player, Facility.Action.START), "start " + hub.statusDetail().getString());
        close(player);
    }
    private static void front(ServerPlayer player) { camera(player, at(6, 0, 5), 11, 207, 15, 2); }
    private boolean formed(ServerLevel level) { return level.getBlockState(at(2, 4, 7)).getValue(CryoWallBlock.FORMED); }
    private static void open(ServerLevel level, BlockPos door) {
        ((CryoDoorBlock) ModBlocks.CRYO_DOOR.get()).open(level, door, false);
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (view) {
            case UNFORMED -> { build(player, level); front(player); }
            case EXTERIOR -> { seal(player, level); front(player); }
            case REAR -> camera(player, at(8, 0, 0), 13, 38, 22, 2);
            case CONSOLE -> camera(player, HUB, 2.45, 171, 7, .66);
            case EXCHANGER -> camera(player, COOLER, 2.3, 196, 9);
            case COIL -> camera(player, COOLER, 1.75, 12, 8);
            case CRYOSTAT -> camera(player, CORE, 3.5, 178, 2, 2.2);
            case SUBMERGED -> {
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()));
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
                camera(player, CORE, 2.7, 152, 8, 1.5);
            }
            case RACKS -> camera(player, at(9, 1, 1), 2.6, 170, 6);
            case DOOR -> camera(player, SINGLE, 3.1, 78, 8, 1);
            case DOOR_OPEN -> { open(level, SINGLE); camera(player, SINGLE, 3.1, 78, 8, 1); }
            case AIRLOCK -> { open(level, OUTER); camera(player, OUTER, 2.6, 270, 5, 1.1); }
            case PANEL -> CabinetPreview.stand(player, HUB);
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        power.receiveEnergy(4096);
        settled = hub.ready() ? settled + 1 : 0;
        // Evacuating takes long enough for the camera to drift, so both halves of the comparison stay pinned.
        if (view == View.EXTERIOR || view == View.UNFORMED) front(player);
        if (age == 6 && screen(view)) click(player, HUB);
        shot = switch (view) {
            case UNFORMED -> age >= 60 && hub.roomFault() == CryoRoomScanner.Fault.BREACH && !formed(level);
            case EXTERIOR -> hub.customRoom() && formed(level) && settled >= 20;
            default -> age >= 31;
        };
        check(age < 410, "stalled " + hub.condition() + " " + hub.statusDetail().getString());
    }
    @Override protected boolean interact(View view, Minecraft game) { return !screen(view) || game.screen instanceof FacilityScreen; }
}
