package br.com.quantumindustries.relay;

import br.com.quantumindustries.QuantumIndustries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.CRC32;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** One copy for the entire save. The vault, a paper copy or a station can be lost independently. */
public final class ArrivalArchive extends SavedData {
    public static final String TEXT = "Impacto confirmado. O cofre abriu e a antena partiu. A última leitura inteira foi salva aqui. "
            + "Se encontrar este registro, reúna madeira, pedra e ferro. Monte uma oficina e descubra o que consegue mover com a água. "
            + "Guarde o registro. Quando tiver duas pontas no ar, tente devolvê-lo.";
    public static final String LABEL = "gui.quantumindustries.relay.";
    public static final int RANGE = 16;

    public record Operator(UUID id, String name) {
        public static final Codec<Operator> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Operator::id),
                Codec.string(1, 64).fieldOf("name").forGetter(Operator::name)
        ).apply(i, Operator::new));

        public static Operator of(ServerPlayer user) {
            return new Operator(user.getUUID(), user.getGameProfile().name());
        }
    }

    public record Packet(UUID world, int number, String body, long checksum) {
        static final Codec<Packet> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("world").forGetter(Packet::world),
                Codec.INT.fieldOf("number").forGetter(Packet::number),
                Codec.string(1, 2048).fieldOf("message").forGetter(Packet::body),
                Codec.LONG.fieldOf("crc32").forGetter(Packet::checksum)
        ).apply(i, Packet::new));

        static Packet first(UUID world) {
            CRC32 crc = new CRC32();
            crc.update((world + "\n01\n" + TEXT).getBytes(StandardCharsets.UTF_8));
            return new Packet(world, 1, TEXT, crc.getValue());
        }
    }

    public record Receipt(BlockPos sender, BlockPos listener, Operator sentBy, Operator returnedBy,
            int channel, long clock, long checksum) {
        static final Codec<Receipt> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("sender").forGetter(Receipt::sender),
                BlockPos.CODEC.fieldOf("listener").forGetter(Receipt::listener),
                Operator.CODEC.fieldOf("sent_by").forGetter(Receipt::sentBy),
                Operator.CODEC.fieldOf("returned_by").forGetter(Receipt::returnedBy),
                Codec.intRange(1, 16).fieldOf("channel").forGetter(Receipt::channel),
                Codec.LONG.fieldOf("clock").forGetter(Receipt::clock),
                Codec.LONG.fieldOf("crc32").forGetter(Receipt::checksum)
        ).apply(i, Receipt::new));
    }

    private static final Codec<ArrivalArchive> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("world").forGetter(a -> a.world),
            Packet.CODEC.fieldOf("record_01").forGetter(a -> a.first),
            BlockPos.CODEC.optionalFieldOf("impact").forGetter(a -> Optional.ofNullable(a.impact)),
            Receipt.CODEC.optionalFieldOf("receipt").forGetter(a -> Optional.ofNullable(a.receipt))
    ).apply(i, ArrivalArchive::new));
    private static final SavedDataType<ArrivalArchive> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "arrival"), ArrivalArchive::new, CODEC);
    private final UUID world;
    private final Packet first;
    private BlockPos impact;
    private Receipt receipt;

    private ArrivalArchive() {
        world = UUID.randomUUID();
        first = Packet.first(world);
        setDirty();
    }

    private ArrivalArchive(UUID world, Packet first, Optional<BlockPos> pos, Optional<Receipt> receipt) {
        this.world = world;
        this.first = first;
        impact = pos.orElse(null);
        this.receipt = receipt.orElse(null);
    }

    public static ArrivalArchive get(ServerLevel server) {
        return server.getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean locate(ServerLevel level, BlockPos site) {
        if (level.dimension() != Level.OVERWORLD || impact != null || !level.isInWorldBounds(site)
                || !level.getWorldBorder().isWithinBounds(site)) return false;
        impact = site.immutable();
        setDirty();
        return true;
    }

    public boolean near(ServerLevel level, BlockPos station) {
        return level.dimension() == Level.OVERWORLD && impact != null && impact.distSqr(station) <= RANGE * RANGE;
    }

    public Packet first() { return first; }
    public BlockPos impact() { return impact; }
    public Receipt receipt() { return receipt; }
    public boolean intact(Packet packet) { return first.equals(packet) && first.equals(Packet.first(world)); }
    public boolean confirmed() {
        return receipt != null && receipt.checksum() == first.checksum() && intact(first);
    }

    boolean record(ServerLevel level, BlockPos sender, BlockPos listener, Operator sent, Operator returned,
            int channel, Packet packet) {
        if (!near(level, sender) || !intact(packet) || sent == null || returned == null) return false;
        if (receipt == null) {
            receipt = new Receipt(sender.immutable(), listener.immutable(), sent, returned, channel,
                    level.getGameTime(), packet.checksum());
            setDirty();
        }
        return confirmed();
    }

    public Component diary() {
        var note = Component.translatable(LABEL + "title").append("\n")
                .append(Component.translatableWithFallback(LABEL + "text", TEXT)).append("\n")
                .append(impact == null ? Component.translatable(LABEL + "recover")
                        : Component.translatable(LABEL + "site", impact.toShortString()));
        if (confirmed()) {
            note.append("\n").append(Component.translatable(LABEL + "receipt", receipt.sentBy.name,
                    receipt.returnedBy.name, receipt.channel, receipt.clock));
        }
        return note;
    }
}
