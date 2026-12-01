package br.com.quantumindustries.logistics;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import net.minecraft.core.Direction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Six independent ports. Missing or malformed legacy data keeps automatic operation. */
public final class ConnectionModes {
    private final ConnectionMode[] modes = new ConnectionMode[6];

    private int synchronizedFaces;

    public ConnectionModes() { Arrays.fill(modes, ConnectionMode.AUTO); }
    public ConnectionMode get(Direction side) { return modes[side.get3DDataValue()]; }
    public void set(Direction side, ConnectionMode mode) {
        modes[side.get3DDataValue()] = java.util.Objects.requireNonNull(mode);
        synchronizedFaces &= ~(1 << side.get3DDataValue());
    }
    public boolean sync(Direction side,ConnectionMode mode) {
        int bit=1 << side.get3DDataValue();
        if(get(side)!=ConnectionMode.AUTO && (synchronizedFaces&bit)==0)return false;
        if(get(side)==mode)return false;
        set(side,mode);
        synchronizedFaces|=bit;
        return true;
    }
    public void save(ValueOutput out) {
        save(out,"connection_modes");
    }
    public void save(ValueOutput out,String key) {
        if(synchronizedFaces!=0)out.putInt(key+"_linked",synchronizedFaces);
        out.store(key, Codec.INT.listOf(), Arrays.stream(modes).map(Enum::ordinal).toList());
    }
    public void load(ValueInput in) {
        load(in,"connection_modes");
    }
    public void load(ValueInput in,String key) {
        Arrays.fill(modes, ConnectionMode.AUTO);
        synchronizedFaces=in.getIntOr(key+"_linked",0)&63;
        var stored = in.read(key, Codec.INT.listOf()).orElse(java.util.List.of());
        if (stored.size() != 6) return;
        var values = ConnectionMode.values();
        for (int i = 0; i < 6; i++) {
            int value = stored.get(i);
            if (value >= 0 && value < values.length) modes[i] = values[value];
        }
    }
}
