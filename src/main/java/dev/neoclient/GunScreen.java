package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Gun cosmetics: pick an inventory item, pick a gun, tune the animation, watch the live preview. Saved per item. */
public class GunScreen extends GlassScreen {
    private static String sel = "";
    private static String lastGun = GunFx.DEFS[0].id;
    private final Screen parent;
    private final GunFx.State prev = new GunFx.State();
    private final Config.GunCfg temp = new Config.GunCfg();
    private final List<ItemStack> inv = new ArrayList<>();
    private String msg = "";

    public GunScreen(Screen parent) {
        super("Gun Cosmetics", 640, 392);
        this.parent = parent;
        prev.start(1);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            Set<String> seen = new LinkedHashSet<>();
            for (int i = 0; i < 36; i++) {
                ItemStack st = mc.player.getInventory().getStack(i);
                if (st.isEmpty()) continue;
                if (seen.add(Registries.ITEM.getId(st.getItem()).toString())) inv.add(st);
            }
            ItemStack hand = mc.player.getMainHandStack();
            if (sel.isEmpty() && !hand.isEmpty()) sel = Registries.ITEM.getId(hand.getItem()).toString();
        }
    }

    private static String idOf(ItemStack s) { return Registries.ITEM.getId(s.getItem()).toString(); }

    private void slider(DrawContext g, double mx, double my, int x, int y, int w, String label, double min, double max, double step,
                        String fmt, DoubleSupplier get, DoubleConsumer set, boolean enabled) {
        double v = get.getAsDouble();
        float f = (float) Math.max(0, Math.min(1, (v - min) / (max - min)));
        int tx = x + w * 44 / 100, tw = w * 36 / 100;
        Ui.text(g, Ui.trim(label, tx - x - 4), x, y + 3, enabled ? 0xFFD5DAE3 : Ui.MUTED);
        Ui.rrect(g, tx, y + 5, tw, 5, 2, 0x30FFFFFF);
        Ui.rrect(g, tx, y + 5, Math.max(5, (int) (tw * f)), 5, 2, enabled ? Ui.accent() : 0xFF4B5160);
        Ui.rrect(g, tx + (int) (tw * f) - 3, y + 3, 7, 9, 3, 0xFFFFFFFF);
        String val = String.format(Locale.ROOT, fmt, v);
        Ui.text(g, val, x + w - Ui.width(val), y + 3, Ui.TEXT);
        if (enabled) hitDrag(tx - 3, y, tw + 6, 16, lx -> {
            double t = Math.max(0, Math.min(1, (lx - tx) / tw));
            double nv = min + t * (max - min);
            nv = Math.round((nv - min) / step) * step + min;
            set.accept(Math.max(min, Math.min(max, nv)));
        });
    }

    private void toggle(DrawContext g, double mx, double my, int x, int y, int w, String label, boolean on, Runnable flip, boolean enabled) {
        Ui.text(g, label, x, y + 3, enabled ? 0xFFD5DAE3 : Ui.MUTED);
        Ui.pill(g, x + w - 28, y + 2, 28, 12, on && enabled);
        if (enabled) hit(x, y, w, 16, b -> flip.run());
    }

    @Override
    protected void drawContent(DrawContext g, double mx, double my, float delta) {
        Ui.windowBg(g, 0, 0, W, H, 12);
        Ui.bold(g, "Gun Cosmetics", 16, 13, 0xFFFFFFFF);
        Ui.text(g, "Client-side only. Assign a gun look to an item - it plays when you hold it.", 16, 26, Ui.MUTED);

        Ui.button(g, W - 76, 12, 60, 20, "Back", Ui.in(mx, my, W - 76, 12, 60, 20), false);
        hit(W - 76, 12, 60, 20, b -> close());
        Ui.pill(g, W - 130, 16, 28, 12, Config.I.gunsEnabled);
        Ui.text(g, "On", W - 146, 18, Ui.MUTED);
        hit(W - 148, 12, 50, 20, b -> Config.I.gunsEnabled = !Config.I.gunsEnabled);

        Config.GunCfg cfg = sel.isEmpty() ? null : Config.I.guns.get(sel);
        boolean has = cfg != null;

        // ------------------------------------------------ left: inventory items
        Ui.bold(g, "1  Item", 16, 46, 0xFFFFFFFF);
        int cols = 6, cell = 28, gx = 16, gy = 62;
        for (int i = 0; i < inv.size() && i < 36; i++) {
            ItemStack st = inv.get(i);
            int x = gx + (i % cols) * cell, y = gy + (i / cols) * cell;
            String id = idOf(st);
            boolean hv = Ui.in(mx, my, x, y, cell - 2, cell - 2), s = id.equals(sel);
            Ui.rrect(g, x, y, cell - 2, cell - 2, 5, s ? Ui.alpha(Ui.accent(), 0x90) : hv ? 0x34FFFFFF : 0x14FFFFFF);
            g.drawItem(st, x + 4, y + 4);
            if (Config.I.guns.containsKey(id)) Ui.rrect(g, x + cell - 9, y + 2, 5, 5, 2, 0xFF4ADE80);
            hit(x, y, cell - 2, cell - 2, b -> { sel = id; msg = ""; prev.start(1); });
        }
        if (inv.isEmpty()) Ui.text(g, "Inventory is empty", 16, 66, Ui.MUTED);
        MinecraftClient mc = MinecraftClient.getInstance();
        Ui.button(g, 16, 62 + 6 * cell + 4, 6 * cell - 2, 18, "Use held item", Ui.in(mx, my, 16, 62 + 6 * cell + 4, 6 * cell - 2, 18), false);
        hit(16, 62 + 6 * cell + 4, 6 * cell - 2, 18, b -> {
            if (mc.player != null && !mc.player.getMainHandStack().isEmpty()) sel = idOf(mc.player.getMainHandStack());
        });
        if (!sel.isEmpty()) {
            String name = Registries.ITEM.get(net.minecraft.util.Identifier.of(sel)).getName().getString();
            Ui.text(g, Ui.trim("Selected: " + name, 6 * cell - 2), 16, 62 + 6 * cell + 28, Ui.TEXT);
        }
        if (has) {
            Ui.button(g, 16, 62 + 6 * cell + 44, 6 * cell - 2, 18, "Unassign this item", Ui.in(mx, my, 16, 62 + 6 * cell + 44, 6 * cell - 2, 18), false);
            hit(16, 62 + 6 * cell + 44, 6 * cell - 2, 18, b -> { Config.I.guns.remove(sel); Config.save(); });
        }

        // ------------------------------------------------ middle: gun selector + animation
        int mxp = 196;
        Ui.bold(g, "2  Gun", mxp, 46, 0xFFFFFFFF);
        for (int i = 0; i < GunFx.DEFS.length; i++) {
            GunFx.Def d = GunFx.DEFS[i];
            int x = mxp + (i % 2) * 104, y = 62 + (i / 2) * 58;
            boolean chosen = has ? cfg.gun.equals(d.id) : lastGun.equals(d.id);
            boolean hv = Ui.in(mx, my, x, y, 100, 54);
            Ui.rrect(g, x - 1, y - 1, 102, 56, 8, chosen ? Ui.accent() : 0x30FFFFFF);
            Ui.rrect(g, x, y, 100, 54, 7, Ui.cardBase());
            Ui.rrect(g, x, y, 100, 54, 7, hv ? 0x24FFFFFF : 0x10FFFFFF);
            GunFx.draw(g, d, temp, new GunFx.State(), x + (100 - d.w) / 2, y + 12, 1, 0f, false);
            Ui.text(g, d.name, x + 6, y + 3, 0xFFFFFFFF);
            hit(x, y, 100, 54, b -> {
                lastGun = d.id;
                if (sel.isEmpty()) { msg = "Pick an item first"; return; }
                Config.GunCfg c = Config.I.guns.computeIfAbsent(sel, k -> new Config.GunCfg());
                c.gun = d.id;
                Config.save();
                prev.start(1);
                msg = "";
            });
        }

        Ui.bold(g, "3  Animation", mxp, 242, 0xFFFFFFFF);
        Config.GunCfg e = has ? cfg : temp;
        int sw2 = 204, y0 = 260;
        Ui.text(g, "Preset", mxp, y0 + 3, has ? 0xFFD5DAE3 : Ui.MUTED);
        Ui.button(g, mxp + sw2 * 44 / 100, y0, sw2 * 56 / 100, 15, GunFx.PRESETS[e.preset], has && Ui.in(mx, my, mxp + sw2 * 44 / 100, y0, sw2 * 56 / 100, 15), false);
        if (has) hit(mxp + sw2 * 44 / 100, y0, sw2 * 56 / 100, 15, b -> { e.preset = (e.preset + (b == 1 ? 3 : 1)) % 4; Config.save(); prev.start(1); });
        slider(g, mx, my, mxp, y0 + 20, sw2, "Draw time", 150, 1500, 25, "%.0f ms", () -> e.drawMs, v -> e.drawMs = (int) v, has);
        slider(g, mx, my, mxp, y0 + 38, sw2, "Rotation", 0, 70, 1, "%.0f\u00B0", () -> e.rot, v -> e.rot = (float) v, has);
        slider(g, mx, my, mxp, y0 + 56, sw2, "Offset X", -60, 60, 1, "%.0f", () -> e.ox, v -> e.ox = (float) v, has);
        slider(g, mx, my, mxp, y0 + 74, sw2, "Offset Y", -60, 60, 1, "%.0f", () -> e.oy, v -> e.oy = (float) v, has);
        slider(g, mx, my, mxp, y0 + 92, sw2, "Size", 0.5, 2.0, 0.25, "%.2fx", () -> e.scale, v -> e.scale = (float) v, has);

        // ------------------------------------------------ right: live preview + sound
        int rx = 416, rw = W - rx - 16;
        Ui.bold(g, "Live preview", rx, 46, 0xFFFFFFFF);
        Ui.rrect(g, rx - 1, 61, rw + 2, 122, 9, 0x34FFFFFF);
        Ui.rrect(g, rx, 62, rw, 120, 8, 0xE0080A0E);
        GunFx.Def pd = GunFx.def(has ? cfg.gun : lastGun);
        int pu = Math.max(1, Math.round(2f * (has ? cfg.scale : 1f)));
        GunFx.draw(g, pd, e, prev, rx + (rw - pd.w * pu) / 2, 62 + (120 - pd.h * pu) / 2 + 6, pu, 0f, false);
        Ui.text(g, pd.name + "  -  " + pd.desc, rx + 6, 66, Ui.MUTED);

        int bw = (rw - 8) / 3, by = 190;
        String[] lbl = {"Draw", "Rack", "Inspect"};
        for (int i = 0; i < 3; i++) {
            final int ph = i == 0 ? 1 : i == 1 ? 2 : 3;
            int bx = rx + i * (bw + 4);
            Ui.button(g, bx, by, bw, 18, lbl[i], Ui.in(mx, my, bx, by, bw, 18), false);
            hit(bx, by, bw, 18, b -> prev.start(ph));
        }
        toggle(g, mx, my, rx, by + 24, rw, "Loop preview", prev.loop, () -> prev.loop = !prev.loop, true);

        Ui.bold(g, "4  Behaviour & sound", rx, 246, 0xFFFFFFFF);
        toggle(g, mx, my, rx, 264, rw, "Rack gun after draw", e.cock, () -> { e.cock = !e.cock; Config.save(); }, has);
        toggle(g, mx, my, rx, 282, rw, "Inspect animation", e.inspect, () -> { e.inspect = !e.inspect; Config.save(); }, has);
        toggle(g, mx, my, rx, 300, rw, "Gun sounds", e.sound, () -> { e.sound = !e.sound; Config.save(); }, has);
        slider(g, mx, my, rx, 320, rw, "Volume", 0, 100, 5, "%.0f%%", () -> e.volume, v -> e.volume = (int) v, has);
        Ui.text(g, "Inspect key: see Gun Cosmetics module keybind (default V)", rx, 342, Ui.MUTED);

        if (!msg.isEmpty()) Ui.text(g, msg, 16, H - 20, Ui.BAD);
        else if (!has) Ui.text(g, sel.isEmpty() ? "Pick an item, then pick a gun." : "Pick a gun to assign it to this item.", 16, H - 20, Ui.MUTED);
        else Ui.text(g, "Saved automatically for this item.", 16, H - 20, Ui.GOOD);
    }

    @Override
    protected void onRelease() { Config.save(); }

    @Override
    public void close() {
        Config.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
