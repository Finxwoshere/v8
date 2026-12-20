package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * The VantaClient menu: a centered frosted-glass window with a sidebar, search, animated module cards and a
 * settings panel. Everything is custom drawn (no vanilla buttons).
 */
public class SettingsScreen extends GlassScreen {
    private static final int SIDE = 140, PW = 232, CH = 62, GY0 = 46, ROW = 72;
    private static final Object KEYBIND = new Object(), CLIENT = new Object();
    private static int cat = -1;               // -1 = all modules
    private static String searchText = "";

    private Modules.Module sel, lastSel;
    private int rowScroll, panelScroll;
    private Modules.Action armed;
    private Modules.Module listening;
    private TextFieldWidget search, clientId;
    private long introAt = System.nanoTime();
    private boolean live;

    public SettingsScreen() {
        super("VantaClient", 620, 350);
        Modules.init();
        Sfx.open();
    }

    @Override
    protected void init() {
        search = new TextFieldWidget(textRenderer, 0, 0, 200, 14, Text.literal("Search"));
        search.setDrawsBackground(false);
        search.setPlaceholder(Text.literal("Search modules..."));
        search.setMaxLength(32);
        search.setText(searchText);
        search.setChangedListener(t -> { searchText = t; rowScroll = 0; });
        addDrawableChild(search);

        clientId = new TextFieldWidget(textRenderer, 0, 0, PW - 32, 14, Text.literal("Client ID"));
        clientId.setDrawsBackground(false);
        clientId.setMaxLength(64);
        clientId.setPlaceholder(Text.literal("Paste Spotify Client ID"));
        clientId.setText(Config.I.spotifyClientId);
        clientId.setChangedListener(t -> Config.I.spotifyClientId = t.trim());
        clientId.visible = false;
        addDrawableChild(clientId);
    }

    // ------------------------------------------------------------ actions
    private void setCat(int i) {
        cat = i;
        sel = null;
        armed = null;
        listening = null;
        rowScroll = 0;
        searchText = "";
        introAt = System.nanoTime();
        if (search != null) search.setText("");
    }

    private void toggle(Modules.Module m) {
        if (m.on == null) return;
        boolean now = !m.on.getAsBoolean();
        m.setOn.accept(now);
        Config.save();
        Sfx.toggle(now);
    }

    private void openPanel(Modules.Module m) {
        if (sel == m) { sel = null; }
        else { sel = m; lastSel = m; panelScroll = 0; }
        armed = null;
        listening = null;
    }

