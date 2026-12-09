package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.plugin.compat.ErrorGate;
import ac.thorium.mc.plugin.compat.Scheduler;
import org.bukkit.plugin.Plugin;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.logging.Logger;

public final class BridgeContext {
    public final Plugin plugin;
    public final ErrorGate gate;
    public final Scheduler sched;
    public final Logger log;
    public final Consumer<Imported> sink;
    public final BooleanSupplier importVanillaKicks;
    public final BooleanSupplier thoriumOwnsKick;

    public BridgeContext(Plugin plugin, ErrorGate gate, Scheduler sched, Logger log, Consumer<Imported> sink,
                         BooleanSupplier importVanillaKicks, BooleanSupplier thoriumOwnsKick) {
        this.plugin = plugin; this.gate = gate; this.sched = sched; this.log = log; this.sink = sink;
        this.importVanillaKicks = importVanillaKicks; this.thoriumOwnsKick = thoriumOwnsKick;
    }
}
