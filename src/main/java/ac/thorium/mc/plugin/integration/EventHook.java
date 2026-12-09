package ac.thorium.mc.plugin.integration;

import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import java.util.function.Consumer;

final class EventHook {
    private final Listener holder = new Listener() {};

    @SuppressWarnings("unchecked")
    boolean register(Plugin plugin, ClassLoader loader, String className, EventPriority priority, boolean ignoreCancelled, Consumer<Event> handler) {
        Class<? extends Event> cls;
        try {
            cls = (Class<? extends Event>) Class.forName(className, true, loader);
        } catch (Throwable t) {
            return false;
        }
        plugin.getServer().getPluginManager().registerEvent(cls, holder, priority, new EventExecutor() {
            @Override public void execute(Listener l, Event e) {
                if (cls.isInstance(e)) handler.accept(e);
            }
        }, plugin, ignoreCancelled);
        return true;
    }

    void unregister() { HandlerList.unregisterAll(holder); }
}
