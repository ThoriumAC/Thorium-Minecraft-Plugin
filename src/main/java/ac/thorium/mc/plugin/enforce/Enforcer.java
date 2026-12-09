package ac.thorium.mc.plugin.enforce;

import ac.thorium.mc.api.ThoriumApi;
import ac.thorium.mc.api.event.ThoriumPunishEvent;
import ac.thorium.mc.api.event.ThoriumPunishedEvent;
import ac.thorium.mc.plugin.compat.ErrorGate;
import ac.thorium.mc.plugin.compat.Scheduler;
import ac.thorium.mc.plugin.compat.ServerCompat;
import ac.thorium.mc.plugin.config.NetworkSettings;
import ac.thorium.mc.plugin.config.PluginConfig;
import ac.thorium.mc.plugin.integration.LoopGuard;
import ac.thorium.mc.plugin.integration.PunishCommands;
import ac.thorium.mc.plugin.telemetry.Names;
import ac.thorium.mc.proto.Verdict;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

public final class Enforcer implements Consumer<Verdict> {
    private final Server server;
    private final Scheduler sched;
    private final ServerCompat compat;
    private final ErrorGate gate;
    private final StaffAlerts alerts;
    private final PluginConfig cfg;
    private final NetworkSettings settings;
    private final Logger log;
    private final MuteCache mutes;
    private final LoopGuard guard;
    private final Supplier<PunishCommands> punish;
    private final java.util.Set<com.google.protobuf.ByteString> announced = java.util.Collections.newSetFromMap(
            new java.util.LinkedHashMap<com.google.protobuf.ByteString, Boolean>(64, 0.75f, false) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<com.google.protobuf.ByteString, Boolean> e) { return size() > 1024; }
            });
    private final PunishEvents events = new PunishEvents(4096);

    public Enforcer(Server server, Scheduler sched, ServerCompat compat, ErrorGate gate, StaffAlerts alerts, PluginConfig cfg, NetworkSettings settings, Logger log,
                    MuteCache mutes, LoopGuard guard, Supplier<PunishCommands> punish) {
        this.server = server; this.sched = sched; this.compat = compat; this.gate = gate; this.alerts = alerts; this.cfg = cfg; this.settings = settings; this.log = log;
        this.mutes = mutes; this.guard = guard; this.punish = punish;
    }

    @Override
    public void accept(Verdict v) {
        PunishCommands pc = punish.get();
        String template = pc == null ? null : pc.templateFor(v);
        if (template != null && !PunishCommands.validPlayerName(v.getPlayer().getUsername())) {
            log.warning("Thorium: not running punish command: '" + v.getPlayer().getUsername() + "' is not a valid player name");
            template = null;
        }
        Outcome o = EnforcementDecision.decide(v, cfg.enforce, template != null);
        log.info(MessageFormat.consoleLine(v, o));
        if (o == Outcome.LOG_ONLY) return;
        final String tpl = template;
        sched.runGlobal(() -> gate.run("enforce", () -> apply(v, o, tpl, pc)));
    }

    static ThoriumApi.Action apiAction(Verdict v) {
        switch (v.getAction()) {
            case ACTION_KICK: return ThoriumApi.Action.KICK;
            case ACTION_BAN: return v.getExpiresAtMs() > 0 ? ThoriumApi.Action.TEMPBAN : ThoriumApi.Action.BAN;
            case ACTION_UNBAN: return ThoriumApi.Action.UNBAN;
            case ACTION_MUTE: return ThoriumApi.Action.MUTE;
            case ACTION_UNMUTE: return ThoriumApi.Action.UNMUTE;
            case ACTION_WARN: return ThoriumApi.Action.WARN;
            default: return null;
        }
    }

    private static String pastTense(ThoriumApi.Action a) {
        switch (a) {
            case BAN: return "banned";
            case TEMPBAN: return "temp-banned";
            case UNBAN: return "unbanned";
            case MUTE: return "muted";
            case UNMUTE: return "unmuted";
            case WARN: return "warned";
            case KICK: return "kicked";
            default: return a.name().toLowerCase(Locale.ROOT);
        }
    }

    static final String JOIN_BANNED = "&8[&cThorium&8] &f%player% &7tried to join while banned";

    String staffLine(Verdict v) {
        ThoriumApi.Action a = apiAction(v);
        if (a == null) return null;
        if (v.getIssuer().isEmpty()) {
            if (a != ThoriumApi.Action.BAN && a != ThoriumApi.Action.TEMPBAN) return null;
            if (!firstAnnouncement(v, "join:")) return null;
            return MessageFormat.colour(joinBannedLine(v.getPlayer().getUsername(), v.getReason()));
        }
        if (!firstAnnouncement(v, "")) return null;
        return MessageFormat.format(cfg.messages.staffNotify.replace("%action%", pastTense(a)), v);
    }

    static String joinBannedLine(String player, String reason) {
        String line = JOIN_BANNED.replace("%player%", player == null ? "" : player);
        return reason == null || reason.isEmpty() ? line : line + " (" + reason + ")";
    }

    private boolean firstAnnouncement(Verdict v, String kind) {
        if (v.getPunishmentId().isEmpty()) return true;
        synchronized (announced) {
            return announced.add(com.google.protobuf.ByteString.copyFromUtf8(kind).concat(v.getPunishmentId()));
        }
    }

    private void apply(Verdict v, Outcome o, String template, PunishCommands pc) {
        String name = v.getPlayer().getUsername();
        UUID id = Names.uuid(v.getPlayer().getUuid());
        Player target = id == null ? null : server.getPlayer(id);
        if (target == null && !name.isEmpty()) target = server.getPlayerExact(name);
        if (id == null && target != null) id = target.getUniqueId();

        if (v.getStaff()) {
            String line = staffLine(v);
            if (line != null) for (Player staff : alerts.recipients(server.getOnlinePlayers())) staff.sendMessage(line);
        } else if (o == Outcome.STAFF_ALERT || o == Outcome.KICK || o == Outcome.KICK_COMMAND || o == Outcome.BAN_KICK || o == Outcome.BAN_COMMAND) {
            String alertLine = MessageFormat.format(cfg.alertFormat, v);
            for (Player staff : alerts.recipients(server.getOnlinePlayers())) staff.sendMessage(alertLine);
        }
        if (!EnforcementDecision.isPunishment(o)) return;

        ThoriumApi.Action action = apiAction(v);
        String issuer = v.getIssuer().isEmpty() ? "Thorium" : v.getIssuer();
        final Player p = target;
        final UUID uid = id;
        boolean actsHere = p != null || template != null || o == Outcome.UNBAN_LOCAL;
        if (!actsHere) return;
        if (action != null) {
            Boolean cancelled = events.decision(v.getPunishmentId());
            if (cancelled == null) {
                ThoriumPunishEvent ev = new ThoriumPunishEvent(id, name, action, v.getReason(), issuer, v.getExpiresAtMs(), !v.getStaff());
                server.getPluginManager().callEvent(ev);
                cancelled = ev.isCancelled();
                events.decide(v.getPunishmentId(), cancelled);
                if (cancelled) log.info("[Thorium] " + action + " of " + name + " cancelled by another plugin");
            }
            if (cancelled) return;
        }

        boolean applied = template != null && runTemplate(v, template, pc, id, name, issuer);
        switch (o) {
            case UNBAN_LOCAL:
            case UNBAN_COMMAND:
                if (liftVanillaBan(uid, name)) applied = true;
                break;
            case MUTE:
                if (p != null) {
                    boolean silent = pushedMuteHere(v, template != null && applied);
                    mutes.mute(p.getUniqueId(), v.getExpiresAtMs(), v.getReason(), issuer, silent);
                    if (!silent) sched.runForPlayer(p, () -> gate.run("enforce:mute", () -> p.sendMessage(MessageFormat.format(settings.muteMessage(), v))));
                    applied = true;
                } else if (template != null && applied) {
                    pushedMuteHere(v, true);
                }
                break;
            case UNMUTE:
                mutes.unmute(uid);
                if (p != null) {
                    sched.runForPlayer(p, () -> gate.run("enforce:unmute", () -> p.sendMessage(MessageFormat.colour(cfg.messages.unmuted))));
                    applied = true;
                }
                break;
            case WARN_PLAYER:
                if (p != null) {
                    sched.runForPlayer(p, () -> gate.run("enforce:warn", () -> warn(p, MessageFormat.format(settings.warnMessage(), v))));
                    applied = true;
                }
                break;
            case KICK:
                if (p != null) {
                    sched.runForPlayer(p, () -> gate.run("enforce:player", () -> {
                        guard.suppress(uid, name, "kick", System.currentTimeMillis());
                        compat.kick(p, MessageFormat.format(settings.kickMessage(), v));
                    }));
                    applied = true;
                }
                break;
            case BAN_KICK:
                if (p != null) {
                    sched.runForPlayer(p, () -> gate.run("enforce:player", () -> {
                        guard.suppress(uid, name, "kick", System.currentTimeMillis());
                        String screen = v.getExpiresAtMs() > 0 ? settings.tempbanMessage() : settings.banMessage(settings.kickMessage());
                        compat.kick(p, MessageFormat.format(screen, v));
                    }));
                    applied = true;
                }
                break;
            default:
                break;
        }
        if (action != null && applied && events.firstApplied(v.getPunishmentId())) {
            server.getPluginManager().callEvent(new ThoriumPunishedEvent(id, name, action, v.getReason(), issuer, v.getExpiresAtMs(), !v.getStaff()));
        }
    }

    private final java.util.Set<com.google.protobuf.ByteString> pushedMutes = java.util.Collections.newSetFromMap(
            new java.util.LinkedHashMap<com.google.protobuf.ByteString, Boolean>(64, 0.75f, false) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<com.google.protobuf.ByteString, Boolean> e) { return size() > 1024; }
            });

    private boolean pushedMuteHere(Verdict v, boolean pushedNow) {
        com.google.protobuf.ByteString pid = v.getPunishmentId();
        synchronized (pushedMutes) {
            if (pushedNow) { if (!pid.isEmpty()) pushedMutes.add(pid); return true; }
            return !pid.isEmpty() && pushedMutes.contains(pid);
        }
    }

    private boolean liftVanillaBan(UUID uid, String name) {
        if (name.isEmpty()) return false;
        BanList list = server.getBanList(BanList.Type.NAME);
        BanEntry e = list.getBanEntry(name);
        if (e == null) return false;
        guard.suppress(uid, name, "unban", System.currentTimeMillis());
        list.pardon(name);
        return true;
    }

    private boolean runTemplate(Verdict v, String template, PunishCommands pc, UUID id, String name, String issuer) {
        if (name.isEmpty()) { log.warning("Thorium: cannot run punish command for an unnamed player"); return false; }
        long now = System.currentTimeMillis();
        long duration = v.getExpiresAtMs() > 0 ? Math.max(1000L, v.getExpiresAtMs() - now) : 0L;
        String cmd = PunishCommands.render(template, name, id, v.getReason(), issuer, duration, v.getAlertType());
        if (cmd == null) { log.warning("Thorium: not running punish command: '" + name + "' is not a valid player name"); return false; }
        String key = pc == null ? null : pc.keyFor(v);
        guard.suppress(id, name, LoopGuard.family(key), now);
        if (key != null && (key.equals("ban") || key.equals("tempban"))) guard.suppress(id, name, "kick", now);
        log.info("[Thorium] running punish command: " + cmd);
        // Only a checked name may reach a console command.
        server.dispatchCommand(server.getConsoleSender(), cmd);
        return true;
    }

    @SuppressWarnings("deprecation")
    private static void warn(Player p, String message) {
        String first = message.split("\n", 2)[0];
        try {
            p.sendTitle("§c§lWARNING", first);
        } catch (Throwable noTitles) {
        }
        for (String line : message.split("\n")) p.sendMessage(line);
    }
}
