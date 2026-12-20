package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Per-module keybinds. Polls the bound GLFW keys each tick (only while no screen is open). */
public final class ModuleKeys {
    private static final Map<String, Boolean> DOWN = new HashMap<>();
    private static final Set<String> EDGES = new HashSet<>();

    private ModuleKeys() {}

    public static boolean down(String module) { return DOWN.getOrDefault(module, false); }

    /** True once per key press (rising edge); consumed by the caller. */
    public static boolean consumeEdge(String module) { return EDGES.remove(module); }

    public static int keyOf(String module) { return Config.I.binds.getOrDefault(module, 0); }

    public static void tick(MinecraftClient mc) {
        Modules.init();
        EDGES.clear();
        long handle = GLFW.glfwGetCurrentContext();
        for (Modules.Module m : Modules.ALL) {
            if (!m.bindable()) continue;
            int key = keyOf(m.name);
            boolean d = key > 0 && handle != 0 && mc.currentScreen == null && mc.player != null
                    && GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS;
            boolean was = DOWN.getOrDefault(m.name, false);
            DOWN.put(m.name, d);
            if (!d || was) continue;
            EDGES.add(m.name);
            if (m.hold) continue;                       // consumers (zoom/freelook) read down()/edges themselves
            if (m.press != null) {
                m.press.run();
            } else if (m.on != null) {
                boolean now = !m.on.getAsBoolean();
                m.setOn.accept(now);
                Config.save();
                Sfx.toggle(now);
                mc.inGameHud.setOverlayMessage(Text.literal(m.name + ": " + (now ? "ON" : "OFF")), false);
                if (Config.I.feedModules) Feed.push(m.name + (now ? " ON" : " OFF"), now ? Ui.GOOD : Ui.MUTED);
            }
        }
    }
}
