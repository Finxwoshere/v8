package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.util.Locale;

/** Drawing helpers, fonts, themes and the (animated / dynamic) accent color shared by the menu and the HUD. */
public final class Ui {
    public static final int[] ACCENTS = {0xFF4D9DFF, 0xFF1DB954, 0xFFA66BFF, 0xFFFF5C7A, 0xFFFFA733, 0xFF2EE6D6};
    public static final String[] ACCENT_NAMES = {"Blue", "Green", "Purple", "Rose", "Orange", "Cyan"};

    // ---- themes (all dark so white text stays readable) ----
    public static final String[] THEME_NAMES = {"Vanta Dark", "Midnight", "Graphite", "Forest", "Crimson"};
    private static final int[] T_WIN = {0x0E1015, 0x0A1124, 0x16171B, 0x0B1712, 0x1A0B0E};
    private static final int[] T_CARD = {0x101319, 0x0D1530, 0x1C1D23, 0x0F1E17, 0x211014};
    private static final int[] T_MUTED = {0xFF8A93A3, 0xFF8EA0C8, 0xFF9C9CA6, 0xFF8FB39F, 0xFFC79DA2};

    public static int TEXT = 0xFFFFFFFF;
    public static int MUTED = 0xFF8A93A3;
    public static int GOOD = 0xFF4ADE80;
    public static int BAD = 0xFFF87171;
    public static int BG_RGB = 0x0E1015;
    public static int CARD_RGB = 0x101319;

    private static Style regular, semibold;
    private static int accentNow = 0xFF4D9DFF;
    private static int biomeTarget = 0xFF4D9DFF, biomeCur = 0xFF4D9DFF;
    private static float healthFrac = 1f;
    private static long lastAccentNs = System.nanoTime();

    private Ui() {}

    public static void applyTheme() {
        int t = Math.max(0, Math.min(THEME_NAMES.length - 1, Config.I.theme));
        BG_RGB = T_WIN[t];
        CARD_RGB = T_CARD[t];
        MUTED = T_MUTED[t];
    }

    public static int cardBase() { return 0xD0000000 | CARD_RGB; }
    public static int fieldBase() { return 0xE6000000 | (CARD_RGB & 0x7F7F7F) >> 1; }

    // ------------------------------------------------------------ accent
    public static int accent() { return accentNow; }

    public static int presetAccent() {
        Config c = Config.I;
        return c.accentCustom ? (0xFF000000 | (c.accentR & 255) << 16 | (c.accentG & 255) << 8 | (c.accentB & 255))
                : ACCENTS[Math.floorMod(c.accent, ACCENTS.length)];
    }

    /** Recompute the accent for this frame (custom / animated / biome / health). Cheap; safe to call often. */
    public static void tickAccent(MinecraftClient mc) {
        long n = System.nanoTime();
        if (n - lastAccentNs < 2_000_000L) return;
        float dt = (float) Math.min(0.1, (n - lastAccentNs) / 1e9);
        lastAccentNs = n;
        Config c = Config.I;
        int base = presetAccent();

        if (c.biomeTheme && mc.player != null && mc.world != null) {
            biomeCur = lerp(biomeCur, biomeTarget, 1f - (float) Math.exp(-dt * 2.5f));
            base = lerp(base, biomeCur, 0.9f);
        }
        if (c.dynamicAccent && mc.player != null) {
            float f = Math.max(0f, Math.min(1f, mc.player.getHealth() / Math.max(1f, mc.player.getMaxHealth())));
            healthFrac += (f - healthFrac) * (1f - (float) Math.exp(-dt * 5f));
            int hc = healthFrac > 0.5f ? lerp(0xFFFFD23F, 0xFF3DDC84, (healthFrac - 0.5f) * 2f)
                    : lerp(0xFFFF3B3B, 0xFFFFD23F, healthFrac * 2f);
            base = lerp(base, hc, 0.92f);
        }
        double time = n / 1e9;
        if (c.accentAnim == 1) {
            float k = 0.78f + 0.22f * (float) Math.sin(time * 2.2);
            base = 0xFF000000 | ((int) (((base >> 16) & 255) * k) << 16) | ((int) (((base >> 8) & 255) * k) << 8) | (int) ((base & 255) * k);
        } else if (c.accentAnim == 2) {
            base = Color.HSBtoRGB((float) ((time / 7.0) % 1.0), 0.62f, 1f) | 0xFF000000;
        }
        accentNow = base | 0xFF000000;
    }

