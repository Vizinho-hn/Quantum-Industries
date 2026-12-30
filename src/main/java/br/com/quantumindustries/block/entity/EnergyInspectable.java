package br.com.quantumindustries.block.entity;

import net.minecraft.network.chat.Component;

/** Implemented by electrical block entities that expose energy readings to Energy Inspection Goggles and adjacent transfer. */
public interface EnergyInspectable {
    int energy();
    int capacity();
    Component inspectTitle();

    /** Whole percent. The product needs a long above 21 million FE. */
    static int percent(int energy, int capacity) {
        return capacity <= 0 ? 0 : (int) (energy * 100L / capacity);
    }

    default int receiveEnergy(int maxReceive) {
        return 0;
    }

    default Component inspectDetail() {
        return null;
    }

    default int extractEnergy(int maxExtract) {
        return 0;
    }

    default boolean acceptsBatteryDischarge() {
        return false;
    }
}
