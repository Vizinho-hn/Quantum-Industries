package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.QuantumIndustries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The client may only ask to cycle or inspect the current server-side setting. */
public record SwarmAction(boolean inspect) implements CustomPacketPayload {
    public static final Type<SwarmAction> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "swarm"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwarmAction> CODEC = StreamCodec.of(
            (out, action) -> out.writeBoolean(action.inspect), in -> new SwarmAction(in.readBoolean()));
    @Override public Type<SwarmAction> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (action, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer user) NaniteSwarm.control(user, action.inspect);
        }));
    }
}
