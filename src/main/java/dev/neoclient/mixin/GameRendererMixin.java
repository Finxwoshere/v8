package dev.neoclient.mixin;

import dev.neoclient.CameraControl;
import dev.neoclient.ZoomControl;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Smooth zoom, and no sprint/effect FOV easing ("zoom fade") while freecam/freelook is active. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void neoclient$fov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (!changingFov) return;
        if (CameraControl.mode() == CameraControl.Mode.NONE && !ZoomControl.active() && ZoomControl.peek() == 1f) return;   // idle: never touch FOV
        float fov = cir.getReturnValue();
        if (CameraControl.mode() != CameraControl.Mode.NONE) {
            fov = MinecraftClient.getInstance().options.getFov().getValue();
        }
        cir.setReturnValue(fov * ZoomControl.factor());
    }
}
