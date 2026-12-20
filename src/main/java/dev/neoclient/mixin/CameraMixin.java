package dev.neoclient.mixin;

import dev.neoclient.CameraControl;
import dev.neoclient.Config;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Overrides the camera position/rotation every frame while freecam/freelook is active. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract float clipToSpace(float distance);

    @Inject(method = "update", at = @At("RETURN"))
    private void neoclient$update(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView,
                                  float tickProgress, CallbackInfo ci) {
        if (!CameraControl.owns(focusedEntity)) return;
        CameraControl.frame();

        if (CameraControl.mode() == CameraControl.Mode.FREECAM) {
            setRotation(CameraControl.yaw(), CameraControl.pitch());
            setPos(CameraControl.x(), CameraControl.y(), CameraControl.z());
        } else {
            boolean front = Config.I.freelookFront;
            float cyaw = CameraControl.yaw() + (front ? 180f : 0f);
            float cpitch = front ? -CameraControl.pitch() : CameraControl.pitch();
            setRotation(cyaw, cpitch);

            double px = CameraControl.pivotX(tickProgress);
            double py = CameraControl.pivotY(tickProgress);
            double pz = CameraControl.pivotZ(tickProgress);
            setPos(px, py, pz);

            // place the camera behind the look direction ourselves (no dependence on moveBy's axis convention)
            float d = Config.I.freelookThroughBlocks ? CameraControl.lookDistance() : clipToSpace(CameraControl.lookDistance());
            double yr = Math.toRadians(cyaw), pr = Math.toRadians(cpitch);
            double fx = -Math.sin(yr) * Math.cos(pr), fy = -Math.sin(pr), fz = Math.cos(yr) * Math.cos(pr);
            setPos(px - fx * d, py - fy * d, pz - fz * d);
        }
    }
}
