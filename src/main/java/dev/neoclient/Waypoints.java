package dev.neoclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Saved coordinates (like Meteor's waypoints) + distance maths including Overworld <-> Nether travel (1:8). */
public final class Waypoints {
    public static class Waypoint {
        public String name = "Waypoint";
        public int x, y, z;
        public int dim;                 // 0 overworld, -1 nether, 1 end
        public int color = 0xFF4D9DFF;
        public boolean visible = true;
    }

    public static final List<Waypoint> LIST = new ArrayList<>();
    public static final String[] DIM_NAMES = {"Overworld", "Nether", "End"};
    public static final int[] DIM_IDS = {0, -1, 1};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("neoclient_waypoints.json");
    private static final double SPRINT_BPS = 5.6; // blocks per second while sprinting

    private Waypoints() {}

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                List<Waypoint> l = GSON.fromJson(Files.readString(FILE), new TypeToken<List<Waypoint>>() {}.getType());
                if (l != null) { LIST.clear(); LIST.addAll(l); }
            }
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not read waypoints", e);
        }
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(LIST));
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not save waypoints", e);
        }
    }

    public static int currentDim(MinecraftClient mc) {
        if (mc.world == null) return 0;
        if (mc.world.getRegistryKey() == World.NETHER) return -1;
        if (mc.world.getRegistryKey() == World.END) return 1;
        return 0;
    }

    public static String dimName(int dim) {
        return dim == -1 ? "Nether" : dim == 1 ? "End" : "Overworld";
    }

    public static String eta(double blocks) {
        int s = (int) Math.round(blocks / SPRINT_BPS);
        return s >= 60 ? (s / 60) + "m " + (s % 60) + "s" : s + "s";
    }

    /** Straight-line distance when the player is in the waypoint's dimension, else NaN. */
    public static double sameDimDistance(Waypoint w, double px, double py, double pz, int pdim) {
        if (pdim != w.dim) return Double.NaN;
        double dx = w.x + 0.5 - px, dy = w.y - py, dz = w.z + 0.5 - pz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Horizontal distance expressed in OVERWORLD blocks (NaN if the End is involved). */
    public static double overworldDistance(Waypoint w, double px, double pz, int pdim) {
        if ((pdim != 0 && pdim != -1) || (w.dim != 0 && w.dim != -1)) return Double.NaN;
        double pox = pdim == 0 ? px : px * 8, poz = pdim == 0 ? pz : pz * 8;
        double wox = w.dim == 0 ? w.x : w.x * 8.0, woz = w.dim == 0 ? w.z : w.z * 8.0;
        return Math.hypot(wox - pox, woz - poz);
    }

    /** Two display lines (live) describing distance and the Nether shortcut. */
    public static String[] describe(Waypoint w, MinecraftClient mc) {
        if (mc.player == null) return new String[]{"", ""};
        int pd = currentDim(mc);
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();

        double same = sameDimDistance(w, px, py, pz, pd);
        String l1 = Double.isNaN(same) ? "In the " + dimName(w.dim)
                : String.format(Locale.ROOT, "%.0f blocks away", same);

        String l2 = "";
        double od = overworldDistance(w, px, pz, pd);
        if (!Double.isNaN(od)) {
            double nd = od / 8.0;
            int nx = w.dim == 0 ? Math.floorDiv(w.x, 8) : w.x;
            int nz = w.dim == 0 ? Math.floorDiv(w.z, 8) : w.z;
            l2 = String.format(Locale.ROOT, "Overworld %.0f | Nether %.0f (~%s) | Nether XZ %d %d",
                    od, nd, eta(nd), nx, nz);
        }
        return new String[]{l1, l2};
    }
}
