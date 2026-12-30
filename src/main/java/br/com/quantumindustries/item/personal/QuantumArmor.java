package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

import static br.com.quantumindustries.item.personal.PhaseDrive.tr;

public final class QuantumArmor extends Item {
    private static final ArmorMaterial MATERIAL = new ArmorMaterial(45,
            Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6,
                    ArmorType.BOOTS, 3, ArmorType.BODY, 11), 17, SoundEvents.ARMOR_EQUIP_NETHERITE, 3.5f, .1f,
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("quantumindustries", "repairs_quantum_armor")),
            ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("quantumindustries", "quantum")));
    private final ArmorType part;

    public QuantumArmor(Properties properties, ArmorType part) {
        super(properties.humanoidArmor(MATERIAL, part));
        this.part = part;
    }

    public static boolean complete(LivingEntity actor) {
        return actor.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.QUANTUM_CHESTPLATE.get())
                && actor.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.QUANTUM_HELMET.get())
                && actor.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.QUANTUM_LEGGINGS.get())
                && actor.getItemBySlot(EquipmentSlot.FEET).is(ModItems.QUANTUM_BOOTS.get());
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                           Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(tr("set"));
        if (part == ArmorType.CHESTPLATE) {
            PhaseDrive.describe(stack, lines);
            lines.accept(tr("recovery"));
            SuitAdaptation.describe(stack, lines);
            lines.accept(tr("terminal", Component.keybind("key.quantumindustries.terminal")));
            lines.accept(tr("terminal_help", Component.keybind("key.sneak"), Component.keybind("key.quantumindustries.terminal")));
            NaniteSwarm.describe(stack, lines);
        }
    }
}
