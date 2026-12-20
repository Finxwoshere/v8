package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** The "someone paid you" scene: an animated banner with counting amount, typed name, particles, rays and sounds. */
public final class DonationScene {
    public static final double[] MIN = {10_000, 100_000, 500_000, 1_000_000, 10_000_000, 100_000_000};
    public static final String[] MIN_NAMES = {"$10K", "$100K", "$500K", "$1M", "$10M", "$100M"};
    public static final int[] TIER_COLORS = {0xFF9CA3AF, 0xFF4ADE80, 0xFF4D9DFF, 0xFFA66BFF, 0xFFFFC83D};
    public static final String[] TIER_NAMES = {"PAYMENT RECEIVED", "DONATION", "BIG DONATION", "HUGE DONATION", "LEGENDARY DONATION"};
    private static final float[] TIER_SCALE = {0.9f, 1.0f, 1.1f, 1.25f, 1.4f};

    private static final class P {
        float x, y, vx, vy, size, life, max, rot, vr;
        int color;
        boolean coin;
    }

    private static final class Ev {
        String name, label;
        double amount;
        int tier;
        long start, durMs;
        float lastT;
        boolean burst;
        final List<P> parts = new ArrayList<>();
    }

    private static final Deque<Ev> QUEUE = new ArrayDeque<>();
    private static final List<String> HISTORY = new ArrayList<>();
    private static final Random R = new Random();
    private static Ev cur;
    private static long lastNs = System.nanoTime();

    private DonationScene() {}

    public static int tierOf(double amount) {
        if (amount >= 100_000_000) return 4;
        if (amount >= 10_000_000) return 3;
        if (amount >= 1_000_000) return 2;
        if (amount >= 100_000) return 1;
        return 0;
    }

    public static void onPayment(String name, double amount) {
        if (!Config.I.donationEnabled) return;
        if (amount < MIN[Config.I.donationMin]) return;
        push(name, amount, null);
    }

    public static void push(String name, double amount, String label) {
        Ev e = new Ev();
        e.name = name;
        e.amount = amount;
        e.label = label;
        e.tier = tierOf(amount);
        long base = Config.I.donationSeconds * 1000L + (e.tier >= 3 ? 2000 : 0) + (e.tier >= 4 ? 2000 : 0);
        e.durMs = QUEUE.size() >= 2 ? (long) (base * 0.6) : base;
        QUEUE.add(e);
        HISTORY.add(0, name + "  " + Ui.money(amount));
        while (HISTORY.size() > 5) HISTORY.remove(HISTORY.size() - 1);
    }

    public static String lastDonation() { return HISTORY.isEmpty() ? "none yet" : HISTORY.get(0); }

    private static int col(int argb, float a) { return Ui.alpha(argb, (int) (255 * Math.max(0f, Math.min(1f, a)))); }

