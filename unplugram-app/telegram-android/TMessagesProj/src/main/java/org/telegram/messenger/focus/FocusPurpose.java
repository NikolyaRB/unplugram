package org.telegram.messenger.focus;

/** Purpose validation; confirmed entries are stored by FocusHistory, never sent. */
public final class FocusPurpose {
    public static final int MAX_LENGTH = 200;
    private FocusPurpose() { }

    public static String checked(String text) {
        if (text == null) throw new IllegalArgumentException("Write a purpose");
        StringBuilder normalized = new StringBuilder();
        boolean space = false;
        boolean hasText = false;
        for (int offset = 0; offset < text.length();) {
            int code = text.codePointAt(offset);
            offset += Character.charCount(code);
            if (Character.isWhitespace(code) || Character.isSpaceChar(code)) {
                space = normalized.length() > 0;
                continue;
            }
            if (Character.getType(code) == Character.FORMAT || Character.isISOControl(code)) continue;
            if (space) normalized.append(' ');
            normalized.appendCodePoint(code);
            space = false;
            hasText |= Character.isLetterOrDigit(code);
        }
        if (!hasText || normalized.codePointCount(0, normalized.length()) > MAX_LENGTH) {
            throw new IllegalArgumentException("Write a purpose up to 200 characters");
        }
        return normalized.toString();
    }

    public static boolean valid(String text) {
        try { checked(text); return true; }
        catch (IllegalArgumentException error) { return false; }
    }
}
