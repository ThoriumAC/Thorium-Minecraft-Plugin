package ac.thorium.mc.plugin.enforce;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MuteCache {
    public static final class Mute {
        public final long expiresAtMs;
        public final String reason;
        public final String issuer;
        public final boolean silent;
        Mute(long expiresAtMs, String reason, String issuer, boolean silent) {
            this.expiresAtMs = expiresAtMs; this.reason = reason == null ? "" : reason; this.issuer = issuer == null ? "" : issuer; this.silent = silent;
        }
        public boolean activeAt(long nowMs) { return expiresAtMs <= 0 || expiresAtMs > nowMs; }
    }

    private final Map<UUID, Mute> mutes = new ConcurrentHashMap<>();

    public void mute(UUID id, long expiresAtMs, String reason, String issuer) { mute(id, expiresAtMs, reason, issuer, false); }

    public void mute(UUID id, long expiresAtMs, String reason, String issuer, boolean silent) {
        if (id == null) return;
        mutes.put(id, new Mute(Math.max(0, expiresAtMs), reason, issuer, silent));
    }

    public void unmute(UUID id) { if (id != null) mutes.remove(id); }

    public void forget(UUID id) { unmute(id); }

    public Mute get(UUID id, long nowMs) {
        if (id == null) return null;
        Mute m = mutes.get(id);
        if (m == null) return null;
        if (!m.activeAt(nowMs)) { mutes.remove(id, m); return null; }
        return m;
    }

    public boolean isMuted(UUID id, long nowMs) { return get(id, nowMs) != null; }

    public long expiry(UUID id, long nowMs) { Mute m = get(id, nowMs); return m == null ? -1L : m.expiresAtMs; }

    public int size() { return mutes.size(); }

    public void clear() { mutes.clear(); }
}
