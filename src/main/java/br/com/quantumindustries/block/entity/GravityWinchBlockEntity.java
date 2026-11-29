package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.KineticSnapshot;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * BlockEntity do Guincho de Contrapeso Gravitacional (Ep,g = m * g * h).
 */
public final class GravityWinchBlockEntity extends RotationalBlockEntity {
    public static final int MAX_SHAFT_DEPTH = 32;
    public static final double GRAVITY = 9.81;
    private static final double LOAD_CLEARANCE = 0.99;

    private static final double DRUM_RADIUS = 0.25;
    // QKS work units are gameplay units, independent of the displayed mgh estimate.
    private static final double WORK_PER_KG_BLOCK = 2.4;

    private Mode mode = Mode.WINDING;
    private MassTier massTier = MassTier.NONE;
    private ItemStack installedMass = ItemStack.EMPTY;
    private boolean massPaid;
    private boolean ropeInstalled;
    private ItemStack paidRope = ItemStack.EMPTY;
    private int availableDepth = 0;
    private double currentHeight = 0.0;
    private double previousDrop;
    private double previousPayout;
    private double previousDrumAngle;
    private double drumAngle;
    private int windingDirection = 1;
    private long visualUpdateTick = Long.MIN_VALUE;

    public GravityWinchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GRAVITY_WINCH_ENTITY.get(), pos, state);
    }

    public enum Mode {
        WINDING("winding"),
        LOCKED("locked"),
        RELEASING("releasing");

        private final String key;

        Mode(String key) {
            this.key = key;
        }

        public Mode next() {
            return switch (this) {
                case WINDING -> LOCKED;
                case LOCKED -> RELEASING;
                case RELEASING -> WINDING;
            };
        }

        public String translationKey() {
            return "gui.quantumindustries.gravity_winch.mode." + key;
        }
    }

    public enum MassTier {
        NONE("none", 0.0, 0, 0),
        STONE("stone", 10.0, 6, 8),
        IRON("iron", 30.0, 14, 18),
        LEAD("lead", 55.0, 24, 32);

        private final String key;
        private final double massKg;
        private final int windingLoad;
        private final int releaseTorque;

        MassTier(String key, double massKg, int windingLoad, int releaseTorque) {
            this.key = key;
            this.massKg = massKg;
            this.windingLoad = windingLoad;
            this.releaseTorque = releaseTorque;
        }

        public double massKg() {
            return massKg;
        }

        public int windingLoad() {
            return windingLoad;
        }

        public int releaseTorque() {
            return releaseTorque;
        }

        public String translationKey() {
            return "gui.quantumindustries.gravity_winch.mass." + key;
        }

        public static MassTier fromItem(ItemStack stack) {
            if (stack.isEmpty()) {
                return NONE;
            }
            if (stack.is(Items.STONE) || stack.is(Items.COBBLESTONE) || stack.is(Items.SMOOTH_STONE)) {
                return STONE;
            }
            if (stack.is(Items.IRON_BLOCK)) {
                return IRON;
            }
            if (stack.is(ModItems.LEAD_BLOCK.get()) || stack.is(ModItems.LEAD_SHEET.get())
                    || stack.is(ModItems.BRASS_WEIGHTS.get())) {
                return LEAD;
            }
            return NONE;
        }


    }

    public void tickServer() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        if (!ropeInstalled || massTier == MassTier.NONE) return;
        rescanShaftDepth(server);
        tickTransmission();
        KineticSnapshot snap = KineticNetworkManager.snapshot(server, worldPosition);
        if (requestedLoad() == 0 || !snap.powered()) return;
        double work = KineticNetworkManager.claimLoadWork(server, worldPosition);
        if (work > 0) {
            windingDirection = snap.spinDirection();
            moveWeight(Math.min(availableDepth, currentHeight + work / workPerBlock()), windingDirection);
        }
    }

    private double workPerBlock() {
        return massTier.massKg() * WORK_PER_KG_BLOCK;
    }

    @Override
    public double availableDriveWork() {
        return ropeInstalled ? currentHeight * workPerBlock() : 0;
    }

    @Override
    public void spendDriveWork(double work) {
        if (massTier != MassTier.NONE)
            moveWeight(Math.max(0, currentHeight - work / workPerBlock()), sourceDirection());
    }

    private void moveWeight(double height, int direction) {
        double travel = Math.abs(height - currentHeight);
        if (travel == 0) return;
        drumAngle += direction * travel / DRUM_RADIUS;
        currentHeight = height;
        syncWeight();
    }

    private void syncWeight() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public double visualDrop(float partialTick) {
        return net.minecraft.util.Mth.lerp(visualFraction(partialTick), previousDrop, drop());
    }

    public boolean hasRope() { return ropeInstalled; }

    private double ropePayout() {
        return ropeInstalled && massTier != MassTier.NONE ? availableDepth - currentHeight : 0;
    }

    public double woundRopeFraction(float partialTick) {
        double payout = net.minecraft.util.Mth.lerp(visualFraction(partialTick), previousPayout, ropePayout());
        return 1 - Math.clamp(payout / MAX_SHAFT_DEPTH, 0, 1);
    }

    private double drop() {
        return availableDepth == 0 ? 0 : ropePayout() * (1 - LOAD_CLEARANCE / availableDepth);
    }

    public double visualDrumAngle(float partialTick) {
        return net.minecraft.util.Mth.lerp(visualFraction(partialTick), previousDrumAngle, drumAngle);
    }

    private float visualFraction(float partialTick) {
        return level != null && level.getGameTime() == visualUpdateTick ? partialTick : 1;
    }

    public boolean canHangWeight() { return ropeInstalled && availableDepth > 0; }

    public MassTier massTier() { return massTier; }

    /** Only the load's block identity is exposed to the renderer. */
    public net.minecraft.world.level.block.Block visualCounterweightBlock() {
        if (massTier == MassTier.IRON) return net.minecraft.world.level.block.Blocks.IRON_BLOCK;
        if (massTier == MassTier.LEAD && !installedMass.is(ModItems.BRASS_WEIGHTS.get()))
            return ModBlocks.LEAD_BLOCK.get();
        if (massTier != MassTier.STONE) return null;
        // Legacy saves had a tier but did not retain the item used to install it.
        return MassTier.fromItem(installedMass) == MassTier.STONE
                && installedMass.getItem() instanceof net.minecraft.world.item.BlockItem item
                ? item.getBlock() : net.minecraft.world.level.block.Blocks.STONE;
    }

    private void rescanShaftDepth(ServerLevel server) {
        int depth = 0;
        for (int dy = 1; dy <= MAX_SHAFT_DEPTH; dy++) {
            if (server.hasChunkAt(worldPosition.below(dy)) && server.getBlockState(worldPosition.below(dy)).isAir()) {
                depth = dy;
            } else {
                break;
            }
        }
        if (depth != availableDepth) {
            availableDepth = depth;
            if (currentHeight > availableDepth) {
                currentHeight = availableDepth;
            }
            syncWeight();
        }
    }

    public Mode effectiveMode() {
        if (level != null && level.hasNeighborSignal(worldPosition) && currentHeight > 0.0 && massTier != MassTier.NONE) {
            return Mode.RELEASING;
        }
        return mode;
    }

    public void installRope(ServerPlayer player, ItemStack stack) {
        if (ropeInstalled || !stack.is(Items.LEAD)) return;
        if (!player.getAbilities().instabuild) {
            paidRope = stack.copyWithCount(1);
            stack.shrink(1);
        }
        ropeInstalled = true;
        changed();
    }

    public void removeRope(ServerPlayer player) {
        if (!ropeInstalled || massTier != MassTier.NONE) return;
        if (!paidRope.isEmpty()) player.getInventory().placeItemBackInInventory(paidRope);
        paidRope = ItemStack.EMPTY;
        ropeInstalled = false;
        changed();
    }

    public void installMass(MassTier newTier, ServerPlayer player, ItemStack heldStack) {
        if (!ropeInstalled || newTier == MassTier.NONE || newTier != MassTier.fromItem(heldStack)
                || (newTier == massTier && ItemStack.isSameItemSameComponents(installedMass, heldStack))) {
            return;
        }
        ItemStack replacement = heldStack.copyWithCount(1);
        ItemStack refund = takePaidMass();
        massTier = newTier;
        installedMass = replacement;
        massPaid = !player.getAbilities().instabuild;
        currentHeight = 0.0;
        if (massPaid) heldStack.shrink(1);
        if (!refund.isEmpty()) player.getInventory().placeItemBackInInventory(refund);
        if (level instanceof ServerLevel server) {
            rescanShaftDepth(server);
        }
        changed();
    }

    public void removeMass(ServerPlayer player) {
        if (massTier == MassTier.NONE) {
            return;
        }
        ItemStack refund = takePaidMass();
        if (!refund.isEmpty()) player.getInventory().placeItemBackInInventory(refund);
        massTier = MassTier.NONE;
        currentHeight = 0.0;
        changed();
    }

    private ItemStack takePaidMass() {
        ItemStack refund = massPaid ? installedMass : ItemStack.EMPTY;
        installedMass = ItemStack.EMPTY;
        massPaid = false;
        return refund;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            ItemStack refund = takePaidMass();
            if (!refund.isEmpty()) Block.popResource(server, pos, refund);
            if (!paidRope.isEmpty()) Block.popResource(server, pos, paidRope);
            paidRope = ItemStack.EMPTY;
        }
    }

    public void cycleMode() {
        mode = mode.next();
        changed();
    }

    public double potentialEnergyJoules() {
        return massTier.massKg() * GRAVITY * currentHeight;
    }

    public Component statusLine() {
        if (!ropeInstalled) return Component.translatable("gui.quantumindustries.gravity_winch.no_rope");
        return Component.translatable(
                "gui.quantumindustries.gravity_winch.status",
                Component.translatable(effectiveMode().translationKey()),
                Component.translatable(massTier.translationKey()),
                String.format("%.1f", currentHeight),
                availableDepth,
                String.format("%.0f", potentialEnergyJoules()))
                .append(Component.translatable("gui.quantumindustries.gravity_winch.rope",
                        String.format("%.1f", ropePayout()), MAX_SHAFT_DEPTH));
    }

    @Override
    public Direction.Axis axle() {
        return getBlockState().getValue(BlockStateProperties.AXIS);
    }

    @Override
    public boolean connectsMechanical(Direction face) {
        return face.getAxis() == axle() && effectiveMode() != Mode.LOCKED;
    }

    @Override
    public boolean allowsCrank() {
        return false;
    }

    @Override
    public int sourceDirection() { return -windingDirection; }

    @Override
    public int sourceCapacity() {
        if (ropeInstalled && effectiveMode() == Mode.RELEASING && massTier != MassTier.NONE && currentHeight > 0) {
            return massTier.releaseTorque();
        }
        return 0;
    }

    @Override
    public int requestedLoad() {
        if (ropeInstalled && effectiveMode() == Mode.WINDING && massTier != MassTier.NONE && currentHeight < availableDepth) {
            return massTier.windingLoad();
        }
        return 0;
    }

    @Override
    public double persistedAngularVelocity() {
        return effectiveMode() == Mode.LOCKED ? 0 : super.persistedAngularVelocity();
    }

    @Override
    public double maxAngularSpeed() {
        // The disengaged component has no kinetic contribution while its brake is set.
        return effectiveMode() == Mode.LOCKED ? 1e-9 : super.maxAngularSpeed();
    }

    @Override
    public double kineticInertia() {
        return 2.5 + massTier.massKg() * 0.08;
    }

    @Override
    public double kineticDrag() {
        return 0.08;
    }

    @Override
    public double staticFrictionTorque() {
        return 0.06;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("winch_mode", mode.name());
        output.putString("mass_tier", massTier.name());
        if (!installedMass.isEmpty()) output.store("installed_mass", ItemStack.CODEC, installedMass);
        output.putBoolean("mass_paid", massPaid);
        output.putBoolean("winch_rope_installed", ropeInstalled);
        if (!paidRope.isEmpty()) output.store("winch_paid_rope", ItemStack.CODEC, paidRope);
        output.putInt("available_depth", availableDepth);
        output.putDouble("current_height", currentHeight);
        output.putDouble("winch_drum_angle", drumAngle);
        output.putInt("winch_winding_direction", windingDirection);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        previousDrop = drop();
        previousPayout = ropePayout();
        try {
            mode = Mode.valueOf(input.getStringOr("winch_mode", Mode.WINDING.name()));
        } catch (IllegalArgumentException ignored) {
            mode = Mode.WINDING;
        }
        try {
            massTier = MassTier.valueOf(input.getStringOr("mass_tier", MassTier.NONE.name()));
        } catch (IllegalArgumentException ignored) {
            massTier = MassTier.NONE;
        }
        // Legacy saves retain their mechanical tier but did not record item identity or payment.
        installedMass = input.read("installed_mass", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        massPaid = !installedMass.isEmpty() && MassTier.fromItem(installedMass) == massTier
                && input.getBooleanOr("mass_paid", false);
        visualUpdateTick = level == null ? Long.MIN_VALUE : level.getGameTime();
        // Powered winches from old worlds retain their original rope, without an item refund.
        ropeInstalled = input.getBooleanOr("winch_rope_installed", massTier != MassTier.NONE);
        paidRope = ropeInstalled ? input.read("winch_paid_rope", ItemStack.CODEC)
                .filter(stack -> stack.is(Items.LEAD)).map(stack -> stack.copyWithCount(1)).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        previousDrumAngle = drumAngle;
        availableDepth = Math.clamp(input.getIntOr("available_depth", 0), 0, MAX_SHAFT_DEPTH);
        double savedHeight = input.getDoubleOr("current_height", 0.0);
        currentHeight = Double.isFinite(savedHeight) ? Math.clamp(savedHeight, 0, availableDepth) : 0;
        windingDirection = input.getIntOr("winch_winding_direction", 1) < 0 ? -1 : 1;
        drumAngle = input.getDoubleOr("winch_drum_angle", 0);
        if (!Double.isFinite(drumAngle)) drumAngle = 0;
    }
}
