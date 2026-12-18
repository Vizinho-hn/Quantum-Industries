package br.com.quantumindustries.production;

import br.com.quantumindustries.QuantumIndustries;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Physical machines with two feed lanes and two discharge lanes. */
public enum Station implements StringRepresentable {
    PRECISION_LATHE,
    ATMOSPHERIC_COLLECTOR,
    AIR_COMPRESSOR,
    HEAT_EXCHANGER,
    CRYOGENIC_COLUMN,
    ELECTROLYTIC_CELL,
    MATERIAL_ANALYZER,
    INDUCTION_CRUCIBLE,
    CIRCUIT_ENGRAVER;

    private final String id = name().toLowerCase(Locale.ROOT);
    public static final StringRepresentable.EnumCodec<Station> CODEC = StringRepresentable.fromEnum(Station::values);

    @Override public String getSerializedName() { return id; }
    public Identifier key() { return Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, id); }
    public Block block() { return BuiltInRegistries.BLOCK.getValue(key()); }
    public static Station of(BlockState state) {
        for (var kind : values()) if (state.is(kind.block())) return kind;
        throw new IllegalArgumentException("No station bound to " + state);
    }
}
