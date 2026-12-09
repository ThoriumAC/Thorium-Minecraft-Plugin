package ac.thorium.mc.plugin.capture;

import ac.thorium.mc.api.event.ThoriumChatLogEvent;
import ac.thorium.mc.plugin.compat.ErrorGate;
import ac.thorium.mc.plugin.compat.Reflect;
import ac.thorium.mc.plugin.compat.Scheduler;
import ac.thorium.mc.plugin.config.NetworkSettings;
import ac.thorium.mc.plugin.enforce.MessageFormat;
import ac.thorium.mc.plugin.enforce.MuteCache;
import ac.thorium.mc.plugin.enforce.MutedCommands;
import ac.thorium.mc.plugin.telemetry.Names;
import ac.thorium.mc.plugin.telemetry.Telemetry;
import ac.thorium.mc.plugin.transport.EngineConnection;
import ac.thorium.mc.proto.Chat;
import ac.thorium.mc.proto.ChatLine;
import ac.thorium.mc.proto.PlayerRef;
import ac.thorium.mc.proto.UpStream;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class ChatListener implements Listener {
    public static final String EXEMPT = "thorium.mute.exempt";
    private static final String PAPER_CHAT = "io.papermc.paper.event.player.AsyncChatEvent";

    private final Plugin plugin;
    private final ErrorGate gate;
    private final MuteCache mutes;
    private final Supplier<NetworkSettings> settings;
    private final Supplier<EngineConnection> connection;
    private final Supplier<Telemetry> telemetry;
    private final Supplier<MutedCommands> blocked;
    private final Map<UUID, Long> told = new ConcurrentHashMap<>();
    private final ChatBuffer buffer = new ChatBuffer();
    private final Listener holder = new Listener() {};
    private Object timer;
    private boolean paper;
    private Method message;
    private Method plainSerialize;
    private Object plainSerializer;

    public ChatListener(Plugin plugin, ErrorGate gate, MuteCache mutes, Supplier<NetworkSettings> settings,
                        Supplier<EngineConnection> connection, Supplier<Telemetry> telemetry, Supplier<MutedCommands> blocked) {
        this.plugin = plugin; this.gate = gate; this.mutes = mutes; this.settings = settings; this.connection = connection; this.telemetry = telemetry;
        this.blocked = blocked;
    }

    public boolean usesPaperChat() { return paper; }

    @SuppressWarnings("unchecked")
    public void register(Scheduler sched) {
        Class<? extends Event> cls = null;
        try {
            Class<?> c = Class.forName(PAPER_CHAT);
            Method msg = c.getMethod("message");
            Class<?> component = msg.getReturnType();
            // Not a literal "net.kyori" name: shading would rewrite it.
            String serializerName = component.getName().replace(".text.Component", ".text.serializer.plain.PlainTextComponentSerializer");
            Class<?> ser = Class.forName(serializerName, true, component.getClassLoader());
            Object instance = ser.getMethod("plainText").invoke(null);
            Method serialize = ser.getMethod("serialize", component);
            serialize.setAccessible(true);
            message = msg; plainSerializer = instance; plainSerialize = serialize;
            cls = (Class<? extends Event>) c;
            paper = true;
        } catch (Throwable t) {
            cls = org.bukkit.event.player.AsyncPlayerChatEvent.class;
            paper = false;
        }
        final Class<? extends Event> chat = cls;
        registerMuteCheck(chat);
        if (paper) registerMuteCheck(org.bukkit.event.player.AsyncPlayerChatEvent.class);
        plugin.getServer().getPluginManager().registerEvent(chat, holder, EventPriority.MONITOR, new EventExecutor() {
            @Override public void execute(Listener l, Event e) { if (chat.isInstance(e)) gate.run("chat:log", () -> monitor(e)); }
        }, plugin, false);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        timer = sched.runGlobalTimer(() -> gate.run("chat:flush", this::flush), 20L, 20L);
    }

    private void registerMuteCheck(final Class<? extends Event> chat) {
        plugin.getServer().getPluginManager().registerEvent(chat, holder, EventPriority.LOWEST, new EventExecutor() {
            @Override public void execute(Listener l, Event e) { if (chat.isInstance(e)) gate.run("chat:mute", () -> lowest(e)); }
        }, plugin, false);
    }

    public void unregister(Scheduler sched) {
        if (timer != null) sched.cancel(timer);
        timer = null;
        HandlerList.unregisterAll(holder);
        HandlerList.unregisterAll(this);
        buffer.clear();
        told.clear();
    }

    private static Player player(Event e) { return e instanceof PlayerEvent ? ((PlayerEvent) e).getPlayer() : null; }

    private boolean mutedHere(Player p, long now) {
        return mutes.get(p.getUniqueId(), now) != null && !p.hasPermission(EXEMPT);
    }

    private void lowest(Event e) {
        Player p = player(e);
        if (p == null || !(e instanceof Cancellable)) return;
        long now = System.currentTimeMillis();
        MuteCache.Mute m = mutes.get(p.getUniqueId(), now);
        if (m == null || p.hasPermission(EXEMPT)) return;
        ((Cancellable) e).setCancelled(true);
        if (m.silent) return;
        Long last = told.get(p.getUniqueId());
        if (last != null && now - last >= 0 && now - last < TELL_INTERVAL_MS) return;
        told.put(p.getUniqueId(), now);
        tellMuted(p, m, now);
    }

    private static final long TELL_INTERVAL_MS = 1000L;

    private void tellMuted(Player p, MuteCache.Mute m, long now) {
        NetworkSettings s = settings.get();
        String template = s == null ? NetworkSettings.DEFAULT_MUTE_MESSAGE : s.muteMessage();
        p.sendMessage(MessageFormat.moderation(template, p.getName(), m.reason, m.issuer, m.expiresAtMs, now));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        gate.run("chat:mute-command", () -> {
            if (e.isCancelled()) return;
            MutedCommands b = blocked.get();
            if (b == null || !b.blocks(e.getMessage())) return;
            Player p = e.getPlayer();
            long now = System.currentTimeMillis();
            MuteCache.Mute m = mutes.get(p.getUniqueId(), now);
            if (m == null || p.hasPermission(EXEMPT)) return;
            e.setCancelled(true);
            tellMuted(p, m, now);
        });
    }

    private String text(Event e) {
        if (paper) {
            Object component = Reflect.invoke(message, e);
            Object s = component == null ? null : Reflect.invoke(plainSerialize, plainSerializer, component);
            return s == null ? "" : s.toString();
        }
        return ((org.bukkit.event.player.AsyncPlayerChatEvent) e).getMessage();
    }

    private void monitor(Event e) {
        NetworkSettings s = settings.get();
        if (s == null || !s.storeChat()) return;
        Player p = player(e);
        if (p == null) return;
        long now = System.currentTimeMillis();
        boolean cancelled = e instanceof Cancellable && ((Cancellable) e).isCancelled();
        boolean byThorium = cancelled && mutedHere(p, now);
        boolean byOther = cancelled && !byThorium;
        String text = text(e);
        ThoriumChatLogEvent log = new ThoriumChatLogEvent(p, text, byThorium, byOther);
        Bukkit.getPluginManager().callEvent(log);
        if (log.isCancelled()) return;
        Telemetry t = telemetry.get();
        PlayerRef ref = t != null ? t.ref(p) : Names.ref(p.getUniqueId(), p.getName(), false);
        buffer.offer(ChatLine.newBuilder().setPlayer(ref).setAtMs(now).setText(ChatBuffer.clamp(log.getMessage()))
                .setCancelled(byThorium).setCancelledByOther(byOther).build());
    }

    void flush() {
        NetworkSettings s = settings.get();
        if (s == null || !s.storeChat()) { buffer.clear(); return; }
        EngineConnection c = connection.get();
        if (c == null) return;
        while (!buffer.isEmpty()) {
            List<ChatLine> batch = buffer.drain();
            if (batch.isEmpty()) return;
            if (!c.send(UpStream.newBuilder().setChat(Chat.newBuilder().addAllLines(batch)).build())) { buffer.requeue(batch); return; }
        }
    }

    public int queued() { return buffer.size(); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        gate.run("chat:quit", () -> { mutes.forget(e.getPlayer().getUniqueId()); told.remove(e.getPlayer().getUniqueId()); });
    }
}
