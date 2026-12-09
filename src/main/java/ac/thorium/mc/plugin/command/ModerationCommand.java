package ac.thorium.mc.plugin.command;

import ac.thorium.mc.plugin.compat.ErrorGate;
import ac.thorium.mc.plugin.compat.Scheduler;
import ac.thorium.mc.plugin.config.Messages;
import ac.thorium.mc.plugin.enforce.MessageFormat;
import ac.thorium.mc.plugin.telemetry.Names;
import ac.thorium.mc.plugin.telemetry.Telemetry;
import ac.thorium.mc.proto.ModAction;
import ac.thorium.mc.proto.ModerationRequest;
import ac.thorium.mc.proto.ModerationResult;
import ac.thorium.mc.proto.PlayerRef;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public class ModerationCommand implements CommandExecutor, TabCompleter {
    public static final String PARENT_PERMISSION = "thorium.moderator";
    public static final List<String> DURATION_PRESETS = Collections.unmodifiableList(Arrays.asList("1h", "1d", "7d", "30d", "perm"));
    public static final ModAction[] ACTIONS = {
            ModAction.MOD_ACTION_BAN, ModAction.MOD_ACTION_TEMPBAN, ModAction.MOD_ACTION_UNBAN, ModAction.MOD_ACTION_MUTE,
            ModAction.MOD_ACTION_UNMUTE, ModAction.MOD_ACTION_WARN, ModAction.MOD_ACTION_KICK, ModAction.MOD_ACTION_HISTORY};

    protected final ModAction action;
    protected final ModerationService service;
    protected final Scheduler sched;
    protected final ErrorGate gate;
    protected final Supplier<Messages> messages;
    protected final Supplier<Telemetry> telemetry;

    public ModerationCommand(ModAction action, ModerationService service, Scheduler sched, ErrorGate gate,
                             Supplier<Messages> messages, Supplier<Telemetry> telemetry) {
        this.action = action; this.service = service; this.sched = sched; this.gate = gate; this.messages = messages; this.telemetry = telemetry;
    }

    public static ModerationCommand create(ModAction action, ModerationService service, Scheduler sched, ErrorGate gate,
                                           Supplier<Messages> messages, Supplier<Telemetry> telemetry) {
        return action == ModAction.MOD_ACTION_HISTORY
                ? new HistoryCommand(service, sched, gate, messages, telemetry)
                : new ModerationCommand(action, service, sched, gate, messages, telemetry);
    }

    public ModAction action() { return action; }

    public String name() { return ModerationArgs.command(action); }

    public String permission() { return "thorium." + name(); }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        gate.run("command:" + name(), () -> execute(sender, label, args));
        return true;
    }

    protected void execute(CommandSender sender, String label, String[] args) {
        Messages m = messages.get();
        if (!sender.hasPermission(permission())) { sender.sendMessage(MessageFormat.colour(m.noPermission)); return; }
        ModerationArgs a = ModerationArgs.parse(action, args);
        switch (a.error) {
            case USAGE: sender.sendMessage(MessageFormat.colour(m.usage.replace("%command%", label).replace("%usage%", ModerationArgs.usage(action)))); return;
            case BAD_DURATION: sender.sendMessage(MessageFormat.colour(m.badDuration.replace("%input%", a.badInput))); return;
            case BAD_PAGE: sender.sendMessage(MessageFormat.colour(m.badPage.replace("%input%", a.badInput))); return;
            default: break;
        }
        Player target = Bukkit.getPlayerExact(a.target);
        if (target == null && !ModerationArgs.validOfflineTarget(a.target)) {
            sender.sendMessage(MessageFormat.colour(m.badPlayer.replace("%input%", a.target)));
            return;
        }
        if (!service.online()) { sender.sendMessage(MessageFormat.colour(m.offline)); return; }
        ModerationRequest.Builder b = ModerationRequest.newBuilder()
                .setAction(action).setTargetName(a.target).setReason(a.reason).setDurationMs(a.durationMs);
        if (target != null) b.setTargetName(target.getName()).setTargetUuid(Names.bytes(target.getUniqueId()));
        if (sender instanceof Player) {
            Player p = (Player) sender;
            Telemetry t = telemetry.get();
            PlayerRef ref = t != null ? t.ref(p) : Names.ref(p.getUniqueId(), p.getName(), false);
            b.setIssuer(ref).setIssuerName(p.getName());
        } else {
            b.setIssuerName("Console");
        }
        service.request(b).thenAccept(r -> reply(sender, render(r, a, label)));
    }

    protected List<String> render(ModerationResult r, ModerationArgs a, String label) {
        List<String> out = new ArrayList<>();
        for (String l : r.getLinesList()) out.add(MessageFormat.colour(l));
        if (out.isEmpty()) out.add(MessageFormat.colour(r.getOk() ? messages.get().done : messages.get().failed));
        return out;
    }

    protected void reply(CommandSender sender, List<String> lines) {
        Runnable send = () -> gate.run("command:reply", () -> { for (String l : lines) sender.sendMessage(l); });
        if (sender instanceof Player) {
            Player p = (Player) sender;
            if (p.isOnline()) sched.runForPlayer(p, send);
        } else {
            sched.runGlobal(send);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission(permission())) return Collections.emptyList();
        List<String> names = new ArrayList<>();
        if (args.length == 1) for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
        return complete(action, args, names);
    }

    public static List<String> complete(ModAction action, String[] args, List<String> onlineNames) {
        List<String> out = new ArrayList<>();
        if (args.length == 0) return out;
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            for (String n : onlineNames) if (n.toLowerCase(Locale.ROOT).startsWith(prefix)) out.add(n);
            Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        } else if (args.length == 2 && (action == ModAction.MOD_ACTION_TEMPBAN || action == ModAction.MOD_ACTION_MUTE)) {
            for (String d : DURATION_PRESETS) {
                if (action == ModAction.MOD_ACTION_TEMPBAN && d.equals("perm")) continue;
                if (d.startsWith(prefix)) out.add(d);
            }
        }
        return out;
    }
}
