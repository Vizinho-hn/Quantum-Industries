package br.com.quantumindustries.engineering;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

public record EngineeringProjection(Identifier dimension, BlockPos origin, Rotation rotation, UUID project,
        List<IndustrialProject.Element> elements) implements CustomPacketPayload {
    private static final Codec<List<IndustrialProject.Element>> CELLS =
            IndustrialProject.Element.CODEC.listOf(0, IndustrialProject.MAX_BLOCKS);
    private static final int MAX_BYTES = 512 * 1024;
    private static Consumer<EngineeringProjection> receiver = projection -> {};
    static final Type<EngineeringProjection> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("quantumindustries", "engineering_projection"));
    static final StreamCodec<RegistryFriendlyByteBuf, EngineeringProjection> CODEC = StreamCodec.of((buffer, value) -> {
        buffer.writeIdentifier(value.dimension());
        buffer.writeBlockPos(value.origin());
        buffer.writeEnum(value.rotation());
        buffer.writeUUID(value.project());
        var bytes = CELLS.encodeStart(JsonOps.INSTANCE, value.elements()).getOrThrow().toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Projection too large");
        buffer.writeByteArray(bytes);
    }, buffer -> {
        var dimension = buffer.readIdentifier();
        var origin = buffer.readBlockPos();
        var rotation = buffer.readEnum(Rotation.class);
        var project = buffer.readUUID();
        var json = JsonParser.parseString(new String(buffer.readByteArray(MAX_BYTES), StandardCharsets.UTF_8));
        return new EngineeringProjection(dimension, origin, rotation, project, CELLS.parse(JsonOps.INSTANCE, json).getOrThrow());
    });

    public EngineeringProjection {
        origin = origin.immutable();
        elements = List.copyOf(elements);
    }

    @Override public Type<EngineeringProjection> type() { return TYPE; }
    public static void setClientReceiver(Consumer<EngineeringProjection> sink) { receiver = sink; }
    static void receive(EngineeringProjection value) { receiver.accept(value); }

    public static Rotation orientation(Direction facing) {
        return switch (facing) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    public BlockPos position(BlockPos local) {
        int x = local.getX(), z = local.getZ();
        return switch (rotation) {
            case CLOCKWISE_90 -> origin.offset(-z, local.getY(), x);
            case CLOCKWISE_180 -> origin.offset(-x, local.getY(), -z);
            case COUNTERCLOCKWISE_90 -> origin.offset(z, local.getY(), -x);
            case NONE -> origin.offset(x, local.getY(), z);
        };
    }

    public enum Match { MATCHING, MISSING, WRONG_BLOCK, WRONG_ORIENTATION, OBSTRUCTED }

    public static Match compare(BlockState expected, BlockState actual, boolean collides) {
        if (actual.is(expected.getBlock())) {
            for (var property : List.of(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
                if (mismatch(expected, actual, property)) return Match.WRONG_ORIENTATION;
            }
            return Match.MATCHING;
        }
        if (actual.isAir() || actual.canBeReplaced()) return Match.MISSING;
        return collides ? Match.OBSTRUCTED : Match.WRONG_BLOCK;
    }

    private static <T extends Comparable<T>> boolean mismatch(BlockState expected, BlockState actual,
            net.minecraft.world.level.block.state.properties.Property<T> property) {
        return expected.hasProperty(property) && !expected.getValue(property).equals(actual.getValue(property));
    }
}
