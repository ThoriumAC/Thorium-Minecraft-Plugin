package ac.thorium.mc.plugin.command;

import ac.thorium.mc.plugin.compat.ErrorGate;
import ac.thorium.mc.plugin.compat.Scheduler;
import ac.thorium.mc.plugin.config.Messages;
import ac.thorium.mc.plugin.enforce.MessageFormat;
import ac.thorium.mc.plugin.telemetry.Telemetry;
import ac.thorium.mc.proto.ModAction;
import ac.thorium.mc.proto.ModerationResult;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class HistoryCommand extends ModerationCommand {
    public HistoryCommand(ModerationService service, Scheduler sched, ErrorGate gate, Supplier<Messages> messages, Supplier<Telemetry> telemetry) {
        super(ModAction.MOD_ACTION_HISTORY, service, sched, gate, messages, telemetry);
    }

    @Override
    protected List<String> render(ModerationResult r, ModerationArgs a, String label) {
        if (!r.getOk()) return super.render(r, a, label);
        List<String> engine = new ArrayList<>();
        for (String l : r.getLinesList()) engine.add(MessageFormat.colour(l));
        String name = r.hasTarget() && !r.getTarget().getUsername().isEmpty() ? r.getTarget().getUsername() : a.target;
        return HistoryRenderer.reply(engine, name, r.getHistoryList(), a.page, System.currentTimeMillis(), label);
    }
}