    /** Called about once a second: finds the biome you are standing in. */
    public static void updateBiome(MinecraftClient mc) {
        if (!Config.I.biomeTheme || mc.player == null || mc.world == null) return;
        try {
            var entry = mc.world.getBiome(mc.player.getBlockPos());
            var key = entry.getKey();
            if (key.isPresent()) biomeTarget = biomeColor(key.get().getValue().getPath());
        } catch (Exception ignored) { }
    }

    private static int biomeColor(String p) {
        if (p.contains("desert") || p.contains("badlands") || p.contains("savanna")) return 0xFFFFA733;
        if (p.contains("ocean") || p.contains("river") || p.contains("beach")) return 0xFF3FA9F5;
        if (p.contains("jungle") || p.contains("bamboo")) return 0xFF39D353;
        if (p.contains("swamp") || p.contains("mangrove")) return 0xFF2EC4B6;
        if (p.contains("cherry")) return 0xFFFF8FC8;
        if (p.contains("snow") || p.contains("frozen") || p.contains("ice") || p.contains("peaks")) return 0xFF9BE7FF;
        if (p.contains("forest") || p.contains("taiga") || p.contains("plains") || p.contains("meadow") || p.contains("grove")) return 0xFF6BD968;
        if (p.contains("warped") || p.contains("soul")) return 0xFF22D3C5;
        if (p.contains("nether") || p.contains("basalt") || p.contains("crimson")) return 0xFFFF5733;
        if (p.contains("end")) return 0xFFB27CFF;
        if (p.contains("deep_dark")) return 0xFF6C5CE7;
        if (p.contains("mushroom")) return 0xFFC77DFF;
        if (p.contains("lush") || p.contains("dripstone")) return 0xFF7BDFA0;
        return 0xFF4D9DFF;
    }

    // ------------------------------------------------------------ colors
    public static int alpha(int argb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (argb & 0xFFFFFF);
    }

    public static int mulAlpha(int argb, float k) {
        int a = (int) (((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, k)));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int out = 0;
        for (int sh = 24; sh >= 0; sh -= 8) {
            int ca = (a >>> sh) & 0xFF, cb = (b >>> sh) & 0xFF;
            out |= ((int) (ca + (cb - ca) * t) & 0xFF) << sh;
        }
        return out;
    }

