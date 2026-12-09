package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.plugin.compat.Reflect;
import ac.thorium.mc.proto.ModAction;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

public final class EssentialsBridge implements ModerationBridge {
    public static final String NAME = "Essentials";
    private final EventHook hook = new EventHook();

    @Override public String name() { return NAME; }
    @Override public boolean importsKicks() { return false; }

    @Override
    public void start(BridgeContext ctx) {
        Plugin ess = Bukkit.getPluginManager().getPlugin(NAME);
        ClassLoader cl = ess != null ? ess.getClass().getClassLoader() : getClass().getClassLoader();
        if (!hook.register(ctx.plugin, cl, "net.ess3.api.events.MuteStatusChangeEvent", EventPriority.MONITOR, true,
                e -> ctx.gate.run("bridge:essentials", () -> muted(ctx, e)))) {
            throw new IllegalStateException("MuteStatusChangeEvent not found");
        }
    }

    @Override public void stop() { hook.unregister(); }

    private static Object call(Object target, String method) {
        if (target == null) return null;
        Method m = Reflect.method(target.getClass(), method);
        return Reflect.invoke(m, target);
    }

    private static void muted(BridgeContext ctx, Event e) {
        Object affected = call(e, "getAffected");
        Object base = call(affected, "getBase");
        if (!(base instanceof Player)) return;
        Player p = (Player) base;
        UUID id = p.getUniqueId();
        boolean value = Boolean.TRUE.equals(call(e, "getValue"));
        Object controller = call(e, "getController");
        String issuer = controller == null ? "Console" : String.valueOf(call(controller, "getName"));
        Object reasonObj = call(e, "getReason");
        String reason = reasonObj == null ? "" : reasonObj.toString();
        long expires = 0;
        Object ts = call(e, "getTimestamp");
        if (ts instanceof Optional && ((Optional<?>) ts).isPresent() && ((Optional<?>) ts).get() instanceof Number) {
            expires = ((Number) ((Optional<?>) ts).get()).longValue();
        }
        long now = System.currentTimeMillis();
        String ext = (value ? "mute:" : "unmute:") + id + ":" + now / 1000;
        ctx.sink.accept(new Imported(value ? ModAction.MOD_ACTION_MUTE : ModAction.MOD_ACTION_UNMUTE, id, p.getName(), issuer, reason,
                value ? expires : 0, NAME, ext));
    }
}
