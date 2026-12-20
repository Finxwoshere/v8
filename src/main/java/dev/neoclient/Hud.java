package dev.neoclient;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Modular HUD: every element has a position/scale/visibility stored in the config and edited in the HUD editor. */
public final class Hud {
    public static final int[] TINTS = {0, 0xFF8800, 0x00AAFF, 0xFF2D95, 0x00FF66, 0x9933FF, 0xFFC83D, 0x9BE7FF, 0xC1121F};
    public static final String[] TINT_NAMES = {"Off", "Warm", "Cool", "Rose", "Mint", "Violet", "Gold", "Ice", "Blood"};

    public abstract static class Element {
        public final String id, title;
        protected Element(String id, String title) { this.id = id; this.title = title; }
        public abstract int w(MinecraftClient mc);
        public abstract int h(MinecraftClient mc);
        public abstract void draw(DrawContext g, MinecraftClient mc, boolean editing);
    }

    public static final List<Element> ELEMENTS = new ArrayList<>();
    /** Last drawn screen bounds per element id: {x, y, w, h}. */
    public static final Map<String, float[]> BOUNDS = new HashMap<>();
    private static int lastTint = 1;

    // Spotify card hit regions (screen coordinates) for the mouse controls used while chat is open
    static boolean spotShown;
    static float cvX, cvY, cvS, barX1, barX2, barY;
    static final float[] btnX = new float[3];
    static float btnY, btnS;

    private Hud() {}

    public static void init() {
        ELEMENTS.add(new Info());
        ELEMENTS.add(new Keys());
        ELEMENTS.add(new Clock());
        ELEMENTS.add(new WpList());
        ELEMENTS.add(new Spotify());
        ELEMENTS.add(new Lyrics());
        ELEMENTS.add(new Donut());
        ELEMENTS.add(new AuctionEl());
        ELEMENTS.add(new HudMore.Target());
        ELEMENTS.add(new HudMore.Pulse());
        ELEMENTS.add(new HudMore.FeedEl());
        HudRenderCallback.EVENT.register(Hud::render);
    }

    private static void render(DrawContext g, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Anim.frame();
        Sfx.pump();
        Ui.tickAccent(mc);
        if (mc.player == null || mc.options.hudHidden) return;
        if (mc.currentScreen instanceof HudEditorScreen) return;
        drawAll(g, mc, false);
    }

    public static void drawAll(DrawContext g, MinecraftClient mc, boolean editing) {
        Config c = Config.I;
        int sw = g.getScaledWindowWidth(), sh = g.getScaledWindowHeight();
        spotShown = false;

        if (!editing) {
            if (c.tint > 0) lastTint = c.tint;
            float tk = Anim.to("tint", c.tint > 0 ? 1f : 0f, 8f, 0f);
            if (tk > 0.01f) {
                int a = (int) (0x5A * (c.tintIntensity / 100f) * tk);
                g.fill(0, 0, sw, sh, (a << 24) | TINTS[Math.max(0, Math.min(TINTS.length - 1, lastTint))]);
            }
            safe(() -> Fx.renderOverlays(g, mc, sw, sh));
            safe(() -> Fx.render(g, mc, sw, sh));
            safe(() -> WaypointMarkers.render(g, mc, sw, sh));
            safe(() -> GunFx.render(g, mc, sw, sh));

            float ck = Anim.to("cine", c.cinematic ? 1f : 0f, 6f, 0f);
            int bar = (int) (sh * (c.cinemaSize / 100f) * ck);
            if (bar > 0) {
                g.fill(0, 0, sw, bar, 0xFF000000);
                g.fill(0, sh - bar, sw, sh, 0xFF000000);
            }
            if (CameraControl.mode() != CameraControl.Mode.NONE) {
                String label = CameraControl.mode() == CameraControl.Mode.FREECAM
                        ? String.format(Locale.ROOT, "FREECAM  speed %.2f", c.freecamSpeed)
                        : String.format(Locale.ROOT, "FREELOOK  dist %.1f", CameraControl.lookDistance());
                Ui.shadowCentered(g, label, sw / 2, bar + 4, 0xFFFFFFFF);
            }
        }

        for (Element e : ELEMENTS) {
            Config.HudPos p = c.hud(e.id);
            if (!p.enabled && !editing) continue;
            int w = e.w(mc), h = e.h(mc);
            float s = p.scale;
            float x = Math.round(p.ax * Math.max(0, sw - w * s));   // whole-pixel positions keep text crisp
            float y = Math.round(p.ay * Math.max(0, sh - h * s));
            BOUNDS.put(e.id, new float[]{x, y, w * s, h * s});

            var m = g.getMatrices();
            m.pushMatrix();
            try {
                m.translate(x, y);
                m.scale(s, s);
                e.draw(g, mc, editing);
            } catch (Throwable t) {
                logOnce(e.id, t);
            } finally {
                m.popMatrix();           // always balanced: one broken element can never blank the whole screen
            }
        }

        if (!editing) safe(() -> DonationScene.render(g, mc, sw, sh));
    }

