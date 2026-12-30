package br.com.quantumindustries.client.render;

import br.com.quantumindustries.item.personal.SuitAdaptation.Piece;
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
    private static final ModelPart FLOWER = flower();
    private static final ModelPart CREST = crest();
    private static final ModelPart BOTTLES = bottles();
    private static final ModelPart RIGHT_FIN = fin(-1), LEFT_FIN = fin(1);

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

    // Two short air bottles lie under the flower while the suit is diving.
    private static ModelPart bottles() {
        var mesh = new MeshDefinition();
        for (int side : new int[]{-1,1}) mesh.getRoot().addOrReplaceChild("bottle"+side, CubeListBuilder.create()
                .texOffs(0,36).addBox(-1.5f,-1,-1,1,2,2)
                .texOffs(8,36).addBox(-.5f,-.875f,-.875f,2,1.75f,1.75f)
                .texOffs(0,36).addBox(1.5f,-1,-1,1,2,2), PartPose.offset(side*2.1f-.5f,10.1f,3.1f));
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }
    // A stepped blade grows from each calf towards the heel, with a light along its edge.
    private static ModelPart fin(int side) {
        var mesh = new MeshDefinition();
        var cubes = CubeListBuilder.create();
        for (int i=0; i<4; i++) {
            float depth = 1 + i*.8f;
            cubes.texOffs(20,36).addBox(-.3f,i*1.25f,-.5f,.6f,1.25f,depth+.5f)
                    .texOffs(30,36).addBox(-.2f,i*1.25f,depth,.4f,1.25f,.4f);
        }
        mesh.getRoot().addOrReplaceChild("fin", cubes, PartPose.offsetAndRotation(side*.6f,5.5f,2,0,side*.2f,0));
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        if (state.isInvisible || state.isSpectator) return;
        var model = getParentModel();
        var suit = NanoSuitModel.look(state);
        // Accessories change with the plates around them. The legs are the last to be reached.
        var back = (suit == null ? SuitLook.NORMAL : suit.at(5)).core;
        var crown = (suit == null ? SuitLook.NORMAL : suit.at(12)).core;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        if (suit != null) {
            NanoSuitModel.relief(suit.narrow()).submit(model, suit, pose, collector, light, overlay);
            if (suit.at(8) == SuitLook.WATER) attach(BOTTLES, model.body, SuitLook.WATER.core, .3f, 1, pose, collector, light, overlay);
            if (suit.at(18) == SuitLook.WATER) {
                attach(RIGHT_FIN, model.rightLeg, SuitLook.WATER.core, .3f, 1, pose, collector, light, overlay);
                attach(LEFT_FIN, model.leftLeg, SuitLook.WATER.core, .3f, 1, pose, collector, light, overlay);
            }
        }
        var gear = NanoSuitModel.gear(state);
        if (gear != null) {
            var shells = NanoSuitModel.relief(gear.narrow());
            shells.submit(model, gear, pose, collector, light, overlay);
            // On the bare back the core sits on the clothes. Over the chest plate it sits on the plate.
            float rest = .3f + .3f * gear.of(Piece.CHEST);
            grow(FLOWER, model.body, gear.tone().core, rest, 4.7f, gear.of(Piece.CORE), pose, collector, light, overlay);
            grow(BOTTLES, model.body, SuitLook.WATER.core, rest, 10, gear.of(Piece.TANKS), pose, collector, light, overlay);
            grow(CREST, model.head, gear.tone().core, 0, -4, gear.of(Piece.HELMET) * 1.15f, pose, collector, light, overlay);
            grow(RIGHT_FIN, model.rightLeg, SuitLook.WATER.core, .3f, 6, gear.of(Piece.FINS), pose, collector, light, overlay);
            grow(LEFT_FIN, model.leftLeg, SuitLook.WATER.core, .3f, 6, gear.of(Piece.FINS), pose, collector, light, overlay);
        }
        if (suit != null ? suit.at(5) != SuitLook.HIDDEN : state.chestEquipment.is(ModItems.QUANTUM_CHESTPLATE))
            attach(FLOWER, model.body, back, suit != null ? .3f : .43f, 1, pose, collector, light, overlay);
        if (suit != null ? suit.at(12) != SuitLook.HIDDEN : state.headEquipment.is(ModItems.QUANTUM_HELMET))
            attach(CREST, model.head, crown, 0, suit != null ? 1.075f : 1.13f, pose, collector, light, overlay);
    }

    private static void attach(ModelPart part, ModelPart joint, SuitLook.Texture texture, float back, float scale, PoseStack pose,
                               SubmitNodeCollector collector, int light, int overlay) {
        grow(part, joint, texture, back, -4, scale, pose, collector, light, overlay);
    }
    /** Scales around the given height of the joint. */
    private static void grow(ModelPart part, ModelPart joint, SuitLook.Texture texture, float back, float middle, float scale, PoseStack pose,
                             SubmitNodeCollector collector, int light, int overlay) {
        if (scale <= 0) return;
        pose.pushPose();
        joint.translateAndRotate(pose);
        pose.translate(0, (1-scale)*middle/16, back/16);
        pose.scale(scale, scale, scale);
        collector.submitModelPart(part, pose, RenderTypes.entityCutout(texture.color()), light, overlay, null);
        collector.order(1).submitModelPart(part, pose, RenderTypes.eyes(texture.glow()), FULL_LIGHT, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }
}
