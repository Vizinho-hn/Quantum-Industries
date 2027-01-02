package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.item.personal.QuantumArmor;
import br.com.quantumindustries.item.personal.SuitMind;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** One pre-paid rescue moves the actual player. No inventory, XP or player snapshot is ever saved here. */
public final class ReconstructionChamber extends Facility implements OperatingCurve.Instrument {
    public static final int LIMIT = 3, ORBITAL_LIMIT = 9, ORBITAL_PRICE = 20_000,
            BIND = 10, UNBIND = 11, RECHARGE = 12, PRICE = 50;
    private static final String SERIAL = "phase_link";
    private ItemStack matrix = ItemStack.EMPTY;
    private UUID serial;
    private boolean cold, linked, inTransit;
    private int stored, stock, rescues;
    private long pulse = -1;

    ReconstructionChamber(BlockPos pos, BlockState state) { super(pos, state); }
    public static int settingsCount() { return 9; }
    @Override public int settings() { return settingsCount(); }
    @Override public int duration() { return 2400; }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return cold; }
    public boolean coupled() { return cold && fins() == 2; }
    public int stored() { return stored; }
    public int rescues() { return rescues; }
    public boolean linked() { return linked; }
    private int rescueLimit() {
        boolean online = level instanceof ServerLevel server && owner != null && SuitMind.orbital(server, owner).online();
        return Math.max(stored, online ? ORBITAL_LIMIT : LIMIT);
    }
    public BlockPos landing() { return worldPosition.relative(front().getOpposite()).above(); }
    public int workGas() { return coupled() ? 12 : 8; }
    public int workEnergy() { return 240; }
    public int remaining() { return Math.ceilDiv(duration() - (matrix.isEmpty() ? 0 : progress), curve().percent()); }
    public float flash(float partial) {
        return pulse < 0 || level == null ? 0 : Math.clamp(1 - (level.getGameTime() - pulse + partial) / 40f, 0f, 1f);
    }
    @Override public List<ItemStack> workInProgress() {
        return matrix.isEmpty() ? List.of() : List.of(matrix.copy());
    }
    @Override public boolean hasClear() { return !enabled && !matrix.isEmpty(); }
    @Override public int comparator() { return complete() && enabled && linked ? Math.min(15, 5 * stored) : 0; }

    // Normalized power of a narrow resonance near the selected center. The game sets its width.
    public static int response(int frequency, boolean cooled) {
        double detuning = (frequency - 320.0) / 64.0;
        return (int) Math.round((cooled ? 100 : 91) / (1 + detuning * detuning));
    }
    public static OperatingCurve model(int step, boolean cooled) {
        int frequency = 280 + 10 * Math.clamp(step, 0, settingsCount() - 1);
        return new OperatingCurve(160, 480, frequency, tr("echo.frequency", frequency),
                f -> response(f, cooled));
    }
    @Override public OperatingCurve curve() { return model(mode, coupled()); }

    @Override protected Blueprint layout() {
        var b = new Blueprint.Builder(worldPosition, front(), 3, 4);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, frame);
        b.add(0, 0, 1, ModBlocks.RETURN_PAD.get(), SOUTH);
        b.add(0, 0, 2, ModBlocks.FE_INLET.get(), NORTH);
        b.add(-1, 0, 1, frame);
        b.add(1, 0, 1, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        for (int side : new int[]{-1, 1}) {
            for (int y = 0; y <= 3; y++) b.add(side, y, 2, frame);
            b.add(side, 3, 1, frame);
            b.extra(side, 3, 0, ModBlocks.COOLING_FIN.get());
        }
        for (int y = 1; y <= 2; y++) {
            b.air(0, y, 0);
            b.air(0, y, 1);
            b.add(-1, y, 1, ModBlocks.PHASE_COIL.get(), EAST);
            b.add(1, y, 1, ModBlocks.PHASE_COIL.get(), WEST);
            b.add(0, y, 2, ModBlocks.PULSE_WINDOW.get(), SOUTH);
        }
        b.add(0, 3, 2, frame);
        b.add(0, 3, 1, ModBlocks.ECHO_EMITTER.get(), SOUTH);
        return b.build();
    }

    private GlobalPos site() { return GlobalPos.of(level.dimension(), worldPosition); }
    private boolean matches(RecoveryLedger.Link link) {
        return link != null && link.serial().equals(serial) && ownedBy(link.owner()) && link.site().equals(site());
    }
    public boolean wearsLinkedSuit(ServerPlayer user) {
        return serial != null && ownedBy(user.getUUID()) && QuantumArmor.complete(user)
                && matches(RecoveryLedger.get(user.level()).current(owner))
                && serial.toString().equals(PhaseDrive.tag(user.getItemBySlot(EquipmentSlot.CHEST)).getStringOr(SERIAL, ""));
    }
    private void revoke(ServerLevel world) {
        if (serial != null) RecoveryLedger.get(world).revoke(owner, site(), serial);
        serial = null;
        linked = false;
    }
    @Override protected boolean option(ServerPlayer user, int code) {
        if (code < settings()) { mode = code; return true; }
        if (code == settings()) { cold = !cold; return true; }
        var world = user.level();
        if (code == UNBIND) {
            if (serial == null) return false;
            var plate = user.getItemBySlot(EquipmentSlot.CHEST);
            if (serial.toString().equals(PhaseDrive.tag(plate).getStringOr(SERIAL, "")))
                CustomData.update(DataComponents.CUSTOM_DATA, plate, t -> t.remove(SERIAL));
            revoke(world);
            user.sendOverlayMessage(PhaseDrive.tr("revoked"));
            return true;
        }
        if (code != BIND && code != RECHARGE) return false;
        refresh(world);
        if (!complete()) return false;
        if (code == BIND) {
            if (!QuantumArmor.complete(user)) { user.sendOverlayMessage(PhaseDrive.tr("incomplete")); return false; }
            serial = RecoveryLedger.get(world).issue(owner, site());
            linked = true;
            var plate = user.getItemBySlot(EquipmentSlot.CHEST);
            CustomData.update(DataComponents.CUSTOM_DATA, plate, tag -> tag.putString(SERIAL, serial.toString()));
            user.sendOverlayMessage(PhaseDrive.tr("paired", worldPosition.toShortString()));
            return true;
        }
        var device = PhaseDrive.select(user);
        if (device.isEmpty()) { user.sendOverlayMessage(PhaseDrive.tr("missing")); return false; }
        int before = PhaseDrive.charge(device), max = PhaseDrive.capacity(device);
        if (before == max) { user.sendOverlayMessage(PhaseDrive.tr("full")); return false; }
        int n = Math.min(max - before, charge() / PRICE);
        if (n <= 0) { user.sendOverlayMessage(PhaseDrive.tr("power", PRICE)); return false; }
        pay(n * PRICE, 0);
        PhaseDrive.charge(device, before + n);
        sample();
        user.sendOverlayMessage(PhaseDrive.tr("battery", before + n, max));
        return true;
    }

    /** Explicit return and lethal damage are the only reasons to wake a distant base. A forged
     * item cannot request chunk loads. Load at most the 3x3 footprint of a known, bound controller. */
    public static boolean recall(ServerPlayer actor, boolean rescue) {
        if (actor.isRemoved() || actor.isSpectator() || !actor.mayBuild() || !QuantumArmor.complete(actor)
                || actor.isPassenger() || actor.isVehicle()) return false;
        var link = RecoveryLedger.get(actor.level()).current(actor.getUUID());
        if (link == null || !link.serial().toString().equals(
                PhaseDrive.tag(actor.getItemBySlot(EquipmentSlot.CHEST)).getStringOr(SERIAL, ""))) return false;
        var world = actor.level().getServer().getLevel(link.site().dimension());
        var pos = link.site().pos();
        if (world == null || !world.isInWorldBounds(pos) || !world.getWorldBorder().isWithinBounds(pos)
                || !world.mayInteract(actor, pos)) return false;
        if (!world.hasChunkAt(pos)) world.getChunkAt(pos);
        if (!(world.getBlockEntity(pos) instanceof ReconstructionChamber chamber)
                || !chamber.matches(link) || !chamber.enabled || chamber.inTransit || chamber.isRemoved()
                || rescue && chamber.stored == 0) return false;
        for (var cell : chamber.plan().cells()) {
            if (!world.isInWorldBounds(cell.pos()) || !world.getWorldBorder().isWithinBounds(cell.pos())) return false;
            if (!world.hasChunkAt(cell.pos())) world.getChunkAt(cell.pos());
        }
        chamber.refresh(world);
        if (!chamber.complete()) return false;
        chamber.inTransit = true;
        try {
            if (!PhaseDrive.move(actor, world, chamber.landing(), rescue, chamber.front().toYRot(), 0)) return false;
            if (rescue) {
                chamber.stored--;
                chamber.rescues++;
                actor.sendOverlayMessage(PhaseDrive.tr("saved", chamber.stored, chamber.rescueLimit()));
                var orbital = SuitMind.orbital(actor);
                if (orbital.online()) {
                    PhaseDrive.charge(actor.getItemBySlot(EquipmentSlot.CHEST), PhaseDrive.SUIT);
                    NaniteSwarm.refillForRescue(actor);
                    actor.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 3));
                    actor.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 2));
                }
            }
            chamber.pulse = world.getGameTime();
            chamber.changed();
            return true;
        } finally {
            chamber.inTransit = false;
        }
    }

    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(matrix);
        matrix = ItemStack.EMPTY;
        progress = 0;
        return true;
    }
    @Override protected void sample() {
        super.sample();
        var hatch = port(MATERIAL_INLET);
        int n = hatch == null ? 0 : hatch.stock().getCount();
        boolean active = serial != null && level instanceof ServerLevel world
                && matches(RecoveryLedger.get(world).current(owner));
        if (linked != active || n != stock) {
            linked = active;
            stock = n;
            changed();
        }
    }
    @Override protected Condition operate(ServerLevel server) {
        var orbital = owner == null ? null : SuitMind.orbital(server, owner);
        if (matrix.isEmpty() && orbital != null && orbital.online() && stored < ORBITAL_LIMIT) {
            if (OrbitalPowerSnapshot.drawFlux(server, orbital.link(), owner, ORBITAL_PRICE)) {
                stored++;
                cycles++;
                cost += ORBITAL_PRICE;
                pulse = server.getGameTime();
                changed();
                return stored == ORBITAL_LIMIT ? Condition.COMPLETE : Condition.ARMED;
            }
        }
        if (stored >= LIMIT) return Condition.COMPLETE;
        var feed = port(MATERIAL_INLET);
        if (matrix.isEmpty() && !feed.stock().is(ModItems.ECHO_MATRIX.get()))
            return stored > 0 ? Condition.ARMED : Condition.INPUT;
        var hold = payment(workEnergy(), workGas());
        if (hold != null) return hold;
        if (matrix.isEmpty()) {
            matrix = feed.pull(1);
            if (matrix.isEmpty()) return Condition.INPUT;
            progress = 0;
        }
        pay(workEnergy(), workGas());
        progress = Math.min(duration(), progress + curve().percent());
        if (progress < duration()) return Condition.RUNNING;
        matrix = ItemStack.EMPTY;
        stored++;
        cycles++;
        return stored >= LIMIT ? Condition.COMPLETE : Condition.ARMED;
    }
    @Override public Component statusDetail() {
        if (problem() == null) {
            if (condition == Condition.INPUT) return tr("echo.missing");
            if (condition == Condition.COMPLETE || condition == Condition.ARMED)
                return tr(linked ? "echo.ready" : "echo.unbound", stored, rescueLimit());
            if (running()) return tr("echo.forming", remaining() * interval());
        }
        return super.statusDetail();
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("echo.count", stored, rescueLimit(), rescues);
            case 1 -> tr("echo.stock", stock, matrix.getCount());
            case 2 -> tr("echo.power", workEnergy(), workGas());
            case 3 -> tr("echo.coils", fins(), 2);
            default -> tr(linked ? "echo.worn" : "echo.setup");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel world) {
            revoke(world);
            if (!matrix.isEmpty()) Block.popResource(world, pos, matrix);
            matrix = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (serial != null) out.store(SERIAL, UUIDUtil.CODEC, serial);
        if (!matrix.isEmpty()) out.store("matrix", ItemStack.CODEC, matrix);
        out.putInt("stored", stored);
        out.putInt("stock", stock);
        out.putInt("rescues", rescues);
        out.putBoolean("cold", cold);
        out.putLong("pulse", pulse);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        serial = in.read(SERIAL, UUIDUtil.CODEC).orElse(null);
        matrix = in.read("matrix", ItemStack.CODEC)
                .filter(s -> s.is(ModItems.ECHO_MATRIX.get()) && s.getCount() == 1).orElse(ItemStack.EMPTY);
        stored = Math.clamp(in.getIntOr("stored", 0), 0, ORBITAL_LIMIT);
        stock = Math.clamp(in.getIntOr("stock", 0), 0, 64);
        rescues = Math.max(0, in.getIntOr("rescues", 0));
        cold = in.getBooleanOr("cold", false);
        linked = in.getBooleanOr("linked", false);
        pulse = in.getLongOr("pulse", -1);
        progress = matrix.isEmpty() ? (stored > 0 ? duration() : 0) : Math.clamp(progress, 0, duration() - 1);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.remove(SERIAL);
        tag.putBoolean("linked", linked);
        return tag;
    }
}
