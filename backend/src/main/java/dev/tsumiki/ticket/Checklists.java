package dev.tsumiki.ticket;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Counts Markdown task list items ({@code - [ ]}, {@code - [x]}) with a plain line regex, no Markdown parser. */
final class Checklists {

    private static final Pattern ITEM = Pattern.compile("^\\s*[-*+]\\s+\\[([ xX])]\\s");
    private static final Pattern FENCE = Pattern.compile("^\\s*```");

    private Checklists() {
    }

    /** Ticked and all task list items outside fenced code blocks, null without items. */
    static @Nullable Progress count(String markdown) {
        long done = 0;
        long total = 0;
        boolean inFence = false;
        for (String line : markdown.split("\\R")) {
            if (FENCE.matcher(line).find()) {
                inFence = !inFence;
                continue;
            }
            Matcher item = ITEM.matcher(line);
            if (!inFence && item.find()) {
                total++;
                if (!item.group(1).isBlank()) {
                    done++;
                }
            }
        }
        return total == 0 ? null : new Progress(done, total);
    }
}
