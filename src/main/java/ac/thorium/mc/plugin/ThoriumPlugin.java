package ac.thorium.mc.plugin;

import ac.thorium.mc.plugin.capture.BukkitEvents;
import ac.thorium.mc.plugin.capture.PacketCapture;
import ac.thorium.mc.plugin.capture.EntityTracker;
import ac.thorium.mc.plugin.telemetry.TickTask;
import ac.thorium.mc.plugin.capture.OutboundCapture;
import ac.thorium.mc.plugin.command.ThoriumCommand;
import ac.thorium.mc.plugin.compat.ErrorGate;
import ac.thorium.mc.plugin.compat.PacketEventsVersions;
import ac.thorium.mc.plugin.compat.Reflect;
import ac.thorium.mc.plugin.compat.Scheduler;
import ac.thorium.mc.plugin.compat.ServerCompat;
import ac.thorium.mc.plugin.config.ConfigFile;
import ac.thorium.mc.plugin.config.PluginConfig;
import ac.thorium.mc.plugin.enforce.Enforcer;
import ac.thorium.mc.plugin.enforce.Mitigator;
import ac.thorium.mc.plugin.enforce.StaffAlerts;
import ac.thorium.mc.plugin.telemetry.SampleBuffer;
import ac.thorium.mc.plugin.telemetry.Telemetry;
import ac.thorium.mc.plugin.transport.*;
import ac.thorium.mc.plugin.world.SnapshotReader;
import ac.thorium.mc.plugin.world.WorldBlockEvents;
import ac.thorium.mc.plugin.world.WorldMirror;
import ac.thorium.mc.plugin.world.WorldSampler;
import ac.thorium.mc.proto.HelloAck;
import ac.thorium.mc.proto.IngestPolicy;
import ac.thorium.mc.proto.PluginUpdate;
import ac.thorium.mc.proto.Mitigate;
import ac.thorium.mc.proto.Verdict;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.logging.Level;

public final class ThoriumPlugin extends JavaPlugin {
    public static final File CONFIG_FILE = new File("config", "thorium.yml");
    private PluginConfig cfg;
    private ErrorGate gate;
    private Scheduler sched;
    private ServerCompat compat;
    private StaffAlerts alerts;
    private Enforcer enforcer;
    private ac.thorium.mc.plugin.config.NetworkSettings settings;
    private Telemetry telemetry;
    private EngineConnection connection;
    private PacketCapture capture;
    private OutboundCapture outbound;
    private Mitigator mitigator;
    private TickTask tickTask;
    private EntityTracker entityTracker;
    private BukkitEvents events;
    private ac.thorium.mc.plugin.capture.ActivityEvents activity;
    private WorldMirror world;
    private WorldSampler worldSampler;
    private WorldBlockEvents worldEvents;
    private boolean packetEventsReady;
    private boolean paperBoostsAvailable;
    private final ac.thorium.mc.plugin.enforce.MuteCache mutes = new ac.thorium.mc.plugin.enforce.MuteCache();
    private final ac.thorium.mc.plugin.integration.LoopGuard loopGuard = new ac.thorium.mc.plugin.integration.LoopGuard();
    private ac.thorium.mc.plugin.command.ModerationService moderation;
    private final java.util.List<ac.thorium.mc.plugin.command.ModerationCommand> modCommands = new java.util.ArrayList<>();
    private ac.thorium.mc.plugin.command.CommandRegistrar registrar;
    private ac.thorium.mc.plugin.integration.BridgeManager bridges;
    private ac.thorium.mc.plugin.capture.ChatListener chat;
    private ac.thorium.mc.api.ThoriumApi api;
    private Object moderationTimer;
    private volatile ac.thorium.mc.plugin.integration.PunishCommands punish = ac.thorium.mc.plugin.integration.PunishCommands.none();

    @Override
    public void onLoad() {
        try {
            PacketEvents.setAPI(SpigotPacketEventsBuilder.build(this));
            PacketEvents.getAPI().getSettings().checkForUpdates(false).reEncodeByDefault(false).debug(false);
            ServerVersion pinned = PacketEventsVersions.pinIfUnknown(getServer().getBukkitVersion());
            if (pinned != null) {
                getLogger().warning("Thorium: packetevents does not know " + getServer().getBukkitVersion()
                        + "; pinning it to " + pinned.getReleaseName() + " so capture still loads");
            }
            PacketEvents.getAPI().load();
            packetEventsReady = true;
        } catch (Throwable t) {
            getLogger().log(Level.SEVERE, "Thorium: packetevents failed to load; capture disabled", t);
        }
    }

