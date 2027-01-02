package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;

/** The specialized industrial armor sets: Scuba (F), Hazmat/Reactor (G), Exoskeleton (B) and Cryogenic. */
public final class IndustrialSuitArmor extends Item {
    public static final String CHARGE_KEY = "qi_suit_charge";
    public static final int SCUBA_MAX_AIR = 6000;
    public static final int CRYO_MAX_AIR = 12000;
    public static final int EXO_MAX_FE = 40000;

    public enum Kind {
        SCUBA("scuba", new ArmorMaterial(22,
                Map.of(ArmorType.HELMET, 2, ArmorType.CHESTPLATE, 5, ArmorType.LEGGINGS, 4,
                        ArmorType.BOOTS, 2, ArmorType.BODY, 5), 12, SoundEvents.ARMOR_EQUIP_COPPER, 1.0f, 0.0f,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("quantumindustries", "repairs_scuba_suit")),
                ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("quantumindustries", "scuba")))),
        HAZMAT("hazmat", new ArmorMaterial(24,
                Map.of(ArmorType.HELMET, 2, ArmorType.CHESTPLATE, 5, ArmorType.LEGGINGS, 4,
                        ArmorType.BOOTS, 2, ArmorType.BODY, 5), 10, SoundEvents.ARMOR_EQUIP_LEATHER, 0.5f, 0.0f,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("quantumindustries", "repairs_hazmat_suit")),
                ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("quantumindustries", "hazmat")))),
        EXOSKELETON("exoskeleton", new ArmorMaterial(32,
                Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 7, ArmorType.LEGGINGS, 5,
                        ArmorType.BOOTS, 3, ArmorType.BODY, 9), 14, SoundEvents.ARMOR_EQUIP_IRON, 2.5f, 0.1f,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("quantumindustries", "repairs_exoskeleton")),
                ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("quantumindustries", "exoskeleton")))),
        CRYO("cryo", new ArmorMaterial(24,
                Map.of(ArmorType.HELMET, 2, ArmorType.CHESTPLATE, 5, ArmorType.LEGGINGS, 4,
                        ArmorType.BOOTS, 2, ArmorType.BODY, 5), 12, SoundEvents.ARMOR_EQUIP_LEATHER, 1.0f, 0.0f,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("quantumindustries", "repairs_cryo_suit")),
                ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("quantumindustries", "cryo"))));

        public final String id;
        public final ArmorMaterial material;

        Kind(String id, ArmorMaterial material) {
            this.id = id;
            this.material = material;
        }

        public int maxCharge() {
            return switch (this) {
                case SCUBA -> SCUBA_MAX_AIR;
                case EXOSKELETON -> EXO_MAX_FE;
                case CRYO -> CRYO_MAX_AIR;
                case HAZMAT -> 0;
            };
        }
    }

    private final Kind kind;
    private final ArmorType part;

    public IndustrialSuitArmor(Properties properties, Kind kind, ArmorType part) {
        super(properties.humanoidArmor(kind.material, part));
        this.kind = kind;
        this.part = part;
    }

    public Kind kind() { return kind; }
    public ArmorType part() { return part; }

    public static boolean matches(ItemStack stack, Kind kind) {
        return stack.getItem() instanceof IndustrialSuitArmor armor && armor.kind == kind;
    }

    public static int count(LivingEntity actor, Kind kind) {
        int n = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (matches(actor.getItemBySlot(slot), kind)) n++;
        }
        return n;
    }

    public static boolean complete(LivingEntity actor, Kind kind) {
        return count(actor, kind) == 4;
    }

    public static int charge(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (stack.getItem() instanceof IndustrialSuitArmor armor) {
            return Math.clamp(data.copyTag().getIntOr(CHARGE_KEY, armor.kind.maxCharge()), 0, armor.kind.maxCharge());
        }
        return 0;
    }

    public static void setCharge(ItemStack stack, int value) {
        if (!(stack.getItem() instanceof IndustrialSuitArmor armor)) return;
        int clamped = Math.clamp(value, 0, armor.kind.maxCharge());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(CHARGE_KEY, clamped));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack self = player.getItemInHand(hand);
        if (part == ArmorType.CHESTPLATE && player instanceof ServerPlayer op && kind != Kind.HAZMAT) {
            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (tryRefill(op, self, other)) return InteractionResult.SUCCESS;
        }
        return super.use(level, player, hand);
    }

    public static boolean tryRefill(ServerPlayer player, ItemStack chest, ItemStack fuel) {
        if (!(chest.getItem() instanceof IndustrialSuitArmor armor) || fuel.isEmpty()) return false;
        int cur = charge(chest);
        int max = armor.kind.maxCharge();
        if (cur >= max) return false;
        if (armor.kind == Kind.SCUBA || armor.kind == Kind.CRYO) {
            if (fuel.is(ModItems.OXYGEN_CYLINDER.get()) || fuel.is(ModItems.COMPRESSED_AIR.get())) {
                setCharge(chest, cur + max / 2);
                if (!player.getAbilities().instabuild) {
                    fuel.shrink(1);
                    ItemStack empty = new ItemStack(ModItems.EMPTY_CYLINDER.get());
                    if (!player.getInventory().add(empty)) player.drop(empty, false);
                }
                player.sendOverlayMessage(Component.translatable("message.quantumindustries.suit.refill_air", charge(chest), max));
                return true;
            }
        } else if (armor.kind == Kind.EXOSKELETON) {
            if (fuel.is(Items.REDSTONE) || fuel.is(ModItems.VOLTAIC_PILE.get())) {
                int gain = fuel.is(ModItems.VOLTAIC_PILE.get()) ? 10000 : 2500;
                setCharge(chest, cur + gain);
                if (!player.getAbilities().instabuild) fuel.shrink(1);
                player.sendOverlayMessage(Component.translatable("message.quantumindustries.suit.refill_fe", charge(chest), max));
                return true;
            }
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.quantumindustries.suit." + kind.id));
        if (part == ArmorType.CHESTPLATE && (kind == Kind.SCUBA || kind == Kind.CRYO)) {
            lines.accept(Component.translatable("tooltip.quantumindustries.suit.scuba_air", charge(stack), kind.maxCharge()));
        } else if (part == ArmorType.CHESTPLATE && kind == Kind.EXOSKELETON) {
            lines.accept(Component.translatable("tooltip.quantumindustries.suit.exo_fe", charge(stack), EXO_MAX_FE));
        }
    }
}
