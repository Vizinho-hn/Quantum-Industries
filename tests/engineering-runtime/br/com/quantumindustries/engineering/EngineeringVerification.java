package br.com.quantumindustries.engineering;

import br.com.quantumindustries.core.ModBlocks;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class EngineeringVerification {
    private static final UUID OWNER = UUID.fromString("16cffc54-1d2a-42e9-8beb-690374b4cb42");
    private static final UUID READER = UUID.fromString("b7215a7d-787d-4ba0-bddb-621413182f64");
    private static final BlockPos BENCH = new BlockPos(8, 101, 8);
    private static final BlockPos CELL = new BlockPos(1, 2, 3);

    @SubscribeEvent
    public static void start(ServerStartedEvent event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.verifyEngineering")) return;
        try {
            check(EngineeringCatalog.search("minecraft:oak_log").stream().anyMatch(EngineeringCatalog.Entry::placeable),
                    "vanilla block is available in catalog");
            check(EngineeringCatalog.search("minecraft:copper_ingot").stream().noneMatch(EngineeringCatalog.Entry::placeable),
                    "ingot is a resource rather than a block");
            check(EngineeringCatalog.search("quantumindustries:mechanical_sawmill").stream()
                    .anyMatch(EngineeringCatalog.Entry::placeable), "mod equipment is available in the same catalog");
            var level = event.getServer().overworld();
            var store = EngineeringProjects.get(level);
            var sameOwner = new FakePlayer(level, new GameProfile(OWNER, "EngineeringQA"));
            Path marker = Path.of("../project-id.txt");
            if (Files.exists(marker)) {
                var project = store.read(READER, UUID.fromString(Files.readString(marker).strip()));
                check(project.name().equals("Oficina Hidráulica") && project.elements().size() == 1, "persistent project");
                check(EngineeringCatalog.resolve(project.elements().getFirst()).orElseThrow()
                        .getValue(BlockStateProperties.AXIS) == Direction.Axis.X, "persistent orientation");
                level.setBlock(BENCH, ModBlocks.RESEARCH_TABLE.get().defaultBlockState(), 3);
                sameOwner.snapTo(8.5, 100, 6.5, 0, 0);
                command(event, sameOwner, "renomear " + project.id() + " Oficina Tier 2");
                check(store.read(OWNER, project.id()).name().equals("Oficina Tier 2"), "same project from Tier 2");
            } else {
                sameOwner.snapTo(8.5, 100, 6.5, 0, 0);
                command(event, sameOwner, "novo 8 4 8 Bloqueado");
                check(store.list(OWNER).isEmpty(), "remote commands cannot create projects");
                level.setBlock(BENCH, ModBlocks.RESEARCH_TABLE_TIER_1.get().defaultBlockState(), 3);
                command(event, sameOwner, "novo 8 4 8 Oficina Hidráulica");
                var project = store.list(OWNER).getFirst();
                var id = project.id();
                check(store.list(READER).isEmpty(), "private by default");
                command(event, sameOwner, "colocar " + id + " 1 2 3 minecraft:oak_log[axis=x]");
                check(store.read(OWNER, id).elements().size() == 1, "registered state placed by command");
                check(!level.getBlockState(CELL).is(Blocks.OAK_LOG), "virtual position never touches world");
                rejected(() -> store.place(OWNER, id, CELL, Blocks.STONE.defaultBlockState()));
                rejected(() -> store.place(OWNER, id, new BlockPos(-1, 1, 1), Blocks.STONE.defaultBlockState()));
                store.share(OWNER, id, READER, true);
                rejected(() -> store.remove(READER, id, CELL));
                var copy = store.duplicate(READER, id, "Minha oficina");
                check(copy.author().equals(READER) && copy.elements().equals(store.read(OWNER, id).elements()), "reader imports a private copy");
                store.delete(READER, copy.id());
                project = store.read(OWNER, id);
                var encoded = IndustrialProject.CODEC.encodeStart(JsonOps.INSTANCE, project).getOrThrow();
                check(IndustrialProject.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow().equals(project), "codec round trip");
                var badVersion = encoded.deepCopy().getAsJsonObject();
                badVersion.addProperty("version", 99);
                check(IndustrialProject.CODEC.parse(JsonOps.INSTANCE, badVersion).error().isPresent(), "reject unsupported version");
                var unknown = new IndustrialProject.Element(CELL,
                        net.minecraft.resources.Identifier.parse("missingmod:missing_block"), java.util.Map.of(), java.util.Map.of());
                check(EngineeringCatalog.resolve(unknown).isEmpty(), "missing blocks remain displayable as unresolved IDs");
                Files.writeString(marker, id.toString());
            }
            Files.writeString(Path.of("../result.txt"), "PASS: engineering projects\n");
        } catch (Throwable error) {
            Files.writeString(Path.of("../result.txt"), "FAIL: " + error + "\n");
            error.printStackTrace();
        } finally {
            event.getServer().halt(false);
        }
    }

    private static void command(ServerStartedEvent event, FakePlayer player, String arguments) {
        event.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(),
                "quantum:engenharia " + arguments);
    }

    private static void rejected(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("invalid operation accepted");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
