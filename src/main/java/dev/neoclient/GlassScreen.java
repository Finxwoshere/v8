package dev.neoclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * Base for the custom (non-vanilla-button) screens. Draws in a fixed logical size that is scaled to fit the window,
 * shows Minecraft's real background blur behind it, and uses immediate-mode hit regions so drawing and clicking can
 * never disagree about where a control is.
 */
public abstract class GlassScreen extends Screen {
    private static final class Hit {
        final int x, y, w, h;
        final IntConsumer click;
        final DoubleConsumer drag;
        Hit(int x, int y, int w, int h, IntConsumer click, DoubleConsumer drag) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.click = click; this.drag = drag;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private DoubleConsumer activeDrag;
    private boolean allowBg;
    protected long openedAt = System.nanoTime();
    protected final int W, H;
    protected float s = 1f;
    protected float ox, oy;

    protected GlassScreen(String title, int w, int h) {
        super(Text.literal(title));
        this.W = w;
        this.H = h;
    }

    public boolean shouldPause() { return false; }

    /**
     * Scale so that one logical pixel is a WHOLE number of device pixels (no fractional scaling = crisp text/edges),
     * and position the window on a device-pixel boundary.
     */
    protected void layout() {
        var win = net.minecraft.client.MinecraftClient.getInstance().getWindow();
        double gs = Math.max(1.0, (double) win.getFramebufferWidth() / Math.max(1, win.getScaledWidth()));
        float raw = Math.min(1.0f, Math.min((width - 12f) / W, (height - 12f) / H));
        s = (float) (Math.max(1.0, Math.floor(raw * gs)) / gs);
        ox = (float) (Math.round((width - W * s) / 2.0 * gs) / gs);
        oy = (float) (Math.round((height - H * s) / 2.0 * gs) / gs);
    }

    protected double lx(double x) { return (x - ox) / s; }
    protected double ly(double y) { return (y - oy) / s; }

    // Only draws when we ask for it (see render), so the blur is applied exactly once and underneath our panels.
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (!allowBg) return;
        if (Config.I.glassEnabled && Config.I.glassBlur) super.renderBackground(context, mouseX, mouseY, deltaTicks);
        else context.fill(0, 0, width, height, 0x66000000);
    }

    protected abstract void drawContent(DrawContext g, double mx, double my, float delta);

    protected void onRelease() { }
    protected boolean onScroll(double mx, double my, double v) { return false; }
    /** Raw key press (GLFW key code). Return true to consume. */
    protected boolean onKey(int key) { return false; }

    protected void hit(int x, int y, int w, int h, IntConsumer click) { hits.add(new Hit(x, y, w, h, click, null)); }
    protected void hitDrag(int x, int y, int w, int h, DoubleConsumer drag) { hits.add(new Hit(x, y, w, h, b -> { }, drag)); }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        Anim.frame();
        Sfx.pump();
        Ui.tickAccent(net.minecraft.client.MinecraftClient.getInstance());
        layout();
        allowBg = true;
        renderBackground(g, mx, my, delta);
        allowBg = false;

        double lmx = lx(mx), lmy = ly(my);
        hits.clear();

        float t = Math.min(1f, (System.nanoTime() - openedAt) / 190_000_000f);
        float e = Config.I.animations ? Anim.back(t) : 1f;
        float sa = s * (0.9f + 0.1f * e);

        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(ox + W * s / 2f, oy + H * s / 2f);
        m.scale(sa, sa);
        m.translate(-W / 2f, -H / 2f);
        drawContent(g, lmx, lmy, delta);
        super.render(g, (int) lmx, (int) lmy, delta); // text fields etc.
        m.popMatrix();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        layout();
        double x = lx(click.x()), y = ly(click.y());
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && x < h.x + h.w && y >= h.y && y < h.y + h.h) {
                setFocused(null);
                Sfx.click();
                if (h.drag != null) {
                    activeDrag = h.drag;
                    h.drag.accept(x);
                } else {
                    h.click.accept(click.button());
                }
                return true;
            }
        }
        return super.mouseClicked(new Click(x, y, click.buttonInfo()), doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        layout();
        if (activeDrag != null) {
            activeDrag.accept(lx(click.x()));
            return true;
        }
        return super.mouseDragged(new Click(lx(click.x()), ly(click.y()), click.buttonInfo()), dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        layout();
        if (activeDrag != null) {
            activeDrag = null;
            onRelease();
            return true;
        }
        return super.mouseReleased(new Click(lx(click.x()), ly(click.y()), click.buttonInfo()));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        layout();
        if (onScroll(lx(mx), ly(my), v)) return true;
        return super.mouseScrolled(lx(mx), ly(my), h, v);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (onKey(input.key())) return true;
        return super.keyPressed(input);
    }

    @Override
    public void removed() {
        Config.save();
    }
}
