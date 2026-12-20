package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side gun cosmetics. Fictional, original gun models are assigned per inventory item; when an assigned item
 * is held, an animated first-person viewmodel is drawn (draw, rack, inspect, sway, recoil). It only draws - normal
 * Minecraft interactions are untouched and no server changes are needed.
 */
public final class GunFx {
    // ------------------------------------------------------------------ models
    /** x,y,w,h in model units, material, group (0 static, 1 slide/bolt, 2 magazine, 3 pump, 4 cylinder, 5 hammer). */
    public static final class Part {
        final int x, y, w, h, mat, grp;
        Part(int x, int y, int w, int h, int mat, int grp) { this.x = x; this.y = y; this.w = w; this.h = h; this.mat = mat; this.grp = grp; }
    }

    public static final class Def {
        public final String id, name, desc;
        final int w, h, px, py, travel;
        final Part[] parts;
        Def(String id, String name, String desc, int w, int h, int px, int py, int travel, Part... parts) {
            this.id = id; this.name = name; this.desc = desc; this.w = w; this.h = h; this.px = px; this.py = py;
            this.travel = travel; this.parts = parts;
        }
    }

    private static Part p(int x, int y, int w, int h, int mat) { return new Part(x, y, w, h, mat, 0); }
    private static Part p(int x, int y, int w, int h, int mat, int grp) { return new Part(x, y, w, h, mat, grp); }

    // materials: 0 dark body, 1 mid body, 2 light metal, 3 accent, 4 wood, 5 black, 6 highlight
    private static final int[] PAL = {0xFF2B2F36, 0xFF3F4652, 0xFF737E90, 0xFFFFFFFF, 0xFF7A4B2A, 0xFF14161A, 0xFFB8C2D2};

    public static final Def[] DEFS = {
            new Def("vanta_p9", "Vanta P9", "Compact pistol", 44, 26, 30, 18, 8,
                    p(6, 4, 26, 6, 1, 1), p(26, 4, 1, 6, 5, 1), p(28, 4, 1, 6, 5, 1), p(30, 4, 1, 6, 5, 1), p(8, 6, 16, 1, 3, 1),
                    p(5, 3, 2, 1, 2, 1), p(30, 3, 2, 1, 2, 1), p(4, 5, 3, 3, 5), p(8, 10, 24, 3, 0), p(17, 13, 7, 1, 0),
                    p(17, 14, 1, 2, 0), p(23, 14, 1, 2, 0), p(17, 16, 7, 1, 0), p(20, 13, 1, 2, 2), p(27, 10, 8, 14, 1),
                    p(28, 24, 7, 1, 5), p(29, 14, 1, 1, 5), p(31, 14, 1, 1, 5), p(29, 17, 1, 1, 5), p(31, 17, 1, 1, 5),
                    p(28, 23, 6, 3, 5, 2), p(33, 4, 2, 2, 2, 5)),
            new Def("hornet_smg", "Hornet SMG", "Fast compact SMG", 56, 28, 36, 16, 6,
                    p(10, 5, 34, 8, 0), p(12, 4, 28, 1, 2), p(2, 6, 10, 3, 5), p(6, 5, 10, 6, 1), p(26, 5, 8, 3, 2, 1),
                    p(30, 4, 3, 1, 6, 1), p(44, 6, 8, 3, 0), p(50, 5, 3, 6, 1), p(34, 13, 6, 10, 1), p(14, 13, 4, 8, 1),
                    p(22, 13, 5, 13, 5, 2), p(12, 8, 20, 1, 3), p(22, 3, 6, 2, 5), p(1, 7, 2, 1, 6)),
            new Def("ridge_ar", "Ridge AR", "Assault rifle", 64, 28, 40, 16, 5,
                    p(18, 5, 26, 8, 0), p(2, 7, 18, 2, 5), p(8, 6, 14, 6, 1), p(10, 7, 1, 4, 5), p(13, 7, 1, 4, 5), p(16, 7, 1, 4, 5),
                    p(0, 6, 3, 4, 5), p(10, 3, 2, 3, 2), p(26, 2, 12, 3, 1), p(34, 6, 6, 2, 2, 1), p(38, 5, 2, 1, 6, 1),
                    p(44, 6, 16, 4, 0), p(56, 5, 4, 8, 1), p(38, 13, 5, 9, 1), p(28, 13, 7, 12, 5, 2), p(32, 22, 4, 3, 5, 2),
                    p(20, 8, 18, 1, 3), p(24, 13, 6, 1, 0), p(24, 14, 1, 3, 0)),
            new Def("brute_12", "Brute 12", "Pump shotgun", 66, 26, 46, 16, 9,
                    p(2, 6, 36, 3, 5), p(4, 10, 32, 2, 0), p(36, 5, 14, 8, 0), p(14, 12, 10, 4, 4, 3), p(50, 6, 14, 5, 4),
                    p(58, 8, 6, 7, 4), p(44, 13, 5, 9, 4), p(2, 4, 1, 2, 6), p(36, 8, 14, 1, 3), p(40, 9, 5, 2, 5),
                    p(40, 13, 5, 1, 0), p(40, 14, 1, 2, 0)),
            new Def("longeye_bolt", "Longeye Bolt", "Bolt-action scoped rifle", 72, 28, 52, 16, 10,
                    p(2, 8, 34, 2, 5), p(0, 7, 3, 4, 5), p(34, 6, 16, 7, 0), p(18, 1, 26, 4, 0), p(16, 0, 3, 6, 2), p(42, 0, 3, 6, 2),
                    p(24, 2, 12, 1, 3), p(22, 5, 2, 1, 2), p(38, 5, 2, 1, 2), p(50, 7, 20, 5, 4), p(62, 9, 8, 9, 4), p(46, 13, 5, 9, 4),
                    p(40, 7, 8, 3, 2, 1), p(47, 10, 2, 2, 6, 1), p(26, 10, 10, 3, 4), p(40, 13, 6, 3, 5, 2)),
            new Def("ember_revolver", "Ember Revolver", "Six-shot revolver", 48, 28, 36, 18, 3,
                    p(2, 6, 22, 3, 1), p(2, 5, 22, 1, 2), p(22, 5, 10, 8, 2), p(24, 6, 1, 6, 5, 4), p(27, 6, 1, 6, 5, 4), p(30, 6, 1, 6, 5, 4),
                    p(22, 8, 10, 1, 3), p(30, 5, 8, 9, 0), p(37, 3, 3, 3, 2, 5), p(34, 13, 8, 11, 4), p(36, 22, 7, 3, 4),
                    p(26, 14, 8, 1, 0), p(26, 15, 1, 3, 0), p(29, 14, 1, 2, 2), p(4, 10, 18, 1, 2), p(3, 4, 2, 1, 6))
    };

