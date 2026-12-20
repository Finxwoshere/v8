package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

/** Projects world positions to HUD (scaled GUI) coordinates through the current camera. */
public final class Projection {
    public static double cx, cy, cz, yawDeg, pitchDeg;
    private static double fx, fy, fz, rx, ry, rz, ux, uy, uz, tanHalf, aspect;
    private static int sw, sh;

    private Projection() {}

    public static void begin(MinecraftClient mc, int screenW, int screenH) {
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d p = cam.getCameraPos();
        cx = p.x; cy = p.y; cz = p.z;
        yawDeg = cam.getYaw();
        pitchDeg = cam.getPitch();
        double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
        fx = -Math.sin(yaw) * Math.cos(pitch);
        fy = -Math.sin(pitch);
        fz = Math.cos(yaw) * Math.cos(pitch);
        rx = -Math.cos(yaw); ry = 0; rz = -Math.sin(yaw);
        ux = ry * fz - rz * fy; uy = rz * fx - rx * fz; uz = rx * fy - ry * fx;
        double fov = mc.options.getFov().getValue() * ZoomControl.peek();
        tanHalf = Math.tan(Math.toRadians(fov) / 2.0);
        aspect = (double) screenW / screenH;
        sw = screenW;
        sh = screenH;
    }

    /** Pixels per world block at the given depth (for sizing things in 3D). */
    public static float pixelsPerBlock(double depth) {
        return (float) (sh / (2.0 * Math.max(0.1, depth) * tanHalf));
    }

    public static double tanHalf() { return tanHalf; }
    public static double aspect() { return aspect; }

    /** out = {screenX, screenY, depth}. Returns false when behind the camera or far off screen. */
    public static boolean project(double x, double y, double z, float[] out) {
        double dx = x - cx, dy = y - cy, dz = z - cz;
        double depth = dx * fx + dy * fy + dz * fz;
        if (depth < 0.1) return false;
        double sxn = (dx * rx + dy * ry + dz * rz) / (depth * tanHalf * aspect);
        double syn = (dx * ux + dy * uy + dz * uz) / (depth * tanHalf);
        if (Math.abs(sxn) > 1.4 || Math.abs(syn) > 1.4) return false;
        out[0] = (float) (sw / 2.0 + sxn * sw / 2.0);
        out[1] = (float) (sh / 2.0 - syn * sh / 2.0);
        out[2] = (float) depth;
        return true;
    }

    /** Y coordinate on screen of the horizon (pitch 0) for the current camera. */
    public static float horizonY() {
        double p = Math.toRadians(pitchDeg);
        return (float) (sh / 2.0 - Math.tan(p) / tanHalf * sh / 2.0);
    }
}
