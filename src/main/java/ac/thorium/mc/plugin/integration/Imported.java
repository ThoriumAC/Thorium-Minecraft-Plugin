package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.proto.ModAction;

import java.util.UUID;

public final class Imported {
    public final ModAction action;
    public final UUID uuid;
    public final String name;
    public final String issuer;
    public final String reason;
    public final long expiresAtMs;
    public final String sourcePlugin;
    public final String externalId;

    public Imported(ModAction action, UUID uuid, String name, String issuer, String reason, long expiresAtMs, String sourcePlugin, String externalId) {
        this.action = action; this.uuid = uuid; this.name = name == null ? "" : name;
        this.issuer = issuer == null || issuer.isEmpty() ? sourcePlugin : issuer;
        this.reason = reason == null ? "" : (reason.length() > 256 ? reason.substring(0, 256) : reason);
        this.expiresAtMs = Math.max(0, expiresAtMs);
        this.sourcePlugin = sourcePlugin == null ? "" : sourcePlugin;
        this.externalId = externalId == null ? "" : (externalId.length() > 128 ? externalId.substring(0, 128) : externalId);
    }

    public boolean accept(LoopGuard guard, long nowMs, long windowMs) {
        if (uuid == null && name.isEmpty()) return false;
        String fam = LoopGuard.family(action);
        if (fam.isEmpty()) return false;
        if ((action == ModAction.MOD_ACTION_TEMPBAN || action == ModAction.MOD_ACTION_MUTE) && expiresAtMs > 0 && expiresAtMs <= nowMs) return false;
        return !guard.suppressed(uuid, name, fam, nowMs, windowMs);
    }

    @Override public String toString() {
        return sourcePlugin + " " + LoopGuard.family(action) + " " + (name.isEmpty() ? String.valueOf(uuid) : name) + " by " + issuer;
    }
}
