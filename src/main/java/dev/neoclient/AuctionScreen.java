package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Auction setup: pick any Minecraft item, a starting price and a countdown, then start. */
public class AuctionScreen extends GlassScreen {
    private static final int COLS = 12, CELL = 24, GX = 16, GY = 70;
    private static final int[] PRESETS = {1, 5, 10, 30, 60};

    private static List<ItemStack> ALL;           // every item, sorted by name
    private static String searchT = "", priceT = "", minT = "10";
    private static String selectedId = "";
    private static int bidMode = 0;

    private final Screen parent;
    private TextFieldWidget search, price, minutes;
    private List<ItemStack> filtered = new ArrayList<>();
    private String filterFor = null;
    private int rowScroll;
    private String error = "";

    public AuctionScreen(Screen parent) {
        super("Auction", 560, 350);
        this.parent = parent;
        buildItems();
        bidMode = Config.I.auctionBidMode;
    }

    private static void buildItems() {
        if (ALL != null) return;
        List<ItemStack> l = new ArrayList<>();
        for (Item it : Registries.ITEM) {
            if (it == Items.AIR) continue;
            l.add(new ItemStack(it));
        }
        l.sort(Comparator.comparing(s -> s.getName().getString().toLowerCase(Locale.ROOT)));
        ALL = l;
    }

    private static String idOf(ItemStack s) { return Registries.ITEM.getId(s.getItem()).toString(); }

