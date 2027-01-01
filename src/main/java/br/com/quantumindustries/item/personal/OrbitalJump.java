package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.facility.OrbitalPowerSnapshot;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Server-owned personal orbital destinations. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class OrbitalJump extends SavedData {
    public static final int MAX_DESTINATIONS = 8, PRICE = 200, COOLDOWN = 40;
    private static final Codec<Destination> DESTINATION_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.string(1, 32).fieldOf("name").forGetter(Destination::name),
            GlobalPos.CODEC.fieldOf("position").forGetter(Destination::position)
    ).apply(i, Destination::new));
    private static final Codec<OwnerDestinations> OWNER_CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(OwnerDestinations::owner),
            DESTINATION_CODEC.listOf(0, MAX_DESTINATIONS).fieldOf("destinations").forGetter(OwnerDestinations::destinations)
    ).apply(i, OwnerDestinations::new));
    private static final SavedDataType<OrbitalJump> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "orbital_jumps"), OrbitalJump::new,
            OWNER_CODEC.listOf().xmap(OrbitalJump::new, data -> data.entries.entrySet().stream()
                    .map(entry -> new OwnerDestinations(entry.getKey(), entry.getValue())).toList()));
    private final Map<UUID, List<Destination>> entries = new HashMap<>();

    private record Destination(String name, GlobalPos position) {}
    private record OwnerDestinations(UUID owner, List<Destination> destinations) {}
    private OrbitalJump() {}
    private OrbitalJump(List<OwnerDestinations> saved) {
        for (var entry : saved) {
            var list = new ArrayList<Destination>();
            for (var destination : entry.destinations()) {
                if (list.size() == MAX_DESTINATIONS || list.stream().anyMatch(d -> d.name().equals(destination.name()))) continue;
                list.add(destination);
            }
            entries.put(entry.owner(), List.copyOf(list));
        }
    }

    private static OrbitalJump get(ServerLevel level) {
        return level.getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    private static boolean authorized(ServerPlayer user) {
        return PhaseDrive.available(user) && QuantumArmor.complete(user) && SuitMind.read(user).trained()
                && SuitMind.orbital(user).online();
    }

    public static boolean save(ServerPlayer user, String name) {
        if (!authorized(user) || !validName(name) || !PhaseDrive.safe(user, user.level(), user.blockPosition())) return false;
        var data = get(user.level());
        var list = new ArrayList<>(data.entries.getOrDefault(user.getUUID(), List.of()));
        int existing = indexOf(list, name);
        if (existing < 0 && list.size() >= MAX_DESTINATIONS) return false;
        var destination = new Destination(name, GlobalPos.of(user.level().dimension(), user.blockPosition()));
        if (existing < 0) list.add(destination); else list.set(existing, destination);
        data.entries.put(user.getUUID(), List.copyOf(list));
        data.setDirty();
        return true;
    }

    public static boolean go(ServerPlayer user, String name) {
        if (!authorized(user) || user.getCooldowns().isOnCooldown(user.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)))
            return false;
        var data = get(user.level());
        var destination = find(data.entries.getOrDefault(user.getUUID(), List.of()), name);
        if (destination == null) return false;
        var global = destination.position();
        ServerLevel world = user.level().getServer().getLevel(global.dimension());
        BlockPos feet = global.pos();
        if (world == null || !world.isInWorldBounds(feet) || !world.getWorldBorder().isWithinBounds(feet)
                || !world.mayInteract(user, feet) || !world.mayInteract(user, feet.below())
                || user.getCooldowns().isOnCooldown(user.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))) return false;
        var power = SuitMind.orbital(user);
        if (!power.online() || power.flux() < PRICE) return false;
        if (!world.hasChunkAt(feet)) world.getChunkAt(feet);
        if (!PhaseDrive.safe(user, world, feet)) return false;
        ServerLevel origin = user.level();
        BlockPos from = user.blockPosition();
        if (!PhaseDrive.move(user, world, feet, false)) return false;
        if (!OrbitalPowerSnapshot.drawFlux(origin, power.link(), user.getUUID(), PRICE)) {
            PhaseDrive.move(user, origin, from, false);
            return false;
        }
        user.getCooldowns().addCooldown(user.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), COOLDOWN);
        return true;
    }

    public static boolean remove(ServerPlayer user, String name) {
        if (!authorized(user)) return false;
        var data = get(user.level());
        var list = new ArrayList<>(data.entries.getOrDefault(user.getUUID(), List.of()));
        if (!list.removeIf(destination -> destination.name().equals(name))) return false;
        data.entries.put(user.getUUID(), List.copyOf(list));
        data.setDirty();
        return true;
    }

    private static boolean validName(String name) {
        return name.length() <= 32 && name.matches("[\\p{L}\\p{N}_-]+");
    }
    private static int indexOf(List<Destination> list, String name) {
        for (int index = 0; index < list.size(); index++) if (list.get(index).name().equals(name)) return index;
        return -1;
    }
    private static Destination find(List<Destination> list, String name) {
        int index = indexOf(list, name);
        return index < 0 ? null : list.get(index);
    }

    private static SuggestionProvider<net.minecraft.commands.CommandSourceStack> suggestions() {
        return (context, builder) -> {
            if (context.getSource().getPlayer() instanceof ServerPlayer player) {
                get(player.level()).entries.getOrDefault(player.getUUID(), List.of())
                        .forEach(destination -> builder.suggest(destination.name()));
            }
            return builder.buildFuture();
        };
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var names = suggestions();
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("quantum_jump")
                .then(net.minecraft.commands.Commands.literal("list").executes(context -> {
                    var user = context.getSource().getPlayerOrException();
                    if (!authorized(user)) return fail(context.getSource());
                    get(user.level()).entries.getOrDefault(user.getUUID(), List.of()).forEach(destination ->
                            context.getSource().sendSuccess(() -> Component.translatable(
                                    "commands.quantumindustries.orbital_jump.entry", destination.name(),
                                    destination.position().dimension().identifier(), destination.position().pos().toShortString()), false));
                    return 1;
                }))
                .then(net.minecraft.commands.Commands.literal("save").then(net.minecraft.commands.Commands.argument("name", StringArgumentType.word())
                        .suggests(names)
                        .executes(context -> result(context.getSource(), save(context.getSource().getPlayerOrException(),
                                StringArgumentType.getString(context, "name")), "saved"))))
                .then(net.minecraft.commands.Commands.literal("go").then(net.minecraft.commands.Commands.argument("name", StringArgumentType.word())
                        .suggests(names).executes(context -> result(context.getSource(), go(context.getSource().getPlayerOrException(),
                                StringArgumentType.getString(context, "name")), "arrived"))))
                .then(net.minecraft.commands.Commands.literal("remove").then(net.minecraft.commands.Commands.argument("name", StringArgumentType.word())
                        .suggests(names).executes(context -> result(context.getSource(), remove(context.getSource().getPlayerOrException(),
                                StringArgumentType.getString(context, "name")), "removed")))));
    }

    private static int fail(net.minecraft.commands.CommandSourceStack source) {
        source.sendFailure(Component.translatable("commands.quantumindustries.orbital_jump.failed"));
        return 0;
    }
    private static int result(net.minecraft.commands.CommandSourceStack source, boolean success, String key) {
        if (!success) return fail(source);
        source.sendSuccess(() -> Component.translatable("commands.quantumindustries.orbital_jump." + key), false);
        return 1;
    }
}
