package com.tower.defense.game.screens;

/**
 * Entry rules of the in-game Delay New keypad (Options). Pure logic so it can be unit-tested; the keypad
 * drawing and touch handling live in {@link MenuScreen}.
 * <ul>
 *   <li>Opening shows the current value; the first digit typed replaces it.</li>
 *   <li>At most {@link #MAX_DIGITS} digits; no leading zero.</li>
 *   <li>OK accepts only {@link #MIN}..{@link #MAX} seconds (the original's valid range); otherwise nothing happens.</li>
 * </ul>
 */
final class DelayEntry {
    enum Result { EDITING, CANCEL, ACCEPT }

    static final int MIN = 10, MAX = 180, MAX_DIGITS = 3;
    static final String DEL = "DEL", OK = "OK", CANCEL = "CANCEL";

    private String text = "";
    private boolean fresh;

    void open(int current) {
        text = String.valueOf(current);
        fresh = true;
    }

    /** The digits shown in the field. */
    String text() {
        return text;
    }

    /** True until the first key edits the value (the field is shown as selected). */
    boolean fresh() {
        return fresh;
    }

    boolean valid() {
        return isValid(text);
    }

    /** The entered value; only meaningful when {@link #valid()}. */
    int value() {
        return Integer.parseInt(text);
    }

    static boolean isValid(String digits) {
        if (digits.isEmpty()) return false;
        int v = Integer.parseInt(digits);
        return v >= MIN && v <= MAX;
    }

    /** Applies a key: "0".."9", {@link #DEL}, {@link #OK} or {@link #CANCEL}. */
    Result press(String key) {
        switch (key) {
            case CANCEL:
                return Result.CANCEL;
            case DEL:
                fresh = false;
                if (!text.isEmpty()) text = text.substring(0, text.length() - 1);
                return Result.EDITING;
            case OK:
                return valid() ? Result.ACCEPT : Result.EDITING;
            default:
                if (key.length() != 1 || key.charAt(0) < '0' || key.charAt(0) > '9') return Result.EDITING;
                if (fresh) text = "";
                fresh = false;
                if (text.length() < MAX_DIGITS && !(text.isEmpty() && key.equals("0"))) text += key;
                return Result.EDITING;
        }
    }
}