    private static final java.util.Set<String> LOGGED = new java.util.HashSet<>();

    private static void logOnce(String id, Throwable t) {
        if (LOGGED.add(id)) org.slf4j.LoggerFactory.getLogger("VantaClient").error("HUD part '" + id + "' failed", t);
    }

    private static void safe(Runnable r) {
        try { r.run(); } catch (Throwable t) { logOnce("fx" + r.getClass().getName(), t); }
    }

    // ------------------------------------------------------------ shared helpers
    static int chroma(int i) {
        float h = ((System.currentTimeMillis() % 4000) / 4000f) * Config.I.chromaSpeed + i * 0.08f;
        return Color.HSBtoRGB(h, 0.6f, 1f) | 0xFF000000;
    }

    static String mmss(long ms) {
        long s = Math.max(0, ms / 1000);
        if (s >= 3600) return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        return (s / 60) + ":" + String.format(Locale.ROOT, "%02d", s % 60);
    }

    /** Scrolls text that is wider than `w` (a rotating window of characters). */
    static String scroll(String s, int w) {
        if (!Config.I.spotMarquee || Ui.width(s) <= w) return Ui.trim(s, w);
        String pad = s + "   \u2022   ";
        int off = (int) ((System.currentTimeMillis() / 230L) % pad.length());
        String rot = (pad + pad).substring(off, off + pad.length());
        return Ui.trim(rot, w);
    }

    static String lineText(List<SpotifyClient.Line> ly, int idx) {
        if (idx < 0 || idx >= ly.size()) return "\u266A";
        String s = ly.get(idx).text();
        return s.isEmpty() ? "\u266A" : s;
    }

    // ---- tiny pixel icons for the Spotify controls (kind: 0 prev, 1 play, 2 pause, 3 next)
    static void icon(DrawContext g, int kind, int cx, int cy, int s, int col) {
        if (kind == 2) {
            g.fill(cx - s / 2, cy - s, cx - s / 2 + Math.max(2, s / 2), cy + s + 1, col);
            g.fill(cx + s / 2 - Math.max(2, s / 2) + 1, cy - s, cx + s / 2 + 1, cy + s + 1, col);
            return;
        }
        int w = s + 1;
        if (kind == 1) { tri(g, cx - w / 2 + 1, cy, w, s, col, true); return; }
        if (kind == 0) { g.fill(cx - s, cy - s, cx - s + 2, cy + s + 1, col); tri(g, cx - s + 2, cy, w, s, col, false); return; }
        tri(g, cx - s, cy, w, s, col, true);
        g.fill(cx + s - 1, cy - s, cx + s + 1, cy + s + 1, col);
    }

    private static void tri(DrawContext g, int x0, int cy, int w, int h, int col, boolean right) {
        for (int i = 0; i < w; i++) {
            int hh = (int) ((right ? (w - i) : (i + 1)) * (float) h / w);
            g.fill(x0 + i, cy - hh, x0 + i + 1, cy + hh + 1, col);
        }
    }

    /** What the mouse is over on the Spotify card: 0 none, 1 prev, 2 play/pause, 3 next, 4 progress bar. */
    static int spotifyHit(double mx, double my) {
        if (!spotShown) return 0;
        for (int i = 0; i < 3; i++) {
            if (mx >= btnX[i] && mx < btnX[i] + btnS && my >= btnY && my < btnY + btnS) return i == 0 ? 1 : i == 1 ? 2 : 3;
        }
        if (Config.I.spotSeek && barX2 > barX1 && mx >= barX1 - 2 && mx <= barX2 + 2 && my >= barY - 4 && my <= barY + 7) return 4;
        return 0;
    }

    // ------------------------------------------------------------ elements
    static final class Info extends Element {
        Info() { super("info", "Info HUD"); }

