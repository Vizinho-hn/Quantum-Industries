package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record PersonalEquipmentAction(boolean backpack) implements CustomPacketPayload {
    public static final Type<PersonalEquipmentAction> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("quantumindustries", "personal_equipment_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PersonalEquipmentAction> CODEC = StreamCodec.of(
            (buffer, action) -> buffer.writeBoolean(action.backpack),
            buffer -> new PersonalEquipmentAction(buffer.readBoolean()));

    @Override public Type<PersonalEquipmentAction> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (action, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                    || player.containerMenu != player.inventoryMenu) return;
            if (action.backpack) {
                PersonalStorageItem.openEquipped(player);
            } else {
                var stack = player.getItemBySlot(EquipmentSlot.HEAD);
                if (stack.is(ModItems.MINING_HELMET.get()) && !player.getCooldowns().isOnCooldown(stack)) {
                    player.getCooldowns().addCooldown(stack, 5);
                    MiningHelmetItem.toggle(player, stack);
                    player.connection.send(new ClientboundSetEquipmentPacket(player.getId(),
                            List.of(Pair.of(EquipmentSlot.HEAD, stack.copy()))));
                }
            }
        }));
    }
}
