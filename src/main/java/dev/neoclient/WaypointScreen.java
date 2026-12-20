package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.function.Consumer;

/** Waypoint manager: set coordinates, pick a dimension/color, and see live distance + Nether travel numbers. */
public class WaypointScreen extends GlassScreen {
    private static final int[] COLORS = {0xFF4D9DFF, 0xFF1DB954, 0xFFA66BFF, 0xFFFF5C7A, 0xFFFFA733, 0xFF2EE6D6, 0xFFFFFFFF};
    private static final int PER_PAGE = 5, ROW_H = 38, LIST_Y = 102;
    private static String nameT = "", xT = "", yT = "", zT = "";
    private static int dimIdx = 0, colorIdx = 0;

    private final Screen parent;
    private int page;
    private TextFieldWidget nameF, xF, yF, zF;

    public WaypointScreen(Screen parent) {
        super("Waypoints", 460, 340);
        this.parent = parent;
    }

    private TextFieldWidget mk(String placeholder, int maxLen, boolean numeric, String init, Consumer<String> sink) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, 0, 0, 50, 14, Text.literal(placeholder));
        f.setDrawsBackground(false);
        f.setPlaceholder(Text.literal(placeholder));
        f.setMaxLength(maxLen);
        if (numeric) f.setTextPredicate(s -> s.matches("-?\\d{0,9}"));
        f.setText(init);
        f.setChangedListener(sink);
        addDrawableChild(f);
        return f;
    }

    @Override
    protected void init() {
        nameF = mk("Name", 24, false, nameT, t -> nameT = t);
        xF = mk("X", 10, true, xT, t -> xT = t);
        yF = mk("Y", 10, true, yT, t -> yT = t);
        zF = mk("Z", 10, true, zT, t -> zT = t);
    }

    private void place(DrawContext g, TextFieldWidget f, int x, int y, int w) {
        Ui.field(g, x, y, w, 20, f.isFocused());
        f.setX(x + 6);
        f.setY(y + 6);
        f.setWidth(w - 12);
    }

    private static int parse(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    private void here() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        xF.setText(String.valueOf((int) Math.floor(mc.player.getX())));
        yF.setText(String.valueOf((int) Math.floor(mc.player.getY())));
        zF.setText(String.valueOf((int) Math.floor(mc.player.getZ())));
        int d = Waypoints.currentDim(mc);
        dimIdx = d == -1 ? 1 : d == 1 ? 2 : 0;
    }

    private void add() {
        Waypoints.Waypoint w = new Waypoints.Waypoint();
        w.name = nameT.isBlank() ? "Waypoint " + (Waypoints.LIST.size() + 1) : nameT.trim();
        w.x = parse(xT);
        w.y = parse(yT);
        w.z = parse(zT);
        w.dim = Waypoints.DIM_IDS[dimIdx];
        w.color = COLORS[colorIdx];
        Waypoints.LIST.add(w);
        Waypoints.save();
        nameF.setText("");
        page = (Waypoints.LIST.size() - 1) / PER_PAGE;
    }

    @Override
    protected void drawContent(DrawContext g, double mx, double my, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Ui.windowBg(g, 0, 0, W, H, 12);
        Ui.bold(g, "Waypoints", 16, 14, 0xFFFFFFFF);
        Ui.text(g, "Overworld coords / 8 = Nether coords", 16, 26, Ui.MUTED);

        Ui.button(g, W - 76, 12, 60, 20, "Done", Ui.in(mx, my, W - 76, 12, 60, 20), false);
        hit(W - 76, 12, 60, 20, b -> close());

        // form
        place(g, nameF, 16, 44, 140);
        place(g, xF, 160, 44, 60);
        place(g, yF, 224, 44, 50);
        place(g, zF, 278, 44, 60);
        Ui.button(g, 342, 44, 60, 20, "Here", Ui.in(mx, my, 342, 44, 60, 20), false);
        hit(342, 44, 60, 20, b -> here());

        Ui.button(g, 16, 70, 130, 20, "Dim: " + Waypoints.DIM_NAMES[dimIdx], Ui.in(mx, my, 16, 70, 130, 20), false);
        hit(16, 70, 130, 20, b -> dimIdx = (dimIdx + 1) % Waypoints.DIM_NAMES.length);

        Ui.button(g, 150, 70, 100, 20, "Color", Ui.in(mx, my, 150, 70, 100, 20), false);
        Ui.rrect(g, 150 + 70, 70 + 5, 10, 10, 3, COLORS[colorIdx]);
        hit(150, 70, 100, 20, b -> colorIdx = (colorIdx + 1) % COLORS.length);

        Ui.button(g, 254, 70, 80, 20, "Add", Ui.in(mx, my, 254, 70, 80, 20), true);
        hit(254, 70, 80, 20, b -> add());

        // list
        List<Waypoints.Waypoint> all = Waypoints.LIST;
        int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));

        if (all.isEmpty()) {
            Ui.centered(g, "No waypoints yet. Fill in the coordinates above and press Add.", W / 2, LIST_Y + 40, Ui.MUTED);
        }

        for (int k = 0; k < PER_PAGE; k++) {
            int idx = page * PER_PAGE + k;
            if (idx >= all.size()) break;
            Waypoints.Waypoint w = all.get(idx);
            int y = LIST_Y + k * ROW_H;

            Ui.rrect(g, 15, y - 1, W - 30, ROW_H - 4, 7, 0x30FFFFFF);
            Ui.rrect(g, 16, y, W - 32, ROW_H - 6, 6, 0xB0101319);
            Ui.rrect(g, 24, y + 5, 8, 8, 2, w.color | 0xFF000000);

            Ui.bold(g, w.name, 38, y + 4, 0xFFFFFFFF);
            String coords = Waypoints.dimName(w.dim) + "  " + w.x + " " + w.y + " " + w.z;
            Ui.text(g, coords, 38 + Ui.widthBold(w.name) + 10, y + 4, Ui.MUTED);

            String[] d = Waypoints.describe(w, mc);
            int textW = W - 32 - 22 - 108;
            Ui.text(g, Ui.trim(d[0], textW), 38, y + 14, 0xFFD5DAE3);
            if (!d[1].isEmpty()) Ui.text(g, Ui.trim(d[1], textW), 38, y + 24, Ui.MUTED);

            int delX = W - 72, visX = W - 124;
            Ui.button(g, visX, y + 8, 48, 16, w.visible ? "Hide" : "Show", Ui.in(mx, my, visX, y + 8, 48, 16), false);
            hit(visX, y + 8, 48, 16, b -> { w.visible = !w.visible; Waypoints.save(); });
            Ui.button(g, delX, y + 8, 48, 16, "Delete", Ui.in(mx, my, delX, y + 8, 48, 16), false);
            hit(delX, y + 8, 48, 16, b -> { Waypoints.LIST.remove(w); Waypoints.save(); });
        }

        // pagination
        int py = H - 30;
        Ui.button(g, W / 2 - 60, py, 28, 18, "<", Ui.in(mx, my, W / 2 - 60, py, 28, 18), false);
        hit(W / 2 - 60, py, 28, 18, b -> page = Math.max(0, page - 1));
        Ui.centered(g, (page + 1) + " / " + pages, W / 2, py + 5, Ui.TEXT);
        Ui.button(g, W / 2 + 32, py, 28, 18, ">", Ui.in(mx, my, W / 2 + 32, py, 28, 18), false);
        hit(W / 2 + 32, py, 28, 18, b -> page = page + 1);
    }

    @Override
    public void close() {
        Waypoints.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