    // ------------------------------------------------------------ fonts / text
    private static Style style(boolean bold) {
        if (Config.I.uiFont != 0) return bold ? Style.EMPTY.withBold(true) : Style.EMPTY;
        if (regular == null) {
            regular = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("neoclient", "ui")));
            semibold = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("neoclient", "ui_bold")));
        }
        return bold ? semibold : regular;
    }

    public static MutableText t(String s) { return Text.literal(s).setStyle(style(false)); }
    public static MutableText tb(String s) { return Text.literal(s).setStyle(style(true)); }

    private static net.minecraft.client.font.TextRenderer tr() { return MinecraftClient.getInstance().textRenderer; }

    public static int width(String s) { return tr().getWidth(t(s)); }
    public static int widthBold(String s) { return tr().getWidth(tb(s)); }

    public static String trim(String s, int w) {
        if (s == null || w <= 0) return "";
        if (width(s) <= w) return s;
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (width(s.substring(0, mid)) <= w) lo = mid; else hi = mid - 1;
        }
        return s.substring(0, lo);
    }

    public static void text(DrawContext g, String s, int x, int y, int color) {
        g.drawText(tr(), t(s), x, y, color, false);
    }

    public static void bold(DrawContext g, String s, int x, int y, int color) {
        g.drawText(tr(), tb(s), x, y, color, false);
    }

    public static void shadow(DrawContext g, String s, int x, int y, int color) {
        g.drawTextWithShadow(tr(), t(s), x, y, color);
    }

    public static void shadowBold(DrawContext g, String s, int x, int y, int color) {
        g.drawTextWithShadow(tr(), tb(s), x, y, color);
    }

    public static void shadowCentered(DrawContext g, String s, int cx, int y, int color) {
        g.drawTextWithShadow(tr(), t(s), cx - width(s) / 2, y, color);
    }

    public static void centered(DrawContext g, String s, int cx, int y, int color) {
        text(g, s, cx - width(s) / 2, y, color);
    }

    // ------------------------------------------------------------ shapes
    public static void rrect(DrawContext g, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        g.fill(x, y + r, x + w, y + h - r, color);
    }

    /** Frosted-glass panel: translucent body over the blurred background, light border and a top sheen. */
    public static void glass(DrawContext g, int x, int y, int w, int h, int r, int alpha) {
        rrect(g, x - 1, y - 1, w + 2, h + 2, r + 1, 0x3CFFFFFF);
        rrect(g, x, y, w, h, r, (Math.max(0, Math.min(255, alpha)) << 24) | BG_RGB);
        int hh = Math.min(26, h / 3);
        for (int i = 0; i < hh; i++) {
            int a = (int) (0x24 * (1.0 - (double) i / hh));
            g.fill(x + r, y + 1 + i, x + w - r, y + 2 + i, (a << 24) | 0xFFFFFF);
        }
    }

    /** Flowing, translucent animated bands inside a panel. */
    public static void liquid(DrawContext g, int x, int y, int w, int h, int r) {
        float t = (System.nanoTime() / 1e9f) * Config.I.liquidSpeed;
        int ac = accent() & 0xFFFFFF;
        int inset = Math.min(r, 3);
        for (int i = 1; i < h - 1; i++) {
            float a = 0.5f + 0.5f * (float) Math.sin(t * 1.7 + i * 0.28 + x * 0.013);
            float b = 0.5f + 0.5f * (float) Math.sin(t * 1.1 - i * 0.17 + 1.7);
            int off = (int) ((0.5f + 0.5f * Math.sin(t * 0.9 + i * 0.21)) * w * 0.45f);
            int sx = x + inset + off / 2, ex = Math.min(x + w - inset, sx + w / 2 + (int) (a * w * 0.3f));
            g.fill(sx, y + i, ex, y + i + 1, (((int) (28 * a)) << 24) | ac);
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, (((int) (14 * b)) << 24) | 0xFFFFFF);
        }
    }

    /** Faceted crystal outline with chamfered corners and a moving shine. */
    public static void crystalBorder(DrawContext g, int x, int y, int w, int h) {
        int c1 = alpha(accent(), 0xE6), c2 = 0xC8FFFFFF;
        g.fill(x + 4, y, x + w - 4, y + 1, c1);
        g.fill(x + 4, y + h - 1, x + w - 4, y + h, c1);
        g.fill(x, y + 4, x + 1, y + h - 4, c1);
        g.fill(x + w - 1, y + 4, x + w, y + h - 4, c1);
        for (int i = 0; i < 4; i++) {
            g.fill(x + 3 - i, y + i, x + 4 - i, y + i + 1, i == 1 || i == 2 ? c2 : c1);
            g.fill(x + w - 4 + i, y + i, x + w - 3 + i, y + i + 1, i == 1 || i == 2 ? c2 : c1);
            g.fill(x + 3 - i, y + h - 1 - i, x + 4 - i, y + h - i, i == 1 || i == 2 ? c2 : c1);
            g.fill(x + w - 4 + i, y + h - 1 - i, x + w - 3 + i, y + h - i, i == 1 || i == 2 ? c2 : c1);
        }
        int span = Math.max(1, w - 24);
        int sx = x + 6 + (int) ((System.nanoTime() / 1_000_000L / 18) % span);
        g.fill(sx, y, Math.min(x + w - 6, sx + 14), y + 1, 0xFFFFFFFF);
    }

    /** Background for HUD panels: glass or flat dark, plus optional liquid / crystal styling. */
    public static void hudPanel(DrawContext g, int x, int y, int w, int h, int r, int alpha) {
        if (Config.I.glassEnabled && Config.I.glassHud) glass(g, x, y, w, h, r, alpha);
        else rrect(g, x, y, w, h, r, (Math.max(0, Math.min(255, alpha)) << 24));
        if (Config.I.liquidPanels) liquid(g, x, y, w, h, r);
        if (Config.I.crystalHud) crystalBorder(g, x, y, w, h);
    }

    /** Main window background: frosted glass, or a flat dark card when Glass UI is switched off. */
    public static void windowBg(DrawContext g, int x, int y, int w, int h, int r) {
        if (Config.I.glassEnabled) glass(g, x, y, w, h, r, Config.I.glassOpacity);
        else {
            rrect(g, x - 1, y - 1, w + 2, h + 2, r + 1, 0x40FFFFFF);
            rrect(g, x, y, w, h, r, 0xF2000000 | CARD_RGB);
        }
        if (Config.I.liquidPanels) liquid(g, x, y, w, h, r);
    }

    public static void button(DrawContext g, int x, int y, int w, int h, String label, boolean hover, boolean primary) {
        rrect(g, x - 1, y - 1, w + 2, h + 2, 7, primary ? alpha(accent(), 0x70) : 0x34FFFFFF);
        rrect(g, x, y, w, h, 6, cardBase());
        rrect(g, x, y, w, h, 6, primary ? alpha(accent(), hover ? 0xF0 : 0xC0) : (hover ? 0x40FFFFFF : 0x20FFFFFF));
        centered(g, label, x + w / 2, y + (h - 8) / 2, TEXT);
    }

    public static void field(DrawContext g, int x, int y, int w, int h, boolean focused) {
        rrect(g, x - 1, y - 1, w + 2, h + 2, 7, focused ? alpha(accent(), 0xC0) : 0x34FFFFFF);
        rrect(g, x, y, w, h, 6, fieldBase());
    }

    public static void pill(DrawContext g, int x, int y, int w, int h, boolean on) {
        rrect(g, x, y, w, h, h / 2, on ? accent() : 0xFF2A2F3A);
        int k = h - 4;
        rrect(g, on ? x + w - k - 2 : x + 2, y + 2, k, k, k / 2, 0xFFFFFFFF);
    }

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static String money(double v) {
        if (Double.isNaN(v)) return "--";
        double a = Math.abs(v);
        String sfx = "";
        double d = a;
        if (a >= 1e12) { d = a / 1e12; sfx = "T"; }
        else if (a >= 1e9) { d = a / 1e9; sfx = "B"; }
        else if (a >= 1e6) { d = a / 1e6; sfx = "M"; }
        else if (a >= 1e3) { d = a / 1e3; sfx = "K"; }
        String num = sfx.isEmpty() ? String.format(Locale.ROOT, "%.0f", d) : String.format(Locale.ROOT, "%.2f", d);
        if (num.contains(".")) num = num.replaceAll("0+$", "").replaceAll("\\.$", "");
        return (v < 0 ? "-" : "") + "$" + num + sfx;
    }

    public static String signedMoney(double v) {
        if (Double.isNaN(v)) return "--";
        return (v >= 0 ? "+" : "") + money(v);
    }
}