    private TextFieldWidget mk(String ph, int max, String init, java.util.function.Consumer<String> sink) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, 0, 0, 50, 14, Text.literal(ph));
        f.setDrawsBackground(false);
        f.setPlaceholder(Text.literal(ph));
        f.setMaxLength(max);
        f.setText(init);
        f.setChangedListener(sink);
        addDrawableChild(f);
        return f;
    }

    @Override
    protected void init() {
        search = mk("Search items...", 32, searchT, t -> { searchT = t; rowScroll = 0; });
        price = mk("e.g. 100k, 1.5m", 16, priceT, t -> priceT = t);
        minutes = mk("min", 5, minT, t -> minT = t);
    }

    private void place(DrawContext g, TextFieldWidget f, int x, int y, int w) {
        Ui.field(g, x, y, w, 20, f.isFocused());
        f.setX(x + 6);
        f.setY(y + 6);
        f.setWidth(w - 12);
    }

    private ItemStack selected() {
        if (selectedId.isEmpty()) return null;
        for (ItemStack s : ALL) if (idOf(s).equals(selectedId)) return s;
        return null;
    }

    private void refilter() {
        String q = searchT.trim().toLowerCase(Locale.ROOT);
        if (q.equals(filterFor)) return;
        filterFor = q;
        filtered = new ArrayList<>();
        for (ItemStack s : ALL) {
            if (q.isEmpty() || s.getName().getString().toLowerCase(Locale.ROOT).contains(q)
                    || idOf(s).contains(q)) filtered.add(s);
        }
    }

    private void startAuction() {
        ItemStack sel = selected();
        double p = Money.parse(priceT);
        int mins;
        try { mins = Integer.parseInt(minT.trim()); } catch (Exception e) { mins = 0; }
        if (sel == null) { error = "Pick an item first"; return; }
        if (Double.isNaN(p) || p <= 0) { error = "Enter a starting price (e.g. 100k)"; return; }
        if (mins < 1) { error = "Duration must be at least 1 minute"; return; }
        Config.I.auctionBidMode = bidMode;
        Config.save();
        Auction.start(idOf(sel), sel.getName().getString(), p, mins);
        Config.I.hud("auction").enabled = true;
        close();
    }

    @Override
    protected void drawContent(DrawContext g, double mx, double my, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        refilter();
        Ui.windowBg(g, 0, 0, W, H, 12);
        Ui.bold(g, "Auction", 16, 14, 0xFFFFFFFF);
        Ui.text(g, "Pick an item, set a price and a countdown. Every payment you receive counts as a bid.", 16, 26, Ui.MUTED);

        Ui.button(g, W - 76, 12, 60, 20, "Back", Ui.in(mx, my, W - 76, 12, 60, 20), false);
        hit(W - 76, 12, 60, 20, b -> close());

        // ---------- left: item picker ----------
        place(g, search, GX, 44, COLS * CELL);
        int visRows = (H - GY - 46) / CELL;
        int rows = (filtered.size() + COLS - 1) / COLS;
        rowScroll = Math.max(0, Math.min(rowScroll, Math.max(0, rows - visRows)));
        String hoverName = null;
        for (int r = 0; r < visRows; r++) {
            for (int c = 0; c < COLS; c++) {
                int idx = (r + rowScroll) * COLS + c;
                if (idx >= filtered.size()) break;
                ItemStack st = filtered.get(idx);
                int x = GX + c * CELL, y = GY + r * CELL;
                boolean hv = Ui.in(mx, my, x, y, CELL - 2, CELL - 2);
                boolean sl = idOf(st).equals(selectedId);
                Ui.rrect(g, x, y, CELL - 2, CELL - 2, 5, sl ? Ui.alpha(Ui.accent(), 0x90) : hv ? 0x34FFFFFF : 0x14FFFFFF);
                g.drawItem(st, x + 3, y + 3);
                if (hv) hoverName = st.getName().getString();
                hit(x, y, CELL - 2, CELL - 2, b -> selectedId = idOf(st));
            }
        }
        if (rows > visRows) {
            int th = visRows * CELL, thumb = Math.max(14, th * visRows / rows);
            int ty = GY + (th - thumb) * rowScroll / Math.max(1, rows - visRows);
            Ui.rrect(g, GX + COLS * CELL + 2, GY, 3, th, 1, 0x18FFFFFF);
            Ui.rrect(g, GX + COLS * CELL + 2, ty, 3, thumb, 1, Ui.alpha(Ui.accent(), 0xC0));
        }
        Ui.text(g, hoverName != null ? hoverName : filtered.size() + " items", GX, H - 30, hoverName != null ? Ui.TEXT : Ui.MUTED);

        // ---------- right: settings ----------
        int px = GX + COLS * CELL + 22, pw = W - px - 16;
        Ui.rrect(g, px - 1, 43, pw + 2, H - 60, 9, 0x30FFFFFF);
        Ui.rrect(g, px, 44, pw, H - 62, 8, 0xB0101319);

        ItemStack sel = selected();
        if (sel != null) {
            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(px + 12, 54);
            m.scale(3f, 3f);
            g.drawItem(sel, 0, 0);
            m.popMatrix();
            Ui.bold(g, Ui.trim(sel.getName().getString(), pw - 80), px + 70, 58, 0xFFFFFFFF);
            Ui.text(g, Ui.trim(idOf(sel), pw - 80), px + 70, 70, Ui.MUTED);
        } else {
            Ui.text(g, "No item selected", px + 12, 66, Ui.MUTED);
        }

        Ui.text(g, "Starting price", px + 12, 108, Ui.TEXT);
        place(g, price, px + 12, 120, 100);
        double p = Money.parse(priceT);
        Ui.text(g, Double.isNaN(p) ? "" : "= " + Ui.money(p), px + 120, 126, Ui.GOOD);

        Ui.text(g, "Countdown (minutes)", px + 12, 150, Ui.TEXT);
        place(g, minutes, px + 12, 162, 56);
        for (int i = 0; i < PRESETS.length; i++) {
            int bx = px + 76 + i * 34;
            final int pv = PRESETS[i];
            String lbl = pv >= 60 ? "1h" : pv + "m";
            Ui.button(g, bx, 162, 30, 20, lbl, Ui.in(mx, my, bx, 162, 30, 20), minT.trim().equals(String.valueOf(pv)));
            hit(bx, 162, 30, 20, b -> { minT = String.valueOf(pv); minutes.setText(minT); });
        }

        Ui.text(g, "Bid counting", px + 12, 192, Ui.TEXT);
        Ui.button(g, px + 12, 204, pw - 24, 20, Auction.MODE_NAMES[bidMode], Ui.in(mx, my, px + 12, 204, pw - 24, 20), false);
        hit(px + 12, 204, pw - 24, 20, b -> bidMode = (bidMode + 1) % Auction.MODE_NAMES.length);

        if (!error.isEmpty()) Ui.text(g, Ui.trim(error, pw - 24), px + 12, 232, Ui.BAD);

        int by = H - 100;
        boolean running = Auction.S.active;
        Ui.button(g, px + 12, by, pw - 24, 22, running ? "Auction running..." : "Start auction",
                Ui.in(mx, my, px + 12, by, pw - 24, 22) && !running, !running);
        if (!running) hit(px + 12, by, pw - 24, 22, b -> startAuction());

        boolean has = Auction.exists();
        Ui.button(g, px + 12, by + 26, (pw - 30) / 2, 18, "End now", Ui.in(mx, my, px + 12, by + 26, (pw - 30) / 2, 18), false);
        hit(px + 12, by + 26, (pw - 30) / 2, 18, b -> Auction.endNow());
        Ui.button(g, px + 18 + (pw - 30) / 2, by + 26, (pw - 30) / 2, 18, "Clear", Ui.in(mx, my, px + 18 + (pw - 30) / 2, by + 26, (pw - 30) / 2, 18), false);
        hit(px + 18 + (pw - 30) / 2, by + 26, (pw - 30) / 2, 18, b -> Auction.clear());

        Ui.button(g, px + 12, by + 48, pw - 24, 18, "Copy announcement", Ui.in(mx, my, px + 12, by + 48, pw - 24, 18), false);
        hit(px + 12, by + 48, pw - 24, 18, b -> {
            if (!has) { error = "Start an auction first"; return; }
            String me = mc.player != null ? mc.player.getName().getString() : "me";
            mc.keyboard.setClipboard(Auction.announcement(me));
            error = "";
        });
    }

    @Override
    protected boolean onScroll(double mx, double my, double v) {
        if (mx < GX + COLS * CELL + 10) {
            rowScroll = Math.max(0, rowScroll + (v > 0 ? -1 : 1));
            return true;
        }
        return false;
    }

    @Override
    public void close() {
        Config.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
