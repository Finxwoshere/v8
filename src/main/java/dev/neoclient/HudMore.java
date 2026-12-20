package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Locale;

/** Newer HUD elements: Target Card, Session Pulse (FPS/ping graphs) and the Action Feed. */
public final class HudMore {
    private HudMore() {}

    // ------------------------------------------------------------------ Target Card
    public static final class Target extends Hud.Element {
        private String name = "", sub = "";
        private float hp = -1f, max = 0f, dist;
        private int armor;

        public Target() { super("target", "Target Card"); }

        public int w(MinecraftClient mc) { return 180; }
        public int h(MinecraftClient mc) { return 50; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            HitResult hr = mc.crosshairTarget;
            boolean has = false;
            if (mc.player != null && hr != null) {
                if (hr.getType() == HitResult.Type.ENTITY && hr instanceof EntityHitResult eh) {
                    Entity e = eh.getEntity();
                    name = e.getName().getString();
                    sub = e.getType().getName().getString();
                    dist = mc.player.distanceTo(e);
                    if (e instanceof LivingEntity le) { hp = le.getHealth(); max = le.getMaxHealth(); armor = le.getArmor(); }
                    else { hp = -1f; }
                    has = true;
                } else if (Config.I.targetBlocks && hr.getType() == HitResult.Type.BLOCK && hr instanceof BlockHitResult bh && mc.world != null) {
                    BlockPos bp = bh.getBlockPos();
                    name = mc.world.getBlockState(bp).getBlock().getName().getString();
                    sub = bp.getX() + ", " + bp.getY() + ", " + bp.getZ();
                    double dx = bp.getX() + 0.5 - mc.player.getX(), dy = bp.getY() + 0.5 - mc.player.getY(), dz = bp.getZ() + 0.5 - mc.player.getZ();
                    dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                    hp = -1f;
                    has = true;
                }
            }
            if (!has && editing) { name = "Zombie"; sub = "Zombie"; hp = 14f; max = 20f; armor = 6; dist = 4.2f; has = true; }
            float a = Anim.to("targetCard", has ? 1f : 0f, 12f, 0f);
            if (a < 0.03f || name.isEmpty()) return;

            int W = w(mc), H = h(mc);
            Ui.hudPanel(g, 0, 0, W, H, 5, (int) (0xC0 * a));
            Ui.rrect(g, 0, 0, 3, H, 1, Ui.mulAlpha(Ui.accent(), a));
            Ui.shadowBold(g, Ui.trim(name, W - 60), 9, 6, Ui.alpha(0xFFFFFF, (int) (255 * a)));
            String d = String.format(Locale.ROOT, "%.1fm", dist);
            Ui.shadow(g, d, W - 8 - Ui.width(d), 6, Ui.mulAlpha(Ui.MUTED, a));
            Ui.shadow(g, Ui.trim(sub, W - 18), 9, 18, Ui.mulAlpha(Ui.MUTED, a));
            if (hp >= 0f && max > 0f) {
                float f = Math.max(0f, Math.min(1f, hp / max));
                int bw = W - 18, col = Ui.lerp(0xFFFF4D4D, 0xFF4ADE80, f);
                Ui.rrect(g, 9, 31, bw, 6, 3, Ui.mulAlpha(0x40FFFFFF, a));
                Ui.rrect(g, 9, 31, Math.max(4, (int) (bw * f)), 6, 3, Ui.mulAlpha(col, a));
                String t = String.format(Locale.ROOT, "%.1f / %.0f", hp, max) + (armor > 0 ? "   Armor " + armor : "");
                Ui.shadow(g, t, 9, 39, Ui.mulAlpha(0xFFE5E7EB, a));
            }
        }
    }

    // ------------------------------------------------------------------ Session Pulse
    public static final class Pulse extends Hud.Element {
        private static final int N = 60;
        private final float[] fps = new float[N];
        private final int[] ping = new int[N];
        private long lastFps, lastPing;

        public Pulse() { super("pulse", "Session Pulse"); }

        public int w(MinecraftClient mc) { return 132; }
        public int h(MinecraftClient mc) { return Config.I.pulsePing ? 86 : 46; }

