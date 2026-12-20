package dev.neoclient.mixin;

import dev.neoclient.CameraControl;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Redirects mouse look to the camera while freecam/freelook is active, so the real player never turns. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void neoclient$look(double dx, double dy, CallbackInfo ci) {
        if ((Object) this instanceof ClientPlayerEntity && CameraControl.look(dx, dy)) ci.cancel();
    }
}
