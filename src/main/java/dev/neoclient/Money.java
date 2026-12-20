package dev.neoclient;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses amounts like "$1,000,000", "100k", "1.5M", "10 m". */
public final class Money {
    private static final Pattern NUM = Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)\\s*([kKmMbBtT])?(?![a-zA-Z])");

    private Money() {}

    public static double parse(String s) {
        if (s == null) return Double.NaN;
        Matcher m = NUM.matcher(s);
        if (!m.find()) return Double.NaN;
        try {
            double v = Double.parseDouble(m.group(1).replace(",", ""));
            String sfx = m.group(2);
            if (sfx != null) {
                switch (Character.toLowerCase(sfx.charAt(0))) {
                    case 'k' -> v *= 1e3;
                    case 'm' -> v *= 1e6;
                    case 'b' -> v *= 1e9;
                    case 't' -> v *= 1e12;
                    default -> { }
                }
            }
            return v;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
