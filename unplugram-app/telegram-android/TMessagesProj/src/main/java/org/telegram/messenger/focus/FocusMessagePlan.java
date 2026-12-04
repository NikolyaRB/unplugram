package org.telegram.messenger.focus;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Validates saved templates and orders the choices for a single recipient. */
public final class FocusMessagePlan {
    public static final int MAX_FRIENDS = 10;
    public static final int MAX_TEMPLATES = 10;
    public static final int MAX_LENGTH = 2000;
    private FocusMessagePlan() { }

    public static List<String> templates(List<String> drafts) {
        if (drafts.size() > MAX_TEMPLATES) throw new IllegalArgumentException("Too many templates");
        LinkedHashSet<String> valid = new LinkedHashSet<>();
        for (String draft : drafts) {
            if (draft != null && !draft.trim().isEmpty()) valid.add(checked(draft));
        }
        return new ArrayList<>(valid);
    }

    public static List<String> forRecipient(List<String> common, String personal) {
        List<String> choices = new ArrayList<>(common);
        if (personal != null && !personal.trim().isEmpty()) {
            String text = checked(personal);
            choices.remove(text);
            choices.add(0, text);
        }
        return choices;
    }

    public static String checked(String text) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > MAX_LENGTH) {
            throw new IllegalArgumentException("Message must contain 1 to 2000 characters");
        }
        return value;
    }
}
