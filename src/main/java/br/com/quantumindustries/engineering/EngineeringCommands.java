package br.com.quantumindustries.engineering;

import br.com.quantumindustries.core.ModBlocks;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class EngineeringCommands {
    private static final String PREFIX = "commands.quantumindustries.engineering.";
    private static final DynamicCommandExceptionType ERROR =
            new DynamicCommandExceptionType(key -> Component.translatable(PREFIX + "error." + key));

    private EngineeringCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("quantum:engenharia")
                .then(Commands.literal("projetos").executes(context -> run(context, (store, player) -> {
                    var list = store.list(player.getUUID());
                    if (list.isEmpty()) reply(context, Component.translatable(PREFIX + "no_projects"));
                    for (var project : list) projectReply(context, project);
                })))
                .then(Commands.literal("catalogo").then(Commands.argument("filtro", StringArgumentType.word())
                        .executes(context -> run(context, (store, player) -> {
                            var results = EngineeringCatalog.search(StringArgumentType.getString(context, "filtro"));
                            if (results.isEmpty()) reply(context, Component.translatable(PREFIX + "no_catalog_results"));
                            for (var entry : results) reply(context, Component.translatable(
                                    PREFIX + (entry.placeable() ? "catalog_block" : "catalog_resource"),
                                    entry.item().getDefaultInstance().getHoverName(), entry.id().toString()));
                        }))))
                .then(Commands.literal("novo")
                        .then(Commands.argument("tamanho", BlockPosArgument.blockPos())
                                .then(Commands.argument("nome", StringArgumentType.greedyString())
                                        .executes(context -> run(context, (store, player) -> projectReply(context,
                                                store.create(player.getUUID(), name(context),
                                                        BlockPosArgument.getBlockPos(context, "tamanho"))))))))
                .then(Commands.literal("abrir").then(Commands.argument("projeto", UuidArgument.uuid())
                        .executes(context -> run(context, (store, player) -> {
                            var project = store.read(player.getUUID(), id(context));
                            projectReply(context, project);
                            materials(context, project, player);
                        }))))
                .then(Commands.literal("renomear").then(Commands.argument("projeto", UuidArgument.uuid())
                        .then(Commands.argument("nome", StringArgumentType.greedyString())
                                .executes(context -> run(context, (store, player) -> projectReply(context,
                                        store.rename(player.getUUID(), id(context), name(context))))))))
                .then(Commands.literal("copiar").then(Commands.argument("projeto", UuidArgument.uuid())
                        .then(Commands.argument("nome", StringArgumentType.greedyString())
                                .executes(context -> run(context, (store, player) -> projectReply(context,
                                        store.duplicate(player.getUUID(), id(context), name(context))))))))
                .then(Commands.literal("colocar").then(Commands.argument("projeto", UuidArgument.uuid())
                        .then(Commands.argument("celula", BlockPosArgument.blockPos())
                                .then(Commands.argument("bloco", BlockStateArgument.block(event.getBuildContext()))
                                        .executes(context -> run(context, (store, player) -> projectReply(context,
                                                store.place(player.getUUID(), id(context), cell(context),
                                                        BlockStateArgument.getBlock(context, "bloco").getState()))))))))
                .then(Commands.literal("remover").then(Commands.argument("projeto", UuidArgument.uuid())
                        .then(Commands.argument("celula", BlockPosArgument.blockPos())
                                .executes(context -> run(context, (store, player) -> projectReply(context,
                                        store.remove(player.getUUID(), id(context), cell(context))))))))
                .then(share("compartilhar", true))
                .then(share("revogar", false))
                .then(Commands.literal("excluir").then(Commands.argument("projeto", UuidArgument.uuid())
                        .then(Commands.literal("confirmar").executes(context -> run(context, (store, player) -> {
                            store.delete(player.getUUID(), id(context));
                            reply(context, Component.translatable(PREFIX + "deleted"));
                        }))))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> share(String action,
            boolean allow) {
        return Commands.literal(action).then(Commands.argument("projeto", UuidArgument.uuid())
                .then(Commands.argument("jogador", EntityArgument.player())
                        .executes(context -> run(context, (store, player) -> projectReply(context,
                                store.share(player.getUUID(), id(context),
                                        EntityArgument.getPlayer(context, "jogador").getUUID(), allow))))));
    }

    private static int run(CommandContext<CommandSourceStack> context, Operation operation)
            throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        if (player.isSpectator() || !(player.pick(Math.min(5, player.blockInteractionRange()), 1, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !player.mayInteract(player.level(), hit.getBlockPos())
                || !player.level().hasChunkAt(hit.getBlockPos())) throw ERROR.create("bench");
        var block = player.level().getBlockState(hit.getBlockPos());
        if (!block.is(ModBlocks.RESEARCH_TABLE.get()) && !block.is(ModBlocks.RESEARCH_TABLE_TIER_1.get())) {
            throw ERROR.create("bench");
        }
        try {
            operation.run(EngineeringProjects.get(player.level()), player);
            return 1;
        } catch (IllegalArgumentException error) {
            throw ERROR.create(error.getMessage());
        }
    }

    private static void materials(CommandContext<CommandSourceStack> context, IndustrialProject project,
            ServerPlayer player) {
        var totals = new LinkedHashMap<Item, Integer>();
        for (var element : project.elements()) {
            var state = EngineeringCatalog.resolve(element).filter(EngineeringCatalog::canPlace);
            if (state.isEmpty()) {
                reply(context, Component.translatable(PREFIX + "missing_block", element.block().toString(),
                        element.position().toShortString()));
                continue;
            }
            totals.merge(EngineeringCatalog.icon(state.get()), 1, Integer::sum);
        }
        for (var entry : totals.entrySet()) {
            var item = entry.getKey();
            int count = entry.getValue();
            int carried = player.getInventory().countItem(item);
            reply(context, Component.translatable(PREFIX + "material", item.getDefaultInstance().getHoverName(),
                    count, carried, Math.max(0, count - carried)));
        }
    }

    private static UUID id(CommandContext<CommandSourceStack> context) {
        return UuidArgument.getUuid(context, "projeto");
    }

    private static String name(CommandContext<CommandSourceStack> context) {
        return StringArgumentType.getString(context, "nome");
    }

    private static net.minecraft.core.BlockPos cell(CommandContext<CommandSourceStack> context) {
        return BlockPosArgument.getBlockPos(context, "celula");
    }

    private static void projectReply(CommandContext<CommandSourceStack> context, IndustrialProject project) {
        var id = Component.literal(project.id().toString()).withStyle(style ->
                style.withClickEvent(new ClickEvent.CopyToClipboard(project.id().toString())));
        reply(context, Component.translatable(PREFIX + "project", project.name(), project.dimensions().toShortString(),
                project.elements().size(), id));
    }

    private static void reply(CommandContext<CommandSourceStack> context, Component message) {
        context.getSource().sendSuccess(() -> message, false);
    }

    @FunctionalInterface
    private interface Operation {
        void run(EngineeringProjects store, ServerPlayer player) throws CommandSyntaxException;
    }
}
