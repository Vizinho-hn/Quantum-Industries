package br.com.quantumindustries.item.personal;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** No target, slot, range or cost comes from the client. */
public record PhaseAction(boolean recall) implements CustomPacketPayload {
    public static final Type<PhaseAction> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("quantumindustries", "phase_jump"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PhaseAction> CODEC = StreamCodec.of(
            (b, action) -> b.writeBoolean(action.recall), b -> new PhaseAction(b.readBoolean()));
    @Override public Type<PhaseAction> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (action, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer operator) PhaseDrive.jump(operator, action.recall);
        }));
    }
}
