package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.facility.SuitTerminal;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Consumables are physically stored in the chestplate. Learning belongs to its wearer. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class NaniteSwarm {
    public static final int DOSE = 64, CAPACITY = 256;
    public enum Mode {
        AUTO, VEIN, BARRIER, REPAIR, OFF;
        public Component title() { return tr(name().toLowerCase(Locale.ROOT)); }
        private static Mode read(String key) {
            for (Mode mode : values()) if (mode.name().equals(key)) return mode;
            return AUTO;
        }
    }
    private static final String UNITS = "nanites", PROGRAM = "nano_mode", LAST = "nano_pulse",
            KIND = "nano_effect", SHIELD = "nano_shield", DEFLECT = "nano_deflect";
    private static final int OVERDRIVE_VEIN_BUDGET = 4, OVERDRIVE_VEIN_LIMIT = 128,
            DEFLECT_COOLDOWN = 10, OVERDRIVE_REPAIR_PERIOD = 20, OVERDRIVE_REPAIR = 8;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final WeakHashMap<ServerPlayer, Vein> JOBS = new WeakHashMap<>();
    private NaniteSwarm() {}

    public record State(int units, Mode mode, Mode effect, long started, long ready) {
        public Mode display(long now) {
            return mode != Mode.OFF && now >= started && now - started < 18 ? effect : mode;
        }
        boolean accepts(Mode action) { return units > 0 && (mode == Mode.AUTO || mode == action); }
    }
    public static State read(ItemStack plate) {
        var tag = PhaseDrive.tag(plate);
        return new State(Math.clamp(tag.getIntOr(UNITS, 0), 0, CAPACITY),
                Mode.read(tag.getStringOr(PROGRAM, "AUTO")), Mode.read(tag.getStringOr(KIND, "AUTO")),
                tag.getLongOr(LAST, -100), tag.getLongOr(SHIELD, 0));
    }
    public static Component tr(String name, Object... args) {
        return Component.translatable("item.quantumindustries.swarm." + name, args);
    }
    static void describe(ItemStack plate, Consumer<Component> lines) {
        if (!PhaseDrive.tag(plate).contains(UNITS)) { lines.accept(tr("empty")); return; }
        var s = read(plate);
        lines.accept(tr("stock", s.mode.title(), s.units, CAPACITY));
        lines.accept(tr("controls", Component.keybind("key.quantumindustries.swarm")));
    }
    private static ItemStack plate(ServerPlayer user) { return user.getItemBySlot(EquipmentSlot.CHEST); }
    private static boolean enabled(ServerPlayer user) {
        return user.isAlive() && !user.isSpectator() && QuantumArmor.complete(user);
    }
    private static void alert(ServerPlayer user) {
        var s = read(plate(user));
        user.sendOverlayMessage(tr("stock", s.mode.title(), s.units, CAPACITY));
    }
    public static void refillForRescue(ServerPlayer user) {
        var armor = plate(user);
        CustomData.update(DataComponents.CUSTOM_DATA, armor, data -> data.putInt(UNITS, CAPACITY));
    }
    public static boolean load(ServerPlayer user, InteractionHand hand) {
        if (!PhaseDrive.available(user) || !user.getItemInHand(hand).is(ModItems.NANITE_CELL.get())) return false;
        if (!QuantumArmor.complete(user)) { user.sendOverlayMessage(PhaseDrive.tr("incomplete")); return false; }
        var plate = plate(user);
        var s = read(plate);
        if (s.units + DOSE > CAPACITY) { user.sendOverlayMessage(tr("full", DOSE)); return false; }
        CustomData.update(DataComponents.CUSTOM_DATA, plate, data -> data.putInt(UNITS, s.units + DOSE));
        if (!user.isCreative()) user.getItemInHand(hand).shrink(1);
        user.level().playSound(null, user.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .7f, 1.4f);
        alert(user);
        return true;
    }
    /** A suit that already carries nanites asks the paired computer for a capsule when it runs low. */
    private static void refill(ServerPlayer user) {
        var plate = plate(user);
        var s = read(plate);
        // Another dimension is only woken for a fight. Mining and repairs wait for the link to be up.
        boolean fight = s.effect == Mode.BARRIER && user.level().getGameTime() - s.started < 200;
        if (s.mode == Mode.OFF || s.units > DOSE || !PhaseDrive.tag(plate).contains(UNITS)
                || !SuitTerminal.draw(user, ModItems.NANITE_CELL.get(), fight)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, plate, data -> data.putInt(UNITS, s.units + DOSE));
        alert(user);
    }
    public static void control(ServerPlayer user, boolean inspect) {
        if (!PhaseDrive.available(user)) return;
        if (!enabled(user)) { user.sendOverlayMessage(PhaseDrive.tr("incomplete")); return; }
        var plate = plate(user);
        if (!PhaseDrive.tag(plate).contains(UNITS)) { user.sendOverlayMessage(tr("empty")); return; }
        var s = read(plate);
        if (!inspect) {
            Mode next = Mode.values()[(s.mode.ordinal() + 1) % Mode.values().length];
            CustomData.update(DataComponents.CUSTOM_DATA, plate, tag -> {
                tag.putString(PROGRAM, next.name());
                tag.remove(LAST);
            });
            JOBS.remove(user);
        }
        alert(user);
    }
    private static void spend(ServerPlayer user, ItemStack plate, Mode action, int price, int cooldown) {
        long now = user.level().getGameTime();
        int balance = read(plate).units - price;
        CustomData.update(DataComponents.CUSTOM_DATA, plate, data -> {
            data.putInt(UNITS, balance);
            data.putLong(LAST, now);
            data.putString(KIND, action.name());
            if (cooldown > 0) data.putLong(SHIELD, now + cooldown);
        });
        if (balance == 0) user.sendOverlayMessage(tr("exhausted"));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void intercept(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer user) || !enabled(user) || user.isCreative()
                || event.getAmount() < 1 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !event.getSource().is(DamageTypeTags.IS_FALL) && (event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)
                || event.getSource().getDirectEntity() == null || event.getSource().getDirectEntity() == user)) return;
        var armor = plate(user);
        var s = read(armor);
        if (!s.accepts(Mode.BARRIER) || user.level().getGameTime() < s.ready) return;
        boolean predicted = s.mode == Mode.AUTO && SuitMind.read(user).predicts(SuitMind.Task.GUARD);
        int price = predicted ? 3 : 4;
        if (s.units < price) return;
        float damage = event.getAmount();
        float absorbed = Math.min(damage, predicted ? 20 : 12);
        if (damage <= absorbed) event.setCanceled(true);
        else event.setAmount(damage - absorbed);
        spend(user, armor, Mode.BARRIER, price, predicted ? 50 : 80);
        user.level().playSound(null, user.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, .7f, 1.55f);
        user.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, user.getX(), user.getY() + 1, user.getZ(), 18, .45, .57, .45, .03);
        if (s.units > price) user.sendOverlayMessage(tr("shield", (int)Math.ceil(absorbed), s.units - price));
    }

    // Acts on the impact: cancelling only the damage would let vanilla arrows bounce a second time.
    @SubscribeEvent public static void deflect(ProjectileImpactEvent event) {
        var projectile = event.getProjectile();
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer user)
                || user.isCreative() || projectile.getOwner() == user
                || SuitMind.effectiveRank(user, SuitMind.Task.GUARD) != 4
                || user.level().getGameTime() < PhaseDrive.tag(plate(user)).getLongOr(DEFLECT, 0)) return;
        var incoming = user.position().subtract(projectile.position());
        if (projectile.getDeltaMovement().dot(incoming) <= 0 || !SuitMind.payOverdrive(user)
                || !projectile.deflect(ProjectileDeflection.REVERSE, user, EntityReference.of(user), true)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, plate(user), data ->
                data.putLong(DEFLECT, user.level().getGameTime() + DEFLECT_COOLDOWN));
        event.setCanceled(true);
    }

    // Never keep the player as a field of a weak map value. A saved world contains no pending break requests.
    private static final class Vein {
        final ServerLevel level;
        final ItemStack tool, plate;
        final Block ore;
        final ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        final Set<BlockPos> seen = new HashSet<>();
        final long expiry;
        int left;
        Vein(ServerPlayer user, Block block, BlockPos center, int max) {
            level = user.level();
            tool = user.getMainHandItem();
            plate = plate(user);
            ore = block;
            left = max;
            expiry = level.getGameTime() + 32;
            seen.add(center.immutable());
            extend(center);
        }
        void extend(BlockPos origin) {
            for (var d : Direction.values()) {
                var next = origin.relative(d);
                if (seen.add(next)) pending.addLast(next);
            }
        }
        boolean advance(ServerPlayer user) {
            if (!PhaseDrive.available(user) || !enabled(user) || user.isShiftKeyDown() || user.isCreative()
                    || user.level() != level || level.getGameTime() > expiry || plate(user) != plate
                    || user.getMainHandItem() != tool || tool.isEmpty() || !read(plate).accepts(Mode.VEIN)) return false;
            int rankFour = SuitMind.effectiveRank(user, SuitMind.Task.MINING);
            int budget = rankFour == 4 ? Math.min(OVERDRIVE_VEIN_BUDGET, read(plate).units) : 1;
            int mined = 0;
            while (!pending.isEmpty() && mined < budget) {
                var pos = pending.removeFirst();
                if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || !user.isWithinBlockInteractionRange(pos, 0) || !user.mayInteract(level, pos)) continue;
                var state = level.getBlockState(pos);
                if (!state.is(ore) || state.hasBlockEntity() || state.getDestroySpeed(level, pos) <= 0
                        || !tool.isCorrectToolForDrops(state)) continue;
                if (!user.gameMode.destroyBlock(pos) || level.getBlockState(pos).is(ore)) continue;
                spend(user, plate, Mode.VEIN, 1, 0);
                mined++;
                if (mined == 1 && rankFour == 4 && !SuitMind.payOverdrive(user)) {
                    rankFour = 3;
                    budget = 1;
                }
                level.sendParticles(ParticleTypes.END_ROD, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5,
                        4, .22, .22, .22, .015);
                extend(pos);
                left--;
                if (mined >= budget) break;
            }
            return left > 0 && !pending.isEmpty();
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void start(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer user) || JOBS.containsKey(user) || user.isCreative()
                || user.isShiftKeyDown() || !enabled(user) || !PhaseDrive.available(user)
                || !event.getState().is(Tags.Blocks.ORES) || event.getDrops().isEmpty()
                || event.getLevel() != user.level() || !user.isWithinBlockInteractionRange(event.getPos(), 0)) return;
        var tool = user.getMainHandItem();
        if (tool.isEmpty() || tool.getItem() instanceof AreaMiningItem || !tool.isCorrectToolForDrops(event.getState())) return;
        var s = read(plate(user));
        if (!s.accepts(Mode.VEIN)) return;
        boolean predicted = s.mode == Mode.AUTO && SuitMind.read(user).predicts(SuitMind.Task.MINING);
        int rankFour = SuitMind.effectiveRank(user, SuitMind.Task.MINING);
        JOBS.put(user, new Vein(user, event.getState().getBlock(), event.getPos(),
                rankFour == 4 ? OVERDRIVE_VEIN_LIMIT : predicted ? 15 : 7));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer user)) return;
        if (user.tickCount % 40 == 20 && enabled(user) && !user.isCreative()) refill(user);
        var task = JOBS.get(user);
        if (task != null) {
            if (!task.advance(user)) JOBS.remove(user);
            return;
        }
        if (enabled(user) && !user.isCreative() && user.tickCount % OVERDRIVE_REPAIR_PERIOD == 0
                && SuitMind.effectiveRank(user, SuitMind.Task.TRAVEL) == 4) {
            // Orbital repair spends flux instead of nanites and also works on the move.
            var repaired = mostDamaged(user, 1);
            if (!repaired.isEmpty() && SuitMind.payOverdrive(user)) {
                repaired.setDamageValue(Math.max(0, repaired.getDamageValue() - OVERDRIVE_REPAIR));
                return;
            }
        }
        if (user.tickCount % 40 != 0 || !enabled(user) || user.isCreative() || user.hurtTime > 0
                || !user.onGround() || user.getDeltaMovement().horizontalDistanceSqr() > .001) return;
        var plate = plate(user);
        var s = read(plate);
        if (!s.accepts(Mode.REPAIR) || s.mode == Mode.AUTO && s.units <= 4) return;
        int restore = s.mode == Mode.AUTO && SuitMind.read(user).predicts(SuitMind.Task.TRAVEL) ? 12 : 8;
        ItemStack chosen = mostDamaged(user, s.mode == Mode.AUTO ? restore : 1);
        if (chosen.isEmpty()) return;
        chosen.setDamageValue(Math.max(0, chosen.getDamageValue() - restore));
        spend(user, plate, Mode.REPAIR, 1, 0);
        user.level().sendParticles(ParticleTypes.WAX_ON, user.getX(), user.getY() + 1, user.getZ(), 7, .27, .42, .27, .01);
    }

    private static ItemStack mostDamaged(ServerPlayer user, int least) {
        ItemStack chosen = ItemStack.EMPTY;
        double worst = 0;
        for (var slot : SLOTS) {
            var piece = user.getItemBySlot(slot);
            if (!piece.isDamaged() || piece.getDamageValue() < least) continue;
            double wear = piece.getDamageValue() / (double) piece.getMaxDamage();
            if (wear > worst) { chosen = piece; worst = wear; }
        }
        return chosen;
    }
}
