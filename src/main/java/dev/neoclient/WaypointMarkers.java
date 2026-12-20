package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

/** Draws waypoint markers on the HUD by projecting their world position through the current camera. */
public final class WaypointMarkers {
    private WaypointMarkers() {}

    public static void render(DrawContext g, MinecraftClient mc, int sw, int sh) {
        Config c = Config.I;
        if (!c.wpMarkers || Waypoints.LIST.isEmpty() || mc.player == null) return;

        Camera cam = mc.gameRenderer.getCamera();
        Vec3d cp = cam.getCameraPos();
        double yaw = Math.toRadians(cam.getYaw()), pitch = Math.toRadians(cam.getPitch());

        // camera basis (Minecraft convention)
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), ry = 0, rz = -Math.sin(yaw);
        double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx; // right x forward

        double fov = mc.options.getFov().getValue() * ZoomControl.peek();
        double tanHalf = Math.tan(Math.toRadians(fov) / 2.0);
        double aspect = (double) sw / sh;

        int pdim = Waypoints.currentDim(mc);
        TextRenderer tr = mc.textRenderer;
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        float pulseT = (System.currentTimeMillis() % 1500L) / 1500f;

        for (Waypoints.Waypoint w : Waypoints.LIST) {
            if (!w.visible || w.dim != pdim) continue;
            double dist = Waypoints.sameDimDistance(w, px, py, pz, pdim);
            if (c.wpMaxRange > 0 && dist > c.wpMaxRange) continue;

            double dx = w.x + 0.5 - cp.x, dy = w.y + 0.5 - cp.y, dz = w.z + 0.5 - cp.z;
            double depth = dx * fx + dy * fy + dz * fz;
            double cx = dx * rx + dy * ry + dz * rz;
            double cy = dx * ux + dy * uy + dz * uz;

            double nx, ny;
            if (depth > 0.05) {
                nx = cx / (depth * tanHalf * aspect);
                ny = cy / (depth * tanHalf);
            } else { // behind the camera: push to the screen edge in the matching direction
                nx = -cx; ny = -cy;
                double mm = Math.max(Math.abs(nx), Math.abs(ny));
                if (mm < 1e-6) { nx = 0; ny = -1; mm = 1; }
                nx = nx / mm * 10; ny = ny / mm * 10;
            }
            double m = Math.max(Math.abs(nx) / 0.9, Math.abs(ny) / 0.9);
            boolean edge = m > 1;
            if (edge) { nx /= m; ny /= m; }

            int sx = (int) Math.round(sw / 2.0 + nx * sw / 2.0);
            int sy = (int) Math.round(sh / 2.0 - ny * sh / 2.0);
            int col = w.color | 0xFF000000;

            if (c.wpPulse) pulse(g, sx, sy, col, pulseT);
            marker(g, sx, sy, col, c.wpStyle);

            String label = c.wpLabels ? w.name : "";
            if (c.wpShowDistance) {
                label += String.format(Locale.ROOT, "%s%.0fm", label.isEmpty() ? "" : " ", dist);
                if (c.wpNetherHint && pdim == 0) label += String.format(Locale.ROOT, " (N %.0f)", dist / 8.0);
            }
            if (label.isEmpty()) continue;
            int tw = Ui.width(label);
            int tx = Math.max(2, Math.min(sw - tw - 2, sx - tw / 2));
            int ty = Math.max(2, Math.min(sh - 11, sy + 8));
            Ui.shadow(g, label, tx, ty, edge ? Ui.alpha(col, 200) : 0xFFFFFFFF);
        }
    }

    private static void pulse(DrawContext g, int x, int y, int col, float t) {
        int r = 4 + (int) (t * 12);
        int c = Ui.alpha(col, (int) ((1f - t) * 150));
        g.fill(x - r, y - r, x + r + 1, y - r + 1, c);
        g.fill(x - r, y + r, x + r + 1, y + r + 1, c);
        g.fill(x - r, y - r, x - r + 1, y + r + 1, c);
        g.fill(x + r, y - r, x + r + 1, y + r + 1, c);
    }

    private static void marker(DrawContext g, int x, int y, int col, int style) {
        if (style == 1) { // diamond
            for (int dy = -5; dy <= 5; dy++) {
                int half = 5 - Math.abs(dy);
                g.fill(x - half, y + dy, x + half + 1, y + dy + 1, 0xFF000000);
            }
            for (int dy = -4; dy <= 4; dy++) {
                int half = 4 - Math.abs(dy);
                g.fill(x - half, y + dy, x + half + 1, y + dy + 1, col);
            }
        } else if (style == 2) { // ring
            g.fill(x - 5, y - 5, x + 6, y + 6, 0xFF000000);
            g.fill(x - 4, y - 4, x + 5, y + 5, col);
            g.fill(x - 2, y - 2, x + 3, y + 3, 0xFF000000);
            g.fill(x - 1, y - 1, x + 2, y + 2, col);
        } else {         // square
            g.fill(x - 3, y - 3, x + 4, y + 4, 0xFF000000);
            g.fill(x - 2, y - 2, x + 3, y + 3, col);
        }
    }
}
