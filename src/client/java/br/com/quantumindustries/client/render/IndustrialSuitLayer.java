package br.com.quantumindustries.client.render;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Polished v3 Quantum-Suit-grade rendering for Scuba (F), Hazmat (G), and Exoskeleton (B):
 * 256x256 skins replacing vanilla armor cubes, 128x128 SuitRelief raised plates,
 * and beveled multi-part 3D packs with octagonal cylinders, cross grilles, stepped pauldrons, and glow layers.
 */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class IndustrialSuitLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final int FULL_LIGHT = 0xF000F0;
    private static final ContextKey<Worn> WORN = new ContextKey<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "industrial_suit_worn"));
    private static final PlayerModel WIDE = hands(false), SLIM = hands(true);

    private static final Identifier PACK_TEX = Identifier.fromNamespaceAndPath(
            QuantumIndustries.MODID, "textures/entity/equipment/industrial_suit_packs.png");
    private static final Identifier PACK_GLOW = Identifier.fromNamespaceAndPath(
            QuantumIndustries.MODID, "textures/entity/equipment/industrial_suit_packs_glow.png");

    private static final Map<Kind, SuitRelief> WIDE_RELIEF = new EnumMap<>(Kind.class);
    private static final Map<Kind, SuitRelief> SLIM_RELIEF = new EnumMap<>(Kind.class);

    private static final ModelPart SCUBA_BACK = scubaBack();
    private static final ModelPart SCUBA_HELM = scubaHelm();
    private static final ModelPart HAZMAT_BACK = hazmatBack();
    private static final ModelPart HAZMAT_HELM = hazmatHelm();
    private static final ModelPart EXO_BACK = exoBack();
    private static final ModelPart EXO_PAULDRON_R = exoPauldron(-1);
    private static final ModelPart EXO_PAULDRON_L = exoPauldron(1);
    private static final ModelPart EXO_HELM = exoHelm();

    private record Worn(Kind kind, boolean narrow) {}

    private IndustrialSuitLayer(AvatarRenderer<?> parent) { super(parent); }

    private static PlayerModel hands(boolean slim) {
        var hands = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot(), slim);
        hands.leftSleeve.visible = hands.rightSleeve.visible = false;
        hands.rightArm.zRot = .1f;
        hands.leftArm.zRot = -.1f;
        return hands;
    }

    private static Identifier skinAsset(Kind kind, boolean narrow) {
        return Identifier.fromNamespaceAndPath(QuantumIndustries.MODID,
                "entity/equipment/" + kind.id + "_" + (narrow ? "slim" : "wide"));
    }

    private static Identifier colorTex(Kind kind, boolean narrow) {
        return Identifier.fromNamespaceAndPath(QuantumIndustries.MODID,
                "textures/entity/equipment/" + kind.id + "_" + (narrow ? "slim" : "wide") + ".png");
    }

    private static Identifier glowTex(Kind kind, boolean narrow) {
        return Identifier.fromNamespaceAndPath(QuantumIndustries.MODID,
                "textures/entity/equipment/" + kind.id + "_" + (narrow ? "slim" : "wide") + "_glow.png");
    }

    private static Identifier reliefTex(Kind kind, boolean narrow) {
        return Identifier.fromNamespaceAndPath(QuantumIndustries.MODID,
                "textures/entity/equipment/" + kind.id + "_" + (narrow ? "slim" : "wide") + "_relief.png");
    }

    private static Kind completeKind(Avatar avatar) {
        for (Kind k : Kind.values()) {
            if (IndustrialSuitArmor.complete(avatar, k)) return k;
        }
        return null;
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        try {
            for (Kind k : Kind.values()) {
                WIDE_RELIEF.put(k, new SuitRelief(reliefTex(k, false), false));
                SLIM_RELIEF.put(k, new SuitRelief(reliefTex(k, true), true));
            }
        } catch (IOException error) {
            throw new UncheckedIOException("Industrial suit relief", error);
        }
        for (var type : event.getSkins()) {
            var player = event.getPlayerRenderer(type);
            var mannequin = event.getMannequinRenderer(type);
            if (player != null) player.addLayer(new IndustrialSuitLayer(player));
            if (mannequin != null) mannequin.addLayer(new IndustrialSuitLayer(mannequin));
        }
    }

    @SubscribeEvent
    public static void extract(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                state.setRenderData(WORN, null);
                if (avatar.isInvisible() || avatar.isSpectator()) return;
                Kind kind = completeKind(avatar);
                if (kind == null) return;
                var skin = state.skin;
                boolean narrow = skin.model() == PlayerModelType.SLIM;
                state.setRenderData(WORN, new Worn(kind, narrow));
                state.headEquipment = state.chestEquipment = state.legsEquipment = state.feetEquipment = ItemStack.EMPTY;
                state.skin = new PlayerSkin(new ClientAsset.ResourceTexture(skinAsset(kind, narrow)),
                        skin.cape(), skin.elytra(), skin.model(), skin.secure());
                state.showHat = state.showJacket = state.showExtraEars = state.showCape = false;
                state.showLeftPants = state.showRightPants = state.showLeftSleeve = state.showRightSleeve = false;
            }
        });
    }

    @SubscribeEvent
    public static void hand(RenderArmEvent event) {
        var player = event.getPlayer();
        if (player.isInvisible() || player.isSpectator()) return;
        Kind kind = completeKind(player);
        if (kind == null) return;
        boolean narrow = player.getSkin().model() == PlayerModelType.SLIM;
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        var hands = narrow ? SLIM : WIDE;
        var arm = right ? hands.rightArm : hands.leftArm;
        var relief = (narrow ? SLIM_RELIEF : WIDE_RELIEF).get(kind);
        event.getSubmitNodeCollector().submitModelPart(arm, event.getPoseStack(),
                RenderTypes.entityTranslucent(colorTex(kind, narrow)), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, null);
        if (relief != null) {
            relief.submitStaticLimb(right ? relief.rightArm : relief.leftArm, arm,
                    colorTex(kind, narrow), glowTex(kind, narrow),
                    event.getPoseStack(), event.getSubmitNodeCollector(),
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        var inner = new CubeDeformation(.38f);
        var suit = HumanoidModel.createArmorMeshSet(inner, new CubeDeformation(.43f));
        var helmet = HumanoidModel.createArmorMeshSet(inner, new CubeDeformation(.54f)).head();
        event.registerItem(extension(helmet), ModItems.SCUBA_HELMET, ModItems.HAZMAT_HELMET, ModItems.EXOSKELETON_HELMET);
        event.registerItem(extension(suit.chest()), ModItems.SCUBA_CHESTPLATE, ModItems.HAZMAT_CHESTPLATE, ModItems.EXOSKELETON_CHESTPLATE);
        event.registerItem(extension(suit.legs()), ModItems.SCUBA_LEGGINGS, ModItems.HAZMAT_LEGGINGS, ModItems.EXOSKELETON_LEGGINGS);
        event.registerItem(extension(suit.feet()), ModItems.SCUBA_BOOTS, ModItems.HAZMAT_BOOTS, ModItems.EXOSKELETON_BOOTS);
    }

    private static IClientItemExtensions extension(MeshDefinition mesh) {
        var fitted = new HumanoidModel<HumanoidRenderState>(LayerDefinition.create(mesh, 64, 32).bakeRoot());
        return new IClientItemExtensions() {
            @Override
            public Model<?> getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType type, Model original) {
                return original instanceof PlayerModel ? fitted : original;
            }
        };
    }

    // --- F: Escafandro (octagonal twin copper tanks, brass valves & bridge, U-pipe, LED, regulator & cross-grille porthole) ---
    private static ModelPart scubaBack() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        for (float cx : new float[]{-2.1f, 2.1f}) {
            // Crossed boxes approximate round copper cylinders!
            root.addOrReplaceChild("tank_x_" + cx, CubeListBuilder.create()
                    .texOffs(0, 0).addBox(cx - 1.4f, 1.8f, 2.6f, 2.8f, 7.6f, 2.0f), PartPose.ZERO);
            root.addOrReplaceChild("tank_z_" + cx, CubeListBuilder.create()
                    .texOffs(0, 0).addBox(cx - 1.0f, 1.8f, 2.2f, 2.0f, 7.6f, 2.8f), PartPose.ZERO);
            root.addOrReplaceChild("valve_" + cx, CubeListBuilder.create()
                    .texOffs(14, 0).addBox(cx - 0.9f, 0.4f, 2.7f, 1.8f, 1.4f, 1.8f), PartPose.ZERO);
        }
        // Brass top manifold bridge + cross straps + U-pipe + red LED
        root.addOrReplaceChild("bridge", CubeListBuilder.create()
                .texOffs(14, 0).addBox(-2.2f, 0.7f, 3.1f, 4.4f, 0.8f, 1.0f), PartPose.ZERO);
        root.addOrReplaceChild("strap", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-3.9f, 3.0f, 2.0f, 7.8f, 0.9f, 3.4f)
                .texOffs(24, 0).addBox(-3.9f, 7.2f, 2.0f, 7.8f, 0.9f, 3.4f), PartPose.ZERO);
        root.addOrReplaceChild("led", CubeListBuilder.create()
                .texOffs(14, 12).addBox(-0.5f, 5.1f, 4.9f, 1.0f, 1.0f, 0.5f), PartPose.ZERO);
        root.addOrReplaceChild("u_pipe", CubeListBuilder.create()
                .texOffs(44, 12).addBox(-2.1f, 9.4f, 3.1f, 4.2f, 0.9f, 0.9f), PartPose.ZERO);
        root.addOrReplaceChild("reg", CubeListBuilder.create()
                .texOffs(0, 12).addBox(-2.0f, 3.8f, -3.1f, 4.0f, 3.0f, 1.2f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart scubaHelm() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Brass porthole bezel + reflective glass + crisp cross grille
        root.addOrReplaceChild("bezel", CubeListBuilder.create()
                .texOffs(20, 12).addBox(-2.5f, -6.5f, -4.9f, 5.0f, 5.0f, 1.0f), PartPose.ZERO);
        root.addOrReplaceChild("glass", CubeListBuilder.create()
                .texOffs(34, 12).addBox(-1.6f, -5.6f, -5.15f, 3.2f, 3.2f, 0.45f), PartPose.ZERO);
        root.addOrReplaceChild("grille_v", CubeListBuilder.create()
                .texOffs(50, 12).addBox(-0.3f, -5.6f, -5.4f, 0.6f, 3.2f, 0.45f), PartPose.ZERO);
        root.addOrReplaceChild("grille_h", CubeListBuilder.create()
                .texOffs(50, 12).addBox(-1.6f, -4.3f, -5.4f, 3.2f, 0.6f, 0.45f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    // --- G: Reator (octagonal glowing cyan canister inside 4-rod steel cage + red top wire + amber visor + respirator) ---
    private static ModelPart hazmatBack() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Octagonal glowing cyan containment core
        root.addOrReplaceChild("core_x", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-2.1f, 1.9f, 2.5f, 4.2f, 7.2f, 2.2f), PartPose.ZERO);
        root.addOrReplaceChild("core_z", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-1.5f, 1.9f, 2.1f, 3.0f, 7.2f, 3.0f), PartPose.ZERO);
        // Heavy dark steel end caps
        root.addOrReplaceChild("caps", CubeListBuilder.create()
                .texOffs(18, 20).addBox(-2.7f, 1.0f, 1.9f, 5.4f, 1.1f, 3.6f)
                .texOffs(18, 20).addBox(-2.7f, 8.9f, 1.9f, 5.4f, 1.1f, 3.6f), PartPose.ZERO);
        // 4 corner steel cage rods
        for (float rx : new float[]{-2.6f, 1.8f}) {
            for (float rz : new float[]{2.0f, 4.6f}) {
                root.addOrReplaceChild("rod_" + rx + "_" + rz, CubeListBuilder.create()
                        .texOffs(38, 20).addBox(rx, 1.5f, rz, 0.8f, 8.0f, 0.8f), PartPose.ZERO);
            }
        }
        // Small red vent wire at top
        root.addOrReplaceChild("wire", CubeListBuilder.create()
                .texOffs(44, 20).addBox(-0.5f, 0.0f, 2.9f, 1.0f, 1.1f, 0.9f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart hazmatHelm() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("visor", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-3.6f, -6.9f, -4.85f, 7.2f, 4.2f, 0.9f), PartPose.ZERO);
        root.addOrReplaceChild("respirator", CubeListBuilder.create()
                .texOffs(20, 32).addBox(-1.1f, -2.5f, -4.9f, 2.2f, 1.8f, 0.8f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    // --- B: Exoesqueleto (2-tier brushed steel pauldrons + dark rack + 4 glowing green cells w/ terminals + copper bus + green visor) ---
    private static ModelPart exoBack() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("rack", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-4.4f, 1.5f, 2.0f, 8.8f, 6.8f, 2.2f), PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            float x = -3.7f + i * 2.05f;
            root.addOrReplaceChild("cell_" + i, CubeListBuilder.create()
                    .texOffs(24, 40).addBox(x, 2.4f, 3.7f, 1.2f, 4.8f, 1.4f), PartPose.ZERO);
            root.addOrReplaceChild("cap_top_" + i, CubeListBuilder.create()
                    .texOffs(20, 52).addBox(x, 1.6f, 3.7f, 1.2f, 0.8f, 1.4f), PartPose.ZERO);
            root.addOrReplaceChild("cap_bot_" + i, CubeListBuilder.create()
                    .texOffs(20, 52).addBox(x, 7.2f, 3.7f, 1.2f, 0.8f, 1.4f), PartPose.ZERO);
            root.addOrReplaceChild("cable_" + i, CubeListBuilder.create()
                    .texOffs(46, 52).addBox(x + 0.2f, 8.0f, 3.2f, 0.8f, 1.6f, 0.8f), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart exoPauldron(int side) {
        var mesh = new MeshDefinition();
        float xLo = side < 0 ? -3.8f : -1.4f;
        float xHi = side < 0 ? -3.2f : -1.2f;
        mesh.getRoot().addOrReplaceChild("pad_lo", CubeListBuilder.create()
                .texOffs(34, 40).addBox(xLo, -2.0f, -2.7f, 5.2f, 2.4f, 5.4f), PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("pad_hi", CubeListBuilder.create()
                .texOffs(28, 52).addBox(xHi, -3.5f, -2.3f, 4.4f, 1.6f, 4.6f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart exoHelm() {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("visor", CubeListBuilder.create()
                .texOffs(0, 52).addBox(-3.5f, -6.1f, -4.85f, 7.0f, 2.2f, 0.85f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                       AvatarRenderState state, float yaw, float pitch) {
        if (state.isInvisible || state.isSpectator) return;
        Worn worn = state.getRenderData(WORN);
        if (worn == null) return;
        var model = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        Kind kind = worn.kind();
        boolean narrow = worn.narrow();

        SuitRelief relief = (narrow ? SLIM_RELIEF : WIDE_RELIEF).get(kind);
        if (relief != null) {
            relief.submitStatic(model, colorTex(kind, narrow), glowTex(kind, narrow),
                    pose, collector, light, overlay);
        }

        switch (kind) {
            case SCUBA -> {
                draw(SCUBA_BACK, model.body, PACK_TEX, pose, collector, light, overlay);
                draw(SCUBA_BACK, model.body, PACK_GLOW, pose, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY);
                draw(SCUBA_HELM, model.head, PACK_TEX, pose, collector, light, overlay);
            }
            case HAZMAT -> {
                draw(HAZMAT_BACK, model.body, PACK_TEX, pose, collector, light, overlay);
                draw(HAZMAT_BACK, model.body, PACK_GLOW, pose, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY);
                draw(HAZMAT_HELM, model.head, PACK_TEX, pose, collector, light, overlay);
            }
            case EXOSKELETON -> {
                draw(EXO_BACK, model.body, PACK_TEX, pose, collector, light, overlay);
                draw(EXO_BACK, model.body, PACK_GLOW, pose, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY);
                draw(EXO_PAULDRON_R, model.rightArm, PACK_TEX, pose, collector, light, overlay);
                draw(EXO_PAULDRON_L, model.leftArm, PACK_TEX, pose, collector, light, overlay);
                draw(EXO_HELM, model.head, PACK_TEX, pose, collector, light, overlay);
                draw(EXO_HELM, model.head, PACK_GLOW, pose, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    private static void draw(ModelPart part, ModelPart joint, Identifier texture,
                             PoseStack pose, SubmitNodeCollector collector, int light, int overlay) {
        pose.pushPose();
        joint.translateAndRotate(pose);
        collector.submitModelPart(part, pose,
                texture == PACK_GLOW ? RenderTypes.eyes(texture) : RenderTypes.entityCutout(texture),
                light, overlay, null);
        pose.popPose();
    }
}
