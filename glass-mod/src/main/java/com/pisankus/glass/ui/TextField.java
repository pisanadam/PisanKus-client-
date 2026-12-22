package com.pisankus.glass.ui;

/** The text and caret of the one field being typed in. */
public final class TextField {
    public Object id;
    public String text = "";
    public int caret;
    public int limit = 256;
    /** Set by Ctrl+A: the next edit replaces everything. */
    public boolean all;

    public boolean open(Object id) {
        return id.equals(this.id);
    }

    public void focus(Object id, String text, int limit) {
        this.id = id;
        this.text = text;
        this.limit = limit;
        caret = text.length();
        all = false;
    }

    public void blur() {
        id = null;
        all = false;
    }

    public void insert(String more) {
        StringBuilder clean = new StringBuilder();
        more.codePoints().filter(c -> c >= 32 && c != 127 && c != '§').forEach(clean::appendCodePoint);
        if (clean.isEmpty()) return;
        clear();
        int room = limit - text.length();
        if (room <= 0) return;
        String added = clean.length() > room ? clean.substring(0, room) : clean.toString();
        text = text.substring(0, caret) + added + text.substring(caret);
        caret += added.length();
    }

    public void backspace() {
        if (clear() || caret == 0) return;
        int from = text.offsetByCodePoints(caret, -1);
        text = text.substring(0, from) + text.substring(caret);
        caret = from;
    }

    public void delete() {
        if (clear() || caret == text.length()) return;
        text = text.substring(0, caret) + text.substring(text.offsetByCodePoints(caret, 1));
    }

    public void move(int step) {
        all = false;
        if (step < 0 && caret > 0) caret = text.offsetByCodePoints(caret, -1);
        if (step > 0 && caret < text.length()) caret = text.offsetByCodePoints(caret, 1);
    }

    public void edge(boolean end) {
        all = false;
        caret = end ? text.length() : 0;
    }

    private boolean clear() {
        if (!all) return false;
        all = false;
        text = "";
        caret = 0;
        return true;
    }
}
