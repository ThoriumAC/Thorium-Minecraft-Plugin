package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.plugin.compat.Reflect;
import ac.thorium.mc.proto.ModAction;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Locale;

public final class AdvancedBanBridge implements ModerationBridge {
    public static final String NAME = "AdvancedBan";
    private static final String PKG = "me.leoko.advancedban.bukkit.event.";
    private final EventHook hook = new EventHook();

    @Override public String name() { return NAME; }
    @Override public boolean importsKicks() { return true; }

    @Override
    public void start(BridgeContext ctx) {
        Plugin ab = Bukkit.getPluginManager().getPlugin(NAME);
        ClassLoader cl = ab != null ? ab.getClass().getClassLoader() : getClass().getClassLoader();
        boolean a = hook.register(ctx.plugin, cl, PKG + "PunishmentEvent", EventPriority.MONITOR, false,
                e -> ctx.gate.run("bridge:advancedban", () -> punished(ctx, e, false)));
        boolean b = hook.register(ctx.plugin, cl, PKG + "RevokePunishmentEvent", EventPriority.MONITOR, false,
                e -> ctx.gate.run("bridge:advancedban", () -> punished(ctx, e, true)));
        if (!a && !b) throw new IllegalStateException("AdvancedBan events not found");
    }

    @Override public void stop() { hook.unregister(); }

    private static Object call(Object target, String method) {
        if (target == null) return null;
        Method m = Reflect.method(target.getClass(), method);
        return Reflect.invoke(m, target);
    }

    private static long num(Object o) { return o instanceof Number ? ((Number) o).longValue() : 0L; }

    private static void punished(BridgeContext ctx, Event e, boolean revoke) {
        Object p = call(e, "getPunishment");
        if (p == null) return;
        Object typeObj = call(p, "getType");
        String type = typeObj == null ? "" : (typeObj instanceof Enum ? ((Enum<?>) typeObj).name() : typeObj.toString()).toUpperCase(Locale.ROOT);
        String name = String.valueOf(call(p, "getName"));
        java.util.UUID id = Uuids.parse(call(p, "getUuid"));
        String reason = String.valueOf(call(p, "getReason") == null ? "" : call(p, "getReason"));
        String operator = String.valueOf(call(p, "getOperator") == null ? "" : call(p, "getOperator"));
        long end = num(call(p, "getEnd"));
        long pid = num(call(p, "getId"));
        ModAction a;
        boolean temp = type.startsWith("TEMP_") && end > 0;
        String fam = type.replace("TEMP_", "").replace("IP_", "");
        if (revoke) {
            if (fam.equals("BAN")) a = ModAction.MOD_ACTION_UNBAN;
            else if (fam.equals("MUTE")) a = ModAction.MOD_ACTION_UNMUTE;
            else return;
            Object by = call(e, "getOperator");
            ctx.sink.accept(new Imported(a, id, name, by == null ? "" : by.toString(), "", 0, NAME, type.toLowerCase(Locale.ROOT) + ":" + pid + ":revoked"));
            return;
        }
        switch (fam) {
            case "BAN": a = temp ? ModAction.MOD_ACTION_TEMPBAN : ModAction.MOD_ACTION_BAN; break;
            case "MUTE": a = ModAction.MOD_ACTION_MUTE; break;
            case "WARNING": a = ModAction.MOD_ACTION_WARN; temp = false; break;
            case "KICK": a = ModAction.MOD_ACTION_KICK; temp = false; break;
            default: return;
        }
        ctx.sink.accept(new Imported(a, id, name, operator, reason, temp ? end : 0, NAME, type.toLowerCase(Locale.ROOT) + ":" + pid));
    }
}