    private List<Modules.Module> shown() {
        List<Modules.Module> out = new ArrayList<>();
        String q = searchText.trim().toLowerCase(Locale.ROOT);
        for (Modules.Module m : Modules.ALL) {
            if (!q.isEmpty()) {
                if (m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q)
                        || m.cat.toLowerCase(Locale.ROOT).contains(q)) out.add(m);
            } else if (cat == -1 || m.cat.equals(Modules.CATS[cat])) {
                out.add(m);
            }
        }
        return out;
    }

    private static List<String> wrap(String text, int maxW, int maxLines) {
        List<String> out = new ArrayList<>();
        String cur = "";
        for (String word : text.split(" ")) {
            String t = cur.isEmpty() ? word : cur + " " + word;
            if (Ui.width(t) <= maxW || cur.isEmpty()) {
                cur = t;
            } else {
                out.add(cur);
                cur = word;
                if (out.size() >= maxLines) { cur = ""; break; }
            }
        }
        if (!cur.isEmpty() && out.size() < maxLines) out.add(cur);
        for (int i = 0; i < out.size(); i++) out.set(i, Ui.trim(out.get(i), maxW));
        return out;
    }

    private void H(int x, int y, int w, int h, IntConsumer c) { if (live) hit(x, y, w, h, c); }

    // ------------------------------------------------------------ drawing
    @Override
    protected void drawContent(DrawContext g, double mx, double my, float delta) {
        clientId.visible = false;
        live = true;

        Ui.windowBg(g, 0, 0, W, H, 12);
        shimmer(g);
        g.fill(SIDE, 12, SIDE + 1, H - 12, 0x22FFFFFF);

        drawSidebar(g, mx, my);
        drawHeader(g, mx, my);
        drawGrid(g, mx, my);

        float pan = Anim.to("pan", sel != null ? 1f : 0f, 14f, 0f);
        if (pan > 0.03f) {
            live = sel != null;
            drawPanel(g, mx, my, pan, sel != null ? sel : lastSel);
        }
    }

    private void shimmer(DrawContext g) {
        if (!Config.I.animations) return;
        float f = ((System.nanoTime() / 1_000_000_000f) * 0.22f) % 1f;
        int head = (int) (f * (W + 200)) - 100;
        for (int i = 0; i < 25; i++) {
            int x = head + i * 4;
            if (x < 14 || x > W - 18) continue;
            float k = (float) Math.sin(Math.PI * i / 24.0);
            g.fill(x, 0, x + 4, 1, Ui.alpha(Ui.accent(), (int) (190 * k)));
        }
    }

    private void drawSidebar(DrawContext g, double mx, double my) {
        Ui.rrect(g, 14, 14, 18, 18, 5, Ui.accent());
        Ui.bold(g, "V", 20, 19, 0xFFFFFFFF);
        Ui.bold(g, "VANTACLIENT", 38, 19, 0xFFFFFFFF);

        boolean searching = !searchText.isEmpty();
        // animated selection highlight that glides between items
        float ty, th, tx;
        if (cat == -1) { ty = 50; th = 22; tx = 10; }
        else if (cat == Modules.CATS.length - 1) { ty = H - 40; th = 24; tx = 10; }
        else { ty = 80 + cat * 20; th = 18; tx = 22; }
        float hy = Anim.to("hlY", ty, 18f), hh = Anim.to("hlH", th, 18f), hx = Anim.to("hlX", tx, 18f);
        if (!searching) Ui.rrect(g, (int) hx, (int) hy, SIDE - (int) hx - 10, (int) hh, 7, 0x24FFFFFF);
        if (!searching) Ui.rrect(g, (int) hx - 4 + (cat == -1 || cat == 5 ? 6 : 0), (int) hy + 4, 2, (int) hh - 8, 1, Ui.accent());

        boolean hv = Ui.in(mx, my, 10, 50, SIDE - 20, 22);
        if (hv) Ui.rrect(g, 10, 50, SIDE - 20, 22, 7, 0x0FFFFFFF);
        Ui.text(g, "Modules", 24, 57, (cat == -1 && !searching) ? Ui.TEXT : 0xFFC3CAD6);
        hit(10, 50, SIDE - 20, 22, b -> setCat(-1));

        int nMain = Modules.CATS.length - 1;
        g.fill(16, 80, 17, 80 + nMain * 20 - 2, 0x22FFFFFF);
        for (int i = 0; i < nMain; i++) {
            final int idx = i;
            int y = 80 + i * 20;
            boolean s = cat == i && !searching;
            if (Ui.in(mx, my, 22, y, SIDE - 32, 20)) Ui.rrect(g, 22, y, SIDE - 32, 18, 6, 0x0FFFFFFF);
            Ui.text(g, Modules.CATS[i], 32, y + 5, s ? Ui.accent() : 0xFFC3CAD6);
            String n = String.valueOf(Modules.count(Modules.CATS[i]));
            Ui.text(g, n, SIDE - 18 - Ui.width(n), y + 5, Ui.MUTED);
            hit(22, y, SIDE - 32, 18, b -> setCat(idx));
        }

        int sy = H - 40;
        int last = Modules.CATS.length - 1;
        boolean s = cat == last && !searching;
        if (Ui.in(mx, my, 10, sy, SIDE - 20, 24)) Ui.rrect(g, 10, sy, SIDE - 20, 24, 7, 0x0FFFFFFF);
        Ui.text(g, Modules.CATS[last], 24, sy + 8, s ? Ui.accent() : 0xFFC3CAD6);
        hit(10, sy, SIDE - 20, 24, b -> setCat(last));
    }

    private void drawHeader(DrawContext g, double mx, double my) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int bx = SIDE + 14, by = 10, bw = 250, bh = 22;
        float glow = Anim.to("searchGlow", search.isFocused() ? 1f : 0f, 14f);
        if (glow > 0.02f) Ui.rrect(g, bx - 1, by - 1, bw + 2, bh + 2, 9, Ui.alpha(Ui.accent(), (int) (200 * glow)));
        Ui.rrect(g, bx, by, bw, bh, 8, 0xFF12151B);
        Ui.rrect(g, bx, by, bw, bh, 8, 0x22FFFFFF);
        Ui.rrect(g, bx + 9, by + 6, 9, 9, 4, 0xFF8A93A3);       // magnifier
        Ui.rrect(g, bx + 11, by + 8, 5, 5, 2, 0xFF12151B);
        g.fill(bx + 16, by + 14, bx + 19, by + 17, 0xFF8A93A3);
        search.setX(bx + 26);
        search.setY(by + 7);
        search.setWidth(bw - 34);

        String name = mc.player != null ? mc.player.getName().getString() : "Player";
        if (name.isEmpty()) name = "Player";
        int ax = W - 12 - 24;
        Ui.rrect(g, ax, 9, 24, 24, 8, Ui.alpha(Ui.accent(), 0x70));
        Ui.centered(g, name.substring(0, 1).toUpperCase(Locale.ROOT), ax + 12, 17, Ui.TEXT);
        Ui.text(g, name, ax - 8 - Ui.width(name), 12, Ui.TEXT);
        Ui.text(g, "VantaClient", ax - 8 - Ui.width("VantaClient"), 23, Ui.MUTED);
    }

    // ---- compact layout: every module as a slim chip, grouped by section
    private static final int CHIP_H = 22, CHIP_GAP = 6, HEAD_H = 18;

    private List<Object> compactLines(List<Modules.Module> l, int cols) {
        List<Object> lines = new ArrayList<>();
        for (String c : Modules.CATS) {
            List<Modules.Module> grp = new ArrayList<>();
            for (Modules.Module m : l) if (m.cat.equals(c)) grp.add(m);
            if (grp.isEmpty()) continue;
            lines.add(c);
            for (int i = 0; i < grp.size(); i += cols) lines.add(new ArrayList<>(grp.subList(i, Math.min(grp.size(), i + cols))));
        }
        return lines;
    }

    @SuppressWarnings("unchecked")
    private void drawCompact(DrawContext g, double mx, double my, List<Modules.Module> l) {
        int cols = sel != null ? 2 : 3;
        int gx = SIDE + 13;
        int gridW = W - gx - 12 - (sel != null ? PW + 10 : 0);
        int cw = (gridW - (cols - 1) * CHIP_GAP) / cols;
        int gy1 = H - 12;
        List<Object> lines = compactLines(l, cols);
        // clamp scroll (in lines) so the last line is still reachable
        int maxScroll = 0, used = 0;
        for (int i = lines.size() - 1; i >= 0; i--) {
            used += lines.get(i) instanceof String ? HEAD_H : CHIP_H + CHIP_GAP;
            if (used > gy1 - GY0) { maxScroll = i + 1; break; }
        }
        rowScroll = Math.max(0, Math.min(rowScroll, maxScroll));
        float introMs = (System.nanoTime() - introAt) / 1e6f;
        int y = GY0, shownLines = 0;
        for (int i = rowScroll; i < lines.size(); i++) {
            Object ln = lines.get(i);
            int h = ln instanceof String ? HEAD_H : CHIP_H + CHIP_GAP;
            if (y + h > gy1 + CHIP_GAP) break;
            shownLines++;
            float k = Config.I.animations ? Anim.ease((introMs - (i - rowScroll) * 28f) / 220f) : 1f;
            if (ln instanceof String head) {
                Ui.bold(g, head.toUpperCase(Locale.ROOT), gx + 2, y + 4, Ui.mulAlpha(Ui.accent(), k));
                g.fill(gx + 4 + Ui.widthBold(head.toUpperCase(Locale.ROOT)) + 6, y + 9, gx + gridW, y + 10, Ui.mulAlpha(0x22FFFFFF, k));
            } else {
                List<Modules.Module> row = (List<Modules.Module>) ln;
                for (int c = 0; c < row.size(); c++) {
                    Modules.Module m = row.get(c);
                    int x = gx + c * (cw + CHIP_GAP);
                    drawChip(g, m, x, y, cw, Ui.in(mx, my, x, y, cw, CHIP_H), m == sel, k);
                    hit(x, y, cw, CHIP_H, b -> { if (b == 1 && m.on != null) toggle(m); else openPanel(m); });
                    if (m.on != null) hit(x + cw - 26, y + 3, 22, CHIP_H - 6, b -> toggle(m));
                }
            }
            y += h;
        }
        if (maxScroll > 0) {
            int trackH = gy1 - GY0;
            int thumbH = Math.max(14, trackH * shownLines / Math.max(1, lines.size()));
            int thumbY = GY0 + (trackH - thumbH) * rowScroll / maxScroll;
            Ui.rrect(g, W - 9, GY0, 3, trackH, 1, 0x18FFFFFF);
            Ui.rrect(g, W - 9, thumbY, 3, thumbH, 1, Ui.alpha(Ui.accent(), 0xC0));
        }
    }

    private void drawChip(DrawContext g, Modules.Module m, int x, int y, int cw, boolean hover, boolean selected, float k) {
        boolean on = m.on != null && m.on.getAsBoolean();
        float h = Anim.to("c:" + m.name + ":h", hover ? 1f : 0f, 16f);
        float o = Anim.to("c:" + m.name + ":o", on ? 1f : 0f, 13f);
        float sl = Anim.to("c:" + m.name + ":s", selected ? 1f : 0f, 14f);
        int border = Ui.lerp(Ui.lerp(0x30FFFFFF, 0x80FFFFFF, o), Ui.accent(), sl);
        Ui.rrect(g, x - 1, y - 1, cw + 2, CHIP_H + 2, 7, Ui.mulAlpha(border, k));
        Ui.rrect(g, x, y, cw, CHIP_H, 6, Ui.mulAlpha(0xD0101319, k));
        int veil = Ui.lerp(Ui.lerp(0x10FFFFFF, 0x2CFFFFFF, o), 0x1CFFFFFF, h * (1f - o));
        Ui.rrect(g, x, y, cw, CHIP_H, 6, Ui.mulAlpha(veil, k));
        int titleCol = (on || m.on == null) ? 0xFFFFFFFF : Ui.lerp(0xFFB4BCC8, 0xFFFFFFFF, h);
        int reserve = (m.on != null ? 30 : 12) + (ModuleKeys.keyOf(m.name) > 0 ? 26 : 0);
        Ui.text(g, Ui.trim(m.name, cw - reserve), x + 9, y + 7, Ui.mulAlpha(titleCol, k));
        if (m.on != null) {
            Ui.rrect(g, x + cw - 20, y + 5, 12, 12, 6, Ui.mulAlpha(Ui.lerp(0x55FFFFFF, Ui.accent(), o), k));
            int dot = 2 + Math.round(4 * o);
            Ui.rrect(g, x + cw - 14 - dot / 2, y + 11 - dot / 2, dot, dot, dot / 2, Ui.mulAlpha(Ui.lerp(0x66000000, 0xFFFFFFFF, o), k));
        }
        if (ModuleKeys.keyOf(m.name) > 0) {
            String kn = Ui.trim(KeyNames.name(ModuleKeys.keyOf(m.name)), 24);
            int kx = x + cw - (m.on != null ? 26 : 8) - Ui.width(kn);
            Ui.text(g, kn, kx, y + 7, Ui.mulAlpha(Ui.MUTED, k));
        }
    }

    private void drawGrid(DrawContext g, double mx, double my) {
        List<Modules.Module> l = shown();
        if (Config.I.layoutCompact) {
            if (l.isEmpty()) { Ui.centered(g, "No modules match your search", SIDE + 13 + (W - SIDE - 25) / 2, GY0 + 40, Ui.MUTED); return; }
            drawCompact(g, mx, my, l);
            return;
        }
        int cols = sel != null ? 1 : 2;
        int gx = SIDE + 13;
        int gridW = W - gx - 12 - (sel != null ? PW + 10 : 0);
        int cw = (gridW - (cols - 1) * 10) / cols;
        int gy1 = H - 12;
        int visibleRows = (gy1 - GY0 + 10) / ROW;
        int rows = (l.size() + cols - 1) / cols;
        rowScroll = Math.max(0, Math.min(rowScroll, Math.max(0, rows - visibleRows)));
        float introMs = (System.nanoTime() - introAt) / 1e6f;

        if (l.isEmpty()) {
            Ui.centered(g, "No modules match your search", gx + gridW / 2, GY0 + 40, Ui.MUTED);
            return;
        }

        for (int i = 0; i < l.size(); i++) {
            int row = i / cols, col = i % cols;
            if (row < rowScroll || row >= rowScroll + visibleRows) continue;
            int x = gx + col * (cw + 10), y = GY0 + (row - rowScroll) * ROW;
            Modules.Module m = l.get(i);
            float k = Config.I.animations ? Anim.ease((introMs - (row - rowScroll) * 45f - col * 25f) / 260f) : 1f;
            boolean hv = Ui.in(mx, my, x, y, cw, CH);
            drawCard(g, m, x, y, cw, hv, m == sel, k);
            hit(x, y, cw, CH, b -> {
                if (b == 1 && m.on != null) toggle(m); else openPanel(m);
            });
            if (m.on != null) hit(x + cw - 30, y + 4, 24, 24, b -> toggle(m));
        }

        if (rows > visibleRows) {
            int trackH = gy1 - GY0;
            int thumbH = Math.max(14, trackH * visibleRows / rows);
            int thumbY = GY0 + (trackH - thumbH) * rowScroll / Math.max(1, rows - visibleRows);
            Ui.rrect(g, W - 9, GY0, 3, trackH, 1, 0x18FFFFFF);
            Ui.rrect(g, W - 9, thumbY, 3, thumbH, 1, Ui.alpha(Ui.accent(), 0xC0));
        }
    }

    private void drawCard(DrawContext g, Modules.Module m, int x, int y, int cw, boolean hover, boolean selected, float k) {
        boolean on = m.on != null && m.on.getAsBoolean();
        float h = Anim.to("c:" + m.name + ":h", hover ? 1f : 0f, 16f);
        float o = Anim.to("c:" + m.name + ":o", on ? 1f : 0f, 13f);
        float sl = Anim.to("c:" + m.name + ":s", selected ? 1f : 0f, 14f);

        y += Math.round((1f - k) * 12f - h * 1.5f);
        int border = Ui.lerp(Ui.lerp(0x30FFFFFF, 0x90FFFFFF, o), Ui.accent(), sl);
        Ui.rrect(g, x - 1, y - 1, cw + 2, CH + 2, 9, Ui.mulAlpha(border, k));
        Ui.rrect(g, x, y, cw, CH, 8, Ui.mulAlpha(0xD0101319, k));
        int veil = Ui.lerp(Ui.lerp(0x10FFFFFF, 0x2CFFFFFF, o), 0x1CFFFFFF, h * (1f - o));
        Ui.rrect(g, x, y, cw, CH, 8, Ui.mulAlpha(veil, k));
        if (o > 0.02f) Ui.rrect(g, x + 1, y + 1, 3, CH - 2, 2, Ui.mulAlpha(Ui.alpha(Ui.accent(), (int) (230 * o)), k));

        int titleCol = (on || m.on == null) ? 0xFFFFFFFF : Ui.lerp(0xFFB4BCC8, 0xFFFFFFFF, h);
        Ui.text(g, Ui.trim(m.name, cw - 70), x + 12, y + 10, Ui.mulAlpha(titleCol, k));

        int ix = x + cw - (m.on != null ? 46 : 24), iy = y + 11, ic = Ui.mulAlpha(Ui.lerp(0xFF8A93A3, 0xFFFFFFFF, h), k);
        g.fill(ix, iy + 1, ix + 10, iy + 2, ic);
        g.fill(ix + 6, iy, ix + 8, iy + 3, ic);
        g.fill(ix, iy + 5, ix + 10, iy + 6, ic);
        g.fill(ix + 2, iy + 4, ix + 4, iy + 7, ic);
        g.fill(ix, iy + 9, ix + 10, iy + 10, ic);
        g.fill(ix + 5, iy + 8, ix + 7, iy + 11, ic);

        if (m.on != null) {
            Ui.rrect(g, x + cw - 24, y + 9, 12, 12, 6, Ui.mulAlpha(Ui.lerp(0x55FFFFFF, 0xFFFFFFFF, o), k));
            int dot = 2 + Math.round(4 * o);
            Ui.rrect(g, x + cw - 18 - dot / 2, y + 15 - dot / 2, dot, dot, dot / 2, Ui.mulAlpha(Ui.lerp(0x66000000, 0xFF2B303B, o), k));
        }
        if (ModuleKeys.keyOf(m.name) > 0) {
            String kn = KeyNames.name(ModuleKeys.keyOf(m.name));
            Ui.rrect(g, x + cw - 12 - Ui.width(kn) - 6, y + CH - 16, Ui.width(kn) + 6, 11, 4, Ui.mulAlpha(0x30FFFFFF, k));
            Ui.text(g, kn, x + cw - 9 - Ui.width(kn), y + CH - 14, Ui.mulAlpha(Ui.MUTED, k));
        }

        List<String> d = wrap(m.desc, cw - 24, 2);
        for (int i = 0; i < d.size(); i++) Ui.text(g, d.get(i), x + 12, y + 28 + i * 11, Ui.mulAlpha(Ui.MUTED, k));
    }

    private List<Object> rowsFor(Modules.Module m) {
        List<Object> r = new ArrayList<>();
        if (m.bindable()) r.add(KEYBIND);
        r.addAll(m.settings);
        if (m.clientIdField) r.add(CLIENT);
        return r;
    }

    private void drawPanel(DrawContext g, double mx, double my, float pan, Modules.Module m) {
        if (m == null) return;
        int px = W - 12 - PW + Math.round((1f - pan) * 40f), py = GY0, ph = H - 12 - GY0;
        Ui.glass(g, px, py, PW, ph, 10, 0xD8);
        H(px, py, PW, ph, b -> { });                      // swallow clicks on the panel background

        Ui.bold(g, m.name, px + 12, py + 10, 0xFFFFFFFF);
        boolean hc = Ui.in(mx, my, px + PW - 22, py + 8, 14, 14);
        Ui.text(g, "x", px + PW - 18, py + 11, hc ? Ui.TEXT : Ui.MUTED);
        H(px + PW - 22, py + 8, 14, 14, b -> sel = null);
        if (m.on != null) {
            float o = Anim.to("c:" + m.name + ":o", m.on.getAsBoolean() ? 1f : 0f, 13f);
            Ui.rrect(g, px + PW - 42, py + 9, 12, 12, 6, Ui.lerp(0x55FFFFFF, 0xFFFFFFFF, o));
            int dot = 2 + Math.round(4 * o);
            Ui.rrect(g, px + PW - 36 - dot / 2, py + 15 - dot / 2, dot, dot, dot / 2, Ui.lerp(0x66000000, 0xFF2B303B, o));
            H(px + PW - 46, py + 5, 20, 20, b -> toggle(m));
        }
        g.fill(px + 10, py + 28, px + PW - 10, py + 29, 0x22FFFFFF);

        List<Object> rows = rowsFor(m);
        int cap = (ph - 38) / 20;
        panelScroll = Math.max(0, Math.min(panelScroll, Math.max(0, rows.size() - cap)));
        int ry = py + 34;
        for (int i = panelScroll; i < Math.min(rows.size(), panelScroll + cap); i++) {
            drawRow(g, rows.get(i), m, px, ry, mx, my);
            ry += 20;
        }
        if (rows.size() > cap) {
            int trackH = cap * 20;
            int thumbH = Math.max(12, trackH * cap / rows.size());
            int thumbY = py + 34 + (trackH - thumbH) * panelScroll / Math.max(1, rows.size() - cap);
            Ui.rrect(g, px + PW - 6, py + 34, 2, trackH, 1, 0x18FFFFFF);
            Ui.rrect(g, px + PW - 6, thumbY, 2, thumbH, 1, Ui.alpha(Ui.accent(), 0xC0));
        }
    }

    private void drawRow(DrawContext g, Object row, Modules.Module m, int px, int ry, double mx, double my) {
        if (row == KEYBIND) {
            int bx = px + PW - 118, bw = 100;
            boolean lis = listening == m;
            boolean hv = Ui.in(mx, my, bx, ry + 3, bw, 14);
            Ui.text(g, "Keybind", px + 12, ry + 6, 0xFFD5DAE3);
            if (lis) {
                float p = 0.5f + 0.5f * (float) Math.sin(System.nanoTime() / 2.2e8);
                Ui.rrect(g, bx - 1, ry + 2, bw + 2, 16, 7, Ui.alpha(Ui.accent(), (int) (120 + 120 * p)));
            }
            Ui.rrect(g, bx, ry + 3, bw, 14, 6, lis ? 0xFF12151B : hv ? 0x34FFFFFF : 0x20FFFFFF);
            Ui.centered(g, lis ? "Press a key..." : KeyNames.name(ModuleKeys.keyOf(m.name)), bx + bw / 2, ry + 6, lis ? Ui.accent() : Ui.TEXT);
            H(bx, ry + 3, bw, 14, b -> {
                if (b == 1) { Config.I.binds.put(m.name, 0); listening = null; Config.save(); }
                else listening = lis ? null : m;
            });
        } else if (row == CLIENT) {
            MinecraftClient mc = MinecraftClient.getInstance();
            int fw = PW - 20 - 46;
            Ui.field(g, px + 10, ry + 1, fw, 18, clientId.isFocused());
            clientId.setX(px + 16);
            clientId.setY(ry + 6);
            clientId.setWidth(fw - 12);
            clientId.visible = true;
            H(px + 10, ry + 1, fw, 18, b -> setFocused(clientId));
            Ui.button(g, px + 14 + fw, ry + 1, 38, 18, "Paste", Ui.in(mx, my, px + 14 + fw, ry + 1, 38, 18), false);
            H(px + 14 + fw, ry + 1, 38, 18, b -> {
                String c = mc.keyboard.getClipboard();
                if (c != null && !c.isBlank()) clientId.setText(c.trim());
            });
        } else if (row instanceof Modules.Setting st) {
            drawSetting(g, st, px, ry, mx, my);
        }
    }

    private void drawSetting(DrawContext g, Modules.Setting st, int px, int ry, double mx, double my) {
        if (st instanceof Modules.Note n) {
            Ui.text(g, Ui.trim(n.text.get(), PW - 24), px + 12, ry + 6, Ui.MUTED);
        } else if (st instanceof Modules.Toggle t) {
            boolean hv = Ui.in(mx, my, px + 6, ry, PW - 12, 20);
            if (hv) Ui.rrect(g, px + 6, ry, PW - 12, 20, 6, 0x0FFFFFFF);
            float o = Anim.to("t:" + t.name + ":" + System.identityHashCode(t), t.get.getAsBoolean() ? 1f : 0f, 16f);
            Ui.text(g, Ui.trim(t.name, PW - 70), px + 12, ry + 6, 0xFFD5DAE3);
            int pw = 28, ph = 12;
            Ui.rrect(g, px + PW - 42, ry + 4, pw, ph, 6, Ui.lerp(0xFF2A2F3A, Ui.accent(), o));
            int kx = px + PW - 42 + 2 + Math.round(o * (pw - ph));
            Ui.rrect(g, kx, ry + 6, 8, 8, 4, 0xFFFFFFFF);
            H(px + 6, ry, PW - 12, 20, b -> { t.set.accept(!t.get.getAsBoolean()); Config.save(); });
        } else if (st instanceof Modules.Slider sl) {
            double v = sl.get.getAsDouble();
            double f = Math.max(0, Math.min(1, (v - sl.min) / (sl.max - sl.min)));
            int tx = px + PW - 134, tw = 66;
            boolean hv = Ui.in(mx, my, tx - 4, ry, tw + 8, 20);
            float fa = Anim.to("sl:" + sl.name + ":" + System.identityHashCode(sl), (float) f, 20f, (float) f);
            Ui.text(g, Ui.trim(sl.name, 84), px + 12, ry + 6, 0xFFD5DAE3);
            Ui.rrect(g, tx, ry + 7, tw, 6, 3, 0x30FFFFFF);
            Ui.rrect(g, tx, ry + 7, Math.max(6, (int) (tw * fa)), 6, 3, Ui.accent());
            int kr = hv ? 5 : 4;
            Ui.rrect(g, tx + (int) (tw * fa) - kr, ry + 10 - kr, kr * 2, kr * 2, kr, 0xFFFFFFFF);
            String val = String.format(Locale.ROOT, sl.fmt, v);
            Ui.text(g, val, px + PW - 12 - Ui.width(val), ry + 6, Ui.TEXT);
            if (live) hitDrag(tx - 4, ry, tw + 8, 20, lxv -> applySlider(sl, lxv, tx, tw));
        } else if (st instanceof Modules.Cycle cy) {
            int bx = px + PW - 118, bw = 100;
            boolean hv = Ui.in(mx, my, bx, ry + 3, bw, 14);
            Ui.text(g, Ui.trim(cy.name, 90), px + 12, ry + 6, 0xFFD5DAE3);
            Ui.rrect(g, bx, ry + 3, bw, 14, 6, hv ? 0x34FFFFFF : 0x20FFFFFF);
            int idx = Math.max(0, Math.min(cy.opts.length - 1, cy.get.getAsInt()));
            Ui.centered(g, Ui.trim(cy.opts[idx], bw - 8), bx + bw / 2, ry + 6, Ui.TEXT);
            H(bx, ry + 3, bw, 14, b -> {
                int n = cy.opts.length, cur = cy.get.getAsInt();
                cy.set.accept(((cur + (b == 1 ? -1 : 1)) % n + n) % n);
                Config.save();
            });
        } else if (st instanceof Modules.Action a) {
            boolean isArmed = armed == a && a.confirm != null;
            boolean hv = Ui.in(mx, my, px + 10, ry + 2, PW - 24, 16);
            Ui.button(g, px + 10, ry + 2, PW - 24, 16, isArmed ? a.confirm : a.name, hv, isArmed);
            H(px + 10, ry + 2, PW - 24, 16, b -> {
                if (a.confirm != null) {
                    if (armed != a) { armed = a; return; }
                    armed = null;
                }
                a.run.accept(this);
                Config.save();
            });
        }
    }

    private void applySlider(Modules.Slider sl, double lxv, int tx, int tw) {
        double t = Math.max(0, Math.min(1, (lxv - tx) / tw));
        double v = sl.min + t * (sl.max - sl.min);
        v = Math.round((v - sl.min) / sl.step) * sl.step + sl.min;
        v = Math.max(sl.min, Math.min(sl.max, v));
        sl.set.accept(v);
    }

    @Override
    protected boolean onKey(int key) {
        if (listening == null) return false;
        Modules.Module m = listening;
        listening = null;
        if (key == GLFW.GLFW_KEY_ESCAPE) return true;                  // cancel
        if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) Config.I.binds.put(m.name, 0);
        else { Config.I.binds.put(m.name, key); Sfx.bound(); }
        Config.save();
        return true;
    }

    @Override
    protected void onRelease() {
        Config.save();
    }

    @Override
    protected boolean onScroll(double mx, double my, double v) {
        if (mx < SIDE || my < GY0 || v == 0) return false;
        if (sel != null && mx > W - 12 - PW - 10) {
            panelScroll = Math.max(0, panelScroll + (v > 0 ? -1 : 1));
            return true;
        }
        rowScroll = Math.max(0, rowScroll + (v > 0 ? -1 : 1));
        return true;
    }
}
