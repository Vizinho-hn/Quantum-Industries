package br.com.quantumindustries.client.render;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The golden flower on the back, the helmet crest and the raised plates of the quantum suit. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class KnightOrnaments extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final int FULL_LIGHT = 0xF000F0;
    private static final int PETALS = 6;
    private static final Identifier COLOR = texture("core");
    private static final Identifier GLOW = texture("core_glow");
    private static final ModelPart FLOWER = flower();
    private static final ModelPart CREST = crest();

    private KnightOrnaments(AvatarRenderer<?> parent) { super(parent); }

    static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "textures/entity/equipment/eclipse_" + name + ".png");
    }

    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
        NanoSuitModel.reload();
        for (var type : event.getSkins()) {
            var player = event.getPlayerRenderer(type);
            var mannequin = event.getMannequinRenderer(type);
            if (player != null) player.addLayer(new KnightOrnaments(player));
            if (mannequin != null) mannequin.addLayer(new KnightOrnaments(mannequin));
        }
    }

    // Texture origins match NanoWeave.core.
    private static ModelPart flower() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(0,8).addBox(-2,-2,1.9f,4,4,.5f)
                .texOffs(12,8).addBox(-1.5f,-1.5f,2.4f,3,3,1.5f)
                .texOffs(24,8).addBox(-1,-1,3.9f,2,2,.5f), PartPose.offset(0,4.7f,0));
        for (int i=0; i<PETALS; i++) {
            var arm = root.addOrReplaceChild("arm"+i, CubeListBuilder.create(),
                    PartPose.offsetAndRotation(0,4.7f,0,0,0,(float)(Math.TAU*i/PETALS)));
            // Two crossed plates make each petal round. The cap faces outward and slightly backward.
            arm.addOrReplaceChild("petal", CubeListBuilder.create()
                    .texOffs(0,0).addBox(-1.5f,-1,-1,3,1,2)
                    .texOffs(12,0).addBox(-1,-1,-1.5f,2,1,3)
                    .texOffs(24,0).addBox(-1,-1.35f,-.625f,2,.35f,1.25f)
                    .texOffs(48,0).addBox(-.625f,-1.35f,-1,1.25f,.35f,2)
                    .texOffs(34,0).addBox(-.75f,-1.5f,-.375f,1.5f,.25f,.75f)
                    .texOffs(56,0).addBox(-.375f,-1.5f,-.75f,.75f,.25f,1.5f)
                    .texOffs(42,0).addBox(-.5f,0,-.5f,1,.5f,1),
                    PartPose.offsetAndRotation(0,-2.55f,3.2f,-.5f,0,0));
        }
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }

    private static ModelPart crest() {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("crest", CubeListBuilder.create()
                .texOffs(0,16).addBox(-1,-8.35f,-4,2,1,8)
                .texOffs(24,16).addBox(-.5f,-8.5f,-4.125f,1,.5f,8.25f)
                .texOffs(0,28).addBox(-1,-8.35f,4,2,5,.5f)
                .texOffs(8,28).addBox(-.5f,-8.5f,4.125f,1,4.5f,.5f)
                .texOffs(14,28).addBox(-1,-8.35f,-4.5f,2,2.5f,.5f)
                .texOffs(20,28).addBox(-.5f,-8.5f,-4.625f,1,1.25f,.5f), PartPose.ZERO);
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        if (state.isInvisible || state.isSpectator) return;
        var model = getParentModel();
        var suit = NanoSuitModel.relief(state);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        if (suit != null) suit.submit(model, pose, collector, light, overlay);
        if (suit != null || state.chestEquipment.is(ModItems.QUANTUM_CHESTPLATE))
            attach(FLOWER, model.body, suit != null ? .3f : .43f, 1, pose, collector, light, overlay);
        if (suit != null || state.headEquipment.is(ModItems.QUANTUM_HELMET))
            attach(CREST, model.head, 0, suit != null ? 1.075f : 1.13f, pose, collector, light, overlay);
    }

    private static void attach(ModelPart part, ModelPart joint, float back, float scale, PoseStack pose,
                               SubmitNodeCollector collector, int light, int overlay) {
        pose.pushPose();
        joint.translateAndRotate(pose);
        // Start from the raised plates. The crest grows around the middle of the head.
        pose.translate(0, (scale-1)*4/16, back/16);
        pose.scale(scale, scale, scale);
        collector.submitModelPart(part, pose, RenderTypes.entityCutout(COLOR), light, overlay, null);
        collector.order(1).submitModelPart(part, pose, RenderTypes.eyes(GLOW), FULL_LIGHT, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }
}
