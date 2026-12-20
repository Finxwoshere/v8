package dev.neoclient;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.lwjgl.glfw.GLFW;

/**
 * While the chat box is open the mouse cursor is free, so we use it to (a) drag HUD elements to new positions and
 * (b) click the Spotify card (previous / play-pause / next on the cover, click the bar to seek).
 * Mouse state is polled, so normal chat behaviour is untouched.
 */
public final class ChatTools {
    public static boolean active;
    public static double mx, my;
    private static boolean prevDown;
    private static String drag;
    private static float grabX, grabY;

    private ChatTools() {}

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof ChatScreen) {
                ScreenEvents.afterRender(screen).register((s, g, mouseX, mouseY, delta) -> frame(g, client, mouseX, mouseY));
                ScreenEvents.remove(screen).register(s -> end());
            }
        });
    }

    private static void end() {
        active = false;
        if (drag != null) { drag = null; Config.save(); }
        prevDown = false;
    }

    private static Hud.Element under(double x, double y) {
        Hud.Element hit = null;
        for (Hud.Element e : Hud.ELEMENTS) {
            if (!Config.I.hud(e.id).enabled) continue;
            float[] b = Hud.BOUNDS.get(e.id);
            if (b != null && x >= b[0] && x <= b[0] + b[2] && y >= b[1] && y <= b[1] + b[3]) hit = e;
        }
        return hit;
    }

    private static void frame(DrawContext g, MinecraftClient mc, int mouseX, int mouseY) {
        active = true;
        mx = mouseX;
        my = mouseY;
        Config c = Config.I;
        long handle = GLFW.glfwGetCurrentContext();
        boolean down = handle != 0 && GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (c.chatEdit) {
            Hud.Element hov = drag != null ? null : under(mx, my);
            for (Hud.Element e : Hud.ELEMENTS) {
                if (!c.hud(e.id).enabled) continue;
                float[] b = Hud.BOUNDS.get(e.id);
                if (b == null) continue;
                boolean on = e.id.equals(drag) || e == hov;
                int col = on ? Ui.accent() : 0x55FFFFFF;
                int x = (int) b[0] - 2, y = (int) b[1] - 2, w = (int) b[2] + 4, h = (int) b[3] + 4;
                g.fill(x, y, x + w, y + 1, col);
                g.fill(x, y + h - 1, x + w, y + h, col);
                g.fill(x, y, x + 1, y + h, col);
                g.fill(x + w - 1, y, x + w, y + h, col);
                if (on) Ui.shadow(g, e.title, x, Math.max(1, y - 10), col);
            }
            Ui.shadowCentered(g, "VantaClient: drag any HUD element  |  Spotify card: hover the cover for controls, click the bar to seek",
                    g.getScaledWindowWidth() / 2, 3, 0x99FFFFFF);
        }

        if (down && !prevDown) {
            int act = c.spotControls ? Hud.spotifyHit(mx, my) : 0;
            if (act != 0) {
                switch (act) {
                    case 1 -> SpotifyClient.previous();
                    case 2 -> SpotifyClient.togglePlay();
                    case 3 -> SpotifyClient.next();
                    case 4 -> {
                        double f = Math.max(0, Math.min(1, (mx - Hud.barX1) / Math.max(1, Hud.barX2 - Hud.barX1)));
                        SpotifyClient.seek((long) (f * SpotifyClient.durationMs));
                    }
                    default -> { }
                }
                Sfx.click();
            } else if (c.chatEdit) {
                Hud.Element hit = under(mx, my);
                if (hit != null) {
                    float[] b = Hud.BOUNDS.get(hit.id);
                    drag = hit.id;
                    grabX = (float) mx - b[0];
                    grabY = (float) my - b[1];
                }
            }
        } else if (down && drag != null) {
            float[] b = Hud.BOUNDS.get(drag);
            if (b != null) {
                Config.HudPos p = c.hud(drag);
                int sw = g.getScaledWindowWidth(), sh = g.getScaledWindowHeight();
                p.ax = Math.max(0f, Math.min(1f, ((float) mx - grabX) / Math.max(1f, sw - b[2])));
                p.ay = Math.max(0f, Math.min(1f, ((float) my - grabY) / Math.max(1f, sh - b[3])));
            }
        } else if (!down && prevDown && drag != null) {
            drag = null;
            Config.save();
        }
        prevDown = down;
    }
}