    public static final String[] PRESETS = {"Smooth", "Snappy", "Heavy", "Flick"};

    public static Def def(String id) {
        for (Def d : DEFS) if (d.id.equals(id)) return d;
        return DEFS[0];
    }

    // ------------------------------------------------------------------ animation state
    public static final class State {
        int phase;                    // 0 idle, 1 draw, 2 cock, 3 inspect
        long phaseStartNs = System.nanoTime();
        long recoilNs;
        boolean cockSnd, inspSnd;
        float sx, sy;                 // smoothed sway inputs
        public boolean loop;

        public void start(int ph) { phase = ph; phaseStartNs = System.nanoTime(); cockSnd = inspSnd = false; }
        public void recoil() { recoilNs = System.nanoTime(); }
    }

    private static final int COCK_MS = 420, INSPECT_MS = 2100, DRAW_PAD_MS = 60;
    public static final State LIVE = new State();
    private static String heldId = "";
    private static Config.GunCfg held;
    private static boolean prevAttack;
    private static final Map<String, Long> LAST_SOUND = new HashMap<>();
    private static float speedSmooth;

    private GunFx() {}

    private static float easePreset(int preset, float t) {
        t = Math.max(0f, Math.min(1f, t));
        switch (preset) {
            case 1: return Anim.back(t);
            case 2: return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
            case 3: { // bouncy settle
                float n1 = 7.5625f, d1 = 2.75f;
                if (t < 1f / d1) return n1 * t * t;
                if (t < 2f / d1) { t -= 1.5f / d1; return n1 * t * t + 0.75f; }
                if (t < 2.5f / d1) { t -= 2.25f / d1; return n1 * t * t + 0.9375f; }
                t -= 2.625f / d1;
                return n1 * t * t + 0.984375f;
            }
            default: return Anim.ease(t);
        }
    }

    // ------------------------------------------------------------------ sounds (original audio, de-duplicated)
    private static void snd(String name, Config.GunCfg cfg, float vol) {
        if (!cfg.sound) return;
        long now = System.currentTimeMillis();
        Long last = LAST_SOUND.get(name);
        if (last != null && now - last < 140) return;          // never repeat the same sound inside 140 ms
        LAST_SOUND.put(name, now);
        SoundEvent ev = SoundEvent.of(Identifier.of("neoclient", name));
        Sfx.play(ev, vol * cfg.volume / 100f, 1f);
    }

