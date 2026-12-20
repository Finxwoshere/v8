package dev.neoclient;

import java.util.ArrayList;
import java.util.List;

/** Recent events shown by the Action Feed element. */
public final class Feed {
    public static final class E {
        public final String text;
        public final int color;
        public final long born;
        E(String text, int color) { this.text = text; this.color = color; this.born = System.currentTimeMillis(); }
    }

    public static final List<E> LIST = new ArrayList<>();

    private Feed() {}

    public static void push(String text, int color) {
        LIST.add(0, new E(text, color));
        while (LIST.size() > 12) LIST.remove(LIST.size() - 1);
    }
}