    @Override
    public void onEnable() {
        cfg = loadConfig();
        gate = new ErrorGate(getLogger(), 60_000, System::currentTimeMillis);
        sched = Scheduler.create(this);
        compat = new ServerCompat(getServer());
        alerts = new StaffAlerts();
        registerRiptide();
        registerElytraBoost();
        ThoriumCommand command = new ThoriumCommand(this);
        getCommand("thorium").setExecutor(command);
        getCommand("thorium").setTabCompleter(command);
        ac.thorium.mc.plugin.command.ReportCommand report = new ac.thorium.mc.plugin.command.ReportCommand(() -> settings, () -> connection, () -> telemetry);
        getCommand("report").setExecutor(report);
        getCommand("report").setTabCompleter(report);
        enableModeration();
        if (packetEventsReady) {
            try { PacketEvents.getAPI().init(); } catch (Throwable t) { packetEventsReady = false; getLogger().log(Level.SEVERE, "Thorium: packetevents init failed; capture disabled", t); }
        }
        if (!cfg.isConfigured()) {
            getLogger().severe("Thorium: not configured. Run /thorium setup <code> with a code from the dashboard, or fill in " + CONFIG_FILE + " and run /thorium reconnect.");
            return;
        }
        if (cfg.needsServerName()) {
            getLogger().severe("Thorium: server-token is a network token, so server-name must say which server this is. "
                    + "Set server-name in " + CONFIG_FILE + " to a server on this network, then /thorium reconnect.");
            return;
        }
        if (!gatewayUsable()) return;
        startPipeline();
        getLogger().info("Thorium " + getDescription().getVersion() + " enabled on " + compat.software().name().replace("SERVER_SOFTWARE_", "") + " " + compat.mcVersion() + (sched.isFolia() ? " (Folia)" : ""));
        logCompatReport();
    }

    private void enableModeration() {
        moderation = new ac.thorium.mc.plugin.command.ModerationService(() -> connection, () -> cfg.messages);
        for (ac.thorium.mc.proto.ModAction a : ac.thorium.mc.plugin.command.ModerationCommand.ACTIONS) {
            ac.thorium.mc.plugin.command.ModerationCommand mc = ac.thorium.mc.plugin.command.ModerationCommand.create(a, moderation, sched, gate, () -> cfg.messages, () -> telemetry);
            modCommands.add(mc);
            org.bukkit.command.PluginCommand pc = getCommand("t" + mc.name());
            if (pc != null) { pc.setExecutor(mc); pc.setTabCompleter(mc); }
        }
        moderationTimer = sched.runGlobalTimer(() -> gate.run("moderation:tick", moderation::tick), 20L, 20L);
        chat = new ac.thorium.mc.plugin.capture.ChatListener(this, gate, mutes, () -> settings, () -> connection, () -> telemetry, () -> cfg.muteBlockedCommands);
        chat.register(sched);
        registrar = new ac.thorium.mc.plugin.command.CommandRegistrar(this, getLogger());
        bridges = new ac.thorium.mc.plugin.integration.BridgeManager(this, gate, sched, getLogger(), loopGuard, moderation::record);
        api = new ac.thorium.mc.plugin.integration.ThoriumApiImpl(moderation, mutes, bridges::imported);
        getServer().getServicesManager().register(ac.thorium.mc.api.ThoriumApi.class, api, this, org.bukkit.plugin.ServicePriority.Normal);
        sched.runGlobalLater(() -> gate.run("moderation:start", () -> {
            registrar.registerPlain(modCommands, cfg.takeOver);
            bridges.start(registrar::ownsKick);
            punish = cfg.resolvePunishCommands(bridges.primary());
            if (!punish.templates().isEmpty()) getLogger().info("Thorium: punish-commands " + punish.templates().keySet()
                    + (punish.presetSource().isEmpty() ? "" : " (presets for " + punish.presetSource() + ")"));
            refreshPushFeature();
        }), 1L);
    }

