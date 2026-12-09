package ac.thorium.mc.plugin.command;

import java.util.Locale;

public enum TakeOver {
    AUTO,
    ALWAYS,
    NEVER;

    public static TakeOver parse(String s) {
        if (s == null) return AUTO;
        switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "always": case "true": case "yes": return ALWAYS;
            case "never": case "false": case "no": case "off": return NEVER;
            default: return AUTO;
        }
    }

    public boolean shouldRegister(String ownerPlugin, String self) {
        switch (this) {
            case ALWAYS: return true;
            case NEVER: return false;
            default: return ownerPlugin == null || ownerPlugin.isEmpty() || ownerPlugin.equalsIgnoreCase(self);
        }
    }
}
