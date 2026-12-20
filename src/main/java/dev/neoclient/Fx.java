package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Visual effects: world-space effects (trail, rings, ripples, particles, damage numbers) are projected onto the HUD
 * through the camera; screen effects (atmosphere, horizon, motion lines) are overlays.
 * Note: these are HUD overlays, so they are drawn on top of the world (no depth test against terrain).
 */
public final class Fx {
    public static final String[] ATM_NAMES = {"Cool haze", "Warm haze", "Misty white", "Deep blue", "Rose dusk"};
    private static final int[] ATM_COLORS = {0x9DB4D6, 0xE2B58A, 0xE6ECF2, 0x3A5C99, 0xD98CA8};
    public static final String[] HORIZON_NAMES = {"Sunset", "Aurora", "Ice", "Violet", "Ember"};
    private static final int[] HORIZON_COLORS = {0xFF8A4D, 0x3DF0A0, 0x8FE3FF, 0xA67BFF, 0xFF4D4D};

    private static final class Ring { double x, y, z; long born, life; float maxR; int color; }
    private static final class Part { double x, y, z, vx, vy, vz; long born, life; int color, shape; float size; }
    private static final class Dmg { double x, y, z; String text; int color; long born; float scale; }
    private static final class Pt { double x, y, z; long born; }

    private static final List<Ring> RINGS = new ArrayList<>();
    private static final List<Part> PARTS = new ArrayList<>();
    private static final List<Dmg> DMGS = new ArrayList<>();
    private static final List<Pt> TRAIL = new ArrayList<>();
    private static final Map<Integer, Float> HP = new HashMap<>();
    private static final Random R = new Random();
    private static final float[] OUT = new float[3];
    private static final float[][] STARS = new float[400][2];   // yaw (deg), elevation (deg)

    private static boolean wasGround = true;
    private static double prevVy;
    private static float lastSelfHp = -1f;
    private static int tickN;

    static {
        Random sr = new Random(1337);
        for (float[] s : STARS) {
            s[0] = sr.nextFloat() * 360f;
            s[1] = (float) Math.toDegrees(Math.asin(sr.nextFloat() * 0.98f + 0.02f));
        }
    }

    private Fx() {}

    public static void clear() {
        RINGS.clear(); PARTS.clear(); DMGS.clear(); TRAIL.clear(); HP.clear();
        lastSelfHp = -1f;
    }

    // ------------------------------------------------------------ spawning
    public static void ripple(BlockPos pos) {
        if (!Config.I.blockRipple) return;
        Ring r = new Ring();
        r.x = pos.getX() + 0.5; r.y = pos.getY() + 0.5; r.z = pos.getZ() + 0.5;
        r.born = System.currentTimeMillis(); r.life = 750; r.maxR = 1.9f; r.color = Ui.accent();
        RINGS.add(r);
        Ring r2 = new Ring();
        r2.x = r.x; r2.y = r.y; r2.z = r.z; r2.born = r.born + 120; r2.life = 750; r2.maxR = 1.3f; r2.color = 0xFFFFFFFF;
        RINGS.add(r2);
    }

    private static void damage(double x, double y, double z, float amount, boolean self) {
        Config c = Config.I;
        if (c.damageNumbers && (!self || c.dmgSelf)) {
            Dmg d = new Dmg();
            d.x = x; d.y = y; d.z = z;
            d.text = (amount >= 10 ? String.format(Locale.ROOT, "%.0f", amount) : String.format(Locale.ROOT, "%.1f", amount)).replace(".0", "");
            d.color = self ? 0xFFFF5C5C : amount >= 8 ? 0xFFFFC83D : amount >= 4 ? 0xFFFF9F43 : 0xFFFFE08A;
            d.born = System.currentTimeMillis();
            d.scale = amount >= 8 ? 1.4f : 1f;
            DMGS.add(d);
        }
        if (c.feedDamage) Feed.push((self ? "Took " : "Hit ") + String.format(Locale.ROOT, "%.1f", amount), self ? 0xFFFF7B7B : 0xFFFFC27A);
    }

