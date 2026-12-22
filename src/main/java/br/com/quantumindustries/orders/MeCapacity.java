package br.com.quantumindustries.orders;

/** Runtime-only ownership. A paid interval never survives reload or migrates to another grid. */
public interface MeCapacity {
    String SOCKET = "quantumindustries:cpu_socket";
    int BYTES = 4096;

    IndustrialController qiProvider();
    void qiProvider(IndustrialController provider);
    default boolean qiAvailable() { return true; }
}