    private void refreshPushFeature() {
        Telemetry t = telemetry;
        EngineConnection c = connection;
        if (t == null || c == null) return;
        Boolean sent = t.advertisedPush();
        if (sent != null && sent != punish.canPush()) {
            getLogger().info("Thorium: punish-commands changed; reconnecting to update the engine");
            c.reconnectNow();
        }
    }

    public java.util.List<String> moderationStatus() {
        java.util.List<String> l = new java.util.ArrayList<>();
        String primary = bridges == null ? "" : bridges.primary();
        l.add("§7moderation: §fbridge " + (primary.isEmpty() ? "none" : primary)
                + (bridges == null ? "" : " §7(" + String.join(", ", bridges.names()) + ")"));
        java.util.List<String> names = registrar == null ? java.util.Collections.<String>emptyList() : registrar.registered();
        l.add("§7commands: §ftake-over " + cfg.takeOver.name().toLowerCase(java.util.Locale.ROOT) + "§7, plain: §f"
                + (names.isEmpty() ? "none (use /tban, /tmute, ...)" : "/" + String.join(" /", names)));
        l.add("§7punish-commands: §f" + (punish.templates().isEmpty() ? "none" : String.join(", ", punish.templates().keySet())));
        l.add("§7chat: §f" + (settings != null && settings.storeChat() ? "logged" : "not logged")
                + (chat != null && chat.usesPaperChat() ? " §7(AsyncChatEvent)" : " §7(AsyncPlayerChatEvent)")
                + "§7, muted here: §f" + mutes.size());
        return l;
    }

    private void logCompatReport() {
        for (String line : ThoriumCommand.compatLines(getDescription().getVersion(),
                compat.software().name().replace("SERVER_SOFTWARE_", ""), compat.mcVersion(),
                sched.isFolia(), System.getProperty("java.version", "?"),
                getServer().getOnlineMode(), compat.proxyForwarding(),
                world != null && world.enabled(), world == null ? 0 : world.heldSections(),
                SnapshotReader.branches())) {
            getLogger().info(line.replaceAll("\u00a7.", "").trim());
        }
    }

    private void registerElytraBoost() {
        try {
            @SuppressWarnings("unchecked")
            Class<? extends org.bukkit.event.Event> cls =
                    (Class<? extends org.bukkit.event.Event>) Class.forName("com.destroystokyo.paper.event.player.PlayerElytraBoostEvent");
            final java.lang.reflect.Method getPlayer = cls.getMethod("getPlayer");
            org.bukkit.event.Listener holder = new org.bukkit.event.Listener() {};
            getServer().getPluginManager().registerEvent(cls, holder, org.bukkit.event.EventPriority.MONITOR,
                    new org.bukkit.plugin.EventExecutor() {
                        @Override public void execute(org.bukkit.event.Listener l, org.bukkit.event.Event e) {
                            gate.run("event:elytraboost", () -> {
                                Object p = Reflect.invoke(getPlayer, e);
                                if (p instanceof org.bukkit.entity.Player && telemetry != null) {
                                    telemetry.event((org.bukkit.entity.Player) p, ac.thorium.mc.plugin.capture.EventFactory.boost("firework"));
                                }
                            });
                        }
                    }, this, true);
            paperBoostsAvailable = true;
        } catch (Throwable t) {
            getLogger().fine("Thorium: no PlayerElytraBoostEvent; firework boosts are read from right clicks");
        }
    }

    private void registerRiptide() {
        try {
            @SuppressWarnings("unchecked")
            Class<? extends org.bukkit.event.Event> cls =
                    (Class<? extends org.bukkit.event.Event>) Class.forName("org.bukkit.event.player.PlayerRiptideEvent");
            final java.lang.reflect.Method getPlayer = cls.getMethod("getPlayer");
            org.bukkit.event.Listener holder = new org.bukkit.event.Listener() {};
            getServer().getPluginManager().registerEvent(cls, holder, org.bukkit.event.EventPriority.MONITOR,
                    new org.bukkit.plugin.EventExecutor() {
                        @Override public void execute(org.bukkit.event.Listener l, org.bukkit.event.Event e) {
                            gate.run("event:riptide", () -> {
                                Object p = Reflect.invoke(getPlayer, e);
                                if (p instanceof org.bukkit.entity.Player && telemetry != null) {
                                    telemetry.event((org.bukkit.entity.Player) p, ac.thorium.mc.plugin.capture.EventFactory.boost("riptide"));
                                }
                            });
                        }
                    }, this, true);
        } catch (Throwable t) {
            getLogger().fine("Thorium: no riptide event on this server; elytra boosts from a trident will not be reported");
        }
    }

