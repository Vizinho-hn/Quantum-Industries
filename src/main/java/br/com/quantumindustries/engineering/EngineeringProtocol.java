package br.com.quantumindustries.engineering;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class EngineeringProtocol {
    private static final int MAX_DOCUMENT_BYTES = 512 * 1024;
    private EngineeringProtocol() {}

    public enum Action { LIST, OPEN, NEW, RENAME, COPY, DELETE, PLACE, REMOVE, ROTATE, MOVE, DUPLICATE, UNDO, REDO, CLEAR, SIM_CONFIG, SIM_TOGGLE, SIM_STEP, SIM_RESET, SIM_FLOW, SIM_END, EXPORT, PORT, SWITCH, RESIZE, OPEN_DOCUMENT_ARCHIVE, OPEN_CODEX, QUERY_RECIPES }

    public record Request(int menu, Action action, UUID project, long revision, BlockPos source, BlockPos destination,
            String value) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("quantumindustries", "engineering_request"));
        static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (buffer, request) -> {
                    buffer.writeVarInt(request.menu());
                    buffer.writeEnum(request.action());
                    buffer.writeUUID(request.project());
                    buffer.writeLong(request.revision());
                    buffer.writeBlockPos(request.source());
                    buffer.writeBlockPos(request.destination());
                    buffer.writeUtf(request.value(), 256);
                },
                buffer -> new Request(buffer.readVarInt(), buffer.readEnum(Action.class), buffer.readUUID(),
                        buffer.readLong(), buffer.readBlockPos(), buffer.readBlockPos(), buffer.readUtf(256)));

        @Override public Type<Request> type() { return TYPE; }
    }

    public record Reply(int menu, String error, java.util.List<Summary> projects, IndustrialProject document)
            implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath("quantumindustries", "engineering_reply"));
        static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = StreamCodec.of(EngineeringProtocol::write,
                EngineeringProtocol::read);
        @Override public Type<Reply> type() { return TYPE; }
    }

    public record Simulation(int menu, EngineeringSimulation.Telemetry telemetry, boolean running)
            implements CustomPacketPayload {
        static final Type<Simulation> TYPE = new Type<>(Identifier.fromNamespaceAndPath("quantumindustries", "engineering_simulation"));
        static final StreamCodec<RegistryFriendlyByteBuf, Simulation> CODEC = StreamCodec.of((buffer, response) -> {
            buffer.writeVarInt(response.menu());
            buffer.writeBoolean(response.running());
            buffer.writeBoolean(response.telemetry() != null);
            if (response.telemetry() == null) return;
            var data = response.telemetry();
            buffer.writeVarInt(data.tick()); buffer.writeVarInt(data.stock()); buffer.writeVarInt(data.processed());
            buffer.writeVarInt(data.produced()); buffer.writeVarInt(data.injected()); buffer.writeVarInt(data.capacity());
            buffer.writeVarInt(data.load()); buffer.writeUtf(data.status(), 32);
            buffer.writeVarInt(data.angles().size());
            data.angles().forEach((pos, angle) -> { buffer.writeBlockPos(pos); buffer.writeFloat(angle); });
            buffer.writeVarInt(data.stored());
            buffer.writeVarInt(data.generatedFe()); buffer.writeVarInt(data.consumedFe()); buffer.writeVarInt(data.storedFe()); buffer.writeVarInt(data.lostFe());
            buffer.writeBoolean(data.diagnosticCell() != null);
            if (data.diagnosticCell() != null) buffer.writeBlockPos(data.diagnosticCell());
            buffer.writeIdentifier(data.result());
            buffer.writeVarInt(data.cargo().size());
            for (var cargo : data.cargo()) {
                buffer.writeBlockPos(cargo.position());
                buffer.writeEnum(cargo.facing());
                buffer.writeFloat((float)cargo.fraction());
            }
        }, buffer -> {
            int menu = buffer.readVarInt();
            boolean running = buffer.readBoolean();
            if (!buffer.readBoolean()) return new Simulation(menu, null, running);
            int tick = buffer.readVarInt(), stock = buffer.readVarInt(), processed = buffer.readVarInt();
            int produced = buffer.readVarInt(), injected = buffer.readVarInt(), capacity = buffer.readVarInt(), load = buffer.readVarInt();
            String status = buffer.readUtf(32);
            int count = buffer.readVarInt();
            if (count < 0 || count > IndustrialProject.MAX_BLOCKS) throw new IllegalArgumentException("Invalid simulated cells");
            var angles = new java.util.LinkedHashMap<BlockPos, Float>();
            for (int i = 0; i < count; i++) angles.put(buffer.readBlockPos(), buffer.readFloat());
            int stored = buffer.readVarInt();
            int generated = buffer.readVarInt(), consumed = buffer.readVarInt(), energy = buffer.readVarInt(), lost = buffer.readVarInt();
            BlockPos diagnostic = buffer.readBoolean() ? buffer.readBlockPos() : null;
            var result = buffer.readIdentifier();
            int cargoCount = buffer.readVarInt();
            if (cargoCount < 0 || cargoCount > IndustrialProject.MAX_BLOCKS) throw new IllegalArgumentException("Invalid cargo count");
            var cargo = new java.util.ArrayList<EngineeringSimulation.Cargo>();
            for (int i = 0; i < cargoCount; i++) cargo.add(new EngineeringSimulation.Cargo(buffer.readBlockPos(),
                    buffer.readEnum(net.minecraft.core.Direction.class), buffer.readFloat()));
            return new Simulation(menu, new EngineeringSimulation.Telemetry(tick, stock, processed, produced,
                    injected, capacity, load, status, java.util.Map.copyOf(angles), stored, java.util.List.copyOf(cargo), result, generated, consumed, energy, lost, diagnostic), running);
        });

        @Override public Type<Simulation> type() { return TYPE; }
    }

    public record RecipePreview(int menu, Identifier product,
            java.util.List<net.minecraft.world.item.crafting.display.RecipeDisplay> displays) implements CustomPacketPayload {
        public static final int MAX_DISPLAYS = 12;
        static final Type<RecipePreview> TYPE = new Type<>(Identifier.fromNamespaceAndPath("quantumindustries", "engineering_recipes"));
        private static final StreamCodec<RegistryFriendlyByteBuf, RecipePreview> CODEC = StreamCodec.of((buffer, response) -> {
            buffer.writeVarInt(response.menu());
            buffer.writeIdentifier(response.product());
            buffer.writeVarInt(response.displays().size());
            for (var display : response.displays()) net.minecraft.world.item.crafting.display.RecipeDisplay.STREAM_CODEC.encode(buffer, display);
        }, buffer -> {
            int menu = buffer.readVarInt();
            var product = buffer.readIdentifier();
            int count = buffer.readVarInt();
            if (count < 0 || count > MAX_DISPLAYS) throw new IllegalArgumentException("Invalid recipe count");
            var displays = new java.util.ArrayList<net.minecraft.world.item.crafting.display.RecipeDisplay>(count);
            for (int i = 0; i < count; i++) displays.add(net.minecraft.world.item.crafting.display.RecipeDisplay.STREAM_CODEC.decode(buffer));
            return new RecipePreview(menu, product, java.util.List.copyOf(displays));
        });

        @Override public Type<RecipePreview> type() { return TYPE; }
    }

    public record Summary(UUID id, String name, boolean editable) {}

    private static void write(RegistryFriendlyByteBuf buffer, Reply response) {
        buffer.writeVarInt(response.menu());
        buffer.writeUtf(response.error(), 32);
        buffer.writeVarInt(response.projects().size());
        for (var project : response.projects()) {
            buffer.writeUUID(project.id());
            buffer.writeUtf(project.name(), IndustrialProject.MAX_NAME);
            buffer.writeBoolean(project.editable());
        }
        buffer.writeBoolean(response.document() != null);
        if (response.document() == null) return;
        var project = response.document();
        var redacted = new IndustrialProject(project.id(), project.author(), project.name(), project.version(),
                project.created(), project.modified(), project.dimensions(), project.elements(), Set.of(),
                project.resources(), project.environment(), java.util.Optional.empty());
        byte[] raw = IndustrialProject.CODEC.encodeStart(JsonOps.INSTANCE, redacted).getOrThrow().toString()
                .getBytes(StandardCharsets.UTF_8);
        if (raw.length > MAX_DOCUMENT_BYTES) throw new IllegalArgumentException("Engineering document too large");
        buffer.writeByteArray(raw);
    }

    private static Reply read(RegistryFriendlyByteBuf buffer) {
        int menu = buffer.readVarInt();
        String error = buffer.readUtf(32);
        int count = buffer.readVarInt();
        if (count < 0 || count > 128) throw new IllegalArgumentException("Invalid project list size");
        var projects = new java.util.ArrayList<Summary>();
        for (int i = 0; i < count; i++) {
            projects.add(new Summary(buffer.readUUID(), buffer.readUtf(IndustrialProject.MAX_NAME), buffer.readBoolean()));
        }
        IndustrialProject document = null;
        if (buffer.readBoolean()) {
            var json = JsonParser.parseString(new String(buffer.readByteArray(MAX_DOCUMENT_BYTES), StandardCharsets.UTF_8));
            document = IndustrialProject.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        }
        return new Reply(menu, error, java.util.List.copyOf(projects), document);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("5").playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof EngineeringMenu menu
                    && menu.containerId == request.menu()) menu.accept(player, request);
        }).playToClient(Reply.TYPE, Reply.CODEC, (reply, context) -> {
            if (context.player().containerMenu instanceof EngineeringMenu menu && menu.containerId == reply.menu()) {
                menu.receive(reply);
            }
        }).playToClient(Simulation.TYPE, Simulation.CODEC, (response, context) -> {
            if (context.player().containerMenu instanceof EngineeringMenu menu && menu.containerId == response.menu()) {
                menu.receive(response);
            }
        }).playToClient(RecipePreview.TYPE, RecipePreview.CODEC, (response, context) -> {
            if (context.player().containerMenu instanceof EngineeringMenu menu && menu.containerId == response.menu()) {
                menu.receive(response);
            }
        }).playToClient(EngineeringProjection.TYPE, EngineeringProjection.CODEC,
                (projection, context) -> EngineeringProjection.receive(projection));
    }
}
