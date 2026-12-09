package ac.thorium.mc.plugin.command;

import ac.thorium.mc.plugin.integration.Imported;
import ac.thorium.mc.plugin.telemetry.Names;
import ac.thorium.mc.plugin.transport.ConnectionState;
import ac.thorium.mc.plugin.transport.EngineConnection;
import ac.thorium.mc.proto.ModerationRequest;
import ac.thorium.mc.proto.ModerationResult;
import ac.thorium.mc.proto.UpStream;

import ac.thorium.mc.proto.ModAction;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class ModerationService {
    private static final int MAX_HELD_RECORDS = 500;
    static final int HELD_PER_WINDOW = 50;
    static final long HELD_WINDOW_MS = 10_000L;

    private final Supplier<EngineConnection> connection;
    private final Supplier<ac.thorium.mc.plugin.config.Messages> messages;
    private final PendingRequests<CompletableFuture<ModerationResult>> pending = new PendingRequests<>();
    private final HeldRecords<ModerationRequest> held = new HeldRecords<>(MAX_HELD_RECORDS, HELD_PER_WINDOW, HELD_WINDOW_MS,
            r -> r.getAction() == ModAction.MOD_ACTION_UNBAN || r.getAction() == ModAction.MOD_ACTION_UNMUTE);

    public ModerationService(Supplier<EngineConnection> connection, Supplier<ac.thorium.mc.plugin.config.Messages> messages) {
        this.connection = connection; this.messages = messages;
    }

    public boolean online() {
        EngineConnection c = connection.get();
        return c != null && c.state() == ConnectionState.READY;
    }

    public static ModerationResult failure(String line) { return ModerationResult.newBuilder().setOk(false).addLines(line).build(); }

    public CompletableFuture<ModerationResult> request(ModerationRequest.Builder b) {
        CompletableFuture<ModerationResult> f = new CompletableFuture<>();
        EngineConnection c = connection.get();
        if (c == null || c.state() != ConnectionState.READY) { f.complete(failure(messages.get().offline)); return f; }
        long id = pending.register(f, System.currentTimeMillis());
        if (!c.send(UpStream.newBuilder().setModeration(b.setRequestId(id)).build())) {
            pending.complete(id);
            f.complete(failure(messages.get().offline));
        }
        return f;
    }

    public void onResult(ModerationResult r) {
        if (r.getRequestId() == 0) return;
        CompletableFuture<ModerationResult> f = pending.complete(r.getRequestId());
        if (f != null) f.complete(r);
    }

    public void tick() {
        for (CompletableFuture<ModerationResult> f : pending.expire(System.currentTimeMillis())) f.complete(failure(messages.get().timeout));
        flushHeld();
    }

    public void flushHeld() {
        EngineConnection c = connection.get();
        if (c == null || c.state() != ConnectionState.READY) return;
        List<ModerationRequest> due = held.due(System.currentTimeMillis());
        for (int i = 0; i < due.size(); i++) {
            if (!c.send(UpStream.newBuilder().setModeration(due.get(i)).build())) {
                held.requeue(due.subList(i, due.size()));
                return;
            }
        }
    }

    public void record(Imported i) {
        long now = System.currentTimeMillis();
        ModerationRequest.Builder b = ModerationRequest.newBuilder()
                .setRequestId(0).setRecordOnly(true).setAction(i.action)
                .setIssuerName(i.issuer).setTargetName(i.name).setReason(i.reason)
                .setSourcePlugin(i.sourcePlugin).setExternalId(i.externalId)
                .setExpiresAtMs(i.expiresAtMs)
                .setDurationMs(i.expiresAtMs > 0 ? Math.max(0, i.expiresAtMs - now) : 0);
        if (i.uuid != null) b.setTargetUuid(Names.bytes(i.uuid));
        ModerationRequest req = b.build();
        EngineConnection c = connection.get();
        if (held.isEmpty() && c != null && c.state() == ConnectionState.READY && c.send(UpStream.newBuilder().setModeration(req).build())) return;
        held.add(req);
    }

    public int pendingCount() { return pending.size(); }

    public int heldCount() { return held.size(); }

    public void shutdown() {
        for (CompletableFuture<ModerationResult> f : pending.drain()) f.complete(failure(messages.get().offline));
    }
}
