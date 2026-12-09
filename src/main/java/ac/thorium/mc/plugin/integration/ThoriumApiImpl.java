package ac.thorium.mc.plugin.integration;

import ac.thorium.mc.api.ThoriumApi;
import ac.thorium.mc.plugin.command.ModerationService;
import ac.thorium.mc.plugin.enforce.MuteCache;
import ac.thorium.mc.plugin.telemetry.Names;
import ac.thorium.mc.proto.HistoryEntry;
import ac.thorium.mc.proto.ModAction;
import ac.thorium.mc.proto.ModerationRequest;
import ac.thorium.mc.proto.ModerationResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class ThoriumApiImpl implements ThoriumApi {
    private final ModerationService service;
    private final MuteCache mutes;
    private final Consumer<Imported> recorder;

    public ThoriumApiImpl(ModerationService service, MuteCache mutes, Consumer<Imported> recorder) {
        this.service = service; this.mutes = mutes; this.recorder = recorder;
    }

    public static ModAction toProto(Action a) { return ModAction.valueOf("MOD_ACTION_" + a.name()); }

    public static Action fromProto(ModAction a) {
        String n = a.name();
        if (!n.startsWith("MOD_ACTION_")) return null;
        try { return Action.valueOf(n.substring(11)); } catch (IllegalArgumentException e) { return null; }
    }

    @Override public boolean isMuted(UUID player) { return mutes.isMuted(player, System.currentTimeMillis()); }

    @Override public long muteExpiry(UUID player) { return mutes.expiry(player, System.currentTimeMillis()); }

    @Override
    public CompletableFuture<Result> punish(PunishRequest r) {
        ModerationRequest.Builder b = ModerationRequest.newBuilder()
                .setAction(toProto(r.action)).setTargetName(r.targetName).setReason(r.reason)
                .setDurationMs(r.durationMs).setIssuerName(r.issuerName);
        if (r.target != null) b.setTargetUuid(Names.bytes(r.target));
        if (r.issuerUuid != null) b.setIssuer(Names.ref(r.issuerUuid, r.issuerName, false));
        return service.request(b).thenApply(res -> new Result(res.getOk(), res.getLinesList()));
    }

    @Override
    public void record(RecordRequest r) {
        recorder.accept(new Imported(toProto(r.action), r.target, r.targetName, r.issuerName, r.reason, r.expiresAtMs,
                r.sourcePlugin.isEmpty() ? "API" : r.sourcePlugin, r.externalId));
    }

    @Override
    public CompletableFuture<List<Entry>> history(UUID player) {
        ModerationRequest.Builder b = ModerationRequest.newBuilder()
                .setAction(ModAction.MOD_ACTION_HISTORY).setTargetUuid(Names.bytes(player)).setIssuerName("API");
        return service.request(b).thenApply(ThoriumApiImpl::entries);
    }

    static List<Entry> entries(ModerationResult r) {
        List<Entry> out = new ArrayList<>();
        for (HistoryEntry h : r.getHistoryList()) {
            Action a = fromProto(h.getAction());
            if (a == null) continue;
            out.add(new Entry(a, h.getReason(), h.getIssuer(), h.getAtMs(), h.getExpiresAtMs(), h.getRevoked(), h.getSource(), h.getSourcePlugin()));
        }
        return out;
    }
}