        private int latency(MinecraftClient mc) {
            ClientPlayNetworkHandler nh = mc.getNetworkHandler();
            if (nh == null || mc.player == null) return 0;
            PlayerListEntry e = nh.getPlayerListEntry(mc.player.getUuid());
            return e == null ? 0 : e.getLatency();
        }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            long now = System.currentTimeMillis();
            if (now - lastFps >= 250) {
                System.arraycopy(fps, 1, fps, 0, N - 1);
                fps[N - 1] = mc.getCurrentFps();
                lastFps = now;
            }
            if (now - lastPing >= 1000) {
                System.arraycopy(ping, 1, ping, 0, N - 1);
                ping[N - 1] = latency(mc);
                lastPing = now;
            }
            int W = w(mc);
            Ui.hudPanel(g, 0, 0, W, h(mc), 5, 0xB8);

            float cur = fps[N - 1], sum = 0, mn = Float.MAX_VALUE, mx = 1;
            int cnt = 0;
            for (float v : fps) if (v > 0) { sum += v; cnt++; mn = Math.min(mn, v); mx = Math.max(mx, v); }
            Ui.shadowBold(g, "FPS " + (int) cur, 7, 5, 0xFFFFFFFF);
            String avg = "avg " + (cnt == 0 ? 0 : (int) (sum / cnt)) + "  min " + (cnt == 0 ? 0 : (int) mn);
            Ui.shadow(g, avg, W - 7 - Ui.width(avg), 5, Ui.MUTED);
            bars(g, 7, 18, W - 14, 20, fps, mx, Ui.accent(), false);

            if (Config.I.pulsePing) {
                int pc = ping[N - 1], pm = 1;
                for (int v : ping) pm = Math.max(pm, v);
                int col = pc < 60 ? Ui.GOOD : pc < 130 ? 0xFFFFC83D : Ui.BAD;
                Ui.shadowBold(g, "PING " + pc + " ms", 7, 45, 0xFFFFFFFF);
                float[] pf = new float[N];
                for (int i = 0; i < N; i++) pf[i] = ping[i];
                bars(g, 7, 58, W - 14, 20, pf, Math.max(50, pm), col, true);
            }
        }

        private void bars(DrawContext g, int x, int y, int w, int h, float[] data, float max, int col, boolean colorByValue) {
            int bw = Math.max(1, w / N);
            for (int i = 0; i < N; i++) {
                float v = data[i];
                if (v <= 0 && !colorByValue) continue;
                int bh = Math.max(1, (int) (h * Math.min(1f, v / max)));
                int c = colorByValue ? (v < 60 ? Ui.GOOD : v < 130 ? 0xFFFFC83D : Ui.BAD) : col;
                int a = 90 + (int) (150 * i / (float) N);
                g.fill(x + i * bw, y + h - bh, x + i * bw + Math.max(1, bw - 1), y + h, Ui.alpha(c, a));
            }
            g.fill(x, y + h, x + w, y + h + 1, 0x30FFFFFF);
        }
    }

    // ------------------------------------------------------------------ Action Feed
    public static final class FeedEl extends Hud.Element {
        public FeedEl() { super("feed", "Action Feed"); }

        private List<Feed.E> visible() {
            List<Feed.E> out = new java.util.ArrayList<>();
            long now = System.currentTimeMillis();
            for (Feed.E e : Feed.LIST) {
                if (now - e.born > 7000) continue;
                out.add(e);
                if (out.size() >= Config.I.feedMax) break;
            }
            return out;
        }

        public int w(MinecraftClient mc) { return 190; }
        public int h(MinecraftClient mc) { return Math.max(1, Math.min(Config.I.feedMax, 6)) * 12 + 4; }

        public void draw(DrawContext g, MinecraftClient mc, boolean editing) {
            List<Feed.E> list = visible();
            long now = System.currentTimeMillis();
            if (list.isEmpty() && editing) {
                Ui.hudPanel(g, 0, 0, w(mc), 30, 4, 0x90);
                Ui.shadow(g, "Hit 4.5", 7, 4, 0xFFFFC27A);
                Ui.shadow(g, "+$1M from Steve", 7, 16, Ui.GOOD);
                return;
            }
            int y = 0;
            for (Feed.E e : list) {
                float age = (now - e.born) / 7000f;
                float in = Anim.ease((now - e.born) / 260f);
                float out = Math.min(1f, (1f - age) * 5f);
                float a = Math.min(in, out);
                int off = Math.round((1f - in) * -24f);
                int tw = Ui.width(e.text) + 14;
                Ui.hudPanel(g, off, y, tw, 12, 3, (int) (0x90 * a));
                g.fill(off, y + 2, off + 2, y + 10, Ui.mulAlpha(e.color, a));
                Ui.shadow(g, e.text, off + 7, y + 2, Ui.mulAlpha(e.color, a));
                y += 14;
            }
        }
    }
}
