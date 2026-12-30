package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.block.MechanicalConveyorBlock;
import br.com.quantumindustries.logistics.ItemRouting;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.KineticLink;
import java.util.ArrayList;
import java.util.List;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** One occupied belt cell per block. The item is consumed from its previous owner only on acceptance. */
public final class MechanicalConveyorBlockEntity extends RotationalBlockEntity implements MachineStatusInspectable {
    public static final int LOAD = 2;
    public static final double INERTIA = .7, DRAG = .07, COUPLING_EFFICIENCY = .99;
    private static final double BLOCKS_PER_RADIAN = .12, MAX_STEP = .20;
    private ItemStack packet = ItemStack.EMPTY;
    private String operator = "";
    private double fraction = .5;
    private long acceptedTick = Long.MIN_VALUE;

    public MechanicalConveyorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MECHANICAL_CONVEYOR_ENTITY.get(), pos, state);
    }
    public Direction facing() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    @Override public Direction.Axis axle() { return facing().getClockWise().getAxis(); }
    @Override public boolean connectsMechanical(Direction face) {
        return !MechanicalConveyorBlock.isRamp(getBlockState()) && super.connectsMechanical(face);
    }
    @Override public List<KineticLink> kineticLinks(ServerLevel server, BlockPos pos) {
        var links = new ArrayList<KineticLink>(super.kineticLinks(server, pos));
        for (Direction side : List.of(facing(), facing().getOpposite())) {
            BlockPos neighbor = MechanicalConveyorBlock.connectedBelt(server, pos, getBlockState(), side);
            if (neighbor != null)
                links.add(new KineticLink(neighbor, 1.0, COUPLING_EFFICIENCY));
        }
        return List.copyOf(links);
    }
    @Override public boolean allowsCrank() { return false; }
    @Override public int sourceCapacity() { return 0; }
    @Override public double kineticInertia() { return INERTIA; }
    @Override public double kineticDrag() { return DRAG; }
    @Override public int requestedLoad() { return !packet.isEmpty() ? LOAD : 0; }
    public ItemStack packet() { return packet.copy(); }
    public double fraction() { return fraction; }
    public boolean bind(Player player) {
        if (!authorized(player)) return false;
        if (operator.isEmpty()) { operator = player.getUUID().toString(); changed(); }
        return true;
    }
    public boolean insertManual(Player player, ItemStack stack) {
        if (!bind(player) || !packet.isEmpty() || stack.isEmpty()) return false;
        packet = stack.split(1); fraction = .5; acceptedTick = level.getGameTime(); changed();
        return true;
    }
    public ItemStack take(Player player) {
        if (!inReach(player) || packet.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = packet;
        packet = ItemStack.EMPTY; fraction = .5; changed(); return result;
    }
    /** Called by neighboring belt or pneumatic endpoint, never by a distant route. */
    public boolean accept(ItemStack incoming, Direction from) {
        return accept(incoming, from, 0);
    }

    public boolean canAccept(ItemStack incoming, Direction from) {
        if (!(level instanceof ServerLevel server)
                || incoming.isEmpty() || !packet.isEmpty() || from.getAxis() != facing().getAxis()) return false;
        var snapshot = KineticNetworkManager.snapshot(server, worldPosition);
        // Refuse delivery against an actively running belt.
        if (snapshot.powered() && Math.abs(snapshot.angularVelocity()) > 1e-3) {
            Direction travel = snapshot.angularVelocity() > 0 ? facing() : facing().getOpposite();
            if (from != travel.getOpposite()) return false;
        }
        return true;
    }

    private boolean accept(ItemStack incoming, Direction from, double remainingTravel) {
        if (!(level instanceof ServerLevel server) || !canAccept(incoming, from)) return false;
        packet = incoming.split(1);
        fraction = from == facing().getOpposite() ? remainingTravel : 1 - remainingTravel;
        acceptedTick = server.getGameTime(); changed(); return true;
    }
    private static boolean vanillaInventory(BlockEntity be) {
        return be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || be instanceof HopperBlockEntity;
    }
    private boolean permitted(BlockEntity be) {
        return vanillaInventory(be) || be instanceof MechanicalSawmillBlockEntity
                || be instanceof br.com.quantumindustries.production.FreightLiftBlockEntity
                || be instanceof br.com.quantumindustries.production.WorkshopFeederBlockEntity
                || be instanceof br.com.quantumindustries.production.MillworkBlockEntity
                || be instanceof JawCrusherBlockEntity
                || be instanceof SteamBoilerBlockEntity
                || be instanceof PneumaticTubeBlockEntity;
    }
    private boolean collectDroppedItem(ServerLevel server) {
        if (!packet.isEmpty()) return false;
        double x = worldPosition.getX(), y = worldPosition.getY(), z = worldPosition.getZ();
        double top = y + MechanicalConveyorBlock.SURFACE_Y / 16.0;
        boolean ramp = MechanicalConveyorBlock.isRamp(getBlockState());
        var surface = new AABB(x + .12, top - (ramp ? 1.02 : .02), z + .12, x + .88, top + .18, z + .88);
        for (var drop : server.getEntitiesOfClass(ItemEntity.class, surface, item -> item.onGround())) {
            if (drop.getItem().isEmpty()) continue;
            double offset = (drop.getX() - x - .5) * facing().getStepX()
                    + (drop.getZ() - z - .5) * facing().getStepZ();
            double position = Math.clamp(.5 + offset, 0, 1);
            double localTop = ramp ? top + position - 1 : top;
            if (drop.getY() < localTop - .08 || drop.getY() > localTop + .18) continue;
            packet = drop.getItem().split(1);
            if (drop.getItem().isEmpty()) drop.discard();
            else drop.setItem(drop.getItem().copy());
            fraction = position;
            acceptedTick = server.getGameTime();
            changed();
            return true;
        }
        return false;
    }

    public static double travelStep(double angularVelocity) {
        return Math.min(MAX_STEP, Math.abs(angularVelocity) * BLOCKS_PER_RADIAN * .05);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        // Refresh the visual joints after loading older worlds or a neighboring chunk.
        if ((server.getGameTime() + worldPosition.asLong()) % 20 == 0) {
            var state = getBlockState();
            var joined = MechanicalConveyorBlock.withJoins(server, worldPosition, state);
            if (joined != state) server.setBlock(worldPosition, joined, Block.UPDATE_CLIENTS);
        }
        var snapshot = KineticNetworkManager.snapshot(server, worldPosition);
        applyKineticSnapshot(snapshot);
        if (acceptedTick == server.getGameTime()) return;
        if (collectDroppedItem(server) || !snapshot.powered() || Math.abs(snapshot.angularVelocity()) <= 1e-3) return;
        boolean forward = snapshot.angularVelocity() > 0;
        Direction travel = forward ? facing() : facing().getOpposite();
        if (packet.isEmpty()) {
            BlockPos source = MechanicalConveyorBlock.endInventory(worldPosition, getBlockState(), travel.getOpposite());
            if (!server.hasChunkAt(source)) return;
            if (!ItemRouting.canExtractFrom(server, source, travel)) return;
            BlockEntity entity = ItemRouting.endpointEntity(server, source);
            // Belts and tubes push; never pull from their in-flight state.
            if (!permitted(entity) || entity instanceof PneumaticTubeBlockEntity) return;
            ItemStack taken = ItemRouting.extract(server, source, 1);
            if (!taken.isEmpty()) {
                packet = taken; fraction = forward ? 0 : 1; acceptedTick = server.getGameTime(); changed();
            }
            return;
        }
        double step = travelStep(snapshot.angularVelocity());
        double advanced = fraction + (forward ? step : -step);
        fraction = Math.clamp(advanced, 0, 1);
        setChanged();
        if (forward ? fraction >= 1 : fraction <= 0) {
            BlockPos destination = MechanicalConveyorBlock.connectedBelt(server, worldPosition, getBlockState(), travel);
            boolean joined = destination != null;
            if (!joined) destination = MechanicalConveyorBlock.endInventory(worldPosition, getBlockState(), travel);
            if (server.hasChunkAt(destination)) {
                BlockEntity target = server.getBlockEntity(destination);
                if (joined && target instanceof MechanicalConveyorBlockEntity next) next.accept(packet, travel.getOpposite(), Math.abs(advanced - fraction));
                else if (permitted(target)) ItemRouting.insert(server, destination, packet, travel.getOpposite());
                else if (!joined && server.getBlockState(destination).getCollisionShape(server, destination).isEmpty())
                    ejectAtEnd(server, destination, travel);
                if (packet.isEmpty()) { packet = ItemStack.EMPTY; fraction = .5; changed(); return; }
            }
        }
        if (server.getGameTime() % 3 == 0) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }
    private void ejectAtEnd(ServerLevel server, BlockPos destination, Direction travel) {
        double y = destination.getY() + MechanicalConveyorBlock.SURFACE_Y / 16.0;
        var drop = new ItemEntity(server, worldPosition.getX() + .5 + travel.getStepX() * .67,
                y + .04, worldPosition.getZ() + .5 + travel.getStepZ() * .67, packet.copy());
        drop.setDeltaMovement(travel.getStepX() * .10, 0, travel.getStepZ() * .10);
        drop.setDefaultPickUpDelay();
        if (server.addFreshEntity(drop)) packet = ItemStack.EMPTY;
    }

    @Override public Component statusTitle() { return Component.translatable("block.quantumindustries.mechanical_conveyor"); }
    @Override public Component statusDetail() { return status(); }
    @Override public State statusState() {
        return packet.isEmpty() ? State.IDLE : rotating() && isSpinning() && fraction > 0 && fraction < 1 ? State.WORKING : State.BLOCKED;
    }
    @Override public float statusProgress() { return packet.isEmpty() ? 0 : (float) fraction; }
    public Component status() {
        return Component.translatable("message.quantumindustries.mechanical_conveyor.status",
                packet.getCount(), Math.round(fraction * 100), Math.round(rpm()));
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!packet.isEmpty()) out.store("belt_item", ItemStack.CODEC, packet);
        out.putString("belt_operator", operator);
        out.putDouble("belt_fraction", fraction);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        packet = in.read("belt_item", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        operator = in.getStringOr("belt_operator", "");
        double saved = in.getDoubleOr("belt_fraction", .5);
        fraction = Double.isFinite(saved) ? Math.clamp(saved, 0, 1) : .5;
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos,state);
        if (level instanceof ServerLevel server && !packet.isEmpty()) {
            ItemStack drop = packet; packet = ItemStack.EMPTY; Block.popResource(server,pos,drop);
        }
    }
}