    // ------------------------------------------------------------------ live tick / render
    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || !Config.I.gunsEnabled) { heldId = ""; held = null; return; }
        ItemStack st = p.getMainHandStack();
        String id = st.isEmpty() ? "" : Registries.ITEM.getId(st.getItem()).toString();
        if (!id.equals(heldId)) {
            heldId = id;
            held = id.isEmpty() ? null : Config.I.guns.get(id);
            if (held != null) {
                LIVE.start(1);
                snd("gun.equip", held, 0.7f);
                snd("gun.draw", held, 0.9f);
            }
        } else if (held != null && !Config.I.guns.containsKey(heldId)) {
            held = null;                                       // unassigned while holding
        } else if (held == null && Config.I.guns.containsKey(heldId)) {
            held = Config.I.guns.get(heldId);                  // assigned while holding
            LIVE.start(1);
            snd("gun.draw", held, 0.9f);
        }

        double sp = Math.hypot(p.getX() - p.lastX, p.getZ() - p.lastZ) * 20.0;
        speedSmooth += ((float) Math.min(8.0, sp) - speedSmooth) * 0.2f;

        boolean atk = mc.options.attackKey.isPressed() && mc.currentScreen == null;
        if (atk && !prevAttack && held != null && LIVE.phase == 0) LIVE.recoil();
        prevAttack = atk;
    }

    public static void inspectLive() {
        if (held != null && held.inspect && LIVE.phase == 0) LIVE.start(3);
    }

    public static boolean holding() { return held != null; }

    public static void render(DrawContext g, MinecraftClient mc, int sw, int sh) {
        if (held == null || !Config.I.gunsEnabled || mc.player == null || mc.currentScreen != null) return;
        if (mc.options.getPerspective() != Perspective.FIRST_PERSON || CameraControl.mode() != CameraControl.Mode.NONE) return;
        Def d = def(held.gun);
        int u = Math.max(1, Math.round(2f * held.scale));
        int ax = sw - d.w * u - 24 - Math.round(held.ox);
        int ay = sh - d.h * u - 10 + Math.round(held.oy);
        draw(g, d, held, LIVE, ax, ay, u, speedSmooth, true);
    }

    // ------------------------------------------------------------------ drawing (shared with the live preview)
    private static int shade(int c, float k) {
        int r = Math.min(255, (int) (((c >> 16) & 255) * k)), gg = Math.min(255, (int) (((c >> 8) & 255) * k)), b = Math.min(255, (int) ((c & 255) * k));
        return 0xFF000000 | r << 16 | gg << 8 | b;
    }

    public static void draw(DrawContext g, Def d, Config.GunCfg cfg, State st, int ax, int ay, int u, float speed, boolean live) {
        long now = System.nanoTime();
        float t = (now - st.phaseStartNs) / 1e6f;               // ms into the current phase (frame-rate independent)

        // phase transitions
        if (st.phase == 1 && t >= cfg.drawMs + DRAW_PAD_MS) {
            if (cfg.cock) { st.start(2); t = 0; }
            else { st.start(0); t = 0; }
        }
        if (st.phase == 2) {
            if (!st.cockSnd) { st.cockSnd = true; snd("gun.cock", cfg, 1f); }
            if (t >= COCK_MS) { st.start(0); t = 0; }
        }
        if (st.phase == 3) {
            if (!st.inspSnd) { st.inspSnd = true; snd("gun.inspect", cfg, 1f); }
            if (t >= INSPECT_MS) { st.start(0); t = 0; }
        }
        if (st.phase == 0 && st.loop && t > 1400) st.start(1);

        float dx = 0, dy = 0, rot = 0, sx = 1f;
        float slide = 0, mag = 0, pump = 0, cyl = 0, hammer = 0;
        float dropMul = cfg.preset == 2 ? 0.8f : cfg.preset == 3 ? 1.4f : 1f;

        if (st.phase == 1) {
            float p = Math.min(1f, t / Math.max(60, cfg.drawMs));
            float e = easePreset(cfg.preset, p);
            dy = (1f - e) * d.h * u * 1.25f * dropMul;
            dx = (1f - e) * u * 9f;
            rot = cfg.rot * (1f - e) * (cfg.preset == 3 ? 2f : 1f);
        } else if (st.phase == 2) {
            float p = t / COCK_MS;
            float f = p < 0.5f ? Anim.ease(p * 2f) : 1f - Anim.ease((p - 0.5f) * 2f);
            slide = f; pump = f; hammer = f; cyl = p * 3f;
            rot = -f * 2.5f;
            dy = f * u * 0.6f;
        } else if (st.phase == 3) {
            float p = t / INSPECT_MS;
            float lift = p < 0.18f ? Anim.ease(p / 0.18f) : p > 0.9f ? 1f - Anim.ease((p - 0.9f) / 0.1f) : 1f;
            dx = -lift * u * 8f;
            dy = -lift * u * 7f;
            if (p < 0.55f) {                                     // turn the gun to show its side
                float a = p < 0.15f ? 0f : (float) Math.sin(Math.min(1f, (p - 0.15f) / 0.4f) * Math.PI);
                sx = Math.max(0.28f, 1f - 0.72f * a);
                rot = -22f * lift - 10f * a;
            } else {
                rot = -22f * lift * (1f - Math.min(1f, (p - 0.55f) / 0.35f) * 0.6f);
            }
            if (p > 0.42f && p < 0.62f) mag = Anim.ease((p - 0.42f) / 0.2f);          // magazine out
            else if (p >= 0.62f && p < 0.78f) mag = 1f;
            else if (p >= 0.78f && p < 0.9f) mag = 1f - Anim.ease((p - 0.78f) / 0.12f); // magazine back in
            if (p > 0.9f) { slide = p < 0.95f ? Anim.ease((p - 0.9f) / 0.05f) : 1f - Anim.ease((p - 0.95f) / 0.05f); pump = slide; }
            cyl = p * 6f;
        } else {
            float tt = now / 1e9f;
            float amp = Math.min(1f, speed / 5f);
            dx = (float) Math.sin(tt * 5.2) * u * 0.8f * amp;
            dy = (float) (Math.abs(Math.cos(tt * 5.2)) * u * 0.9f * amp + Math.sin(tt * 1.3) * u * 0.35f);
            rot = (float) Math.sin(tt * 2.6) * 0.9f * amp;
        }
        if (st.recoilNs != 0) {
            float rt = (now - st.recoilNs) / 1e6f;
            if (rt < 160f) {
                float k = rt < 40f ? rt / 40f : 1f - (rt - 40f) / 120f;
                dx += k * u * 3.5f;
                dy += k * u * 1.2f;
                rot -= k * 4f;
                if (d.parts.length > 0 && rt < 90f) slide = Math.max(slide, k * 0.7f);
            } else st.recoilNs = 0;
        }

        var m = g.getMatrices();
        m.pushMatrix();
        float pvx = ax + d.px * u, pvy = ay + d.py * u;
        m.translate(pvx + dx, pvy + dy);
        m.rotate((float) Math.toRadians(rot));
        m.scale(sx, 1f);
        m.translate(-pvx, -pvy);

        // soft drop shadow
        for (Part q : d.parts) {
            int[] o = offset(q, d, slide, mag, pump, cyl, hammer, u);
            g.fill(ax + q.x * u + o[0] + u, ay + q.y * u + o[1] + u * 2, ax + (q.x + q.w) * u + o[0] + u, ay + (q.y + q.h) * u + o[1] + u * 2, 0x40000000);
        }
        for (Part q : d.parts) {
            int[] o = offset(q, d, slide, mag, pump, cyl, hammer, u);
            int base = q.mat == 3 ? Ui.accent() : PAL[q.mat];
            int x0 = ax + q.x * u + o[0], y0 = ay + q.y * u + o[1], x1 = x0 + q.w * u, y1 = y0 + q.h * u;
            g.fill(x0, y0, x1, y1, base);
            if (q.h * u >= 3) g.fill(x0, y0, x1, y0 + Math.max(1, u / 2), shade(base, 1.45f));        // top light
            if (q.h * u >= 3) g.fill(x0, y1 - Math.max(1, u / 2), x1, y1, shade(base, 0.62f));         // bottom shade
            if (q.w * u >= 4) g.fill(x1 - Math.max(1, u / 3), y0, x1, y1, shade(base, 0.8f));
        }
        m.popMatrix();
    }

    private static int[] offset(Part q, Def d, float slide, float mag, float pump, float cyl, float hammer, int u) {
        int ox = 0, oy = 0;
        switch (q.grp) {
            case 1 -> ox = Math.round(slide * d.travel * u);
            case 2 -> oy = Math.round(mag * 16f * u);
            case 3 -> ox = Math.round(pump * d.travel * u);
            case 4 -> ox = Math.round((cyl % 3f) / 3f * 2f * u);
            case 5 -> { ox = Math.round(hammer * u); oy = -Math.round(hammer * u * 1.2f); }
            default -> { }
        }
        return new int[]{ox, oy};
    }
}
