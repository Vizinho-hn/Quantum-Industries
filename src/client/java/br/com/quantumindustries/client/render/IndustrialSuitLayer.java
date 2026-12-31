package br.com.quantumindustries.client.render;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Renders 3D packs, visors, pauldrons, and glowing cells for Scuba (F), Hazmat (G), and Exoskeleton (B). */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class IndustrialSuitLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    private static final int FULL_LIGHT = 0xF000F0;
    private static final Identifier TEX = Identifier.fromNamespaceAndPath(
            QuantumIndustries.MODID, "textures/entity/equipment/industrial_suit_packs.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(
            QuantumIndustries.MODID, "textures/entity/equipment/industrial_suit_packs_glow.png");

    private static final ModelPart SCUBA_BACK = scubaBack();
    private static final ModelPart SCUBA_HELM = scubaHelm();
    private static final ModelPart HAZMAT_BACK = hazmatBack();
    private static final ModelPart HAZMAT_HELM = hazmatHelm();
    private static final ModelPart EXO_BACK = exoBack();
    private static final ModelPart EXO_PAULDRON_R = exoPauldron(-1);
    private static final ModelPart EXO_PAULDRON_L = exoPauldron(1);
    private static final ModelPart EXO_HELM = exoHelm();

    private IndustrialSuitLayer(RenderLayerParent<S, M> parent) { super(parent); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (var type : event.getSkins()) {
            var player = event.getPlayerRenderer(type);
            var mannequin = event.getMannequinRenderer(type);
            if (player != null) player.addLayer(new IndustrialSuitLayer<>(player));
            if (mannequin != null) mannequin.addLayer(new IndustrialSuitLayer<>(mannequin));
        }
    }

    // --- F: Escafandro (twin copper cylinders on back + front regulator + porthole helmet) ---
    private static ModelPart scubaBack() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Left & right copper tanks
        root.addOrReplaceChild("tank_l", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5f, 1.5f, 2.2f, 3, 8, 3)
                .texOffs(12, 0).addBox(-3.0f, 0.8f, 2.7f, 2, 1, 2), PartPose.ZERO);
        root.addOrReplaceChild("tank_r", CubeListBuilder.create()
                .texOffs(0, 0).addBox(0.5f, 1.5f, 2.2f, 3, 8, 3)
                .texOffs(12, 0).addBox(1.0f, 0.8f, 2.7f, 2, 1, 2), PartPose.ZERO);
        // Brass cross straps
        root.addOrReplaceChild("strap", CubeListBuilder.create()
                .texOffs(20, 0).addBox(-3.8f, 3.0f, 2.0f, 7.6f, 1, 3.4f)
                .texOffs(20, 0).addBox(-3.8f, 7.0f, 2.0f, 7.6f, 1, 3.4f), PartPose.ZERO);
        // Front brass regulator box
        root.addOrReplaceChild("reg", CubeListBuilder.create()
                .texOffs(20, 6).addBox(-2.0f, 4.0f, -3.1f, 4, 3, 1.2f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart scubaHelm() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Raised brass porthole bezel + cyan glass on front face
        root.addOrReplaceChild("porthole", CubeListBuilder.create()
                .texOffs(0, 12).addBox(-2.5f, -6.5f, -5.0f, 5, 5, 1.0f)
                .texOffs(12, 12).addBox(-1.5f, -5.5f, -5.3f, 3, 3, 0.5f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    // --- G: Reator / Hazmat (glowing cyan containment canister on back + amber visor) ---
    private static ModelPart hazmatBack() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("cage", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-2.5f, 1.5f, 2.2f, 5, 8, 3), PartPose.ZERO);
        root.addOrReplaceChild("canister_cap", CubeListBuilder.create()
                .texOffs(16, 20).addBox(-3.0f, 1.0f, 2.0f, 6, 1.2f, 3.6f)
                .texOffs(16, 20).addBox(-3.0f, 8.8f, 2.0f, 6, 1.2f, 3.6f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart hazmatHelm() {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("visor", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-3.6f, -6.8f, -4.9f, 7.2f, 4.2f, 0.9f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    // --- B: Exoesqueleto (4 glowing green battery cells on back + steel pauldrons + green visor) ---
    private static ModelPart exoBack() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("frame", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-4.2f, 1.5f, 2.0f, 8.4f, 6.5f, 2.2f), PartPose.ZERO);
        // 4 raised battery cells
        for (int i = 0; i < 4; i++) {
            float x = -3.6f + i * 2.0f;
            root.addOrReplaceChild("cell_" + i, CubeListBuilder.create()
                    .texOffs(22, 40).addBox(x, 2.2f, 3.8f, 1.2f, 5.0f, 1.2f), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart exoPauldron(int side) {
        var mesh = new MeshDefinition();
        float x = side < 0 ? -3.6f : -1.4f;
        mesh.getRoot().addOrReplaceChild("pad", CubeListBuilder.create()
                .texOffs(32, 40).addBox(x, -2.9f, -2.6f, 5.0f, 3.2f, 5.2f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ModelPart exoHelm() {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("visor", CubeListBuilder.create()
                .texOffs(0, 52).addBox(-3.5f, -6.0f, -4.9f, 7.0f, 2.2f, 0.9f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yaw, float pitch) {
        if (state.isInvisible) return;
        var model = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);

        // Check chest & head pieces
        var chest = state.chestEquipment;
        var head = state.headEquipment;

        if (IndustrialSuitArmor.matches(chest, IndustrialSuitArmor.Kind.SCUBA)) {
            draw(SCUBA_BACK, model.body, TEX, pose, collector, light, overlay);
        }
        if (IndustrialSuitArmor.matches(head, IndustrialSuitArmor.Kind.SCUBA)) {
            draw(SCUBA_HELM, model.head, TEX, pose, collector, light, overlay);
        }

        if (IndustrialSuitArmor.matches(chest, IndustrialSuitArmor.Kind.HAZMAT)) {
            draw(HAZMAT_BACK, model.body, TEX, pose, collector, light, overlay);
            draw(HAZMAT_BACK, model.body, GLOW, pose, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY);
        }
        if (IndustrialSuitArmor.matches(head, IndustrialSuitArmor.Kind.HAZMAT)) {
            draw(HAZMAT_HELM, model.head, TEX, pose, collector, light, overlay);
        }

        if (IndustrialSuitArmor.matches(chest, IndustrialSuitArmor.Kind.EXOSKELETON)) {
            draw(EXO_BACK, model.body, TEX, pose, collector, light, overlay);
            draw(EXO_BACK, model.body, GLOW, pose, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY);
            draw(EXO_PAULDRON_R, model.rightArm, TEX, pose, collector, light, overlay);
            draw(EXO_PAULDRON_L, model.leftArm, TEX, pose, collector, light, overlay);
        }
        if (IndustrialSuitArmor.matches(head, IndustrialSuitArmor.Kind.EXOSKELETON)) {
            draw(EXO_HELM, model.head, TEX, pose, collector, light, overlay);
            draw(EXO_HELM, model.head, GLOW, pose, collector, FULL_LIGHT, OverlayTexture.NO_OVERLAY);
        }
    }

    private static void draw(ModelPart part, ModelPart joint, Identifier texture,
                             PoseStack pose, SubmitNodeCollector collector, int light, int overlay) {
        pose.pushPose();
        joint.translateAndRotate(pose);
        collector.submitModelPart(part, pose, RenderTypes.entityCutout(texture), light, overlay, null);
        pose.popPose();
    }
}