    // ------------------------------------------------------------ per tick
    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) { if (!TRAIL.isEmpty() || !PARTS.isEmpty()) clear(); return; }
        Config c = Config.I;
        long now = System.currentTimeMillis();
        tickN++;

        if (c.prismTrail) {
            Pt t = new Pt();
            t.x = p.getX(); t.y = p.getY() + 0.12; t.z = p.getZ(); t.born = now;
            TRAIL.add(t);
        }
        long trailLife = c.prismLength * 50L;
        while (!TRAIL.isEmpty() && now - TRAIL.get(0).born > trailLife) TRAIL.remove(0);
        if (!c.prismTrail && !TRAIL.isEmpty()) TRAIL.clear();

        boolean ground = p.isOnGround();
        if (ground && !wasGround && prevVy < -0.5 && c.impactRings) {
            Ring r = new Ring();
            r.x = p.getX(); r.y = p.getY() + 0.05; r.z = p.getZ();
            r.born = now; r.life = 700;
            r.maxR = (float) Math.min(5.5, 1.5 + (-prevVy) * 2.2) * c.impactSize;
            r.color = Ui.accent();
            RINGS.add(r);
        }
        if (!ground) prevVy = p.getVelocity().y;
        wasGround = ground;

        if (c.crystalParticles && PARTS.size() < 300) {
            float want = c.crystalDensity / 100f * 2.2f;
            int n = (int) want + (R.nextFloat() < (want - (int) want) ? 1 : 0);
            for (int i = 0; i < n; i++) {
                Part q = new Part();
                double ang = R.nextDouble() * Math.PI * 2, rad = 0.45 + R.nextDouble() * 0.7;
                q.x = p.getX() + Math.cos(ang) * rad;
                q.z = p.getZ() + Math.sin(ang) * rad;
                q.y = p.getY() + R.nextDouble() * 1.9;
                q.vx = (R.nextDouble() - 0.5) * 0.004; q.vz = (R.nextDouble() - 0.5) * 0.004;
                q.vy = 0.010 + R.nextDouble() * 0.018;
                q.born = now; q.life = 900 + R.nextInt(800);
                q.shape = c.crystalShape == 3 ? R.nextInt(3) : c.crystalShape;
                q.size = 0.8f + R.nextFloat() * 0.9f;
                q.color = c.crystalColor == 1 ? (Color.HSBtoRGB(R.nextFloat(), 0.55f, 1f) | 0xFF000000)
                        : c.crystalColor == 2 ? (R.nextBoolean() ? 0xFF9BE7FF : 0xFFE8F8FF) : Ui.accent();
                PARTS.add(q);
            }
        }
        for (int i = 0; i < PARTS.size(); i++) {
            Part q = PARTS.get(i);
            q.x += q.vx * 20;
            q.z += q.vz * 20;
            q.y += q.vy;
            if (now - q.born > q.life) PARTS.remove(i--);
        }
        if (!c.crystalParticles && !PARTS.isEmpty()) PARTS.clear();

        if ((tickN & 1) == 0 && (c.damageNumbers || c.feedDamage)) trackDamage(mc, p);
        else if (!(c.damageNumbers || c.feedDamage)) { HP.clear(); lastSelfHp = -1f; }

        while (!RINGS.isEmpty() && now - RINGS.get(0).born > RINGS.get(0).life + 200) RINGS.remove(0);
        for (int i = 0; i < DMGS.size(); i++) if (now - DMGS.get(i).born > 1200) DMGS.remove(i--);
    }

    private static void trackDamage(MinecraftClient mc, ClientPlayerEntity p) {
        Set<Integer> seen = new HashSet<>();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity le) || e == p) continue;
            if (le.squaredDistanceTo(p) > 48 * 48) continue;
            int id = le.getId();
            float hp = le.getHealth();
            seen.add(id);
            Float prev = HP.put(id, hp);
            if (prev != null && prev - hp >= 0.1f) damage(le.getX(), le.getY() + le.getHeight() * 0.85, le.getZ(), prev - hp, false);
        }
        HP.keySet().retainAll(seen);
        float my = p.getHealth();
        if (lastSelfHp >= 0 && lastSelfHp - my >= 0.1f) damage(p.getX(), p.getY() + p.getHeight() + 0.3, p.getZ(), lastSelfHp - my, true);
        lastSelfHp = my;
    }

    // ------------------------------------------------------------ world effects (projected)
    public static void render(DrawContext g, MinecraftClient mc, int sw, int sh) {
        Config c = Config.I;
        long now = System.currentTimeMillis();
        boolean any = !TRAIL.isEmpty() || !RINGS.isEmpty() || !PARTS.isEmpty() || !DMGS.isEmpty();
        if (!any) return;
        Projection.begin(mc, sw, sh);

        // prism trail
        int n = TRAIL.size();
        float px = 0, py = 0;
        boolean havePrev = false;
        for (int i = 0; i < n; i++) {
            Pt t = TRAIL.get(i);
            float age = (now - t.born) / (float) (c.prismLength * 50L);
            if (!Projection.project(t.x, t.y, t.z, OUT)) { havePrev = false; continue; }
            int rgb = Color.HSBtoRGB(((now / 9 + i * 7) % 360) / 360f, 0.75f, 1f) & 0xFFFFFF;
            int col = ((int) (Math.max(0f, 1f - age) * 210) << 24) | rgb;
            float size = Math.max(1.5f, Math.min(9f, Projection.pixelsPerBlock(OUT[2]) * 0.13f));
            if (c.prismStyle == 1 && havePrev) {
                for (int s = 1; s <= 3; s++) {
                    float f = s / 4f;
                    int sx = Math.round(px + (OUT[0] - px) * f), sy = Math.round(py + (OUT[1] - py) * f);
                    int h = Math.round(size);
                    g.fill(sx - h / 2, sy - h / 2, sx - h / 2 + h, sy - h / 2 + h, col);
                }
            }
            int h = Math.round(size);
            g.fill(Math.round(OUT[0]) - h / 2, Math.round(OUT[1]) - h / 2, Math.round(OUT[0]) - h / 2 + h, Math.round(OUT[1]) - h / 2 + h, col);
            px = OUT[0]; py = OUT[1]; havePrev = true;
        }

        // rings (landing + block ripples)
        for (Ring r : RINGS) {
            float f = (now - r.born) / (float) r.life;
            if (f < 0f || f > 1f) continue;
            float rad = r.maxR * Anim.ease(f);
            int col = Ui.alpha(r.color, (int) ((1f - f) * 220));
            for (int i = 0; i < 36; i++) {
                double a = i * Math.PI * 2 / 36;
                if (!Projection.project(r.x + Math.cos(a) * rad, r.y, r.z + Math.sin(a) * rad, OUT)) continue;
                int s = Math.max(1, Math.round(Projection.pixelsPerBlock(OUT[2]) * 0.05f));
                g.fill(Math.round(OUT[0]), Math.round(OUT[1]), Math.round(OUT[0]) + s + 1, Math.round(OUT[1]) + s + 1, col);
            }
        }

        // crystal particles
        for (Part q : PARTS) {
            float f = (now - q.born) / (float) q.life;
            if (!Projection.project(q.x, q.y, q.z, OUT)) continue;
            int a = (int) (Math.sin(Math.PI * Math.min(1f, f)) * 230);
            int s = Math.max(2, Math.round(Projection.pixelsPerBlock(OUT[2]) * 0.06f * q.size));
            shape(g, Math.round(OUT[0]), Math.round(OUT[1]), s, q.shape, Ui.alpha(q.color, a));
        }

        // damage numbers
        for (Dmg d : DMGS) {
            float f = (now - d.born) / 1200f;
            if (!Projection.project(d.x, d.y + 0.9 * Anim.ease(f), d.z, OUT)) continue;
            float sc = Math.max(0.8f, Math.min(2.8f, Projection.pixelsPerBlock(OUT[2]) * 0.05f * Config.I.dmgScale)) * d.scale;
            int a = (int) (255 * Math.min(1f, (1f - f) * 2.2f));
            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(OUT[0], OUT[1]);
            m.scale(sc, sc);
            Ui.shadowBold(g, d.text, -Ui.widthBold(d.text) / 2, -4, Ui.alpha(d.color, Math.max(8, a)));
            m.popMatrix();
        }
    }

    private static void shape(DrawContext g, int x, int y, int s, int kind, int col) {
        if (kind == 0) { // diamond
            for (int dy = -s; dy <= s; dy++) g.fill(x - (s - Math.abs(dy)), y + dy, x + (s - Math.abs(dy)) + 1, y + dy + 1, col);
        } else if (kind == 1) { // star
            g.fill(x - s, y, x + s + 1, y + 1, col);
            g.fill(x, y - s, x + 1, y + s + 1, col);
            int d = Math.max(1, s * 2 / 3);
            for (int i = -d; i <= d; i++) {
                g.fill(x + i, y + i, x + i + 1, y + i + 1, Ui.mulAlpha(col, 0.6f));
                g.fill(x + i, y - i, x + i + 1, y - i + 1, Ui.mulAlpha(col, 0.6f));
            }
        } else { // triangle
            for (int dy = 0; dy <= s * 2; dy++) g.fill(x - dy / 2, y - s + dy, x + dy / 2 + 1, y - s + dy + 1, col);
        }
    }

    // ------------------------------------------------------------ screen overlays
    public static void renderOverlays(DrawContext g, MinecraftClient mc, int sw, int sh) {
        Config c = Config.I;
        if (c.atmosphere) atmosphere(g, sw, sh);
        if (c.horizon) horizon(g, mc, sw, sh);
        if (c.motionLines) motionLines(g, mc, sw, sh);
    }

    private static void atmosphere(DrawContext g, int sw, int sh) {
        Config c = Config.I;
        int col = ATM_COLORS[Math.max(0, Math.min(ATM_COLORS.length - 1, c.atmColor))];
        if (c.atmHaze > 0) {
            int a = (int) (c.atmHaze / 100f * 150);
            g.fillGradient(0, 0, sw, sh, Ui.alpha(col, a / 4), Ui.alpha(col, a));
        }
        if (c.atmVignette > 0) {
            float v = c.atmVignette / 100f;
            int steps = 14;
            for (int i = 0; i < steps; i++) {
                int a = (int) (170 * v * Math.pow(1f - i / (float) steps, 2.2));
                int ex = (int) (sw * 0.22f * i / steps), ey = (int) (sh * 0.30f * i / steps);
                int ex2 = (int) (sw * 0.22f * (i + 1) / steps), ey2 = (int) (sh * 0.30f * (i + 1) / steps);
                g.fill(ex, 0, ex2, sh, a << 24);
                g.fill(sw - ex2, 0, sw - ex, sh, a << 24);
                g.fill(0, ey, sw, ey2, a << 24);
                g.fill(0, sh - ey2, sw, sh - ey, a << 24);
            }
        }
        if (c.atmWarmth != 0) {
            int a = (int) (Math.abs(c.atmWarmth) / 60f * 55);
            g.fill(0, 0, sw, sh, Ui.alpha(c.atmWarmth > 0 ? 0xFF9A3C : 0x3C7BFF, a));
        }
    }

    private static void horizon(DrawContext g, MinecraftClient mc, int sw, int sh) {
        Config c = Config.I;
        if (mc.player == null) return;
        Projection.begin(mc, sw, sh);
        float yh = Projection.horizonY();
        int col = HORIZON_COLORS[Math.max(0, Math.min(HORIZON_COLORS.length - 1, c.horizonColor))];
        int a = (int) (c.horizonGlow / 100f * 150);
        int up = (int) (sh * 0.28f), down = (int) (sh * 0.10f);
        int y0 = Math.round(yh) - up, y1 = Math.round(yh), y2 = Math.round(yh) + down;
        if (a > 0 && y2 > 0 && y0 < sh) {
            g.fillGradient(0, Math.max(0, y0), sw, Math.min(sh, y1), Ui.alpha(col, 0), Ui.alpha(col, a));
            g.fillGradient(0, Math.max(0, y1), sw, Math.min(sh, y2), Ui.alpha(col, a), Ui.alpha(col, 0));
        }
        if (c.horizonStars) {
            long t = System.currentTimeMillis();
            int count = Math.min(STARS.length, c.horizonStarCount);
            for (int i = 0; i < count; i++) {
                double yawR = Math.toRadians(STARS[i][0]), el = Math.toRadians(STARS[i][1]);
                double dx = -Math.sin(yawR) * Math.cos(el), dy = Math.sin(el), dz = Math.cos(yawR) * Math.cos(el);
                if (!Projection.project(Projection.cx + dx * 200, Projection.cy + dy * 200, Projection.cz + dz * 200, OUT)) continue;
                if (OUT[1] > yh - 2) continue;                       // only above the horizon
                int tw = (int) (110 + 120 * (0.5 + 0.5 * Math.sin(t / 420.0 + i * 1.3)));
                int s = (i % 7 == 0) ? 2 : 1;
                g.fill(Math.round(OUT[0]), Math.round(OUT[1]), Math.round(OUT[0]) + s, Math.round(OUT[1]) + s, (tw << 24) | 0xFFFFFF);
            }
        }
    }

    private static void motionLines(DrawContext g, MinecraftClient mc, int sw, int sh) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null) return;
        double sp = Math.sqrt(Math.pow(p.getX() - p.lastX, 2) + Math.pow(p.getY() - p.lastY, 2) + Math.pow(p.getZ() - p.lastZ, 2)) * 20.0;
        float target = (float) Math.max(0, Math.min(1, (sp - c.motionThreshold) / (c.motionThreshold * 1.6))) * (c.motionIntensity / 100f);
        float k = Anim.to("motion", target, 7f, 0f);
        if (k < 0.02f) return;
        Random rr = new Random((System.nanoTime() / 45_000_000L) * 31L);
        float cx = sw / 2f, cy = sh / 2f, base = Math.min(sw, sh) * 0.30f;
        var m = g.getMatrices();
        for (int i = 0; i < 36; i++) {
            float ang = (float) (rr.nextDouble() * Math.PI * 2);
            float r0 = base + rr.nextFloat() * base * 0.9f;
            float len = (0.10f + rr.nextFloat() * 0.35f) * Math.min(sw, sh) * (0.5f + k);
            int a = (int) (150 * k * (0.4f + rr.nextFloat() * 0.6f));
            m.pushMatrix();
            m.translate(cx, cy);
            m.rotate(ang);
            g.fill(Math.round(r0), 0, Math.round(r0 + len), 1, (a << 24) | 0xFFFFFF);
            m.popMatrix();
        }
    }
}
