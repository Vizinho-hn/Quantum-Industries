package br.com.quantumindustries.client.render;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/** Draws each worn piece of the diving suit, the reactor suit and the exoskeleton with its own 3D model. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class IndustrialSuitLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final ContextKey<Worn> WORN = new ContextKey<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "industrial_suit_worn"));
    private static final PlayerModel WIDE = hands(false), SLIM = hands(true);
    private static final Map<Kind, IndustrialSuitModel> WIDE_SUITS = new EnumMap<>(Kind.class), SLIM_SUITS = new EnumMap<>(Kind.class);

    private record Worn(Map<ArmorType, Kind> pieces, boolean slim) {}

    private IndustrialSuitLayer(AvatarRenderer<?> parent) { super(parent); }

    private static PlayerModel hands(boolean slim) {
        var hands = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot(), slim);
        hands.rightArm.zRot = .1f;
        hands.leftArm.zRot = -.1f;
        return hands;
    }

    private static IndustrialSuitModel model(Kind kind, boolean slim) { return (slim ? SLIM_SUITS : WIDE_SUITS).get(kind); }

    private static Kind worn(Avatar avatar, EquipmentSlot slot) {
        return avatar.getItemBySlot(slot).getItem() instanceof IndustrialSuitArmor armor ? armor.kind() : null;
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        var resources = Minecraft.getInstance().getResourceManager();
        try {
            for (var kind : Kind.values()) {
                WIDE_SUITS.put(kind, IndustrialSuitModel.load(resources, kind, false));
                SLIM_SUITS.put(kind, IndustrialSuitModel.load(resources, kind, true));
            }
        } catch (IOException error) {
            throw new UncheckedIOException("Industrial suit model", error);
        }
        for (var type : event.getSkins()) {
            var player = event.getPlayerRenderer(type);
            var mannequin = event.getMannequinRenderer(type);
            if (player != null) player.addLayer(new IndustrialSuitLayer(player));
            if (mannequin != null) mannequin.addLayer(new IndustrialSuitLayer(mannequin));
        }
    }

    /** The model takes the place of the flat armor and of the outer skin layer under each piece. */
    @SubscribeEvent
    public static void extract(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                state.setRenderData(WORN, null);
                if (avatar.isInvisible() || avatar.isSpectator()) return;
                var pieces = new EnumMap<ArmorType, Kind>(ArmorType.class);
                Kind head = worn(avatar, EquipmentSlot.HEAD), chest = worn(avatar, EquipmentSlot.CHEST),
                        legs = worn(avatar, EquipmentSlot.LEGS), feet = worn(avatar, EquipmentSlot.FEET);
                if (head != null) {
                    pieces.put(ArmorType.HELMET, head);
                    state.headEquipment = ItemStack.EMPTY;
                    state.showHat = state.showExtraEars = false;
                }
                if (chest != null) {
                    pieces.put(ArmorType.CHESTPLATE, chest);
                    state.chestEquipment = ItemStack.EMPTY;
                    state.showJacket = state.showLeftSleeve = state.showRightSleeve = state.showCape = false;
                }
                if (legs != null) {
                    pieces.put(ArmorType.LEGGINGS, legs);
                    state.legsEquipment = ItemStack.EMPTY;
                    state.showLeftPants = state.showRightPants = false;
                }
                if (feet != null) {
                    pieces.put(ArmorType.BOOTS, feet);
                    state.feetEquipment = ItemStack.EMPTY;
                }
                if (!pieces.isEmpty()) state.setRenderData(WORN, new Worn(pieces, state.skin.model() == PlayerModelType.SLIM));
            }
        });
    }

    @SubscribeEvent
    public static void hand(RenderArmEvent event) {
        var player = event.getPlayer();
        if (player.isInvisible() || player.isSpectator()) return;
        var kind = worn(player, EquipmentSlot.CHEST);
        if (kind == null) return;
        boolean slim = player.getSkin().model() == PlayerModelType.SLIM, right = event.getArm() == HumanoidArm.RIGHT;
        var hands = slim ? SLIM : WIDE;
        model(kind, slim).submit(ArmorType.CHESTPLATE, right ? IndustrialSuitModel.Joint.RIGHT_ARM : IndustrialSuitModel.Joint.LEFT_ARM,
                right ? hands.rightArm : hands.leftArm, event.getPoseStack(), event.getSubmitNodeCollector(),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        event.setCanceled(true);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch) {
        if (state.isInvisible || state.isSpectator) return;
        var worn = state.getRenderData(WORN);
        if (worn == null) return;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        worn.pieces().forEach((piece, kind) ->
                model(kind, worn.slim()).submit(piece, getParentModel(), pose, collector, light, overlay));
    }
}
