package br.com.quantumindustries.research;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.material.HeatTreatment;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Real registry and item-component checks for material-driven machine effects. */
@EventBusSubscriber(modid = "quantumindustries")
public final class MaterialScienceRuntimeVerification {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.verifyMaterialScience")) return;
        try {
            verify(event.getServer().overworld());
            Files.writeString(Path.of("../result.txt"), "PASS: " + checks + " material science assertions\n");
        } catch (Throwable error) {
            Files.writeString(Path.of("../result.txt"), "FAIL: " + error + "\n");
            error.printStackTrace();
        } finally {
            event.getServer().halt(false);
        }
    }

    private static void verify(ServerLevel level) {
        var copperProperties = MaterialPropertyCatalog.forStack(new ItemStack(Items.COPPER_INGOT));
        var steelProperties = MaterialPropertyCatalog.forStack(new ItemStack(ModItems.ALLOY_INGOTS.get("steel").get()));
        check(copperProperties != null && copperProperties.id().equals("copper"), "vanilla copper ingot resolves to copper profile");
        check(steelProperties != null && steelProperties.id().equals("steel"), "steel alloy resolves to steel profile");
        check(HeatTreatment.canHeat(new ItemStack(Items.COPPER_INGOT)), "copper follows normal brazier input validation");
        check(HeatTreatment.canHeat(new ItemStack(ModItems.ALLOY_INGOTS.get("steel").get())), "steel follows normal brazier input validation");

        var copper = HeatTreatment.heat(new ItemStack(Items.COPPER_INGOT), level);
        var steelInput = new ItemStack(ModItems.ALLOY_INGOTS.get("steel").get());
        var steel = HeatTreatment.heat(steelInput, level);
        check(copper.is(ModItems.HEATED_COPPER_INGOT.get()), "copper produces heated copper ingot");
        check(steel.is(ModItems.HEATED_STEEL_INGOT.get()), "steel produces heated steel ingot");
        check(HeatTreatment.hotWorkTicks(new ItemStack(Items.COPPER_INGOT)) == 460,
                "copper thermal stability yields a 460 tick work window");
        check(HeatTreatment.hotWorkTicks(steelInput) == 580, "steel thermal stability yields a 580 tick work window");

        var ops = RegistryOps.create(NbtOps.INSTANCE, level.registryAccess());
        var copperReloaded = roundTrip(copper, ops);
        var steelReloaded = roundTrip(steel, ops);
        check(copperReloaded.is(ModItems.HEATED_COPPER_INGOT.get())
                        && HeatTreatment.isHot(copperReloaded, level),
                "copper heated state and deadline survive an item save/reload");
        check(steelReloaded.is(ModItems.HEATED_STEEL_INGOT.get())
                        && HeatTreatment.isHot(steelReloaded, level),
                "steel heated state and deadline survive an item save/reload");

        var legacy = new ItemStack(ModItems.HEATED_COPPER_INGOT.get());
        var oldTag = new net.minecraft.nbt.CompoundTag();
        oldTag.putLong("hot_until", level.getServer().overworld().getGameTime() + HeatTreatment.HOT_TICKS);
        legacy.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(oldTag));
        var legacyReloaded = roundTrip(legacy, ops);
        check(HeatTreatment.isHot(legacyReloaded, level), "legacy heated item with hot_until remains valid after reload");
        check(legacyReloaded.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.EMPTY).copyTag()
                        .getLongOr("hot_until", 0L) == oldTag.getLongOr("hot_until", 0L),
                "legacy hot_until is preserved exactly");

        verifyPressEntry(level, new BlockPos(4, 100, 0), new BlockPos(8, 100, 0), copperReloaded, author(level));

        check(MaterialPropertyEffects.impactChargeCost(1.5f, steelProperties.hardnessIndex()) == 1,
                "steel impact tool costs one spring charge on stone");
        check(MaterialPropertyEffects.impactChargeCost(50f, steelProperties.hardnessIndex()) == 8,
                "steel impact tool costs eight spring charges on obsidian");
        verifyImpactPickaxe(level);
    }

    private static void verifyPressEntry(ServerLevel level, BlockPos coldPos, BlockPos hotPos,
                                         ItemStack heatedCopper, FakePlayer operator) {
        var coldPress = placePress(level, coldPos);
        var hotPress = placePress(level, hotPos);
        operator.setPos(coldPos.getX() + .5, coldPos.getY(), coldPos.getZ() + .5);
        check(coldPress.bindAutomation(operator) && hotPress.bindAutomation(operator),
                "survival player binds both physical presses");
        check(coldPress.insertIngot(new ItemStack(Items.COPPER_INGOT))
                        && hotPress.insertIngot(heatedCopper.copy()),
                "cold and material-heated ingots enter through normal press input");
        check(!HeatTreatment.isHot(coldPress.input(), level), "normal press input has no thermal status");
        charge(coldPress);
        charge(hotPress);
        for (int tick = 0; tick < 10; tick++) {
            coldPress.tick();
            hotPress.tick();
        }
        check(hotPress.output().is(ModItems.COPPER_SHEET.get()),
                "copper's material stability enables the heated press cycle in ten ticks");
        check(coldPress.output().isEmpty(), "unheated copper still requires the full press cycle, output="
                + coldPress.output() + ", progress=" + coldPress.progress());
        for (int tick = 0; tick < 10; tick++) coldPress.tick();
        check(coldPress.output().is(ModItems.COPPER_SHEET.get()),
                "unheated copper completes the normal twenty tick press cycle");
    }

    private static FakePlayer author(ServerLevel level) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MaterialScienceQA"));
        player.setPos(4.5, 100, .5);
        return player;
    }

    private static ElectromechanicalPressBlockEntity placePress(ServerLevel level, BlockPos pos) {
        var state = ModBlocks.ELECTROMECHANICAL_PRESS.get().defaultBlockState();
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        return (ElectromechanicalPressBlockEntity) level.getBlockEntity(pos);
    }

    private static void charge(ElectromechanicalPressBlockEntity press) {
        // Restore a full battery before simulating several work ticks in one server tick.
        var registry = press.getLevel().registryAccess();
        var charged = press.saveWithoutMetadata(registry);
        charged.putInt("stored_fe", press.capacity());
        press.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, registry, charged));
    }

    private static void verifyImpactPickaxe(ServerLevel level) {
        var item = (br.com.quantumindustries.item.personal.ImpactPickaxeItem) ModItems.IMPACT_PICKAXE.get();
        var state = Blocks.OBSIDIAN.defaultBlockState();
        check(new ItemStack(item).isCorrectToolForDrops(state), "steel impact pickaxe can mine obsidian normally");

        var full = new ItemStack(item);
        var partial = new ItemStack(item);
        check(br.com.quantumindustries.item.personal.ImpactPickaxeItem.addCharge(full,
                br.com.quantumindustries.item.personal.ImpactPickaxeItem.CAPACITY) == 12,
                "full pickaxe receives twelve spring charges");
        check(br.com.quantumindustries.item.personal.ImpactPickaxeItem.addCharge(partial, 1) == 1,
                "partial pickaxe receives one spring charge");
        var player = author(level);
        armImpactPickaxe(item, full, level, player);
        armImpactPickaxe(item, partial, level, player);

        float baseSpeed = item.getDestroySpeed(new ItemStack(item), state);
        float fullSpeed = item.getDestroySpeed(full, state);
        float partialSpeed = item.getDestroySpeed(partial, state);
        check(Math.abs(fullSpeed - baseSpeed * 1.75f) < 0.001f,
                "full charge applies the full obsidian speed boost");
        check(Math.abs(partialSpeed - baseSpeed * 1.0625f) < 0.001f,
                "one charge applies only a proportional obsidian speed boost");

        BlockPos fullPos = new BlockPos(12, 100, 0);
        BlockPos partialPos = new BlockPos(16, 100, 0);
        level.setBlock(fullPos, state, Block.UPDATE_ALL);
        level.setBlock(partialPos, state, Block.UPDATE_ALL);
        item.mineBlock(full, level, state, fullPos, player);
        item.mineBlock(partial, level, state, partialPos, player);
        check(br.com.quantumindustries.item.personal.ImpactPickaxeItem.charge(full) == 4,
                "real full-charge obsidian mining spends eight charges");
        check(br.com.quantumindustries.item.personal.ImpactPickaxeItem.charge(partial) == 0,
                "real partial-charge obsidian mining spends only the available charge");
    }

    private static void armImpactPickaxe(br.com.quantumindustries.item.personal.ImpactPickaxeItem item,
                                         ItemStack stack, ServerLevel level, FakePlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setShiftKeyDown(true);
        item.use(level, player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
    }

    private static ItemStack roundTrip(ItemStack stack, RegistryOps<net.minecraft.nbt.Tag> ops) {
        var encoded = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        return ItemStack.CODEC.parse(ops, encoded).getOrThrow();
    }
}
