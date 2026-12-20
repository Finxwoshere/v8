package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/** Smooth, frame-rate independent zoom. The factor is applied to the FOV by GameRendererMixin. */
public final class ZoomControl {
    private static boolean active;
    private static float factor = 1f;
    private static long last = System.nanoTime();

    private ZoomControl() {}

    public static void setActive(boolean a) { active = a; }

    /** Immediately return to normal FOV (used by the emergency reset). */
    public static void snapReset() { active = false; factor = 1f; }
    public static boolean active() { return active; }

    /** Advance the animation (call once per rendered frame) and return the FOV multiplier. */
    public static float factor() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, Math.max(0, (now - last) / 1e9));
        last = now;
        float target = 1f;
        if (active) {
            MinecraftClient mc = MinecraftClient.getInstance();
            float base = Math.max(30f, mc.options.getFov().getValue());
            target = Math.max(0.05f, Math.min(1f, Config.I.zoomFov / base));
        }
        factor += (target - factor) * (float) (1 - Math.exp(-dt * Config.I.zoomSpeed));
        if (Math.abs(factor - target) < 0.0005f) factor = target;
        return factor;
    }

    /** Current factor without advancing the animation. */
    public static float peek() { return factor; }

    /** Scroll wheel while zooming adjusts the zoom level. Returns true if consumed. */
    public static boolean onScroll(double v) {
        if (!active || !Config.I.zoomScroll || v == 0) return false;
        Config.I.zoomFov = Math.max(10, Math.min(90, Config.I.zoomFov + (v > 0 ? -3 : 3)));
        MinecraftClient.getInstance().inGameHud.setOverlayMessage(Text.literal("Zoom FOV: " + Config.I.zoomFov), false);
        return true;
    }
}
