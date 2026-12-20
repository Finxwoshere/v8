package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;

/**
 * Freecam + Freelook.
 *
 * The real player stays the camera entity (so the game keeps predicting your movement locally - no rubber-banding),
 * and CameraMixin overrides the camera position/rotation EVERY FRAME from the state kept here. Nothing depends on
 * tick interpolation, so there is no jitter, and no FOV/eye-height easing when switching.
 *
 *  FREECAM  - noclip fly camera, movement keys are redirected to the camera, the player stands still.
 *  FREELOOK - orbit camera around the player. With "360 movement" the movement keys are relative to the camera and
 *             the player turns toward the direction of travel (smoothly or instantly).
 */
public final class CameraControl {
    public enum Mode { NONE, FREECAM, FREELOOK }

    private static Mode mode = Mode.NONE;
    private static ClientPlayerEntity owner;
    private static Perspective saved = Perspective.FIRST_PERSON;

    private static float yaw, pitch, tYaw, tPitch;     // rendered angles + mouse-driven targets
    private static double x, y, z, vx, vy, vz;         // freecam position + velocity
    private static float inF, inS, inU;                // freecam input sampled each tick
    private static boolean inBoost;
    private static float eyeSmooth = 1.62f;            // freelook pivot height
    private static float lookDist = 4f;
    private static long lastNanos;
    private static boolean returning;                  // freelook: easing back to the original view

    private CameraControl() {}

    public static Mode mode() { return mode; }
    public static boolean owns(Entity e) { return mode != Mode.NONE && owner != null && e == owner; }
    public static float yaw() { return yaw; }
    public static float pitch() { return pitch; }
    public static double x() { return x; }
    public static double y() { return y; }
    public static double z() { return z; }
    public static float lookDistance() { return lookDist; }

    // ------------------------------------------------------------ start / stop
    public static void toggleFreecam(MinecraftClient mc) {
        if (mode == Mode.FREECAM) { stop(mc); return; }
        if (!Config.I.freecamEnabled) return;
        if (mode != Mode.NONE) stop(mc);
        start(mc, Mode.FREECAM);
    }

    public static void startFreelook(MinecraftClient mc) {
        if (Config.I.freelookEnabled && mode == Mode.NONE) start(mc, Mode.FREELOOK);
    }

    public static void stopFreelook(MinecraftClient mc) {
        if (mode != Mode.FREELOOK || returning) return;
        if (Config.I.freelookSmoothReturn && mc.player != null) { returning = true; return; }   // eased in frame()
        stop(mc);
    }

    /** Emergency reset: drops any camera override, zoom and sensitivity change. */
    public static void hardReset(MinecraftClient mc) {
        stop(mc);
        returning = false;
        ZoomControl.setActive(false);
        ZoomControl.snapReset();
    }

    public static void toggleFreelook(MinecraftClient mc) {
        if (mode == Mode.FREELOOK) { if (returning) return; stopFreelook(mc); } else startFreelook(mc);
    }

    private static void start(MinecraftClient mc, Mode m) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;

        owner = p;
        saved = mc.options.getPerspective();
        yaw = tYaw = p.getYaw();
        pitch = tPitch = p.getPitch();
        x = p.getX();
        y = p.getEyeY();
        z = p.getZ();
        vx = vy = vz = 0;
        eyeSmooth = (float) (p.getEyeY() - p.getY());
        lookDist = Config.I.freelookDistance;
        inF = inS = inU = 0;
        inBoost = false;
        lastNanos = System.nanoTime();

        // Third person for both modes: keeps the player model visible and hides the first-person hand.
        boolean front = m == Mode.FREELOOK && Config.I.freelookFront;
        mc.options.setPerspective(front ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
        mode = m;
        returning = false;
    }

    public static void stop(MinecraftClient mc) {
        if (mode == Mode.NONE) return;
        mode = Mode.NONE;
        returning = false;
        owner = null;
        mc.options.setPerspective(saved);
    }

