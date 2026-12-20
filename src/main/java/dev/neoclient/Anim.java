package dev.neoclient;

import java.util.HashMap;
import java.util.Map;

/** Frame-rate independent smoothing for UI animations. Respects the Animations on/off + speed settings. */
public final class Anim {
    private static final Map<String, Float> V = new HashMap<>();
    private static long last = System.nanoTime();
    private static float dt = 0.016f;

    private Anim() {}

    /** Call once per rendered frame (extra calls within the same frame are ignored). */
    public static void frame() {
        long n = System.nanoTime();
        if (n - last < 1_000_000L) return;
        dt = (float) Math.min(0.1, (n - last) / 1e9);
        last = n;
    }

    public static float dt() { return dt; }

    public static float to(String key, float target, float speed) { return to(key, target, speed, target); }

    public static float to(String key, float target, float speed, float initial) {
        if (!Config.I.animations) { V.put(key, target); return target; }
        float cur = V.getOrDefault(key, initial);
        cur += (target - cur) * (float) (1 - Math.exp(-dt * speed * Config.I.animSpeed));
        if (Math.abs(cur - target) < 0.002f) cur = target;
        V.put(key, cur);
        return cur;
    }

    public static void set(String key, float v) { V.put(key, v); }
    public static float ease(float t) { t = Math.max(0f, Math.min(1f, t)); return 1f - (1f - t) * (1f - t) * (1f - t); }
    public static float back(float t) { // ease-out-back (slight overshoot)
        t = Math.max(0f, Math.min(1f, t));
        float c1 = 1.70158f, c3 = c1 + 1f;
        return 1f + c3 * (float) Math.pow(t - 1f, 3) + c1 * (float) Math.pow(t - 1f, 2);
    }
}
