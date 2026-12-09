package ac.thorium.mc.plugin.command;

import ac.thorium.mc.proto.HistoryEntry;
import ac.thorium.mc.proto.ModAction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HistoryRenderer {
    public static final int PAGE_SIZE = 8;

    private HistoryRenderer() {}

    public static int pages(int entries) { return Math.max(1, (entries + PAGE_SIZE - 1) / PAGE_SIZE); }

    public static List<String> render(String player, List<HistoryEntry> entries, int page, long nowMs, String label) {
        List<String> out = new ArrayList<>();
        if (entries == null || entries.isEmpty()) {
            out.add("§8[§cThorium§8] §7No history for §f" + player + "§7.");
            return out;
        }
        int pages = pages(entries.size());
        int p = Math.max(1, Math.min(page, pages));
        out.add("§8[§cThorium§8] §fHistory of §e" + player + " §7(" + entries.size() + " entries, page " + p + "/" + pages + ")");
        int from = (p - 1) * PAGE_SIZE;
        int to = Math.min(entries.size(), from + PAGE_SIZE);
        for (int i = from; i < to; i++) out.add(line(entries.get(i), nowMs));
        if (p < pages) out.add("§7Next page: §f/" + label + " " + player + " " + (p + 1));
        return out;
    }

    public static List<String> reply(List<String> engineLines, String player, List<HistoryEntry> entries, int page, long nowMs, String label) {
        if ((entries == null || entries.isEmpty()) && engineLines != null && !engineLines.isEmpty()) return new ArrayList<>(engineLines);
        return render(player, entries, page, nowMs, label);
    }

    public static String line(HistoryEntry e, long nowMs) {
        StringBuilder sb = new StringBuilder();
        sb.append("§8- §7").append(DurationParser.elapsed(nowMs - e.getAtMs())).append(" ago ");
        sb.append(colour(e.getAction())).append(e.getRevoked() ? "§m" : "").append(name(e.getAction())).append("§r");
        if (!e.getReason().isEmpty()) sb.append(" §f").append(e.getReason());
        sb.append(" §7by §f").append(e.getIssuer().isEmpty() ? "?" : e.getIssuer());
        if (e.getExpiresAtMs() > 0) {
            long left = e.getExpiresAtMs() - nowMs;
            if (e.getRevoked()) sb.append(" §8(" + DurationParser.human(e.getExpiresAtMs() - e.getAtMs()) + ")");
            else if (left > 0) sb.append(" §7expires in §f").append(DurationParser.human(left));
            else sb.append(" §8expired");
        } else if (!e.getRevoked() && (e.getAction() == ModAction.MOD_ACTION_BAN || e.getAction() == ModAction.MOD_ACTION_MUTE)) {
            sb.append(" §7permanent");
        }
        if (e.getRevoked()) sb.append(" §8[revoked]");
        if (!e.getSourcePlugin().isEmpty()) sb.append(" §8via ").append(e.getSourcePlugin());
        else if (!e.getSource().isEmpty() && !e.getSource().equals("ingame")) sb.append(" §8via ").append(e.getSource());
        return sb.toString();
    }

    public static String name(ModAction a) {
        String n = a.name();
        return n.startsWith("MOD_ACTION_") ? n.substring(11).toLowerCase(Locale.ROOT) : n.toLowerCase(Locale.ROOT);
    }

    private static String colour(ModAction a) {
        switch (a) {
            case MOD_ACTION_BAN: case MOD_ACTION_TEMPBAN: return "§c";
            case MOD_ACTION_UNBAN: case MOD_ACTION_UNMUTE: return "§a";
            case MOD_ACTION_MUTE: return "§6";
            case MOD_ACTION_WARN: return "§e";
            case MOD_ACTION_KICK: return "§d";
            default: return "§7";
        }
    }
}
