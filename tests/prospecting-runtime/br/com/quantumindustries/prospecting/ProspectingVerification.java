package br.com.quantumindustries.prospecting;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.item.personal.ProspectingCompassItem;
import br.com.quantumindustries.world.prospecting.ReserveFeature;
import br.com.quantumindustries.world.prospecting.ReserveIndex;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class ProspectingVerification {
    @SubscribeEvent
    public static void start(ServerStartedEvent event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.verifyProspecting")) return;
        try {
            var level = event.getServer().overworld();
            Path marker = Path.of("../reserve.txt");
            if (Files.exists(marker)) verifyReload(level, Files.readString(marker).trim().split(" "));
            else verifyNew(level, marker);
            Files.writeString(Path.of("../result.txt"), "PASS: prospecting\n");
        } catch (Throwable error) {
            Files.writeString(Path.of("../result.txt"), "FAIL: " + error + "\n");
            error.printStackTrace();
        } finally {
            event.getServer().halt(false);
        }
    }

    private static void verifyNew(ServerLevel level, Path marker) throws Exception {
        var minerals = new HashSet<String>();
        ReserveIndex.Deposit coal = null;
        var distribution = new StringBuilder();
        for (int cx = -8; cx <= 8; cx++) {
            for (int cz = -8; cz <= 8; cz++) {
                var chunk = level.getChunk(cx, cz);
                var index = chunk.getExistingDataOrNull(ReserveFeature.INDEX.get());
                if (index == null) continue;
                for (var deposit : index.deposits()) {
                    check(!deposit.remaining().isEmpty(), "natural index contains ore");
                    check(deposit.remaining().size() == new HashSet<>(deposit.remaining()).size(), "no duplicates");
                    for (var pos : deposit.remaining()) {
                        check(pos.getX() >> 4 == cx && pos.getZ() >> 4 == cz, "generation stays in the owning chunk");
                        check(!chunk.getBlockState(pos).isAir(), "recorded position has a real block");
                    }
                    distribution.append(deposit.mineral()).append(' ').append(deposit.origin().asLong()).append(' ');
                    for (var pos : deposit.remaining()) distribution.append(pos.asLong()).append(',');
                    distribution.append('\n');
                    minerals.add(deposit.mineral());
                    if (deposit.mineral().equals("coal")) coal = deposit;
                }
            }
        }
        check(minerals.size() == 5 && coal != null, "fixed seed produces all five minerals, found " + minerals);
        Files.writeString(Path.of("../distribution.txt"), distribution);
        var anchor = coal.origin();
        double x = anchor.getX() + .5, z = anchor.getZ() + .5;
        var levelChunk = level.getChunk(anchor.getX() >> 4, anchor.getZ() >> 4);
        check(ReserveIndex.survey(level, x, z, "coal", 16).strength() == 4, "very strong at deposit");
        var near = ReserveIndex.survey(level, x, z - 3, "coal", 16);
        check(near.strength() == 4 && near.bearing() == 0, "bearing south from north of deposit");
        check(ReserveIndex.survey(level, x + 80000, z, "coal", 128).strength() == 0, "unloaded area has no known reserves");
        check(level.getChunkSource().getChunkNow((anchor.getX() + 80000) >> 4, anchor.getZ() >> 4) == null,
                "survey never loads a chunk");
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Prospector"));
        var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OtherProspector"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(x, anchor.getY(), z);
        var compass = new ItemStack(ModItems.PROSPECTING_COMPASS.get());
        var recipeId = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("quantumindustries", "prospecting_compass"));
        var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getServer().getRecipeManager()
                .byKey(recipeId).orElseThrow().value();
        var copper = new ItemStack(net.minecraft.world.item.Items.COPPER_INGOT);
        var grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.List.of(
                new ItemStack(net.minecraft.world.item.Items.RAW_IRON), copper, ItemStack.EMPTY,
                copper, new ItemStack(net.minecraft.world.item.Items.COMPASS), copper,
                ItemStack.EMPTY, copper, ItemStack.EMPTY));
        check(recipe.matches(grid, level) && recipe.assemble(grid).is(compass.getItem()), "survival recipe with raw iron");
        var otherCompass = new ItemStack(ModItems.PROSPECTING_COMPASS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, compass);
        other.setItemInHand(InteractionHand.MAIN_HAND, otherCompass);
        compass.getItem().use(level, player, InteractionHand.MAIN_HAND);
        check(ProspectingCompassItem.reading(compass).getIntOr("strength", 0) == 4, "server updates actual held compass");
        player.getCooldowns().removeCooldown(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(compass.getItem()));
        player.setShiftKeyDown(true);
        compass.getItem().use(level, player, InteractionHand.MAIN_HAND);
        check(ProspectingCompassItem.reading(compass).getIntOr("mineral", -1) == 1, "sneak cycles ore");
        check(ProspectingCompassItem.reading(otherCompass).getIntOr("mineral", 0) == 0, "other player's compass unaffected");

        for (var pos : coal.remaining()) {
            var ore = level.getBlockState(pos);
            check(level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3), "extract mineral block");
            level.setBlock(pos, ore, 3);
        }
        check(levelChunk.getExistingDataOrNull(ReserveFeature.INDEX.get()).deposits().stream()
                .anyMatch(d -> d.origin().equals(anchor) && d.remaining().isEmpty()), "replacing ore leaves deposit exhausted");
        check(ReserveIndex.survey(level, x, z, "coal", 1).strength() == 0, "exhausted deposit produces no signal");
        Files.writeString(marker, anchor.getX() + " " + anchor.getY() + " " + anchor.getZ());
    }

    private static void verifyReload(ServerLevel level, String[] coords) {
        var anchor = new BlockPos(Integer.parseInt(coords[0]), Integer.parseInt(coords[1]), Integer.parseInt(coords[2]));
        var chunk = level.getChunk(anchor.getX() >> 4, anchor.getZ() >> 4);
        var data = chunk.getExistingDataOrNull(ReserveFeature.INDEX.get());
        check(data != null && data.deposits().stream().anyMatch(d -> d.origin().equals(anchor) && d.remaining().isEmpty()),
                "exhaustion persists after restart");
        check(!chunk.getBlockState(anchor).isAir(), "placed ore survives without becoming natural");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
