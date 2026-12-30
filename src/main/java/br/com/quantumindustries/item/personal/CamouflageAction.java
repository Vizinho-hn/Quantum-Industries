package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.QuantumIndustries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The client may only ask to turn the camouflage on or off. */
public record CamouflageAction() implements CustomPacketPayload {
    public static final Type<CamouflageAction> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "camouflage"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CamouflageAction> CODEC = StreamCodec.unit(new CamouflageAction());
    @Override public Type<CamouflageAction> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (action, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer user) SuitAdaptation.camouflage(user);
        }));
    }
}
