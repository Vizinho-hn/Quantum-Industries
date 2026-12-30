package br.com.quantumindustries.relay;

import br.com.quantumindustries.ModItems;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A copy only points to a verified entry. All authority stays in the server archive. */
public final class OrbitalPlanItem extends Item {
    private static final String LABEL = ArrivalArchive.LABEL + "plan.";
    public OrbitalPlanItem(Properties p) { super(p.stacksTo(1)); }

    static ItemStack print(ArrivalArchive archive) {
        if (!archive.confirmed()) return ItemStack.EMPTY;
        ItemStack plan = new ItemStack(ModItems.ORBITAL_PLAN.get());
        var data = new CompoundTag();
        data.putInt("record", archive.first().number());
        data.putLong("checksum", archive.first().checksum());
        data.putString("source", archive.first().world().toString());
        CustomData.set(DataComponents.CUSTOM_DATA, plan, data);
        return plan;
    }

    public static UUID key(ItemStack plan) {
        String id = plan.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("brain", "");
        if (id.isEmpty()) return null;
        try { return UUID.fromString(id); }
        catch (IllegalArgumentException invalid) { return null; }
    }

    public static void stamp(ItemStack plan, UUID key) {
        CustomData.update(DataComponents.CUSTOM_DATA, plan, tag -> {
            if (key == null) tag.remove("brain");
            else tag.putString("brain", key.toString());
        });
    }

    public static boolean valid(ServerLevel level, ItemStack plan) {
        if (!plan.is(ModItems.ORBITAL_PLAN.get())) return false;
        var archive = ArrivalArchive.get(level);
        var data = plan.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return archive.confirmed() && data.getIntOr("record", 0) == archive.first().number()
                && data.getLongOr("checksum", -1) == archive.first().checksum()
                && data.getStringOr("source", "").equals(archive.first().world().toString());
    }

    @Override public boolean doesSneakBypassUse(ItemStack stack, net.minecraft.world.level.LevelReader level,
            net.minecraft.core.BlockPos pos, Player player) {
        return level.getBlockEntity(pos) instanceof br.com.quantumindustries.facility.Cabinet
                || level.getBlockEntity(pos) instanceof br.com.quantumindustries.facility.MatrioshkaBrain;
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer operator) {
            if (!valid(server, operator.getItemInHand(hand))) {
                operator.sendOverlayMessage(Component.translatable(LABEL + "invalid"));
            } else {
                operator.sendSystemMessage(Component.translatable(LABEL + "target"));
                operator.sendSystemMessage(Component.translatable(LABEL + "layout"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable(LABEL + "target"));
        lines.accept(Component.translatable(LABEL + "layout"));
        lines.accept(Component.translatable(LABEL + (key(stack) == null ? "publish" : "connect")));
    }
}
