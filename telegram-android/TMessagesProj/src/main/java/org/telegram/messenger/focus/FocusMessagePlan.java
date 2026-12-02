package org.telegram.messenger.focus;

import java.util.LinkedHashMap;
import java.util.Map;

/** Builds the entire user-reviewed batch before any send is attempted. No automatic triggers. */
public final class FocusMessagePlan {
    public static final int MAX_FRIENDS = 10;
    public static final int MAX_LENGTH = 2000;
    private FocusMessagePlan() { }

    public static Map<Long, String> build(String common, Map<Long, String> selected) {
        if (selected.isEmpty() || selected.size() > MAX_FRIENDS) throw new IllegalArgumentException("Select friends");
        String fallback = checked(common);
        Map<Long, String> plan = new LinkedHashMap<>();
        for (Map.Entry<Long, String> entry : selected.entrySet()) {
            if (entry.getKey() <= 0) throw new IllegalArgumentException("Personal chats only");
            String custom = entry.getValue() == null ? "" : entry.getValue().trim();
            plan.put(entry.getKey(), custom.isEmpty() ? fallback : checked(custom));
        }
        return plan;
    }

    public static String checked(String text) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > MAX_LENGTH) {
            throw new IllegalArgumentException("Message must contain 1 to 2000 characters");
        }
        return value;
    }
}
