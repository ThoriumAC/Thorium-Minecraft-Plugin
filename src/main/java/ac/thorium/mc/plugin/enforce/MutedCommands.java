package ac.thorium.mc.plugin.enforce;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class MutedCommands {
    public static final List<String> DEFAULTS = Collections.unmodifiableList(Arrays.asList(
            "msg", "tell", "w", "whisper", "me", "r", "reply", "m", "pm", "dm", "mail"));

    private final Set<String> labels;

    public MutedCommands(Collection<String> labels) {
        Set<String> s = new HashSet<>();
        if (labels != null) for (String l : labels) {
            String b = base(l);
            if (!b.isEmpty()) s.add(b);
        }
        this.labels = Collections.unmodifiableSet(s);
    }

    public static MutedCommands defaults() { return new MutedCommands(DEFAULTS); }

    public static String base(String commandLine) {
        if (commandLine == null) return "";
        String s = commandLine.trim();
        while (s.startsWith("/")) s = s.substring(1);
        int end = 0;
        while (end < s.length() && !Character.isWhitespace(s.charAt(end))) end++;
        String label = s.substring(0, end);
        int colon = label.lastIndexOf(':');
        if (colon >= 0) label = label.substring(colon + 1);
        return label.toLowerCase(Locale.ROOT);
    }

    public boolean blocks(String commandLine) {
        String b = base(commandLine);
        return !b.isEmpty() && labels.contains(b);
    }

    public Set<String> labels() { return labels; }
}
