package dev.neoclient;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks how much money you earn over a chosen period by passively reading your balance from the sidebar
 * scoreboard once a second. Nothing is sent to the server and nothing is automated.
 */
public final class DonutTracker {
    public static final int[] PERIOD_MIN = {0, 5, 15, 30, 60, 180, 360, 720, 1440}; // 0 = this session
    public static final String[] PERIOD_NAMES = {"Session", "5 min", "15 min", "30 min", "1 hour", "3 hours", "6 hours", "12 hours", "24 hours"};
    public static final String[] KEYWORDS = {"money", "balance", "coins", "cash", "any $ line"};

    private static final Pattern NUM = Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)(?:\\s*([kKmMbBtT])(?![a-zA-Z]))?");
    private static final Gson GSON = new Gson();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("neoclient_donut.json");
    private static final long KEEP_MS = 48L * 3600_000L;
    private static final int MAX_SAMPLES = 6000;

    /** [timeMs, balance] pairs, oldest first. */
    private static final List<double[]> SAMPLES = new ArrayList<>();
    private static double current = Double.NaN;
    private static String detectedLine = "";
    private static int sidebarCount = -1;
    private static int counter;
    private static long lastSave;
    private static boolean dirty;

    private DonutTracker() {}

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                List<double[]> l = GSON.fromJson(Files.readString(FILE), new TypeToken<List<double[]>>() {}.getType());
                if (l != null) { SAMPLES.clear(); SAMPLES.addAll(l); }
            }
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not read donut tracker data", e);
        }
    }

    private static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(SAMPLES));
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not save donut tracker data", e);
        }
        dirty = false;
        lastSave = System.currentTimeMillis();
    }

    public static void flush() { if (dirty) save(); }

    /** Call every client tick. */
    public static void tick(MinecraftClient mc) {
        if (!Config.I.hud("donut").enabled || mc.world == null) return;
        if (++counter % 20 != 0) return;

        List<String> lines = Sidebar.lines(mc);
        sidebarCount = lines.size();
        double found = Double.NaN;
        String foundLine = "";
        int k = Config.I.donutKeyword;
        String kw = k < 4 ? KEYWORDS[k] : null;
        for (String l : lines) {
            String low = l.toLowerCase(Locale.ROOT);
            if (kw != null ? !low.contains(kw) : !l.contains("$")) continue;
            double v = parse(l, kw);
            if (!Double.isNaN(v)) { found = v; foundLine = l.trim(); break; }
        }
        detectedLine = foundLine;
        if (Double.isNaN(found)) return;

        long now = System.currentTimeMillis();
        boolean changed = Double.isNaN(current) || found != current;
        current = found;
        double[] last = SAMPLES.isEmpty() ? null : SAMPLES.get(SAMPLES.size() - 1);
        if (changed || last == null || now - last[0] > 60_000) {
            SAMPLES.add(new double[]{now, found});
            dirty = true;
        }
        while (SAMPLES.size() > 1 && now - SAMPLES.get(0)[0] > KEEP_MS) SAMPLES.remove(0);
        while (SAMPLES.size() > MAX_SAMPLES) SAMPLES.remove(0);
        if (dirty && now - lastSave > 30_000) save();
    }

    static double parse(String line, String keyword) {
        int from = 0;
        if (keyword != null) {
            int i = line.toLowerCase(Locale.ROOT).indexOf(keyword);
            if (i < 0) return Double.NaN;
            from = i + keyword.length();
        }
        Matcher m = NUM.matcher(line.substring(from));
        if (!m.find()) return Double.NaN;
        try {
            double v = Double.parseDouble(m.group(1).replace(",", ""));
            String s = m.group(2);
            if (s != null) {
                switch (Character.toLowerCase(s.charAt(0))) {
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

    // ------------------------------------------------------------ results
    public static double balance() { return current; }
    public static String periodName() { return PERIOD_NAMES[Config.I.donutPeriodIdx]; }

    private static long cutoff() {
        int min = PERIOD_MIN[Config.I.donutPeriodIdx];
        return min <= 0 ? NeoClient.SESSION_START : System.currentTimeMillis() - min * 60_000L;
    }

    private static double[] baseline() {
        if (SAMPLES.isEmpty()) return null;
        long cut = cutoff();
        double[] base = SAMPLES.get(0);
        for (double[] s : SAMPLES) {
            if (s[0] <= cut) base = s; else break;
        }
        return base;
    }

    /** Money gained (or lost, if negative) during the selected period. */
    public static double earned() {
        double[] b = baseline();
        if (b == null || Double.isNaN(current)) return Double.NaN;
        return current - b[1];
    }

    /** Earned per hour over the measured span (NaN until at least 30 s of data). */
    public static double perHour() {
        double[] b = baseline();
        if (b == null || Double.isNaN(current)) return Double.NaN;
        long start = Math.max((long) b[0], cutoff());
        double hours = (System.currentTimeMillis() - start) / 3_600_000.0;
        if (hours < 30.0 / 3600.0) return Double.NaN;
        return (current - b[1]) / hours;
    }

    public static void reset() {
        SAMPLES.clear();
        if (!Double.isNaN(current)) SAMPLES.add(new double[]{System.currentTimeMillis(), current});
        save();
    }

    public static String status() {
        if (!Double.isNaN(current)) return "Reading: " + Ui.trim(detectedLine, 150);
        if (sidebarCount < 0) return "Waiting for the server scoreboard...";
        if (sidebarCount == 0) return "No sidebar scoreboard found";
        return "No '" + KEYWORDS[Config.I.donutKeyword] + "' line in sidebar";
    }
}