    private boolean gatewayUsable() {
        boolean dev = !cfg.devSessionToken.isEmpty();
        String msg = SessionAuth.insecureGatewayMessage(cfg.gatewayUrl, dev);
        if (msg != null) getLogger().severe(msg);
        return SessionAuth.gatewayAllowed(cfg.gatewayUrl, dev);
    }

    private void startPipeline() {
        String version = getDescription().getVersion();
        SampleBuffer buffer = new SampleBuffer(2048);
        settings = new ac.thorium.mc.plugin.config.NetworkSettings();
        enforcer = new Enforcer(getServer(), sched, compat, gate, alerts, cfg, settings, getLogger(), mutes, loopGuard, () -> punish);
        world = new WorldMirror();
        ConnectionConfig ccfg = new ConnectionConfig(cfg.gatewayUrl, cfg.devSessionToken, version);
        TokenSource tokens = new SessionAuth(cfg.gatewayUrl, cfg.serverToken, cfg.serverName, version, 10_000);
        connection = new EngineConnection(ccfg, tokens, () -> telemetry.buildHello(), new Handler(), getLogger());
        telemetry = new Telemetry(connection, buffer, world, compat, sched, gate, cfg, version, compat.cracked(getServer().getOnlineMode()), getLogger());
        telemetry.setPushCapable(() -> punish.canPush());
        if (entityTracker == null) entityTracker = new EntityTracker(cfg.entityRadius);
        if (packetEventsReady) {
            capture = new PacketCapture(telemetry, gate, entityTracker);
            PacketEvents.getAPI().getEventManager().registerListener(capture);
            outbound = new OutboundCapture(telemetry, entityTracker, gate);
            telemetry.setOutbound(outbound);
            PacketEvents.getAPI().getEventManager().registerListener(outbound);
            mitigator = new Mitigator(sched, compat, gate, cfg, () -> telemetry.tick(), telemetry::isAwaitedTeleport, getLogger());
            PacketEvents.getAPI().getEventManager().registerListener(mitigator);
            telemetry.enableTransactions(true);
        }
        events = new BukkitEvents(telemetry, capture, gate, settings);
        events.paperBoosts = paperBoostsAvailable;
        getServer().getPluginManager().registerEvents(events, this);
        activity = new ac.thorium.mc.plugin.capture.ActivityEvents(settings, () -> connection, telemetry, gate);
        getServer().getPluginManager().registerEvents(activity, this);
        activity.start(sched);
        final ac.thorium.mc.plugin.capture.ActivityEvents a = activity;
        ac.thorium.mc.api.ThoriumStats.bind((p, kind, key, amount) -> a.custom(p, kind, key, amount));
        worldEvents = new WorldBlockEvents(world, gate);
        getServer().getPluginManager().registerEvents(worldEvents, this);
        worldSampler = new WorldSampler(world, sched, gate, getServer(), this::engineReady);
        worldSampler.start();
        for (Player p : getServer().getOnlinePlayers()) telemetry.track(p);
        telemetry.start();
        tickTask = new TickTask(sched, compat, gate, telemetry, buffer);
        tickTask.start();
        connection.start();
    }

    private boolean engineReady() {
        EngineConnection c = connection;
        return c != null && c.state() == ConnectionState.READY;
    }

    private void stopPipeline() {
        if (tickTask != null) tickTask.stop();
        if (connection != null) connection.stop();
        if (worldSampler != null) worldSampler.stop();
        if (worldEvents != null) HandlerList.unregisterAll(worldEvents);
        if (telemetry != null) telemetry.stop();
        if (capture != null && packetEventsReady) PacketEvents.getAPI().getEventManager().unregisterListener(capture);
        if (outbound != null && packetEventsReady) PacketEvents.getAPI().getEventManager().unregisterListener(outbound);
        if (mitigator != null && packetEventsReady) PacketEvents.getAPI().getEventManager().unregisterListener(mitigator);
        if (events != null) HandlerList.unregisterAll(events);
        if (activity != null) { activity.stop(sched); HandlerList.unregisterAll(activity); }
        ac.thorium.mc.api.ThoriumStats.bind(null);
        activity = null;
        connection = null; telemetry = null; capture = null; outbound = null; mitigator = null; tickTask = null; events = null;
        worldSampler = null; worldEvents = null; world = null;
    }