    public static void render(DrawContext g, MinecraftClient mc, int sw, int sh) {
        long now = System.nanoTime();
        float dt = (float) Math.min(0.1, (now - lastNs) / 1e9);
        lastNs = now;

        if (cur == null) {
            cur = QUEUE.poll();
            if (cur == null) return;
            cur.start = now;
            Sfx.payment(cur.tier);
        }
        Ev e = cur;
        float t = (now - e.start) / 1e6f;                       // ms since start
        if (t > e.durMs) { cur = null; return; }

        int tier = e.tier;
        int tc = TIER_COLORS[tier];
        float intro = Anim.back(t / 650f);
        float introE = Anim.ease(t / 650f);
        float outro = Math.max(0f, Math.min(1f, (e.durMs - t) / 450f));
        float alphaAll = Math.min(introE, outro);
        float pulse = 0.5f + 0.5f * (float) Math.sin(t / 180f);

        // ---- screen shake (tier 3+) ----
        var m = g.getMatrices();
        m.pushMatrix();
        if (Config.I.donationShake && tier >= 3 && t < 700) {
            float k = 1f - t / 700f;
            m.translate((R.nextFloat() - 0.5f) * 6f * k, (R.nextFloat() - 0.5f) * 6f * k);
        }

        // ---- flash ----
        if (Config.I.donationFlash && t < 380) {
            float a = (1f - t / 380f) * (tier >= 3 ? 0.55f : 0.32f);
            g.fill(0, 0, sw, sh, col(0xFFFFFFFF, a * 0.9f));
        }

        // ---- edge glow (tier 2+) ----
        if (tier >= 2) {
            float ga = alphaAll * (0.20f + 0.10f * pulse);
            int h = (int) (sh * 0.22f);
            g.fillGradient(0, 0, sw, h, col(tc, ga), col(tc, 0f));
            g.fillGradient(0, sh - h, sw, sh, col(tc, 0f), col(tc, ga));
            int w = (int) (sw * 0.10f);
            for (int i = 0; i < 10; i++) {
                float f = (1f - i / 10f) * ga * 0.8f;
                g.fill(i * w / 10, 0, (i + 1) * w / 10, sh, col(tc, f));
                g.fill(sw - (i + 1) * w / 10, 0, sw - i * w / 10, sh, col(tc, f));
            }
        }

        float scale = Config.I.donationScale * TIER_SCALE[tier];
        final int BW = 250, BH = 74;
        float cx = sw / 2f;
        float topY = 14f;
        float bannerY = -BH * scale + (topY + BH * scale) * intro - (1f - outro) * (BH * scale + topY);
        float cy = bannerY + BH * scale / 2f;

        // ---- rotating light rays (tier 3+) ----
        if (tier >= 3) {
            int rays = tier >= 4 ? 18 : 12;
            float len = Math.max(sw, sh) * 0.6f * introE;
            for (int i = 0; i < rays; i++) {
                m.pushMatrix();
                m.translate(cx, cy);
                m.rotate((float) (t / 2200f + i * Math.PI * 2 / rays));
                int c = tier >= 4 ? (Hud.chroma(i) & 0xFFFFFF) : (tc & 0xFFFFFF);
                g.fill(24, -2, (int) len, 2, col(0xFF000000 | c, 0.16f * alphaAll));
                g.fill(24, -1, (int) (len * 0.7f), 1, col(0xFF000000 | c, 0.22f * alphaAll));
                m.popMatrix();
            }
        }

        // ---- particles ----
        updateParticles(e, t, dt, sw, sh, cx, cy);
        for (P p : e.parts) {
            float f = Math.max(0f, p.life / p.max);
            int s = Math.max(1, Math.round(p.size));
            int px = Math.round(p.x), py = Math.round(p.y);
            if (p.coin) {
                int w = Math.max(1, Math.round(s * Math.abs((float) Math.cos(p.rot))));
                g.fill(px, py, px + w, py + s, col(0xFFFFC83D, f));
                g.fill(px, py, px + Math.max(1, w / 2), py + Math.max(1, s / 2), col(0xFFFFF1A8, f));
            } else {
                int w = Math.max(1, Math.round(s * Math.abs((float) Math.cos(p.rot))));
                g.fill(px, py, px + w, py + s, col(p.color, f));
            }
        }

        // ---- banner ----
        m.pushMatrix();
        m.translate(cx, bannerY);
        m.scale(scale, scale);

        int bx = -BW / 2;
        int border = tier >= 4 ? Hud.chroma((int) (t / 90f)) : tc;
        Ui.rrect(g, bx - 3, -3, BW + 6, BH + 6, 14, col(border, 0.55f * alphaAll));
        Ui.rrect(g, bx - 1, -1, BW + 2, BH + 2, 12, col(border, 0.9f * alphaAll));
        Ui.glass(g, bx, 0, BW, BH, 11, 0xE6);
        Ui.rrect(g, bx + 1, 1, BW - 2, 3, 2, col(tc, 0.9f * alphaAll));

        // avatar
        int ax = bx + 14, ay = 17, as = 40;
        float ring = (t % 1200f) / 1200f;
        Ui.rrect(g, ax - (int) (ring * 10), ay - (int) (ring * 10), as + (int) (ring * 20), as + (int) (ring * 20), 12,
                col(tc, (1f - ring) * 0.35f * alphaAll));
        Ui.rrect(g, ax, ay, as, as, 10, col(tc, 0.85f * alphaAll));
        String initial = e.name.isEmpty() ? "?" : e.name.substring(0, 1).toUpperCase(Locale.ROOT);
        var tr = mc.textRenderer;
        m.pushMatrix();
        m.translate(ax + as / 2f, ay + as / 2f);
        m.scale(2f, 2f);
        Ui.shadowCentered(g, initial, 0, -4, 0xFFFFFFFF);
        m.popMatrix();

        // label
        String label = e.label != null ? e.label : (tier >= 4 ? "\u2605 " + TIER_NAMES[tier] + " \u2605" : TIER_NAMES[tier]);
        int lc = tier >= 4 ? Hud.chroma((int) (t / 120f)) : tc;
        Ui.shadowBold(g, label, ax + as + 12, 9, lc);

        // counting amount (big)
        float count = Anim.ease(t / 1500f);
        String amt = Ui.money(e.amount * count);
        float amtScale = 2.2f + 0.08f * pulse * (tier >= 2 ? 1f : 0f);
        int amtX = ax + as + 12;
        m.pushMatrix();
        m.translate(amtX, 21);
        m.scale(amtScale, amtScale);
        Ui.shadowBold(g, amt, 1, 1, col(tc, 0.35f * alphaAll));
        Ui.shadowBold(g, amt, 0, 0, col(0xFFFFFFFF, alphaAll));
        m.popMatrix();

        // typewriter name
        int chars = (int) Math.max(0, Math.min(e.name.length(), (t - 500f) / 55f));
        String shown = e.name.substring(0, chars) + ((t / 300) % 2 == 0 && chars < e.name.length() ? "_" : "");
        Ui.shadow(g, "from", ax + as + 12, 55, 0xFF8A93A3);
        Ui.shadowBold(g, shown, ax + as + 12 + Ui.width("from ") + 2, 55, col(tc, alphaAll));

        // timer bar
        float frac = Math.max(0f, 1f - t / e.durMs);
        Ui.rrect(g, bx + 10, BH - 7, BW - 20, 3, 1, col(0xFFFFFFFF, 0.12f * alphaAll));
        Ui.rrect(g, bx + 10, BH - 7, Math.max(2, (int) ((BW - 20) * frac)), 3, 1, col(tc, alphaAll));

        // sparkles
        for (int i = 0; i < 7; i++) {
            float ph = i * 1.7f;
            float a = Math.abs((float) Math.sin(t / 260f + ph)) * alphaAll;
            int sx = bx + (int) ((BW + 20) * ((i * 0.137f + 0.07f) % 1f)) - 10;
            int sy = (i % 2 == 0 ? -6 : BH + 2) + (int) (Math.sin(t / 400f + ph) * 3);
            int c = col(0xFFFFFFFF, a);
            g.fill(sx - 3, sy, sx + 4, sy + 1, c);
            g.fill(sx, sy - 3, sx + 1, sy + 4, c);
        }
        m.popMatrix();
        m.popMatrix();
    }

