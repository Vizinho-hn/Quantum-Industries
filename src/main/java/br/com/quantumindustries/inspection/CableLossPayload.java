package br.com.quantumindustries.inspection;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.energy.CableLossReading;
import br.com.quantumindustries.energy.ElectricalNetworkTelemetry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record CableLossPayload(Identifier dimension, int menuId, List<CableLossReading> readings)
        implements CustomPacketPayload {
    public static final int GOGGLES = -1;
    public static final Type<CableLossPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "cable_loss"));

    public CableLossPayload {
        validateCount(menuId, readings.size());
        readings = List.copyOf(readings);
    }

    private static void validateCount(int menuId, int count) {
        if (menuId < GOGGLES || count < 0 || count > ElectricalNetworkTelemetry.TOP
                || (menuId == GOGGLES && count != 1)) {
            throw new IllegalArgumentException("Invalid cable loss payload");
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, CableLossPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeIdentifier(payload.dimension());
                buf.writeVarInt(payload.menuId());
                buf.writeVarInt(payload.readings().size());
                for (var reading : payload.readings()) {
                    buf.writeBlockPos(reading.pos());
                    buf.writeVarLong(reading.endTick());
                    buf.writeVarInt(reading.lossFe());
                }
            }, buf -> {
                var dimension = buf.readIdentifier();
                int menuId = buf.readVarInt();
                int count = buf.readVarInt();
                validateCount(menuId, count);
                var readings = new ArrayList<CableLossReading>(count);
                for (int i = 0; i < count; i++) {
                    readings.add(new CableLossReading(buf.readBlockPos(), buf.readVarLong(), buf.readVarInt()));
                }
                return new CableLossPayload(dimension, menuId, readings);
            });

    @Override public Type<CableLossPayload> type() { return TYPE; }
}
