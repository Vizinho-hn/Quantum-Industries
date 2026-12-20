package br.com.quantumindustries.facility;

import java.util.function.IntUnaryOperator;
import net.minecraft.network.chat.Component;

/** Both indicators sample the same model as the server. Coordinates are in the machine's own units. */
public record OperatingCurve(int minimum, int maximum, int setting, Component reading, IntUnaryOperator response) {
    public interface Instrument {
        OperatingCurve curve();
        default boolean coolingEnabled() { return false; }
        default boolean adjustableCooling() { return false; }
    }

    public OperatingCurve {
        if (maximum <= minimum || setting < minimum || setting > maximum)
            throw new IllegalArgumentException("Instrument scale");
    }

    public int at(int x) {
        return Math.clamp(response.applyAsInt(Math.clamp(x, minimum, maximum)), 0, 100);
    }
    public int percent() { return at(setting); }

    public int sample(int step, int divisions) {
        return at(minimum + Math.round((maximum - minimum) * (step / (float) divisions)));
    }
    public float marker() { return (setting - minimum) / (float) (maximum - minimum); }
}
