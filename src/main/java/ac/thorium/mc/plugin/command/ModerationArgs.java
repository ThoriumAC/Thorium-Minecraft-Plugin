package ac.thorium.mc.plugin.command;

import ac.thorium.mc.proto.ModAction;

import java.util.Arrays;

public final class ModerationArgs {
    public enum Error { NONE, USAGE, BAD_DURATION, BAD_PAGE }

    public final Error error;
    public final String target;
    public final long durationMs;
    public final String reason;
    public final int page;
    public final String badInput;

    private ModerationArgs(Error error, String target, long durationMs, String reason, int page, String badInput) {
        this.error = error; this.target = target; this.durationMs = durationMs; this.reason = reason; this.page = page; this.badInput = badInput;
    }

    private static ModerationArgs fail(Error e, String input) { return new ModerationArgs(e, "", 0, "", 1, input == null ? "" : input); }

    public boolean ok() { return error == Error.NONE; }

    public static String usage(ModAction a) {
        switch (a) {
            case MOD_ACTION_BAN: return "<player> [reason]";
            case MOD_ACTION_TEMPBAN: return "<player> <duration> [reason]";
            case MOD_ACTION_UNBAN: return "<player> [reason]";
            case MOD_ACTION_MUTE: return "<player> [duration] [reason]";
            case MOD_ACTION_UNMUTE: return "<player> [reason]";
            case MOD_ACTION_WARN: return "<player> <reason>";
            case MOD_ACTION_KICK: return "<player> [reason]";
            case MOD_ACTION_HISTORY: return "<player> [page]";
            default: return "<player>";
        }
    }

    public static String command(ModAction a) { return HistoryRenderer.name(a); }

    public static ModerationArgs parse(ModAction a, String[] args) {
        if (args == null || args.length < 1 || args[0].trim().isEmpty()) return fail(Error.USAGE, null);
        String target = args[0].trim();
        if (target.length() > 36) return fail(Error.USAGE, target);
        switch (a) {
            case MOD_ACTION_TEMPBAN: {
                if (args.length < 2) return fail(Error.USAGE, null);
                long d = DurationParser.parse(args[1]);
                if (d <= 0) return fail(Error.BAD_DURATION, args[1]);
                return new ModerationArgs(Error.NONE, target, d, rest(args, 2), 1, "");
            }
            case MOD_ACTION_MUTE: {
                if (args.length >= 2) {
                    long d = DurationParser.parse(args[1]);
                    if (d != DurationParser.INVALID) return new ModerationArgs(Error.NONE, target, d, rest(args, 2), 1, "");
                }
                return new ModerationArgs(Error.NONE, target, 0, rest(args, 1), 1, "");
            }
            case MOD_ACTION_WARN: {
                String r = rest(args, 1);
                if (r.isEmpty()) return fail(Error.USAGE, null);
                return new ModerationArgs(Error.NONE, target, 0, r, 1, "");
            }
            case MOD_ACTION_HISTORY: {
                int page = 1;
                if (args.length >= 2) {
                    try { page = Integer.parseInt(args[1]); } catch (NumberFormatException e) { return fail(Error.BAD_PAGE, args[1]); }
                    if (page < 1) return fail(Error.BAD_PAGE, args[1]);
                }
                return new ModerationArgs(Error.NONE, target, 0, "", page, "");
            }
            default:
                return new ModerationArgs(Error.NONE, target, 0, rest(args, 1), 1, "");
        }
    }

    private static final java.util.regex.Pattern NAME = java.util.regex.Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final java.util.regex.Pattern UUID_FORM = java.util.regex.Pattern.compile(
            "[0-9a-fA-F]{8}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{12}");

    public static boolean validOfflineTarget(String target) {
        return target != null && (NAME.matcher(target).matches() || UUID_FORM.matcher(target).matches());
    }

    static String rest(String[] args, int from) {
        if (args.length <= from) return "";
        String r = String.join(" ", Arrays.copyOfRange(args, from, args.length)).trim();
        return r.length() > 256 ? r.substring(0, 256) : r;
    }
}
