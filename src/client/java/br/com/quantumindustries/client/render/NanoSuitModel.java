package br.com.quantumindustries.client.render;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.QuantumArmor;
import br.com.quantumindustries.item.personal.SuitAdaptation;
import br.com.quantumindustries.item.personal.SuitAdaptation.Piece;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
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
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** A complete suit uses the avatar's own UVs and joints, including three-pixel arms. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class NanoSuitModel {
    private static final PlayerModel WIDE = hands(false), SLIM = hands(true);
    private static final ContextKey<SuitLook.Blend> LOOK = new ContextKey<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "suit_look"));
    private static final ContextKey<SuitGear> GEAR = new ContextKey<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "suit_gear"));
    private record Lean(float value, float time) {}
    private static final WeakHashMap<LivingEntity, Lean> LEANS = new WeakHashMap<>();
    private static SuitRelief wide, slim;

    private NanoSuitModel() {}

    private static PlayerModel hands(boolean slim) {
        var hands = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot(), slim);
        hands.leftSleeve.visible = hands.rightSleeve.visible = false;
        hands.rightArm.zRot = .1f;
        hands.leftArm.zRot = -.1f;
        return hands;
    }

    // Only the transient render state changes. Unequipping restores the original skin and overlays.
    static void fit(LivingEntity avatar, AvatarRenderState state) {
        var skin = state.skin;
        boolean narrow = skin.model() == PlayerModelType.SLIM;
        var look = SuitLook.blend(avatar, state.partialTick, narrow);
        state.setRenderData(LOOK, look);
        var gear = SuitGear.worn(avatar, state.partialTick, look);
        state.setRenderData(GEAR, gear);
        if (gear != null && gear.of(Piece.CORE) > 0) state.showCape = false;
        // The coolant keeps the flames off the plates.
        if (SuitLook.cooled(avatar)) state.displayFireAnimation = false;
        pose(avatar, state);
        state.headEquipment = state.chestEquipment = state.legsEquipment = state.feetEquipment = ItemStack.EMPTY;
        // The fabric under the plates follows once the change has covered the torso.
        if (look.at(9) == SuitLook.HIDDEN) return;
        state.skin = new PlayerSkin(look.at(9).suit(narrow).skin(), skin.cape(), skin.elytra(), skin.model(), skin.secure());
        state.showHat = state.showJacket = state.showExtraEars = state.showCape = false;
        state.showLeftPants = state.showRightPants = state.showLeftSleeve = state.showRightSleeve = false;
    }

    /** The legs hang still while the core holds the wearer. The thrusters pitch the whole body forward. */
    private static void pose(LivingEntity avatar, AvatarRenderState state) {
        var lift = SuitAdaptation.lift(avatar.getItemBySlot(EquipmentSlot.CHEST));
        float time = avatar.tickCount + state.partialTick;
        float goal = lift == SuitAdaptation.Lift.THRUST ? 1 : 0;
        var old = LEANS.getOrDefault(avatar, new Lean(goal, time));
        float step = Math.clamp((time - old.time) / 8, 0, 1);
        float value = old.value + Math.clamp(goal - old.value, -step, step);
        LEANS.put(avatar, new Lean(value, time));
        if (lift != SuitAdaptation.Lift.NONE) state.walkAnimationSpeed = 0;
        if (value <= 0 || state.isFallFlying || state.swimAmount > 0) return;
        state.isFallFlying = true;
        state.shouldApplyFlyingYRot = false;
        // The gliding pose turns by the square of this time, up to horizontal at ten ticks.
        float eased = value * value * (3 - 2 * value);
        state.fallFlyingTimeInTicks = 10 * (float) Math.sqrt(.78 * eased);
    }
    /** Colors of a complete suit, or null when the avatar wears something else. */
    static SuitLook.Blend look(AvatarRenderState state) { return state.getRenderData(LOOK); }
    static void clear(AvatarRenderState state) { 
        state.setRenderData(LOOK, null);
        state.setRenderData(GEAR, null);
    }
    static SuitGear gear(AvatarRenderState state) { return state.getRenderData(GEAR); }
    static SuitRelief relief(boolean narrow) { return narrow ? slim : wide; }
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
        boolean narrow = player.getSkin().model() == PlayerModelType.SLIM;
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var look = SuitLook.blend(player, partial, narrow);
        var hands = narrow ? SLIM : WIDE;
        var arm = right ? hands.rightArm : hands.leftArm;
        if (look.at(9) == SuitLook.HIDDEN) {
            // The player's own arm is drawn as usual, inside the gauntlet.
            var gear = SuitGear.worn(player, partial, look);
            var shells = relief(narrow);
            if (gear != null) shells.submit(right ? shells.rightGauntlet : shells.leftGauntlet, arm, gear,
                    right ? Piece.RIGHT_GAUNTLET : Piece.LEFT_GAUNTLET, event.getPoseStack(),
                    event.getSubmitNodeCollector(), event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            return;
        }
        event.getSubmitNodeCollector().submitModelPart(arm, event.getPoseStack(),
                RenderTypes.entityTranslucent(look.at(9).suit(narrow).color()), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, null);
        var relief = relief(narrow);
        relief.submit(right ? relief.rightArm : relief.leftArm, arm, look, event.getPoseStack(),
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

    /** Flames would hide the view that the suit is protecting. */
    @SubscribeEvent public static void flames(RenderBlockScreenEffectEvent event) {
        var player = event.getPlayer();
        if (event.getOverlayType() == RenderBlockScreenEffectEvent.OverlayType.FIRE
                && QuantumArmor.complete(player) && SuitLook.cooled(player)) event.setCanceled(true);
    }
}