    // ------------------------------------------------------------ per tick
    private static float b(KeyBinding k) { return k.isPressed() ? 1f : 0f; }

    /** START of every client tick: sample + redirect movement keys. */
    public static void tickStart(MinecraftClient mc) {
        if (mode == Mode.NONE) return;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || p != owner) {
            stop(mc); // death, dimension change, disconnect...
            return;
        }
        GameOptions o = mc.options;

        if (mc.currentScreen != null || returning) {
            inF = inS = inU = 0;
            inBoost = false;
            return;
        }

        if (mode == Mode.FREECAM) {
            KeyBinding.updatePressedStates(); // sync with the real key state, then read it
            inF = b(o.forwardKey) - b(o.backKey);
            inS = b(o.rightKey) - b(o.leftKey);
            inU = b(o.jumpKey) - b(o.sneakKey);
            inBoost = o.sprintKey.isPressed();

            // the real player must not react
            KeyBinding[] block = {o.forwardKey, o.backKey, o.leftKey, o.rightKey, o.jumpKey, o.sneakKey, o.sprintKey,
                    o.attackKey, o.useKey};
            for (KeyBinding k : block) k.setPressed(false);
            while (o.attackKey.wasPressed()) { }
            while (o.useKey.wasPressed()) { }
        } else if (Config.I.freelookTurn != 0) {
            KeyBinding.updatePressedStates();
            float f = b(o.forwardKey) - b(o.backKey);
            float s = b(o.rightKey) - b(o.leftKey);
            if (f != 0 || s != 0) {
                double yr = Math.toRadians(yaw + (Config.I.freelookFront ? 180f : 0f));
                double dx = -Math.sin(yr) * f - Math.cos(yr) * s;
                double dz = Math.cos(yr) * f - Math.sin(yr) * s;
                float desired = (float) Math.toDegrees(Math.atan2(-dx, dz));

                // turn the player BEFORE this tick's movement, so facing and walking direction always agree
                float cur = p.getYaw();
                float maxStep = Config.I.freelookTurn == 2 ? 180f : 55f;
                p.setYaw(cur + MathHelper.clamp(MathHelper.wrapDegrees(desired - cur), -maxStep, maxStep));

                o.forwardKey.setPressed(true);   // always walk "forward"
                o.backKey.setPressed(false);
                o.leftKey.setPressed(false);
                o.rightKey.setPressed(false);
            }
        }
    }

    // ------------------------------------------------------------ per frame (called from CameraMixin)
    public static void frame() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, Math.max(0, (now - lastNanos) / 1e9));
        lastNanos = now;
        if (dt <= 0) return;

        boolean fc = mode == Mode.FREECAM;
        if (returning) {
            ClientPlayerEntity rp = MinecraftClient.getInstance().player;
            if (rp == null) { stop(MinecraftClient.getInstance()); return; }
            float k = (float) (1 - Math.exp(-dt * 13));
            yaw += MathHelper.wrapDegrees(rp.getYaw() - yaw) * k;
            pitch += (rp.getPitch() - pitch) * k;
            tYaw = yaw; tPitch = pitch;
            float eye = (float) (rp.getEyeY() - rp.getY());
            eyeSmooth += (eye - eyeSmooth) * (float) (1 - Math.exp(-dt * 18));
            lookDist += (0.3f - lookDist) * k;
            if (Math.abs(MathHelper.wrapDegrees(rp.getYaw() - yaw)) < 0.8f && Math.abs(rp.getPitch() - pitch) < 0.8f || lookDist < 0.6f) {
                stop(MinecraftClient.getInstance());
            }
            return;
        }
        boolean smoothMouse = fc ? Config.I.freecamSmoothMouse : Config.I.freelookSmoothMouse;
        int rate = fc ? Config.I.freecamMouseSmooth : Config.I.freelookMouseSmooth;
        if (smoothMouse) {
            float k = (float) (1 - Math.exp(-dt * rate));
            yaw += (tYaw - yaw) * k;
            pitch += (tPitch - pitch) * k;
        } else {
            yaw = tYaw;
            pitch = tPitch;
        }

        if (fc) {
            double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
            double fx = -Math.sin(yr) * Math.cos(pr), fy = -Math.sin(pr), fz = Math.cos(yr) * Math.cos(pr);
            double rx = -Math.cos(yr), rz = -Math.sin(yr);
            double mx = fx * inF + rx * inS, my = fy * inF + inU, mz = fz * inF + rz * inS;
            double len = Math.sqrt(mx * mx + my * my + mz * mz);
            double speed = Config.I.freecamSpeed * 20.0 * (inBoost ? Config.I.freecamBoost : 1);
            double tx = 0, ty = 0, tz = 0;
            if (len > 1e-6) { tx = mx / len * speed; ty = my / len * speed; tz = mz / len * speed; }
            if (Config.I.freecamSmoothMove) {
                double k = 1 - Math.exp(-dt * Config.I.freecamAccel);
                vx += (tx - vx) * k;
                vy += (ty - vy) * k;
                vz += (tz - vz) * k;
            } else {                       // instant: full speed immediately, stops immediately
                vx = tx; vy = ty; vz = tz;
            }
            x += vx * dt;
            y += vy * dt;
            z += vz * dt;
        } else if (mode == Mode.FREELOOK) {
            ClientPlayerEntity p = MinecraftClient.getInstance().player;
            if (p != null) {
                float eye = (float) (p.getEyeY() - p.getY());
                eyeSmooth += (eye - eyeSmooth) * (float) (1 - Math.exp(-dt * 18));
            }
        }
    }

    public static double pivotX(float tp) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        return p == null ? 0 : MathHelper.lerp(tp, p.lastX, p.getX());
    }

    public static double pivotY(float tp) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        return p == null ? 0 : MathHelper.lerp(tp, p.lastY, p.getY()) + eyeSmooth;
    }

    public static double pivotZ(float tp) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        return p == null ? 0 : MathHelper.lerp(tp, p.lastZ, p.getZ());
    }

    // ------------------------------------------------------------ input hooks (called from mixins)
    /** Mouse look. Returns true if consumed (the real player must not turn). */
    public static boolean look(double dx, double dy) {
        if (mode == Mode.NONE || returning) return false;
        boolean fc = mode == Mode.FREECAM;
        float sens = fc ? Config.I.freecamSens : Config.I.freelookSens;
        boolean invert = fc ? Config.I.freecamInvertY : Config.I.freelookInvertY;
        tYaw += (float) (dx * 0.15 * sens);
        tPitch = MathHelper.clamp(tPitch + (float) (dy * 0.15 * sens) * (invert ? -1f : 1f), -90f, 90f);
        return true;
    }

    /** Scroll wheel: zoom level while zooming, else freecam speed / freelook distance. Returns true if consumed. */
    public static boolean onScroll(double vertical) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.currentScreen != null || vertical == 0) return false;
        if (ZoomControl.onScroll(vertical)) return true;
        if (mode == Mode.NONE) return false;
        if (mode == Mode.FREECAM && Config.I.freecamScroll) {
            float f = vertical > 0 ? 1.2f : 1f / 1.2f;
            Config.I.freecamSpeed = MathHelper.clamp(Config.I.freecamSpeed * f, 0.05f, 12f);
            mc.inGameHud.setOverlayMessage(
                    Text.literal(String.format(Locale.ROOT, "Freecam speed: %.2f", Config.I.freecamSpeed)), false);
            return true;
        }
        if (mode == Mode.FREELOOK) {
            lookDist = MathHelper.clamp(lookDist + (vertical > 0 ? -0.5f : 0.5f), 1.5f, 10f);
            Config.I.freelookDistance = lookDist;
            mc.inGameHud.setOverlayMessage(
                    Text.literal(String.format(Locale.ROOT, "Freelook distance: %.1f", lookDist)), false);
            return true;
        }
        return false;
    }
}
