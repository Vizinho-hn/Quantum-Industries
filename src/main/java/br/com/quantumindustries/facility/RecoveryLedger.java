package br.com.quantumindustries.facility;

import br.com.quantumindustries.QuantumIndustries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Each operator has one live destination in this save. The armor never supplies a destination. */
final class RecoveryLedger extends SavedData {
    record Link(UUID owner, GlobalPos site, UUID serial) {
        static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Link::owner),
                GlobalPos.CODEC.fieldOf("site").forGetter(Link::site),
                UUIDUtil.CODEC.fieldOf("serial").forGetter(Link::serial)
        ).apply(i, Link::new));
    }

    private static final SavedDataType<RecoveryLedger> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "reconstruction"), RecoveryLedger::new,
            Link.CODEC.listOf().xmap(RecoveryLedger::new, db -> List.copyOf(db.links.values())));
    private static final SavedDataType<RecoveryLedger> TERMINALS = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "suit_terminals"), RecoveryLedger::new,
            Link.CODEC.listOf().xmap(RecoveryLedger::new, db -> List.copyOf(db.links.values())));
    private static final SavedDataType<RecoveryLedger> HOMES = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "home_batteries"), RecoveryLedger::new,
            Link.CODEC.listOf().xmap(RecoveryLedger::new, db -> List.copyOf(db.links.values())));
    private final Map<UUID, Link> links = new HashMap<>();
    private RecoveryLedger() {}
    private RecoveryLedger(List<Link> entries) {
        for (Link entry : entries) links.put(entry.owner, entry);
    }
    static RecoveryLedger get(ServerLevel world) {
        return world.getServer().getDataStorage().computeIfAbsent(TYPE);
    }
    static RecoveryLedger terminals(ServerLevel world) {
        return world.getServer().getDataStorage().computeIfAbsent(TERMINALS);
    }
    static RecoveryLedger homes(ServerLevel world) {
        return world.getServer().getDataStorage().computeIfAbsent(HOMES);
    }
    Link current(UUID owner) { return links.get(owner); }
    boolean serves(GlobalPos site) { return links.values().stream().anyMatch(link -> link.site.equals(site)); }
    void clear(GlobalPos site) {
        if (links.values().removeIf(link -> link.site.equals(site))) setDirty();
    }
    UUID issue(UUID owner, GlobalPos site) {
        var link = new Link(owner, site, UUID.randomUUID());
        links.put(owner, link);
        setDirty();
        return link.serial;
    }
    void revoke(UUID owner, GlobalPos site, UUID serial) {
        if (links.remove(owner, new Link(owner, site, serial))) setDirty();
    }
}
