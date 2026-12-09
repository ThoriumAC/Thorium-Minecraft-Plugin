package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.proto.ModAction;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.server.ServerCommandEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class VanillaBridge implements ModerationBridge, Listener {
    public static final String NAME = "vanilla";
    public static final long GUARD_WINDOW_MS = 40_000L;
    private static final long PERIOD_TICKS = 600L;
    private static final long KICK_WINDOW_MS = 2_000L;

    private BridgeContext ctx;
    private Map<String, BanListDiff.Ban> last;
    private Object timer;
    private volatile String pendingKickTarget = "";
    private volatile String pendingKickIssuer = "";
    private volatile long pendingKickAt;

    @Override public String name() { return NAME; }
    @Override public boolean importsKicks() { return false; }

    @Override
    public void start(BridgeContext ctx) {
        this.ctx = ctx;
        last = snapshot();
        timer = ctx.sched.runGlobalTimer(() -> ctx.gate.run("bridge:vanilla", this::poll), PERIOD_TICKS, PERIOD_TICKS);
        Bukkit.getPluginManager().registerEvents(this, ctx.plugin);
    }

    @Override
    public void stop() {
        if (ctx != null && timer != null) ctx.sched.cancel(timer);
        timer = null;
        HandlerList.unregisterAll(this);
    }

    static Map<String, BanListDiff.Ban> snapshot() {
        List<BanListDiff.Ban> out = new ArrayList<>();
        for (BanEntry e : Bukkit.getBanList(BanList.Type.NAME).getBanEntries()) {
            out.add(new BanListDiff.Ban(e.getTarget(), e.getSource(), e.getReason(),
                    e.getCreated() == null ? 0 : e.getCreated().getTime(), e.getExpiration() == null ? 0 : e.getExpiration().getTime()));
        }
        return BanListDiff.index(out);
    }

    void poll() {
        Map<String, BanListDiff.Ban> now = snapshot();
        BanListDiff d = BanListDiff.of(last, now, System.currentTimeMillis());
        last = now;
        for (BanListDiff.Ban b : d.added) {
            if ("Thorium".equals(b.source)) continue;
            ModAction a = b.expiresMs > 0 ? ModAction.MOD_ACTION_TEMPBAN : ModAction.MOD_ACTION_BAN;
            ctx.sink.accept(new Imported(a, uuidOf(b.name), b.name, issuer(b.source), stripColours(b.reason), b.expiresMs, NAME, "ban:" + b.id()));
        }
        for (BanListDiff.Ban b : d.removed) {
            if ("Thorium".equals(b.source)) continue;
            ctx.sink.accept(new Imported(ModAction.MOD_ACTION_UNBAN, uuidOf(b.name), b.name, "", "", 0, NAME, "ban:" + b.id() + ":removed"));
        }
    }

    private static final java.util.regex.Pattern COLOUR = java.util.regex.Pattern.compile("[\u00A7&](?:#[0-9A-Fa-f]{6}|[0-9A-Fa-fK-Ok-oRrXx])");

    static String stripColours(String s) {
        if (s == null || s.isEmpty()) return "";
        String out = COLOUR.matcher(s).replaceAll("");
        return out.replace("\u00A7", "").trim();
    }

    static String issuer(String source) {
        source = stripColours(source);
        if (source.isEmpty() || source.equals("(Unknown)")) return "";
        if (source.equalsIgnoreCase("Server") || source.equalsIgnoreCase("CONSOLE")) return "Console";
        return source;
    }

    private static java.util.UUID uuidOf(String name) {
        Player p = Bukkit.getPlayerExact(name);
        return p == null ? null : p.getUniqueId();
    }


    static String kickTarget(String commandLine) {
        if (commandLine == null) return "";
        String s = commandLine.trim();
        if (s.startsWith("/")) s = s.substring(1);
        String[] parts = s.split("\\s+");
        if (parts.length < 2) return "";
        String label = parts[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (colon >= 0) {
            if (label.startsWith("thorium:")) return "";
            label = label.substring(colon + 1);
        }
        return label.equals("kick") || label.equals("ekick") ? parts[1] : "";
    }

    private void noteKick(CommandSender sender, String line) {
        if (!ctx.importVanillaKicks.getAsBoolean()) return;
        String target = kickTarget(line);
        if (target.isEmpty()) return;
        String label = line.trim().startsWith("/") ? line.trim().substring(1) : line.trim();
        if (!label.contains(":") && ctx.thoriumOwnsKick.getAsBoolean()) return;
        pendingKickTarget = target;
        pendingKickIssuer = sender instanceof Player ? sender.getName() : "Console";
        pendingKickAt = System.currentTimeMillis();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent e) { ctx.gate.run("bridge:vanilla:cmd", () -> noteKick(e.getPlayer(), e.getMessage())); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onServerCommand(ServerCommandEvent e) { ctx.gate.run("bridge:vanilla:cmd", () -> noteKick(e.getSender(), e.getCommand())); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKick(PlayerKickEvent e) {
        ctx.gate.run("bridge:vanilla:kick", () -> {
            long now = System.currentTimeMillis();
            if (now - pendingKickAt > KICK_WINDOW_MS || !e.getPlayer().getName().equalsIgnoreCase(pendingKickTarget)) return;
            pendingKickTarget = "";
            Player p = e.getPlayer();
            String reason = stripColours(e.getReason());
            ctx.sink.accept(new Imported(ModAction.MOD_ACTION_KICK, p.getUniqueId(), p.getName(), pendingKickIssuer, reason, 0, NAME,
                    "kick:" + p.getUniqueId() + ":" + now));
        });
    }
}
