package br.com.quantumindustries.logistics;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.VoltaicPileBlock;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.block.entity.VoltaicPileBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.VoltaicCharge;
import br.com.quantumindustries.item.VoltaicPileItem;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@EventBusSubscriber(modid = "quantumindustries")
final class VoltaicPileVerification {
    private static final BlockPos POS = new BlockPos(9, 115, 8);
    private static final BlockPos RELOAD_POS = new BlockPos(513, 115, 513);
    private static final int STORED = 3200;

    @SubscribeEvent public static void registerChargeableFixtures(RegisterCapabilitiesEvent event) {
        if (Boolean.getBoolean("quantumindustries.verifyConnections")) {
            event.registerItem(Capabilities.Energy.ITEM,
                    (stack, access) -> new ItemAccessEnergyHandler(access, DataComponents.REPAIR_COST, 100),
                    Items.COMPASS, Items.IRON_HELMET);
        }
    }

    private static void check(boolean result, String description) {
        if (!result) throw new AssertionError(description);
    }

    private static ItemStack craft(ServerLevel level, int width, int height, List<ItemStack> items) {
        var input = CraftingInput.of(width, height, items);
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow().value().assemble(input);
    }

    static void verify(ServerLevel level, FakePlayer player) {
        var crafted = craft(level, 3, 3, List.of(
                new ItemStack(ModItems.COPPER_SHEET.get()), new ItemStack(ModItems.ZINC_SHEET.get()), new ItemStack(ModItems.COPPER_SHEET.get()),
                new ItemStack(Items.WHITE_WOOL), new ItemStack(ModItems.GALVANIC_ELECTROLYTE.get()), new ItemStack(Items.WHITE_WOOL),
                new ItemStack(Items.OAK_PLANKS), new ItemStack(ModItems.COPPER_WIRE.get()), new ItemStack(ModItems.ALLOY_INGOTS.get("brass").get())));
        check(crafted.is(ModItems.VOLTAIC_PILE.get()) && VoltaicPileItem.storedEnergy(crafted) == VoltaicCharge.CAPACITY,
                "newly crafted piles are full");
        var restored = craft(level, 3, 1, List.of(VoltaicPileItem.withEnergy(0),
                new ItemStack(ModItems.ZINC_SHEET.get()), new ItemStack(ModItems.GALVANIC_ELECTROLYTE.get())));
        check(restored.is(ModItems.VOLTAIC_PILE.get()) && VoltaicPileItem.storedEnergy(restored) == VoltaicCharge.CAPACITY,
                "chemical restoration produces a full pile");

        var wrench = player.getMainHandItem();
        player.setPos(POS.getX() + 2.5, POS.getY(), POS.getZ() + .5);
        level.setBlock(POS.below(), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(POS.below(2), ModBlocks.ELECTROMECHANICAL_PRESS.get().defaultBlockState(), Block.UPDATE_ALL);
        player.setItemInHand(InteractionHand.MAIN_HAND, VoltaicPileItem.withEnergy(STORED));
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(POS), Direction.UP, POS.below(), false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        ModItems.VOLTAIC_PILE.get().useOn(context);
        var pile = (VoltaicPileBlockEntity) level.getBlockEntity(POS);
        check(pile != null && pile.energy() == STORED && player.getMainHandItem().isEmpty(), "placement preserves charge");
        for (Direction side : Direction.values()) {
            check((level.getCapability(Capabilities.Energy.BLOCK, POS, side) != null) == (side == Direction.DOWN),
                    "only bottom exposes an energy capability");
        }
        check(level.getCapability(Capabilities.Energy.BLOCK, POS, null) == null, "unsided access cannot bypass the port");
        check(ConfigurableConduit.modeAt(level, POS, Direction.DOWN, MachineFaces.Medium.ENERGY) == ConnectionMode.PUSH,
                "bottom port exposes a fixed output to the cable network");
        var port = level.getCapability(Capabilities.Energy.BLOCK, POS, Direction.DOWN);
        try (var tx = Transaction.openRoot()) {
            check(port.insert(20, tx) == 0 && port.extract(3, tx) == 3, "bottom output only");
        }
        check(pile.energy() == STORED, "simulated extraction rolls back");
        pile.tick();
        var press = (ElectromechanicalPressBlockEntity) level.getBlockEntity(POS.below(2));
        check(press.energy() == 4 && pile.energy() == STORED - 4 && pile.extractEnergy(1) == 0,
                "bottom cable receives exactly the shared discharge budget");
        var drops = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(POS))
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY).withParameter(LootContextParams.BLOCK_ENTITY, pile);
        check(VoltaicPileItem.storedEnergy(level.getBlockState(POS).getDrops(drops).getFirst()) == STORED - 4,
                "break drop carries the remaining FE");
        pile.setStoredEnergy(0);
        check(level.getBlockState(POS).getValue(VoltaicPileBlock.CHARGE_STAGE) == 0
                && level.getBlockState(POS).getDrops(drops).getFirst().is(ModItems.DEPLETED_VOLTAIC_PILE.get()),
                "spent placed pile has depleted model and drop");
        level.setBlock(POS.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        pile.setStoredEnergy(STORED - 4);

        Inventory inventory = player.getInventory();
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, VoltaicPileItem.withEnergy(250));
        ModItems.VOLTAIC_PILE.get().use(level, player, InteractionHand.MAIN_HAND);
        check(VoltaicPileItem.storedEnergy(player.getMainHandItem()) == 250, "no compatible gear consumes no energy");
        inventory.setItem(1, new ItemStack(Items.COMPASS));
        inventory.setItem(39, new ItemStack(Items.IRON_HELMET));
        inventory.setItem(9, new ItemStack(Items.COMPASS));
        var guest = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "VoltaicGuest"));
        guest.setItemInHand(InteractionHand.MAIN_HAND, VoltaicPileItem.withEnergy(300));
        guest.getInventory().setItem(1, new ItemStack(Items.COMPASS));
        ModItems.VOLTAIC_PILE.get().useOn(context);
        check(player.getMainHandItem().is(ModItems.DEPLETED_VOLTAIC_PILE.get())
                && inventory.getItem(1).getOrDefault(DataComponents.REPAIR_COST, 0) == 100
                && inventory.getItem(39).getOrDefault(DataComponents.REPAIR_COST, 0) == 100
                && inventory.getItem(9).getOrDefault(DataComponents.REPAIR_COST, 0) == 50,
                "shift use charges hotbar, equipment and inventory in order and conserves FE");
        check(VoltaicPileItem.storedEnergy(guest.getMainHandItem()) == 300
                && guest.getInventory().getItem(1).getOrDefault(DataComponents.REPAIR_COST, 0) == 0,
                "portable charging is isolated to the activating player");
        player.setItemInHand(InteractionHand.MAIN_HAND, VoltaicPileItem.withEnergy(100));
        ModItems.VOLTAIC_PILE.get().use(level, player, InteractionHand.MAIN_HAND);
        ModItems.VOLTAIC_PILE.get().use(level, player, InteractionHand.MAIN_HAND);
        check(VoltaicPileItem.storedEnergy(player.getMainHandItem()) == 50, "full equipment consumes no energy");
        for (int slot : new int[]{1, 39, 9}) inventory.setItem(slot, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
    }

    static void prepareChunkReload(ServerLevel level) {
        level.getChunkAt(RELOAD_POS);
        level.setBlockAndUpdate(RELOAD_POS, ModBlocks.VOLTAIC_PILE.get().defaultBlockState());
        ((VoltaicPileBlockEntity) level.getBlockEntity(RELOAD_POS)).setStoredEnergy(STORED);
    }

    static void verifyChunkReload(ServerLevel level) {
        check(!level.hasChunkAt(RELOAD_POS), "test pile chunk unloaded while its player remained elsewhere");
        level.getChunkAt(RELOAD_POS);
        check(level.getBlockEntity(RELOAD_POS) instanceof VoltaicPileBlockEntity pile && pile.energy() == STORED,
                "a placed pile retains energy through chunk unload and reload");
    }

    static void verifyRestart(ServerLevel level) {
        check(level.getBlockEntity(POS) instanceof VoltaicPileBlockEntity pile && pile.energy() == STORED - 4,
                "a placed pile preserves its remaining energy after restart");
    }
}
