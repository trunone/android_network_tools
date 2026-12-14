package io.github.trunone.network_tools;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shared log for the foreground watcher service and its screen.
 */
final class WatcherLog {

    private static final int MAX_LINES = 500;
    private static final List<String> LINES = Collections.synchronizedList(new ArrayList<>());

    private WatcherLog() {
    }

    static void clear() {
        LINES.clear();
    }

    static void add(String line) {
        synchronized (LINES) {
            LINES.add(line);
            while (LINES.size() > MAX_LINES) {
                LINES.remove(0);
            }
        }
    }

    static String snapshot() {
        synchronized (LINES) {
            StringBuilder builder = new StringBuilder();
            for (String line : LINES) {
                builder.append(line).append('\n');
            }
            return builder.toString();
        }
    }
}
