package dev.propulsionteam.computed.editor;

import io.github.humbleui.skija.Font;

/** Single-line text input behind the sidebar search bar. */
final class SearchField {
    static final int MAX_LENGTH = 48;

    private static final int ENTER = 257;
    private static final int KP_ENTER = 335;
    private static final int ESCAPE = 256;
    private static final int BACKSPACE = 259;
    private static final int DELETE = 261;
    private static final int RIGHT = 262;
    private static final int LEFT = 263;
    private static final int HOME = 268;
    private static final int END = 269;
    private static final int KEY_A = 65;
    private static final int KEY_C = 67;
    private static final int KEY_V = 86;
    private static final int KEY_X = 88;
    private static final int MOD_SHIFT = 1;
    private static final int MOD_CTRL = 2;
    private static final int MOD_SUPER = 8;

    private final StringBuilder text = new StringBuilder();
    private int caret;
    private int anchor;
    private boolean focused;
    private long focusNanos;

    boolean isFocused() {
        return focused;
    }

    String text() {
        return text.toString();
    }

    String query() {
        return text.toString().strip().toLowerCase(java.util.Locale.ROOT);
    }

    int selStart() {
        return Math.min(caret, anchor);
    }

    int selEnd() {
        return Math.max(caret, anchor);
    }

    int caret() {
        return caret;
    }

    boolean caretVisible() {
        return ((System.nanoTime() - focusNanos) / 500_000_000L) % 2 == 0;
    }

    void focus(boolean selectAll) {
        focused = true;
        if (selectAll) {
            anchor = 0;
            caret = text.length();
        }
        focusNanos = System.nanoTime();
    }

    void blur() {
        focused = false;
        anchor = caret;
    }

    void clear() {
        text.setLength(0);
        caret = 0;
        anchor = 0;
        focusNanos = System.nanoTime();
    }

    float scrollOffset(Font font, float width) {
        float caretPx = font.measureTextWidth(text.substring(0, caret));
        return Math.min(0f, width - caretPx - 1f);
    }

    void setCaretAt(Font font, float left, double px, boolean extend) {
        double local = px - left;
        int best = 0;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i <= text.length(); i++) {
            double d = Math.abs(font.measureTextWidth(text.substring(0, i)) - local);
            if (d < bestDistance) {
                bestDistance = d;
                best = i;
            }
        }
        caret = best;
        if (!extend) {
            anchor = best;
        }
        focusNanos = System.nanoTime();
    }

    boolean charTyped(char c) {
        if (!focused) {
            return false;
        }
        if (c >= 32 && c != 127) {
            replaceSelection(String.valueOf(c));
        }
        return true;
    }

    boolean keyPressed(int key, int mods, Clipboard clipboard) {
        if (!focused) {
            return false;
        }
        boolean shift = (mods & MOD_SHIFT) != 0;
        boolean ctrl = (mods & (MOD_CTRL | MOD_SUPER)) != 0;
        switch (key) {
            case ENTER, KP_ENTER -> blur();
            case ESCAPE -> {
                if (text.length() > 0) {
                    clear();
                } else {
                    blur();
                }
            }
            case BACKSPACE -> {
                if (selStart() != selEnd()) {
                    replaceSelection("");
                } else if (caret > 0) {
                    text.deleteCharAt(--caret);
                    anchor = caret;
                }
            }
            case DELETE -> {
                if (selStart() != selEnd()) {
                    replaceSelection("");
                } else if (caret < text.length()) {
                    text.deleteCharAt(caret);
                }
            }
            case LEFT -> move(Math.max(0, caret - 1), shift);
            case RIGHT -> move(Math.min(text.length(), caret + 1), shift);
            case HOME -> move(0, shift);
            case END -> move(text.length(), shift);
            case KEY_A -> {
                if (ctrl) {
                    anchor = 0;
                    caret = text.length();
                }
            }
            case KEY_C -> {
                if (ctrl && selStart() != selEnd()) {
                    clipboard.set(text.substring(selStart(), selEnd()));
                }
            }
            case KEY_X -> {
                if (ctrl && selStart() != selEnd()) {
                    clipboard.set(text.substring(selStart(), selEnd()));
                    replaceSelection("");
                }
            }
            case KEY_V -> {
                if (ctrl) {
                    String paste = clipboard.get();
                    if (paste != null) {
                        replaceSelection(paste.replaceAll("\\p{Cntrl}", ""));
                    }
                }
            }
            default -> {
            }
        }
        focusNanos = System.nanoTime();
        return true;
    }

    private void move(int to, boolean extend) {
        caret = to;
        if (!extend) {
            anchor = to;
        }
    }

    private void replaceSelection(String insert) {
        int a = selStart();
        int b = selEnd();
        text.replace(a, b, insert);
        if (text.length() > MAX_LENGTH) {
            text.setLength(MAX_LENGTH);
        }
        caret = Math.min(a + insert.length(), text.length());
        anchor = caret;
    }
}
