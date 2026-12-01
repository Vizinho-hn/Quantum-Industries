package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.assay.AssayCatalog;
import br.com.quantumindustries.assay.AssayProfile;
import br.com.quantumindustries.assay.InstrumentalAnalysis;
import br.com.quantumindustries.research.ResearchCatalog;
import br.com.quantumindustries.block.entity.ResearchTableBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ResearchTableMenu;
import br.com.quantumindustries.research.MaterialCharacterization;
import br.com.quantumindustries.research.WorldResearchData;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Uses the production menu and full player serialization in two independent dedicated server runs. */
@EventBusSubscriber(modid = "quantumindustries")
public final class MaterialCharacterizationVerification {
    private static final BlockPos BASIC = new BlockPos(0, 100, 0);
    private static final BlockPos INDUSTRIAL = BASIC.east();
    private static final String PHASE = "quantumindustries.characterizationPhase";

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static FakePlayer player(ServerLevel level, String name) {
        var id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var actor = new FakePlayer(level, new GameProfile(id, name));
        actor.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        actor.setPos(0.5, 100, 0.5);
        return actor;
    }

    private static ResearchTableMenu open(ServerLevel level, FakePlayer actor, BlockPos pos) {
        var table = (ResearchTableBlockEntity) level.getBlockEntity(pos);
        var menu = new ResearchTableMenu(9, actor.getInventory(), table, new SimpleContainerData(ResearchTableMenu.DATA_SIZE));
        actor.containerMenu = menu;
        return menu;
    }

    private static Path fixture(FakePlayer actor) {
        return Path.of("../" + actor.getUUID() + ".nbt");
    }

    private static void save(ServerLevel level, FakePlayer actor) throws Exception {
        var data = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        actor.saveWithoutId(data);
        NbtIo.writeCompressed(data.buildResult(), fixture(actor));
    }

    private static void restore(ServerLevel level, FakePlayer actor) throws Exception {
        var stored = NbtIo.readCompressed(fixture(actor), NbtAccounter.unlimitedHeap());
        actor.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), stored));
    }

    private static void learnPrerequisites(WorldResearchData data, FakePlayer scientist, String key) {
        var study = ResearchCatalog.find(key);
        for (var prerequisite : study.prerequisites()) {
            if (!data.knows(scientist, prerequisite)) {
                learnPrerequisites(data, scientist, prerequisite);
                require(data.learn(scientist, prerequisite), "fixture prerequisite " + prerequisite);
            }
        }
    }

    @SubscribeEvent
    public static void run(ServerStartedEvent event) throws Exception {
        var phase = System.getProperty(PHASE);
        if (phase == null) return;
        var level = event.getServer().overworld();
        var researcher = player(level, "QuartzOperator");
        var guest = player(level, "QuartzVisitor");
        var result = Path.of("../result-" + phase + ".txt");
        try {
            if (phase.equals("write")) {
                WorldResearchData.get(level).clearAll(researcher);
                level.setBlock(BASIC, ModBlocks.RESEARCH_TABLE_TIER_1.get().defaultBlockState(), 3);
                level.setBlock(INDUSTRIAL, ModBlocks.RESEARCH_TABLE.get().defaultBlockState(), 3);
                researcher.getInventory().add(new ItemStack(Items.QUARTZ, 4));
                researcher.getInventory().add(new ItemStack(Items.PAPER, 8));
                researcher.getInventory().add(new ItemStack(Items.DIAMOND));
                researcher.getInventory().add(new ItemStack(Items.AMETHYST_SHARD));
                var first = open(level, researcher, BASIC);
                require(!first.clickMenuButton(researcher, ResearchTableMenu.EXPORT_MATERIAL_BLUEPRINT), "premature export");
                require(first.clickMenuButton(researcher, ResearchTableMenu.CHARACTERIZE_MATERIAL), "MK1 action");
                require(MaterialCharacterization.level(researcher) == 1, "inconclusive assay");
                int paperAfterBasic = researcher.getInventory().countItem(Items.PAPER);
                require(!first.clickMenuButton(researcher, ResearchTableMenu.CHARACTERIZE_MATERIAL), "basic bench advanced to MK2");
                require(researcher.getInventory().countItem(Items.PAPER) == paperAfterBasic, "rejected MK2 spent paper");
                var industrial = open(level, researcher, INDUSTRIAL);
                require(industrial.clickMenuButton(researcher, ResearchTableMenu.CHARACTERIZE_MATERIAL), "MK2 action");
                require(MaterialCharacterization.level(researcher) == 2, "instrumental identification");
                require(!industrial.clickMenuButton(researcher, ResearchTableMenu.EXPORT_MATERIAL_BLUEPRINT), "partial blueprint");
                require(!industrial.clickMenuButton(researcher, ResearchTableMenu.CHARACTERIZE_MATERIAL), "early MK3 access");
                require(researcher.getInventory().countItem(Items.DIAMOND) == 1, "rejected MK3 spent a diamond");
                var research = WorldResearchData.get(level);
                var evidence = AssayProfile.of(researcher);
                for (var material : AssayCatalog.Material.values()) evidence.learnComplete(material);
                for (var profile : InstrumentalAnalysis.profiles()) InstrumentalAnalysis.record(researcher, profile);
                research.recordDynamoGeneration(researcher.getUUID().toString());
                learnPrerequisites(research, researcher, "atomic_characterization");
                researcher.getInventory().add(new ItemStack(Items.DIAMOND));
                researcher.getInventory().add(new ItemStack(Items.AMETHYST_SHARD, 2));
                require(industrial.clickMenuButton(researcher, ResearchCatalog.indexOf("atomic_characterization")),
                        "era IV study purchase through research menu");
                require(industrial.clickMenuButton(researcher, ResearchTableMenu.CHARACTERIZE_MATERIAL), "MK3 action");
                require(industrial.clickMenuButton(researcher, ResearchTableMenu.EXPORT_MATERIAL_BLUEPRINT), "blueprint export");
                require(!industrial.clickMenuButton(researcher, ResearchTableMenu.EXPORT_MATERIAL_BLUEPRINT), "duplicate issuance");
                save(level, researcher);
                save(level, guest);
            } else if (phase.equals("read")) {
                restore(level, researcher);
                restore(level, guest);
                open(level, researcher, INDUSTRIAL);
            } else throw new IllegalArgumentException(phase);
            require(MaterialCharacterization.level(researcher) == 3, "characterization absent");
            require(researcher.getInventory().countItem(ModItems.MATERIAL_BLUEPRINT.get()) == 1, "exported item count");
            require("inconclusive".equals(MaterialCharacterization.stageStatus(researcher, 1)), "MK1 finding overwritten");
            var blueprint = researcher.getInventory().getNonEquipmentItems().stream().filter(item -> item.is(ModItems.MATERIAL_BLUEPRINT.get())).findFirst().orElseThrow();
            require(br.com.quantumindustries.research.MaterialBlueprintItem.read(blueprint).orElseThrow()
                    .equals(br.com.quantumindustries.research.MaterialBlueprint.quartz()), "blueprint payload after serialization");
            require(MaterialCharacterization.level(guest) == 0, "visitor inherited research");
            require(guest.getInventory().countItem(ModItems.MATERIAL_BLUEPRINT.get()) == 0, "visitor inherited item");
            Files.writeString(result, "PASS " + phase + System.lineSeparator());
        } catch (Throwable error) {
            Files.writeString(result, "FAIL " + error + System.lineSeparator());
            error.printStackTrace();
        } finally {
            event.getServer().halt(false);
        }
    }
}
