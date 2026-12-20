package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Drag HUD elements around, scroll to scale them, right-click to show/hide them. */
public class HudEditorScreen extends Screen {
    private final Screen parent;
    private String drag;
    private float grabX, grabY;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("HUD Editor"));
        this.parent = parent;
    }

    public boolean shouldPause() { return false; }

    // no blur: keep the live world visible
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) { }

    private Hud.Element at(double mx, double my) {
        Hud.Element hit = null;
        for (Hud.Element e : Hud.ELEMENTS) {
            float[] b = Hud.BOUNDS.get(e.id);
            if (b != null && mx >= b[0] && mx <= b[0] + b[2] && my >= b[1] && my <= b[1] + b[3]) hit = e; // last = topmost
        }
        return hit;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0x55000000);
        Hud.drawAll(ctx, MinecraftClient.getInstance(), true);

        for (Hud.Element e : Hud.ELEMENTS) {
            float[] b = Hud.BOUNDS.get(e.id);
            if (b == null) continue;
            boolean on = Config.I.hud(e.id).enabled;
            boolean active = e.id.equals(drag) || at(mx, my) == e;
            int col = active ? Ui.accent() : on ? 0x99FFFFFF : 0x99F87171;
            int x = (int) b[0] - 2, y = (int) b[1] - 2, w = (int) b[2] + 4, h = (int) b[3] + 4;
            ctx.fill(x, y, x + w, y + 1, col);
            ctx.fill(x, y + h - 1, x + w, y + h, col);
            ctx.fill(x, y, x + 1, y + h, col);
            ctx.fill(x + w - 1, y, x + w, y + h, col);
            String label = e.title + (on ? "" : " (hidden)");
            Ui.shadow(ctx, label, x, Math.max(1, y - 10), col | 0xFF000000);
        }

        Ui.shadowCentered(ctx, "HUD Editor", width / 2, 8, 0xFFFFFFFF);
        Ui.shadowCentered(ctx, "Drag = move   Scroll = scale   Right-click = show/hide   Esc = save & close",
                width / 2, 20, 0xFFB3B3B3);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        Hud.Element hit = at(click.x(), click.y());
        if (hit != null) {
            if (click.button() == 1) {
                Config.HudPos p = Config.I.hud(hit.id);
                p.enabled = !p.enabled;
                Config.save();
            } else {
                float[] b = Hud.BOUNDS.get(hit.id);
                drag = hit.id;
                grabX = (float) click.x() - b[0];
                grabY = (float) click.y() - b[1];
            }
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (drag != null) {
            float[] b = Hud.BOUNDS.get(drag);
            if (b != null) {
                Config.HudPos p = Config.I.hud(drag);
                float freeW = Math.max(1f, width - b[2]), freeH = Math.max(1f, height - b[3]);
                p.ax = Math.max(0f, Math.min(1f, ((float) click.x() - grabX) / freeW));
                p.ay = Math.max(0f, Math.min(1f, ((float) click.y() - grabY) / freeH));
            }
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (drag != null) {
            drag = null;
            Config.save();
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        Hud.Element hit = at(mx, my);
        if (hit != null && v != 0) {
            Config.HudPos p = Config.I.hud(hit.id);
            p.scale = Math.max(0.4f, Math.min(4f, Math.round((p.scale + (v > 0 ? 0.1f : -0.1f)) * 10f) / 10f));
            Config.save();
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public void close() {
        Config.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
