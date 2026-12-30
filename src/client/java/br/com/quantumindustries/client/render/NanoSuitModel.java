package br.com.quantumindustries.client.render;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.QuantumArmor;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** A complete suit uses the avatar's own UVs and joints, including three-pixel arms. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class NanoSuitModel {
    private static final Fabric WIDE = new Fabric("wide", false);
    private static final Fabric SLIM = new Fabric("slim", true);
    private static SuitRelief wide, slim;

    private NanoSuitModel() {}

    private record Fabric(ClientAsset.ResourceTexture texture, PlayerModel hands) {
        Fabric(String name, boolean slim) {
            this(new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID,
                            "entity/equipment/eclipse_" + name)),
                    new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim),
                            64, 64).bakeRoot(), slim));
            hands.leftSleeve.visible = hands.rightSleeve.visible = false;
            hands.rightArm.zRot = .1f;
            hands.leftArm.zRot = -.1f;
        }
    }

    private static Fabric fabric(PlayerSkin skin) {
        return skin.model() == PlayerModelType.SLIM ? SLIM : WIDE;
    }

    // Only the transient render state changes. Unequipping restores the original skin and overlays.
    static void fit(AvatarRenderState state) {
        var skin = state.skin;
        state.skin = new PlayerSkin(fabric(skin).texture(), skin.cape(), skin.elytra(), skin.model(), skin.secure());
        state.showHat = state.showJacket = state.showExtraEars = state.showCape = false;
        state.showLeftPants = state.showRightPants = state.showLeftSleeve = state.showRightSleeve = false;
        state.headEquipment = state.chestEquipment = state.legsEquipment = state.feetEquipment = ItemStack.EMPTY;
    }

    /** Relief and lights of a complete suit, or null when the avatar wears something else. */
    static SuitRelief relief(AvatarRenderState state) {
        return state.skin.body() == WIDE.texture() ? wide : state.skin.body() == SLIM.texture() ? slim : null;
    }
    static void reload() {
        try {
            wide = new SuitRelief("wide", false);
            slim = new SuitRelief("slim", true);
        } catch (IOException error) {
            throw new UncheckedIOException("Quantum suit relief", error);
        }
    }

    @SubscribeEvent
    public static void hand(RenderArmEvent event) {
        var player = event.getPlayer();
        if (player.isInvisible() || player.isSpectator() || !QuantumArmor.complete(player)) return;
        var fabric = fabric(player.getSkin());
        var hands = fabric.hands();
        var arm = event.getArm() == HumanoidArm.RIGHT ? hands.rightArm : hands.leftArm;
        event.getSubmitNodeCollector().submitModelPart(arm, event.getPoseStack(),
                RenderTypes.entityTranslucent(fabric.texture().texturePath()), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, null);
        var relief = fabric == SLIM ? slim : wide;
        relief.submit(event.getArm() == HumanoidArm.RIGHT ? relief.rightArm : relief.leftArm, arm, event.getPoseStack(),
                event.getSubmitNodeCollector(), event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        event.setCanceled(true);
    }

    // Separate pieces leave room for the player's enabled skin overlays.
    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        var inner = new CubeDeformation(.38f);
        var suit = HumanoidModel.createArmorMeshSet(inner, new CubeDeformation(.43f));
        var helmet = HumanoidModel.createArmorMeshSet(inner, new CubeDeformation(.54f)).head();
        event.registerItem(extension(helmet), ModItems.QUANTUM_HELMET);
        event.registerItem(extension(suit.chest()), ModItems.QUANTUM_CHESTPLATE);
        event.registerItem(extension(suit.legs()), ModItems.QUANTUM_LEGGINGS);
        event.registerItem(extension(suit.feet()), ModItems.QUANTUM_BOOTS);
    }

    private static IClientItemExtensions extension(MeshDefinition mesh) {
        var fitted = new HumanoidModel<HumanoidRenderState>(LayerDefinition.create(mesh,64,32).bakeRoot());
        return new IClientItemExtensions() {
            @Override
            public Model<?> getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType type, Model original) {
                // Specialized rigs such as armor stands have their own animation state.
                return original instanceof PlayerModel ? fitted : original;
            }
        };
    }
}
