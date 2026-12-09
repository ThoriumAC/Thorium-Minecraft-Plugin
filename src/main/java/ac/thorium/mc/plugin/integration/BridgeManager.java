package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.plugin.compat.ErrorGate;
import ac.thorium.mc.plugin.compat.Scheduler;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.logging.Logger;

public final class BridgeManager {
    private final Plugin plugin;
    private final ErrorGate gate;
    private final Scheduler sched;
    private final Logger log;
    private final LoopGuard guard;
    private final Consumer<Imported> recorder;
    private final List<ModerationBridge> active = new ArrayList<>();
    private volatile String primary = "";

    public BridgeManager(Plugin plugin, ErrorGate gate, Scheduler sched, Logger log, LoopGuard guard, Consumer<Imported> recorder) {
        this.plugin = plugin; this.gate = gate; this.sched = sched; this.log = log; this.guard = guard; this.recorder = recorder;
    }

    private static boolean enabled(Plugin self, String name) {
        Plugin p = self.getServer().getPluginManager().getPlugin(name);
        return p != null && p.isEnabled();
    }

    public synchronized void start(BooleanSupplier thoriumOwnsKick) {
        stop();
        List<ModerationBridge> found = new ArrayList<>();
        // Names are checked as strings: a direct reference loads the bridge without its plugin.
        if (enabled(plugin, "LiteBans")) found.add(newBridge("ac.thorium.mc.plugin.integration.LiteBansBridge"));
        if (enabled(plugin, "AdvancedBan")) found.add(new AdvancedBanBridge());
        if (enabled(plugin, "Essentials")) found.add(new EssentialsBridge());
        found.add(new VanillaBridge());
        boolean otherImportsKicks = false;
        for (ModerationBridge b : found) if (b != null && b.importsKicks()) otherImportsKicks = true;
        final boolean vanillaKicks = !otherImportsKicks;
        BridgeContext ctx = new BridgeContext(plugin, gate, sched, log, this::imported, () -> vanillaKicks, thoriumOwnsKick);
        for (ModerationBridge b : found) {
            if (b == null) continue;
            try {
                b.start(ctx);
                active.add(b);
                if (primary.isEmpty() && !(b instanceof VanillaBridge)) primary = b.name();
            } catch (Throwable t) {
                log.warning("Thorium: could not hook " + b.name() + " (" + t + "); its actions will not be imported");
            }
        }
        if (!primary.isEmpty()) log.info(detectedLine(primary));
    }

    static String detectedLine(String primary) {
        if (EssentialsBridge.NAME.equals(primary)) {
            return "Thorium: moderation bridge Essentials detected; its mutes are recorded in Thorium, and its bans are picked up from the server ban list (checked about every 30s)";
        }
        return "Thorium: moderation bridge " + primary + " detected; its bans, mutes, warns and kicks are recorded in Thorium";
    }

    private ModerationBridge newBridge(String cls) {
        try { return (ModerationBridge) Class.forName(cls).getDeclaredConstructor().newInstance(); }
        catch (Throwable t) { log.warning("Thorium: could not load " + cls + ": " + t); return null; }
    }

    public synchronized void stop() {
        for (ModerationBridge b : active) { try { b.stop(); } catch (Throwable ignored) {} }
        active.clear();
        primary = "";
    }

    public String primary() { return primary; }

    public synchronized List<String> names() {
        List<String> out = new ArrayList<>();
        for (ModerationBridge b : active) out.add(b.name());
        return Collections.unmodifiableList(out);
    }

    public void imported(Imported i) {
        long now = System.currentTimeMillis();
        long window = VanillaBridge.NAME.equals(i.sourcePlugin) ? VanillaBridge.GUARD_WINDOW_MS : LoopGuard.WINDOW_MS;
        if (!i.accept(guard, now, window)) return;
        log.fine("Thorium: importing " + i);
        recorder.accept(i);
    }
}
