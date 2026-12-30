package br.com.quantumindustries.client.render;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.WorkshopTheme;
import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.client.inspection.ClientInspectionCache;
import br.com.quantumindustries.client.inspection.InspectionCard;
import br.com.quantumindustries.inspection.InspectionSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class DynamoInspectionHud {
    private static final int PANEL_TOP = 7;
    private DynamoInspectionHud() {}

    @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Identifier.fromNamespaceAndPath("quantumindustries", "energy_inspection"),
                (graphics, delta) -> draw(graphics, delta.getGameTimeDeltaPartialTick(false)));
    }

    private static void draw(GuiGraphicsExtractor g, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.screen != null || minecraft.options.hideGui) return;
        if (!(player.pick(6.0, partialTick, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;

        br.com.quantumindustries.client.gui.Stage.enter(minecraft.level.getBlockState(hit.getBlockPos()).getBlock());
        var target = br.com.quantumindustries.block.entity.MachinePartBlockEntity.target(minecraft.level, hit.getBlockPos());
        var blockEntity = minecraft.level.getBlockEntity(target);
        boolean hasGoggles = player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ENERGY_INSPECTION_GOGGLES.get());

        if (hasGoggles && blockEntity != null) {
            boolean shift = player.isShiftKeyDown();
            InspectionSnapshot snap = ClientInspectionCache.forPos(target);
            if (blockEntity instanceof RotaryConversionBlockEntity rotor && rotor.isGenerator()) {
                if (shift) {
                    AlternatorInspectionHud.draw(g, minecraft, rotor,
                            snap != null && snap.kind() == InspectionSnapshot.Kind.MECHANICAL ? snap : null);
                } else {
                    AlternatorDial.draw(g, minecraft, rotor);
                }
                return;
            }
            var rows = GogglesReadings.read(blockEntity, hit, snap, shift);
            if (!rows.isEmpty()) {
                InspectionCard.draw(g, minecraft, rows);
                return;
            }
        }

        if (blockEntity instanceof MachineStatusInspectable machine) {
            drawCompactStatus(g, minecraft, machine);
        }
    }

    private static void drawCompactStatus(GuiGraphicsExtractor g, Minecraft minecraft, MachineStatusInspectable machine) {
        Component title = machine.statusTitle();
        Component detail = machine.statusDetail();
        MachineStatusInspectable.State state = machine.statusState();

        var font = minecraft.font;
        int textWidth = Math.clamp(g.guiWidth() / 2 - 36, 122, 182);
        var heading = font.split(title, textWidth);
        var lines = font.split(detail, textWidth);
        int contentWidth = 106;
        for (var line : heading) contentWidth = Math.max(contentWidth, font.width(line));
        for (var line : lines) contentWidth = Math.max(contentWidth, font.width(line));
        int innerW = contentWidth + 25;
        int left = PANEL_TOP;
        int right = left + innerW;
        // Keep the crosshair and sight glasses unobstructed, including at large GUI scales.
        int top = InspectionCard.top(g, innerW);
        int bottom = top + 15 + 10 * (heading.size() + lines.size());

        int detailColor = InspectionCard.stateColor(state);
        WorkshopTheme.plate(g, left - 1, top - 1, right - left + 2, bottom - top + 2);
        WorkshopTheme.lamp(g, right - 15, top + 4, detailColor);
        int y = top + 5;
        for (var line : heading) {
            g.text(font, line, left + 6, y, WorkshopTheme.TEXT, false);
            y += 10;
        }
        for (var line : lines) {
            g.text(font, line, left + 6, y, detailColor, false);
            y += 10;
        }
        int progress = Math.round(Math.clamp(machine.statusProgress(), 0f, 1f) * 1000);
        WorkshopTheme.meter(g, left + 6, bottom - 8, innerW - 12, 5, progress, 1000, detailColor);
    }
}