    private PluginConfig loadConfig() {
        ConfigFile.migrate(new File(getDataFolder(), "config.yml").toPath(), CONFIG_FILE.toPath(), getLogger());
        if (!CONFIG_FILE.exists()) {
            try (InputStream in = getResource("config.yml")) {
                Files.createDirectories(CONFIG_FILE.toPath().getParent());
                Files.copy(in, CONFIG_FILE.toPath());
            } catch (IOException e) {
                getLogger().log(Level.SEVERE, "Thorium: could not write " + CONFIG_FILE, e);
            }
        }
        return PluginConfig.from(YamlConfiguration.loadConfiguration(CONFIG_FILE));
    }

    public void reconnect() {
        cfg = loadConfig();
        punish = cfg.resolvePunishCommands(bridges == null ? "" : bridges.primary());
        stopPipeline();
        if (!cfg.isConfigured()) { getLogger().severe("Thorium: still not configured."); return; }
        if (!gatewayUsable()) return;
        startPipeline();
    }

    @Override
    public void onDisable() {
        if (registrar != null) registrar.unregisterAll();
        if (bridges != null) bridges.stop();
        if (chat != null && sched != null) chat.unregister(sched);
        if (moderationTimer != null && sched != null) sched.cancel(moderationTimer);
        if (moderation != null) moderation.shutdown();
        if (api != null) getServer().getServicesManager().unregister(ac.thorium.mc.api.ThoriumApi.class, api);
        mutes.clear();
        stopPipeline();
        if (packetEventsReady) { try { PacketEvents.getAPI().terminate(); } catch (Throwable ignored) {} }
        if (sched != null) sched.cancelAll();
    }

    public EngineConnection connection() { return connection; }
    public Telemetry telemetry() { return telemetry; }
    public StaffAlerts staffAlerts() { return alerts; }
    public ServerCompat compat() { return compat; }
    public Scheduler scheduler() { return sched; }
    public PluginConfig config() { return cfg; }
    public WorldMirror world() { return world; }

    private final class Handler implements DownstreamHandler {
        @Override public void onHelloAck(HelloAck ack) {
            Telemetry t = telemetry;
            if (t != null && ack.hasPolicy()) t.applyPolicy(ack.getPolicy());
            if (t != null) t.snapshotAll();
            if (ack.hasConfig()) settings.apply(ack.getConfig());
            ac.thorium.mc.plugin.command.ModerationService m = moderation;
            if (m != null) m.flushHeld();
        }
        @Override public void onModerationResult(ac.thorium.mc.proto.ModerationResult r) { ac.thorium.mc.plugin.command.ModerationService m = moderation; if (m != null) m.onResult(r); }
        @Override public void onConfig(ac.thorium.mc.proto.NetworkConfig c) { settings.apply(c); }
        @Override public void onVerdict(Verdict v) { enforcer.accept(v); }
        @Override public void onMitigate(Mitigate m) { if (mitigator != null) mitigator.accept(m); }
        @Override public void onPolicy(IngestPolicy p) { Telemetry t = telemetry; if (t != null) t.applyPolicy(p); }
        @Override public void onPluginUpdate(PluginUpdate u) { getLogger().warning("Thorium: plugin update available: " + u.getVersion() + " " + u.getDownloadUrl()); }
        @Override public void onGatewayControl(int opcode, byte[] payload) {
            if (opcode == FrameDiscriminator.GATEWAY_MESSAGE) getLogger().info("Thorium gateway: " + new String(payload, StandardCharsets.UTF_8));
            else if (opcode == FrameDiscriminator.GATEWAY_MOD_UPDATE) getLogger().warning("Thorium gateway: update notice");
        }
        @Override public void onStateChange(ConnectionState from, ConnectionState to) {
            Level lvl = (to == ConnectionState.HELD || to == ConnectionState.STOPPED) ? Level.INFO : Level.FINE;
            getLogger().log(lvl, "Thorium: connection " + from + " -> " + to);
        }
        @Override public void onDisconnected() { Telemetry t = telemetry; if (t != null) t.onDisconnected(); }
    }
}
