package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.facility.OrbitalPowerSnapshot;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import static br.com.quantumindustries.item.personal.PhaseDrive.tr;

/** A three-state first-order Markov model, distilled locally at the Matrioshka.
 * Only server observations enter the model. Moving or replacing a chestplate does not transfer it. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class SuitMind extends SavedData {
    public enum Task {
        TRAVEL(8, 32, 96), MINING(16, 80, 256), GUARD(6, 24, 72);
        private final int[] levels;
        Task(int... levels) { this.levels = levels; }
        public int target(int rank) { return levels[Math.clamp(rank, 0, 2)]; }
        public int rank(int count, boolean calibrated) {
            if (calibrated && count >= levels[2]) return 3;
            if (count >= levels[1]) return 2;
            return count >= levels[0] ? 1 : 0;
        }
        public Component title() { return tr("task" + ordinal()); }
    }
    private static final Identifier SPEED = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "suit_mining");
    private static final List<Integer> BLANK = List.of(0,0,0, 0,0,0, 0,0,0);
    private static final Profile EMPTY = new Profile(new UUID(0, 0), false, List.of(0,0,0), BLANK, -1, -1);
    private static final Codec<Profile> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("user").forGetter(Profile::id),
            Codec.BOOL.fieldOf("trained").forGetter(Profile::trained),
            Codec.intRange(0, 256).listOf(3, 3).fieldOf("counts").forGetter(Profile::counts),
            Codec.intRange(0, 128).listOf(9, 9).fieldOf("transitions").forGetter(Profile::matrix),
            Codec.intRange(-1, 2).fieldOf("previous").forGetter(Profile::previous),
            Codec.LONG.fieldOf("jump").forGetter(Profile::lastJump)
    ).apply(i, Profile::new));
    private static final SavedDataType<SuitMind> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "suit_mind"), SuitMind::new,
            CODEC.listOf().xmap(SuitMind::new, db -> List.copyOf(db.profiles.values())));
    private final Map<UUID, Profile> profiles = new HashMap<>();
    private static final Map<UUID, CachedPower> ORBITAL = new HashMap<>();
    private static final Map<UUID, Long> OVERDRIVE_PAID = new HashMap<>();
    private static final Map<UUID, Long> OVERDRIVE_EMPTY = new HashMap<>();
    private record CachedPower(ServerLevel level, long checked, OrbitalPowerSnapshot snapshot) {}

    public static int range(int rank) {
        return switch (rank) {
            case 3 -> 128; case 2 -> 96; case 1 -> 80; default -> PhaseDrive.SUIT_RANGE;
        };
    }

    public record Profile(UUID id, boolean trained, List<Integer> counts, List<Integer> matrix, int previous, long lastJump) {
        public int count(Task t) { return counts.get(t.ordinal()); }
        public int rank(Task t) { return t.rank(count(t), trained); }
        public int range() { return SuitMind.range(rank(Task.TRAVEL)); }
        public int prediction() {
            if (!trained || previous < 0) return -1;
            int best = -1, total = 0, largest = 0;
            for (int i = 0; i < 3; i++) {
                int weight = matrix.get(3 * previous + i);
                total += weight;
                if (weight > largest) { largest = weight; best = i; }
            }
            return total >= 4 && largest * 2 > total ? best : -1;
        }
        public boolean predicts(Task t) { return prediction() == t.ordinal(); }
        public int delay() { return predicts(Task.TRAVEL) ? 4 : 10; }
        public int speed() { return 25 * rank(Task.MINING) + (predicts(Task.MINING) ? 50 : 0); }
        public int protection() { return 10 * rank(Task.GUARD) + (predicts(Task.GUARD) ? 10 : 0); }

        // Decay the source row independently, so recent changes of routine can outweigh old habits.
        public Profile observe(UUID user, Task task, long now) {
            if (task == Task.TRAVEL && lastJump >= 0 && now >= lastJump && now - lastJump < 40) return this;
            int to = task.ordinal();
            var next = new ArrayList<>(counts);
            next.set(to, Math.min(task.target(2), count(task) + 1));
            var weights = new ArrayList<>(matrix);
            if (previous >= 0) {
                int row = 3 * previous;
                int n = weights.get(row) + weights.get(row + 1) + weights.get(row + 2);
                if (n >= 24) for (int j = row; j < row + 3; j++) weights.set(j, weights.get(j) / 2);
                weights.set(row + to, weights.get(row + to) + 1);
            }
            return new Profile(user, trained, List.copyOf(next), List.copyOf(weights), to, task == Task.TRAVEL ? now : lastJump);
        }
    }
    private SuitMind() {}
    private SuitMind(List<Profile> list) { for (Profile p : list) profiles.put(p.id, p); }
    private static SuitMind get(ServerPlayer user) {
        return user.level().getServer().getDataStorage().computeIfAbsent(TYPE);
    }
    public static Profile read(ServerPlayer user) { return get(user).profiles.getOrDefault(user.getUUID(), EMPTY); }

    public static OrbitalPowerSnapshot orbital(ServerPlayer user) {
        long now = user.level().getGameTime();
        var cached = ORBITAL.get(user.getUUID());
        if (cached == null || cached.level() != user.level() || now - cached.checked() >= 5) {
            var snapshot = OrbitalPowerSnapshot.best(user.level(), user.getUUID());
            cached = new CachedPower(user.level(), now, snapshot);
            ORBITAL.put(user.getUUID(), cached);
        }
        return cached.snapshot();
    }

    public static OrbitalPowerSnapshot orbital(ServerLevel level, UUID owner) {
        if (owner == null) return OrbitalPowerSnapshot.OFFLINE;
        long now = level.getGameTime();
        var cached = ORBITAL.get(owner);
        if (cached == null || cached.level() != level || now - cached.checked() >= 5) {
            var snapshot = OrbitalPowerSnapshot.best(level, owner);
            cached = new CachedPower(level, now, snapshot);
            ORBITAL.put(owner, cached);
        }
        return cached.snapshot();
    }

    public static int effectiveRank(ServerPlayer user, Task task) {
        var profile = read(user);
        return profile.trained() && QuantumArmor.complete(user) && profile.rank(task) == 3 && overdriveAvailable(user)
                ? 4 : profile.rank(task);
    }

    private static boolean overdriveAvailable(ServerPlayer user) {
        long second = user.level().getGameTime() / 20;
        if (OVERDRIVE_EMPTY.getOrDefault(user.getUUID(), Long.MIN_VALUE) == second) return false;
        return orbital(user).online() && orbital(user).flux() >= 20;
    }

    /** Called only after a rank-four effect has actually changed the world or equipment. */
    public static boolean payOverdrive(ServerPlayer user) {
        long second = user.level().getGameTime() / 20;
        if (OVERDRIVE_PAID.getOrDefault(user.getUUID(), Long.MIN_VALUE) == second) return true;
        var snapshot = orbital(user);
        if (!snapshot.online() || !OrbitalPowerSnapshot.drawFlux(user.level(), snapshot.link(), user.getUUID(), 20)) {
            OVERDRIVE_EMPTY.put(user.getUUID(), second);
            return false;
        }
        OVERDRIVE_PAID.put(user.getUUID(), second);
        return true;
    }

    private static void save(ServerPlayer user, Profile p) {
        var db = get(user);
        db.profiles.put(p.id, p);
        db.setDirty();
    }
    public static boolean train(ServerPlayer user) {
        var p = read(user);
        if (p.trained || !QuantumArmor.complete(user)) return false;
        save(user, new Profile(user.getUUID(), true, p.counts, p.matrix, p.previous, p.lastJump));
        user.sendOverlayMessage(tr("online"));
        return true;
    }
    private static void learn(ServerPlayer user, Task task) {
        if (user.isCreative() || user.isSpectator() || !user.isAlive() || !QuantumArmor.complete(user)) return;
        var p = read(user);
        var next = p.observe(user.getUUID(), task, user.level().getGameTime());
        if (next == p) return;
        save(user, next);
        if (next.rank(task) > p.rank(task))
            user.sendSystemMessage(tr("rank", task.title(), next.rank(task)));
    }
    static void traveled(ServerPlayer user, double distanceSquared) {
        if (distanceSquared >= 64) learn(user, Task.TRAVEL);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void mine(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer user) || !event.getState().is(Tags.Blocks.ORES)
                || event.getDrops().isEmpty() || event.getDrops().stream()
                .anyMatch(drop -> drop.getItem().is(event.getState().getBlock().asItem()))) return;
        if (effectiveRank(user, Task.MINING) == 4) payOverdrive(user);
        learn(user, Task.MINING);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void defend(LivingDeathEvent event) {
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer user)
            learn(user, Task.GUARD);
    }
    @SubscribeEvent public static void absorb(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer user) || user.isSpectator() || !QuantumArmor.complete(user)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) return;
        int rank = effectiveRank(user, Task.GUARD);
        int reduction = 10 * rank + (read(user).predicts(Task.GUARD) ? 10 : 0);
        if (reduction > 0) {
            event.setAmount(event.getAmount() * (100 - reduction) / 100f);
            if (rank == 4) payOverdrive(user);
        }
    }
    @SubscribeEvent public static void update(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer user)) return;
        var attr = user.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (attr == null) return;
        boolean equipped = user.isAlive() && !user.isSpectator() && QuantumArmor.complete(user);
        var old = attr.getModifier(SPEED);
        if (!equipped && old == null) return;
        int speed = equipped ? effectiveSpeed(user) : 0;
        if (speed == 0) {
            if (old != null) attr.removeModifier(SPEED);
        } else if (old == null || old.amount() != speed / 100.0)
            attr.addOrUpdateTransientModifier(new AttributeModifier(SPEED, speed / 100.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static int effectiveSpeed(ServerPlayer user) {
        int rank = effectiveRank(user, Task.MINING);
        return 25 * rank + (read(user).predicts(Task.MINING) ? 50 : 0);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        ORBITAL.remove(event.getEntity().getUUID());
        OVERDRIVE_PAID.remove(event.getEntity().getUUID());
        OVERDRIVE_EMPTY.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        ORBITAL.clear();
        OVERDRIVE_PAID.clear();
        OVERDRIVE_EMPTY.clear();
    }
}