        private List<String> lines(MinecraftClient mc) {
            Config c = Config.I;
            List<String> l = new ArrayList<>();
            if (c.showFps) l.add("FPS " + mc.getCurrentFps());
            if (c.showCoords && mc.player != null) l.add(String.format(Locale.ROOT, "XYZ %.1f %.1f %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ()));
            if (c.showFacing && mc.player != null) l.add("Facing " + mc.player.getHorizontalFacing().asString());
            if (l.isEmpty()) l.add("Info HUD");
            return l;
        }

        public int w(MinecraftClient mc) {
            int w = 50;
            for (String s : lines(mc)) w = Math.max(w, Ui.width(s) + 10);
            return w;
        }

        public int h(MinecraftClient mc) { return lines(mc).size() * 11 + 6; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            List<String> l = lines(mc);
            if (Config.I.infoBg > 4) Ui.hudPanel(g, 0, 0, w(mc), h(mc), 3, Config.I.infoBg);
            for (int i = 0; i < l.size(); i++) {
                int col = Config.I.chroma ? chroma(i) : 0xFFFFFFFF;
                Ui.shadow(g, l.get(i), 5, 4 + i * 11, col);
            }
        }
    }

    static final class Keys extends Element {
        Keys() { super("keys", "Keystrokes"); }
        public int w(MinecraftClient mc) { return 70; }
        public int h(MinecraftClient mc) {
            int y = 48;
            if (Config.I.keysSpace) y += 16;
            if (Config.I.keysMouse) y += 22;
            return y;
        }

        private void key(DrawContext g, int x, int y, int w, int h, String label, boolean down) {
            float a = Config.I.keysSmooth ? Anim.to("key:" + label, down ? 1f : 0f, 24f, 0f) : (down ? 1f : 0f);
            Ui.rrect(g, x, y, w, h, 3, Ui.lerp(0x80000000, Ui.alpha(Ui.accent(), 0xD0), a));
            Ui.shadowCentered(g, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            var o = mc.options;
            key(g, 24, 0, 22, 22, "W", o.forwardKey.isPressed());
            key(g, 0, 24, 22, 22, "A", o.leftKey.isPressed());
            key(g, 24, 24, 22, 22, "S", o.backKey.isPressed());
            key(g, 48, 24, 22, 22, "D", o.rightKey.isPressed());
            int y = 48;
            if (Config.I.keysSpace) { key(g, 0, y, 70, 14, "SPACE", o.jumpKey.isPressed()); y += 16; }
            if (Config.I.keysMouse) {
                key(g, 0, y, 34, 22, "LMB", o.attackKey.isPressed());
                key(g, 36, y, 34, 22, "RMB", o.useKey.isPressed());
            }
        }
    }

    static final class Clock extends Element {
        Clock() { super("clock", "Clock & Session"); }

        private List<String> lines() {
            Config c = Config.I;
            List<String> l = new ArrayList<>();
            if (c.showClock) {
                String pat = c.clock24 ? (c.clockSeconds ? "HH:mm:ss" : "HH:mm") : (c.clockSeconds ? "hh:mm:ss a" : "hh:mm a");
                l.add(LocalTime.now().format(DateTimeFormatter.ofPattern(pat, Locale.ENGLISH)));
            }
            if (c.showSession) l.add("Session " + mmss(System.currentTimeMillis() - NeoClient.SESSION_START));
            if (l.isEmpty()) l.add("Clock");
            return l;
        }

        public int w(MinecraftClient mc) {
            int w = 50;
            for (String s : lines()) w = Math.max(w, Ui.width(s) + 10);
            return w;
        }

        public int h(MinecraftClient mc) { return lines().size() * 11 + 6; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            List<String> l = lines();
            Ui.hudPanel(g, 0, 0, w(mc), h(mc), 3, 0x90);
            for (int i = 0; i < l.size(); i++) Ui.shadow(g, l.get(i), 5, 4 + i * 11, 0xFFFFFFFF);
        }
    }

    static final class WpList extends Element {
        WpList() { super("wplist", "Waypoint List"); }

        private List<String[]> rows(MinecraftClient mc) {
            List<String[]> out = new ArrayList<>();
            if (mc.player == null) return out;
            int pd = Waypoints.currentDim(mc);
            List<Waypoints.Waypoint> near = new ArrayList<>();
            for (Waypoints.Waypoint w : Waypoints.LIST) if (w.visible && w.dim == pd) near.add(w);
            double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
            near.sort((a, b) -> Double.compare(Waypoints.sameDimDistance(a, px, py, pz, pd),
                    Waypoints.sameDimDistance(b, px, py, pz, pd)));
            for (int i = 0; i < Math.min(Config.I.wpListMax, near.size()); i++) {
                Waypoints.Waypoint w = near.get(i);
                double d = Waypoints.sameDimDistance(w, px, py, pz, pd);
                String s = String.format(Locale.ROOT, "%.0fm", d);
                if (pd == 0 && Config.I.wpNetherHint) s += String.format(Locale.ROOT, "  N %.0f", d / 8.0);
                out.add(new String[]{w.name, s, String.valueOf(w.color)});
            }
            return out;
        }

        public int w(MinecraftClient mc) { return 140; }
        public int h(MinecraftClient mc) { return Math.max(1, rows(mc).size()) * 12 + 6; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            List<String[]> r = rows(mc);
            Ui.hudPanel(g, 0, 0, w(mc), h(mc), 3, 0x90);
            if (r.isEmpty()) { Ui.shadow(g, "No waypoints", 5, 4, Ui.MUTED); return; }
            for (int i = 0; i < r.size(); i++) {
                int col = Integer.parseInt(r.get(i)[2]) | 0xFF000000;
                g.fill(5, 6 + i * 12, 9, 10 + i * 12, col);
                Ui.shadow(g, Ui.trim(r.get(i)[0], 50), 13, 4 + i * 12, 0xFFFFFFFF);
                String d = r.get(i)[1];
                Ui.shadow(g, d, w(mc) - 5 - Ui.width(d), 4 + i * 12, 0xFFB3B3B3);
            }
        }
    }

    static final class Spotify extends Element {
        static final int W = 236, PAD = 5, LH = 12;
        Spotify() { super("spotify", "Spotify"); }

        private int cover(boolean editing) {
            Config c = Config.I;
            if (!c.showCover) return 0;
            return (SpotifyClient.coverReady && SpotifyClient.hasTrack) || editing ? c.coverSize : 0;
        }

        private int rows() {
            Config c = Config.I;
            return (c.showTitle ? 1 : 0) + (c.showArtist ? 1 : 0) + (c.showAlbum ? 1 : 0) + (c.showProgress ? 1 : 0);
        }

        public int w(MinecraftClient mc) { return W; }

        public int h(MinecraftClient mc) {
            Config c = Config.I;
            int panelH = PAD * 2 + Math.max(cover(true), rows() * LH);
            int lyH = c.showLyrics ? 20 : 0;
            return panelH + (lyH > 0 ? 3 + lyH : 0);
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            Config c = Config.I;
            boolean has = SpotifyClient.hasTrack;
            if (!has && !editing) {
                if (c.refreshToken.isEmpty()) Ui.shadow(g, "Spotify: not connected (open the menu)", 0, 0, 0xFFB3B3B3);
                return;
            }
            String title = has ? SpotifyClient.title : "Song title";
            String artist = has ? SpotifyClient.artist : "Artist name";
            String album = has ? SpotifyClient.album : "Album";
            long el = has ? SpotifyClient.playbackMs() : 83_000, dur = has ? SpotifyClient.durationMs : 215_000;

            int cover = cover(editing);
            int textX0 = PAD + (cover > 0 ? cover + PAD : 0);
            int textW = W - textX0 - PAD;
            int rows = rows();
            int panelH = PAD * 2 + Math.max(cover, rows * LH);

            float[] b = BOUNDS.get("spotify");
            float sc = Config.I.hud("spotify").scale;
            double mx = ChatTools.mx, my = ChatTools.my;

            Ui.hudPanel(g, 0, 0, W, panelH, 4, c.bgOpacity);
            Ui.rrect(g, 0, 0, 3, panelH, 1, Ui.accent());

            boolean ctl = false;
            if (cover > 0) {
                if (has && SpotifyClient.coverReady) {
                    g.drawTexture(RenderPipelines.GUI_TEXTURED, SpotifyClient.COVER_ID,
                            PAD, PAD, 0f, 0f, cover, cover, 128, 128, 128, 128);
                } else {
                    Ui.rrect(g, PAD, PAD, cover, cover, 3, 0xFF2A2F3A);
                }
                if (b != null && has) {
                    spotShown = true;
                    cvX = b[0] + PAD * sc; cvY = b[1] + PAD * sc; cvS = cover * sc;
                    ctl = c.spotControls && ChatTools.active && mx >= cvX && mx < cvX + cvS && my >= cvY && my < cvY + cvS;
                    float hv = Anim.to("spotCtl", ctl ? 1f : 0f, 16f, 0f);
                    if (hv > 0.02f) {
                        Ui.rrect(g, PAD, PAD, cover, cover, 3, (int) (170 * hv) << 24);
                        int bs = Math.max(11, cover / 3 - 1);
                        int gap = Math.max(1, (cover - bs * 3) / 4);
                        int by = PAD + (cover - bs) / 2;
                        for (int i = 0; i < 3; i++) {
                            int bx = PAD + gap + i * (bs + gap);
                            btnX[i] = b[0] + bx * sc;
                            boolean over = mx >= btnX[i] && mx < btnX[i] + bs * sc && my >= b[1] + by * sc && my < b[1] + (by + bs) * sc;
                            Ui.rrect(g, bx, by, bs, bs, bs / 2, over ? Ui.alpha(Ui.accent(), (int) (230 * hv)) : (int) (70 * hv) << 24 | 0xFFFFFF);
                            int kind = i == 0 ? 0 : i == 2 ? 3 : (SpotifyClient.playing ? 2 : 1);
                            icon(g, kind, bx + bs / 2, by + bs / 2, Math.max(3, bs / 4), Ui.alpha(0xFFFFFF, (int) (255 * hv)));
                        }
                        btnY = b[1] + by * sc;
                        btnS = bs * sc;
                    } else {
                        btnS = 0;
                    }
                }
            }

            int tx = textX0;
            int ty = PAD + Math.max(0, (cover - rows * LH) / 2);
            boolean eq = c.spotEq && (has ? SpotifyClient.playing : editing);
            if (c.showTitle) {
                int tw = textW - 8 - (eq ? 24 : 0);
                Ui.shadowBold(g, scroll(title, tw), tx, ty, 0xFFFFFFFF);
                if (eq) {
                    long t = System.currentTimeMillis();
                    for (int i = 0; i < 4; i++) {
                        int bh = 2 + (int) (7 * Math.abs(Math.sin(t / (170.0 + i * 43) + i * 1.9)));
                        g.fill(tx + textW - 20 + i * 5, ty + 8 - bh, tx + textW - 17 + i * 5, ty + 8, Ui.accent());
                    }
                }
                ty += LH;
            }
            if (c.showArtist) { Ui.shadow(g, scroll(artist, textW), tx, ty, 0xFFB3B3B3); ty += LH; }
            if (c.showAlbum) { Ui.shadow(g, scroll(album, textW), tx, ty, 0xFF808080); ty += LH; }
            if (c.showProgress) {
                String a = mmss(el), bt = mmss(dur);
                int aw = Ui.width(a), bw = Ui.width(bt);
                Ui.shadow(g, a, tx, ty, 0xFFB3B3B3);
                Ui.shadow(g, bt, tx + textW - bw, ty, 0xFFB3B3B3);
                int bx1 = tx + aw + 5, bx2 = tx + textW - bw - 5, by = ty + 4;
                if (bx2 > bx1) {
                    boolean over = false;
                    if (b != null && has) {
                        barX1 = b[0] + bx1 * sc; barX2 = b[0] + bx2 * sc; barY = b[1] + by * sc;
                        over = c.spotSeek && ChatTools.active && mx >= barX1 - 2 && mx <= barX2 + 2 && my >= barY - 4 && my <= barY + 7;
                    }
                    float ho = Anim.to("spotBar", over ? 1f : 0f, 16f, 0f);
                    int th = 3 + Math.round(ho);
                    g.fill(bx1, by, bx2, by + th, 0x80FFFFFF);
                    if (dur > 0) {
                        int fw = (int) ((bx2 - bx1) * Math.min(1.0, (double) el / dur));
                        g.fill(bx1, by, bx1 + fw, by + th, Ui.accent());
                        int kr = 1 + Math.round(2 * ho);
                        g.fill(bx1 + fw - kr, by + th / 2 - kr, bx1 + fw + kr + 1, by + th / 2 + kr + 1, 0xFFFFFFFF);
                    }
                    if (over && dur > 0) {
                        float f = (float) Math.max(0, Math.min(1, (mx - barX1) / (barX2 - barX1)));
                        String tip = mmss((long) (f * dur));
                        int tw2 = Ui.width(tip);
                        int px = (int) Math.max(bx1, Math.min(bx2 - tw2, bx1 + f * (bx2 - bx1) - tw2 / 2f));
                        Ui.rrect(g, px - 3, by - 14, tw2 + 6, 11, 3, 0xE0000000);
                        Ui.shadow(g, tip, px, by - 12, 0xFFFFFFFF);
                    }
                }
            }

            if (c.showLyrics) {
                int ly0 = panelH + 3;
                Ui.hudPanel(g, 0, ly0, W, 20, 4, c.bgOpacity);
                List<SpotifyClient.Line> ly = SpotifyClient.lyrics;
                String s = ly.isEmpty() ? (SpotifyClient.lyricsLoading ? "Loading lyrics..." : "No synced lyrics found")
                        : lineText(ly, SpotifyClient.lineIndex(c.lyricOffsetMs));
                Ui.shadowCentered(g, Ui.trim(s, W - 12), W / 2, ly0 + 6, ly.isEmpty() ? 0xFF808080 : 0xFFFFFFFF);
            }
        }
    }

    /** Large, borderless lyrics with configurable previous/upcoming lines and word-by-word highlighting. */
    static final class Lyrics extends Element {
        private int lastIdx = -2;
        private long changedAt;

        Lyrics() { super("lyrics", "Floating Lyrics"); }

        private int rows() { return Config.I.lyricsBefore + 1 + Config.I.lyricsAfter; }

        public int w(MinecraftClient mc) { return 380; }
        public int h(MinecraftClient mc) { return rows() * 14; }

        private int baseColor(int i) {
            int mode = Config.I.lyricColor;
            if (mode == 1) return Ui.accent() & 0xFFFFFF;
            if (mode == 2) return chroma(i) & 0xFFFFFF;
            return 0xFFFFFF;
        }

        private void centeredLine(DrawContext g, String s, int cx, int y, int rgb, int alpha, boolean glow, float sc) {
            int wdt = Ui.width(s);
            var m = g.getMatrices();
            boolean scaled = Math.abs(sc - 1f) > 0.01f;
            int left = cx - wdt / 2, dy = y;
            if (scaled) { m.pushMatrix(); m.translate(cx, y + 4); m.scale(sc, sc); left = -wdt / 2; dy = -4; }
            if (glow) {
                int gc = (Math.max(8, alpha / 6) << 24) | (Ui.accent() & 0xFFFFFF);
                Ui.text(g, s, left - 1, dy, gc);
                Ui.text(g, s, left + 1, dy, gc);
                Ui.text(g, s, left, dy - 1, gc);
                Ui.text(g, s, left, dy + 1, gc);
            }
            Ui.shadow(g, s, left, dy, (Math.max(8, alpha) << 24) | rgb);
            if (scaled) m.popMatrix();
        }

        /** Draws the line being sung word by word: sung words lit, the current word sweeping, the rest dim. */
        private void wordLine(DrawContext g, SpotifyClient.WT wt, long pos, int cx, int y, int rgb, int alpha) {
            Config c = Config.I;
            int n = wt.words.length, space = Ui.width(" ");
            int[] ww = new int[n];
            int total = 0;
            for (int i = 0; i < n; i++) { ww[i] = Ui.width(wt.words[i]); total += ww[i] + (i > 0 ? space : 0); }
            int x = cx - total / 2;
            var m = g.getMatrices();
            for (int i = 0; i < n; i++) {
                long st = wt.start[i], en = wt.end[i];
                float p = Math.max(0f, Math.min(1f, (pos - st) / (float) Math.max(1, en - st)));
                boolean active = pos >= st && pos < en;
                int dim = (Math.max(8, (int) (alpha * 0.5f)) << 24) | rgb;
                int lit = (Math.max(8, alpha) << 24) | rgb;
                float sc = 1f;
                int dy = y;
                if (active && c.lyricWordPop) {
                    float f = Math.max(0f, Math.min(1f, (pos - st) / 170f));
                    sc = 1f + 0.16f * (1f - Anim.ease(f));
                    dy = y - 1;
                }
                int wx = x, wy = dy;
                boolean scaled = sc > 1.01f;
                if (scaled) { m.pushMatrix(); m.translate(x + ww[i] / 2f, dy + 4); m.scale(sc, sc); wx = -ww[i] / 2; wy = -4; }
                if (active && c.lyricGlow) {
                    int gc = (Math.max(8, alpha / 5) << 24) | (Ui.accent() & 0xFFFFFF);
                    Ui.text(g, wt.words[i], wx - 1, wy, gc);
                    Ui.text(g, wt.words[i], wx + 1, wy, gc);
                    Ui.text(g, wt.words[i], wx, wy - 1, gc);
                    Ui.text(g, wt.words[i], wx, wy + 1, gc);
                }
                Ui.shadow(g, wt.words[i], wx, wy, p >= 1f ? lit : dim);
                if (p > 0f && p < 1f) {
                    String pre = Ui.trim(wt.words[i], Math.max(1, (int) (ww[i] * p)));
                    Ui.shadow(g, pre, wx, wy, lit);
                }
                if (scaled) m.popMatrix();
                x += ww[i] + space;
            }
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            Config c = Config.I;
            List<SpotifyClient.Line> ly = SpotifyClient.lyrics;
            int cx = w(mc) / 2, before = c.lyricsBefore, rows = rows();
            if (!SpotifyClient.hasTrack || ly.isEmpty()) {
                if (editing) Ui.shadowCentered(g, "\u266A Floating lyrics appear here", cx, before * 14 + 3, 0xFFFFFFFF);
                return;
            }

            int idx = SpotifyClient.lineIndex(c.lyricOffsetMs);
            long now = System.nanoTime();
            if (idx != lastIdx) { lastIdx = idx; changedAt = now; }
            float dur = c.lyricStyle == 3 ? 420_000_000f : 280_000_000f;
            float t = c.lyricAnim ? Math.min(1f, (now - changedAt) / dur) : 1f;
            float e = Anim.ease(t);
            long pos = SpotifyClient.playbackMs() + c.lyricOffsetMs;

            if (c.lyricPill) Ui.hudPanel(g, 2, -6, w(mc) - 4, h(mc) + 12, 9, 0x70);

            float slide = c.lyricStyle == 0 ? (1f - e) * 14f : 0f;
            for (int r = 0; r < rows; r++) {
                int i = idx - before + r;
                boolean cur = r == before;
                if (!cur && (i < 0 || i >= ly.size())) continue;
                String s = (i < 0 || i >= ly.size()) ? "" : ly.get(i).text();
                if (s.isEmpty()) {
                    if (!cur) continue;
                    s = "\u266A";
                }
                s = Ui.trim(s, w(mc) - 8);
                int dist = Math.abs(r - before);
                float a = cur ? 0.45f + 0.55f * e : Math.max(0.18f, 0.55f - 0.14f * dist);
                if (!cur && r == before - 1) a = Math.max(a, 0.9f - 0.45f * e);
                int alpha = Math.max(8, Math.min(255, (int) (a * 255)));
                int y = Math.round(r * 14 + slide);
                int rgb = baseColor(r);

                if (cur && c.lyricKaraoke && !(c.lyricStyle == 3 && e < 1f)) {
                    SpotifyClient.WT wt = SpotifyClient.wordTiming(idx);
                    if (wt != null) { wordLine(g, wt, pos, cx, y, rgb, alpha); continue; }
                }
                if (cur && c.lyricStyle == 3) s = s.substring(0, Math.max(1, (int) Math.ceil(s.length() * e)));
                float sc = (cur && c.lyricStyle == 2) ? 1f + 0.28f * (1f - e) : 1f;
                centeredLine(g, s, cx, y, rgb, alpha, cur && c.lyricGlow, sc);
            }
        }
    }

    static final class Donut extends Element {
        Donut() { super("donut", "Donut Tracker"); }

        public int w(MinecraftClient mc) { return 156; }
        public int h(MinecraftClient mc) { return 46; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            Ui.hudPanel(g, 0, 0, w(mc), h(mc), 4, 0xB0);
            Ui.rrect(g, 0, 0, 3, h(mc), 1, Ui.accent());
            Ui.shadowBold(g, "Donut Tracker", 9, 5, 0xFFFFFFFF);

            double bal = DonutTracker.balance();
            if (Double.isNaN(bal)) {
                Ui.shadow(g, editing ? "Balance appears here" : "Waiting for balance...", 9, 19, Ui.MUTED);
                Ui.shadow(g, Ui.trim(DonutTracker.status(), w(mc) - 16), 9, 31, 0xFF6B7280);
                return;
            }
            double earned = DonutTracker.earned();
            row(g, 19, "Balance", Ui.money(bal), 0xFFFFFFFF);
            row(g, 31, "Earned " + DonutTracker.periodName(), Ui.signedMoney(earned), earned >= 0 ? Ui.GOOD : Ui.BAD);
        }

        private void row(DrawContext g, int y, String label, String value, int color) {
            Ui.shadow(g, Ui.trim(label, 76), 9, y, Ui.MUTED);
            Ui.shadow(g, value, 156 - 9 - Ui.width(value), y, color);
        }
    }

    /** Live auction card: item, countdown, top bid + bidder, recent payments. */
    static final class AuctionEl extends Element {
        private static final Map<String, ItemStack> STACKS = new HashMap<>();

        AuctionEl() { super("auction", "Auction"); }

        private static ItemStack stack(String id) {
            return STACKS.computeIfAbsent(id, k -> {
                try { return new ItemStack(Registries.ITEM.get(Identifier.of(k))); }
                catch (Exception e) { return ItemStack.EMPTY; }
            });
        }

        public int w(MinecraftClient mc) { return 216; }

        public int h(MinecraftClient mc) {
            int bids = Math.min(2, Auction.S.bids.size());
            return 76 + bids * 11 + (Auction.S.ended ? 11 : 0);
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            Auction.State s = Auction.S;
            boolean preview = !Auction.exists();
            if (preview && !editing) return;

            int W = w(mc), H = h(mc);
            float flash = Math.max(0f, 1f - (System.nanoTime() - Auction.lastBidNs) / 750_000_000f);
            int gold = 0xFFFFC83D;

            if (flash > 0.01f) Ui.rrect(g, -2, -2, W + 4, H + 4, 8, Ui.alpha(Ui.accent(), (int) (170 * flash)));
            Ui.hudPanel(g, 0, 0, W, H, 6, 0xD0);
            Ui.rrect(g, 0, 0, 3, H, 1, s.ended && !s.winner.isEmpty() ? gold : Ui.accent());

            ItemStack st = preview ? new ItemStack(Registries.ITEM.get(Identifier.of("minecraft:diamond_sword"))) : stack(s.itemId);
            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(10, 10);
            m.scale(2f, 2f);
            g.drawItem(st, 0, 0);
            m.popMatrix();

            String name = preview ? "Diamond Sword" : s.itemName;
            Ui.shadowBold(g, Ui.trim(name, W - 62), 50, 8, 0xFFFFFFFF);

            if (preview) {
                Ui.shadow(g, "Top bid  $0", 50, 21, Ui.GOOD);
                Ui.shadow(g, "Auction preview", 50, 33, Ui.MUTED);
                return;
            }

            String[] top = Auction.top();
            double topAmt = top == null ? 0 : Double.parseDouble(top[1]);
            boolean valid = Auction.leaderValid();

            if (s.active) {
                long rem = Auction.remainingMs();
                boolean urgent = rem < 30_000;
                int tc = urgent ? (((System.currentTimeMillis() / 300) % 2 == 0) ? Ui.BAD : 0xFFFFFFFF) : 0xFFFFFFFF;
                Ui.shadow(g, "Time left", 50, 21, Ui.MUTED);
                String t = mmss(rem);
                Ui.shadow(g, t, W - 8 - Ui.width(t), 21, tc);
            } else {
                Ui.shadow(g, s.winner.isEmpty() ? "ENDED - no winner" : "SOLD!", 50, 21, s.winner.isEmpty() ? Ui.BAD : gold);
            }

            String topLine = top == null ? "No bids yet (min " + Ui.money(s.startPrice) + ")"
                    : "Top bid " + Ui.money(topAmt) + (valid ? "" : "  (below min)");
            Ui.shadow(g, Ui.trim(topLine, W - 58), 50, 33, top == null ? Ui.MUTED : valid ? Ui.GOOD : 0xFFFFA733);
            if (top != null) Ui.shadow(g, Ui.trim("by " + top[0], W - 58), 50, 45, 0xFFE5E7EB);

            int by = 57;
            Ui.rrect(g, 8, by, W - 16, 4, 2, 0x30FFFFFF);
            if (s.active) {
                float f = Math.max(0f, Math.min(1f, Auction.remainingMs() / (float) Math.max(1, s.endAt - s.startedAt)));
                Ui.rrect(g, 8, by, Math.max(3, (int) ((W - 16) * f)), 4, 2, Ui.accent());
            }

            String stats = s.bids.size() + " bids  \u00B7  " + Ui.money(Auction.totalReceived()) + " received";
            Ui.shadow(g, Ui.trim(stats, W - 16), 8, 64, 0xFF9CA3AF);

            int y = 76;
            if (s.ended && !s.winner.isEmpty()) {
                Ui.shadow(g, Ui.trim(s.winner + " won for " + Ui.money(s.winAmount), W - 16), 8, y, gold);
                y += 11;
            }
            for (int i = 0; i < Math.min(2, s.bids.size()); i++) {
                Auction.Bid bd = s.bids.get(s.bids.size() - 1 - i);
                String amt = Ui.money(bd.amount);
                Ui.shadow(g, Ui.trim(bd.name, W - 24 - Ui.width(amt)), 8, y, 0xFFB3B3B3);
                Ui.shadow(g, amt, W - 8 - Ui.width(amt), y, Ui.GOOD);
                y += 11;
            }
        }
    }
}
