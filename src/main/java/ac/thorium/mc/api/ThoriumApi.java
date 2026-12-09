package ac.thorium.mc.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface ThoriumApi {
    String VERSION = "1";

    enum Action { BAN, TEMPBAN, UNBAN, MUTE, UNMUTE, WARN, KICK }

    boolean isMuted(UUID player);

    long muteExpiry(UUID player);

    CompletableFuture<Result> punish(PunishRequest request);

    void record(RecordRequest request);

    CompletableFuture<List<Entry>> history(UUID player);

    final class PunishRequest {
        public final UUID target;
        public final String targetName;
        public final Action action;
        public final String reason;
        public final long durationMs;
        public final String issuerName;
        public final UUID issuerUuid;

        public PunishRequest(UUID target, String targetName, Action action, String reason, long durationMs, String issuerName, UUID issuerUuid) {
            if (target == null && (targetName == null || targetName.isEmpty())) throw new IllegalArgumentException("target or targetName required");
            this.target = target; this.targetName = targetName == null ? "" : targetName;
            this.action = Objects.requireNonNull(action, "action"); this.reason = reason == null ? "" : reason;
            this.durationMs = Math.max(0, durationMs); this.issuerName = issuerName == null || issuerName.isEmpty() ? "API" : issuerName;
            this.issuerUuid = issuerUuid;
        }

        public static PunishRequest of(UUID target, Action action, String reason, String issuerName) {
            return new PunishRequest(target, null, action, reason, 0, issuerName, null);
        }
    }

    final class RecordRequest {
        public final UUID target;
        public final String targetName;
        public final Action action;
        public final String reason;
        public final String issuerName;
        public final long expiresAtMs;
        public final String sourcePlugin;
        public final String externalId;

        public RecordRequest(UUID target, String targetName, Action action, String reason, String issuerName,
                             long expiresAtMs, String sourcePlugin, String externalId) {
            if (target == null && (targetName == null || targetName.isEmpty())) throw new IllegalArgumentException("target or targetName required");
            this.target = target; this.targetName = targetName == null ? "" : targetName;
            this.action = Objects.requireNonNull(action, "action"); this.reason = reason == null ? "" : reason;
            this.issuerName = issuerName == null ? "" : issuerName; this.expiresAtMs = Math.max(0, expiresAtMs);
            this.sourcePlugin = sourcePlugin == null ? "" : sourcePlugin; this.externalId = externalId == null ? "" : externalId;
        }
    }

    final class Result {
        public final boolean ok;
        public final List<String> lines;

        public Result(boolean ok, List<String> lines) {
            this.ok = ok;
            this.lines = Collections.unmodifiableList(new ArrayList<>(lines == null ? Collections.<String>emptyList() : lines));
        }
    }

    final class Entry {
        public final Action action;
        public final String reason;
        public final String issuer;
        public final long atMs;
        public final long expiresAtMs;
        public final boolean revoked;
        public final String source;
        public final String sourcePlugin;

        public Entry(Action action, String reason, String issuer, long atMs, long expiresAtMs, boolean revoked, String source, String sourcePlugin) {
            this.action = action; this.reason = reason; this.issuer = issuer; this.atMs = atMs; this.expiresAtMs = expiresAtMs;
            this.revoked = revoked; this.source = source; this.sourcePlugin = sourcePlugin;
        }
    }
}
