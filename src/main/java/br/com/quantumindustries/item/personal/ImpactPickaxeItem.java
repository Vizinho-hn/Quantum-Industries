package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.research.MaterialPropertyCatalog;
import br.com.quantumindustries.research.MaterialPropertyEffects;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class ImpactPickaxeItem extends Item {
    private static final String IMPACT = "qi_impact";
    private static final String STROKE_UNTIL = "qi_impact_stroke_until";
    public static final int CAPACITY = 12;
    private static final int WINDING = 3;
    private static final ToolMaterial STEEL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            768, 7f, 2f, 12, TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/steel")));

    public ImpactPickaxeItem(Properties properties) {
        super(properties.pickaxe(STEEL, 1f, -2.8f));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() && charge(stack) >= CAPACITY) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            if (player.isShiftKeyDown()) {
                MiningSettings.setEnabled(stack, IMPACT, !MiningSettings.enabled(stack, IMPACT));
                server.sendOverlayMessage(mode(stack));
            } else {
                addCharge(stack, WINDING);
                player.getCooldowns().addCooldown(stack, 16);
                level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, .5f, .8f);
                server.sendOverlayMessage(reserve(stack));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        float speed = super.getDestroySpeed(stack, state);
        return assist(stack, state)
                ? speed * MaterialPropertyEffects.impactSpeedMultiplier(charge(stack), CAPACITY)
                : speed;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (level instanceof ServerLevel && assist(stack, state) && state.getDestroySpeed(level, pos) > 0) {
            var steel = MaterialPropertyCatalog.properties("steel");
            int steelHardness = steel != null && steel.hasHardness() ? steel.hardnessIndex() : 85;
            int springCost = MaterialPropertyEffects.impactChargeCost(
                    state.getDestroySpeed(level, pos), steelHardness);
            MiningSettings.setCharge(stack, Math.max(0, charge(stack) - springCost));
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(STROKE_UNTIL, level.getGameTime() + 3));
            setStrokeFrame(stack, true);
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, .22f, 1.6f);
        }
        return super.mineBlock(stack, level, state, pos, miner);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity carrier, EquipmentSlot slot) {
        var model = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
        if (!Boolean.TRUE.equals(model.getBoolean(0))) return;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (level.getGameTime() < data.getLongOr(STROKE_UNTIL, 0L)) return;
        setStrokeFrame(stack, false);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(STROKE_UNTIL));
    }

    private static void setStrokeFrame(ItemStack stack, boolean extended) {
        var model = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
        var flags = new ArrayList<>(model.flags());
        if (flags.isEmpty()) flags.add(extended);
        else flags.set(0, extended);
        if (!extended && flags.size() == 1 && model.floats().isEmpty()
                && model.strings().isEmpty() && model.colors().isEmpty()) {
            stack.remove(DataComponents.CUSTOM_MODEL_DATA);
            return;
        }
        stack.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(model.floats(), List.copyOf(flags), model.strings(), model.colors()));
    }

    private boolean assist(ItemStack stack, BlockState state) {
        return MiningSettings.enabled(stack, IMPACT) && charge(stack) > 0
                && state.is(BlockTags.MINEABLE_WITH_PICKAXE) && stack.isCorrectToolForDrops(state);
    }

    public static int charge(ItemStack stack) {
        return MiningSettings.charge(stack, CAPACITY);
    }

    public static int addCharge(ItemStack stack, int steps) {
        if (!(stack.getItem() instanceof ImpactPickaxeItem) || steps <= 0) return 0;
        int stored = charge(stack);
        int added = Math.min(steps, CAPACITY - stored);
        if (added > 0) MiningSettings.setCharge(stack, stored + added);
        return added;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return charge(stack) < CAPACITY || super.isBarVisible(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return super.isBarVisible(stack) ? super.getBarWidth(stack) : Math.round(13f * charge(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return super.isBarVisible(stack) ? super.getBarColor(stack) : 0xCF9B4B;
    }

    private static Component mode(ItemStack stack) {
        return Component.translatable("item.quantumindustries.personal.mode."
                + (MiningSettings.enabled(stack, IMPACT) ? "impact" : "conventional"));
    }

    private static Component reserve(ItemStack stack) {
        return Component.translatable("item.quantumindustries.personal.impact_charge", charge(stack), CAPACITY);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(mode(stack));
        tooltip.accept(reserve(stack));
    }
}
