package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.proto.ModAction;
import litebans.api.Entry;
import litebans.api.Events;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.UUID;

public final class LiteBansBridge implements ModerationBridge {
    public static final String NAME = "LiteBans";
    private Events.Listener listener;

    @Override public String name() { return NAME; }
    @Override public boolean importsKicks() { return true; }

    @Override
    public void start(BridgeContext ctx) {
        listener = new Events.Listener() {
            @Override public void entryAdded(Entry e) { ctx.gate.run("bridge:litebans", () -> added(ctx, e)); }
            @Override public void entryRemoved(Entry e) { ctx.gate.run("bridge:litebans", () -> removed(ctx, e)); }
        };
        Events.get().register(listener);
    }

    @Override
    public void stop() {
        if (listener != null) { try { Events.get().unregister(listener); } catch (Throwable ignored) {} }
        listener = null;
    }

    private static void added(BridgeContext ctx, Entry e) {
        UUID id = Uuids.parse(e.getUuid());
        if (id == null) return;
        String type = String.valueOf(e.getType()).toLowerCase(Locale.ROOT);
        long end = e.getDateEnd();
        boolean temp = end > 0 && !e.isPermanent();
        ModAction a;
        switch (type) {
            case "ban": a = temp ? ModAction.MOD_ACTION_TEMPBAN : ModAction.MOD_ACTION_BAN; break;
            case "mute": a = ModAction.MOD_ACTION_MUTE; break;
            case "warn": a = ModAction.MOD_ACTION_WARN; temp = false; break;
            case "kick": a = ModAction.MOD_ACTION_KICK; temp = false; break;
            default: return;
        }
        ctx.sink.accept(new Imported(a, id, nameOf(id), e.getExecutorName(), e.getReason(), temp ? end : 0, NAME, type + ":" + e.getId()));
    }

    private static void removed(BridgeContext ctx, Entry e) {
        UUID id = Uuids.parse(e.getUuid());
        if (id == null) return;
        String type = String.valueOf(e.getType()).toLowerCase(Locale.ROOT);
        ModAction a;
        switch (type) {
            case "ban": a = ModAction.MOD_ACTION_UNBAN; break;
            case "mute": a = ModAction.MOD_ACTION_UNMUTE; break;
            default: return;
        }
        ctx.sink.accept(new Imported(a, id, nameOf(id), e.getRemovedByName(), "", 0, NAME, type + ":" + e.getId() + ":removed"));
    }

    @SuppressWarnings("deprecation")
    static String nameOf(UUID id) {
        Player p = Bukkit.getPlayer(id);
        if (p != null) return p.getName();
        try { OfflinePlayer op = Bukkit.getOfflinePlayer(id); return op == null || op.getName() == null ? "" : op.getName(); } catch (Throwable t) { return ""; }
    }
}
