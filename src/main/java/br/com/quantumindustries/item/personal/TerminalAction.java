package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.facility.SuitTerminal;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** No target, dimension or range comes from the client. */
public record TerminalAction(boolean pair) implements CustomPacketPayload {
    public static final Type<TerminalAction> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("quantumindustries", "suit_terminal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalAction> CODEC = StreamCodec.of(
            (b, action) -> b.writeBoolean(action.pair), b -> new TerminalAction(b.readBoolean()));
    @Override public Type<TerminalAction> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (action, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer operator) SuitTerminal.press(operator, action.pair);
        }));
    }
}