    private static void updateParticles(Ev e, float t, float dt, int sw, int sh, float cx, float cy) {
        float density = Config.I.donationParticles / 100f;
        int tier = e.tier;

        if (density > 0 && !e.burst && t > 250 && tier >= 1) {
            e.burst = true;
            int n = (int) ((new int[]{0, 30, 80, 160, 300}[tier]) * density);
            for (int i = 0; i < n; i++) {
                P p = new P();
                double a = R.nextDouble() * Math.PI * 2;
                float sp = 90 + R.nextFloat() * (120 + tier * 60);
                p.x = cx;
                p.y = cy;
                p.vx = (float) Math.cos(a) * sp;
                p.vy = (float) Math.sin(a) * sp - 120;
                p.size = 2 + R.nextFloat() * 3;
                p.max = p.life = 1.8f + R.nextFloat() * 1.6f;
                p.coin = R.nextFloat() < 0.45f;
                p.color = confetti(tier);
                p.rot = R.nextFloat() * 6f;
                p.vr = 6 + R.nextFloat() * 10;
                e.parts.add(p);
            }
        }
        if (density > 0 && tier >= 1 && t < e.durMs * 0.7f) {
            int rate = (int) ((tier * 22) * density * dt + R.nextFloat());
            for (int i = 0; i < rate; i++) {
                P p = new P();
                p.x = R.nextFloat() * sw;
                p.y = -6;
                p.vx = (R.nextFloat() - 0.5f) * 40;
                p.vy = 70 + R.nextFloat() * 80;
                p.size = 2 + R.nextFloat() * 3;
                p.max = p.life = 3.5f + R.nextFloat() * 2f;
                p.coin = R.nextFloat() < 0.5f;
                p.color = confetti(tier);
                p.rot = R.nextFloat() * 6f;
                p.vr = 5 + R.nextFloat() * 9;
                e.parts.add(p);
            }
        }
        for (int i = 0; i < e.parts.size(); i++) {
            P p = e.parts.get(i);
            p.vy += 260f * dt;
            p.vx *= (1f - 0.35f * dt);
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.rot += p.vr * dt;
            p.life -= dt;
            if (p.life <= 0 || p.y > sh + 10) e.parts.remove(i--);
        }
        if (e.parts.size() > 700) e.parts.subList(0, e.parts.size() - 700).clear();
    }

    private static int confetti(int tier) {
        int[] pal = {0xFFFF5C7A, 0xFFFFC83D, 0xFF4ADE80, 0xFF4D9DFF, 0xFFA66BFF, 0xFFFFFFFF};
        if (tier >= 4) return Hud.chroma(R.nextInt(50)) | 0xFF000000;
        return pal[R.nextInt(pal.length)];
    }

    public static String formatPreview(double amount) { return String.format(Locale.ROOT, "%s", Ui.money(amount)); }
}
