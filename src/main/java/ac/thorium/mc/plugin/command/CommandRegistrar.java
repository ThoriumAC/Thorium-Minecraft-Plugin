package ac.thorium.mc.plugin.command;

import ac.thorium.mc.plugin.compat.Reflect;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public final class CommandRegistrar {
    private final Plugin plugin;
    private final Logger log;
    private final List<String> registered = new ArrayList<>();
    private final List<Command> mine = new ArrayList<>();
    private final Map<String, Command> replaced = new java.util.HashMap<>();
    private volatile boolean ownsKick;

    public CommandRegistrar(Plugin plugin, Logger log) { this.plugin = plugin; this.log = log; }

    static final class Plain extends Command implements PluginIdentifiableCommand {
        private final ModerationCommand delegate;
        private final Plugin owner;

        Plain(String name, ModerationCommand delegate, Plugin owner) {
            super(name, "Thorium " + name, "/" + name + " " + ModerationArgs.usage(delegate.action()), Collections.<String>emptyList());
            this.delegate = delegate; this.owner = owner;
            setPermission(delegate.permission());
        }

        @Override public boolean execute(CommandSender sender, String label, String[] args) { return delegate.onCommand(sender, this, label, args); }

        @Override public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
            List<String> l = delegate.onTabComplete(sender, this, alias, args);
            return l == null ? Collections.<String>emptyList() : l;
        }

        @Override public Plugin getPlugin() { return owner; }
    }

    static CommandMap commandMap(Plugin plugin) {
        Method m = Reflect.method(plugin.getServer().getClass(), "getCommandMap");
        Object o = Reflect.invoke(m, plugin.getServer());
        return o instanceof CommandMap ? (CommandMap) o : null;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Command> knownCommands(CommandMap map) {
        Method getter = Reflect.method(map.getClass(), "getKnownCommands");
        Object o = Reflect.invoke(getter, map);
        if (o instanceof Map) return (Map<String, Command>) o;
        for (Class<?> c = map.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField("knownCommands");
                f.setAccessible(true);
                return (Map<String, Command>) f.get(map);
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    static String owner(Command c) {
        if (c == null) return null;
        if (c instanceof PluginCommand) return ((PluginCommand) c).getPlugin().getName();
        if (c instanceof PluginIdentifiableCommand) return ((PluginIdentifiableCommand) c).getPlugin().getName();
        return null;
    }

    public synchronized List<String> registerPlain(List<ModerationCommand> commands, TakeOver mode) {
        if (mode == TakeOver.NEVER) return Collections.emptyList();
        CommandMap map = commandMap(plugin);
        Map<String, Command> known = map == null ? null : knownCommands(map);
        if (known == null) {
            log.warning("Thorium: could not reach the server's command map; only the t-prefixed commands (/tban, /tmute, ...) are available");
            return Collections.emptyList();
        }
        String prefix = plugin.getName().toLowerCase(java.util.Locale.ROOT);
        List<String> skipped = new ArrayList<>();
        for (ModerationCommand mc : commands) {
            String name = mc.name();
            Command existing = known.get(name);
            String owner = owner(existing);
            if (!mode.shouldRegister(owner, plugin.getName())) { skipped.add("/" + name + " (" + owner + ")"); continue; }
            Plain cmd = new Plain(name, mc, plugin);
            try { cmd.register(map); } catch (Throwable ignored) {}
            if (cmd.getLabel() == null || !cmd.getLabel().equals(name)) cmd.setLabel(name);
            if (existing != null) replaced.put(name, existing);
            known.put(name, cmd);
            known.put(prefix + ":" + name, cmd);
            if (name.equals("kick")) ownsKick = true;
            mine.add(cmd);
            registered.add(name);
        }
        syncCommands();
        if (!skipped.isEmpty()) log.info("Thorium: left " + String.join(", ", skipped) + " to their plugins; use the t-prefixed commands for Thorium's");
        return Collections.unmodifiableList(new ArrayList<>(registered));
    }

    public synchronized void unregisterAll() {
        CommandMap map = commandMap(plugin);
        Map<String, Command> known = map == null ? null : knownCommands(map);
        if (known != null) {
            known.values().removeIf(mine::contains);
            for (Command c : mine) { try { c.unregister(map); } catch (Throwable ignored) {} }
            for (Map.Entry<String, Command> e : replaced.entrySet()) known.putIfAbsent(e.getKey(), e.getValue());
        }
        replaced.clear();
        ownsKick = false;
        mine.clear();
        registered.clear();
    }

    public synchronized List<String> registered() { return Collections.unmodifiableList(new ArrayList<>(registered)); }

    public boolean ownsKick() { return ownsKick; }

    private void syncCommands() {
        Method sync = Reflect.method(plugin.getServer().getClass(), "syncCommands");
        if (sync == null) return;
        Reflect.invoke(sync, plugin.getServer());
        Method update = Reflect.method(Player.class, "updateCommands");
        if (update == null) return;
        for (Player p : plugin.getServer().getOnlinePlayers()) Reflect.invoke(update, p);
    }
}
