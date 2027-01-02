package br.com.quantumindustries.facility;

import br.com.quantumindustries.QuantumIndustries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Only a console in the End can publish an address. A plan never supplies chunk coordinates. */
public final class OrbitalLinks extends SavedData {
    public static final DeferredRegister<TicketType> TICKETS =
            DeferredRegister.create(Registries.TICKET_TYPE, QuantumIndustries.MODID);
    private static final Supplier<TicketType> COMPUTE = TICKETS.register("orbital_compute", () ->
            new TicketType(60, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

    private record Address(UUID key, UUID owner, BlockPos pos) {
        static final Codec<Address> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("key").forGetter(Address::key),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Address::owner),
                BlockPos.CODEC.fieldOf("pos").forGetter(Address::pos)
        ).apply(i, Address::new));
    }
    private static final SavedDataType<OrbitalLinks> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "orbital_links"), () -> new OrbitalLinks(List.of()),
            Address.CODEC.listOf().xmap(OrbitalLinks::new, links -> List.copyOf(links.entries.values())));
    private final Map<UUID, Address> entries = new HashMap<>();

    private OrbitalLinks(List<Address> saved) {
        for (var address : saved) entries.put(address.key(), address);
    }
    static OrbitalLinks get(ServerLevel level) {
        return level.getServer().getDataStorage().computeIfAbsent(TYPE);
    }
    UUID publish(UUID key, UUID owner, BlockPos pos) {
        if (key != null && new Address(key, owner, pos).equals(entries.get(key))) return key;
        UUID id = UUID.randomUUID();
        entries.put(id, new Address(id, owner, pos.immutable()));
        setDirty();
        return id;
    }
    void revoke(UUID key, UUID owner, BlockPos pos) {
        if (key != null && entries.remove(key, new Address(key, owner, pos))) setDirty();
    }
    boolean matches(UUID key, UUID owner) {
        var addr = entries.get(key);
        return addr != null && addr.owner.equals(owner);
    }
    List<UUID> owned(UUID owner) {
        return entries.values().stream().filter(address -> address.owner.equals(owner)).map(Address::key).toList();
    }
    MatrioshkaBrain resolve(ServerLevel level, UUID key, UUID owner, boolean wake) {
        if (!matches(key, owner)) return null;
        var end = level.getServer().getLevel(Level.END);
        var pos = entries.get(key).pos;
        if (end == null || !end.isInWorldBounds(pos) || !end.getWorldBorder().isWithinBounds(pos)) return null;
        // Radius 3 gives entity ticks in the 3x3 chunks occupied by the 31x31 array.
        if (wake) end.getChunkSource().addTicketWithRadius(COMPUTE.get(), ChunkPos.containing(pos), 3);
        if (!end.hasChunkAt(pos) || !end.isPositionEntityTicking(pos)) return null;
        return end.getBlockEntity(pos) instanceof MatrioshkaBrain brain && brain.ownedBy(owner)
                && key.equals(brain.linkKey()) && !brain.isRemoved() ? brain : null;
    }
}
