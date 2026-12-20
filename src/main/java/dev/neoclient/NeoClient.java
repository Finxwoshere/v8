package dev.neoclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.BlockItem;
import net.minecraft.util.ActionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** VantaClient entrypoint (internal id kept as "neoclient" so existing configs keep working). */
public class NeoClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("vantaclient");
    public static final long SESSION_START = System.currentTimeMillis();

    private static boolean sensSaved, nightVisionByUs;
    private static double savedSens;
    private static int tickCounter;

    @Override
    public void onInitializeClient() {
        Config.load();
        Ui.applyTheme();
        Waypoints.load();
        DonutTracker.load();
        Auction.load();

        ClientTickEvents.START_CLIENT_TICK.register(NeoClient::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(NeoClient::endTick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            CameraControl.hardReset(mc);
            restoreSens(mc);
            DonutTracker.flush();
            Waypoints.save();
            Auction.save();
            Config.save();
        });

        // block placement -> ripple effect (passive; never cancels or changes the interaction)
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient() && Config.I.blockRipple && player.getStackInHand(hand).getItem() instanceof BlockItem) {
                Fx.ripple(hit.getBlockPos().offset(hit.getSide()));
            }
            return ActionResult.PASS;
        });

        Hud.init();
        Payments.init();
        ChatTools.init();
        SpotifyClient.start();
    }

    /** Runs before the game processes input this tick. */
    private static void startTick(MinecraftClient mc) {
        Config c = Config.I;
        ModuleKeys.tick(mc);
        boolean inGame = mc.player != null && mc.currentScreen == null;

        // Freelook: hold the key (or press to toggle). The key is the module keybind (default Left Alt).
        boolean edge = ModuleKeys.consumeEdge("Freelook");
        boolean held = ModuleKeys.down("Freelook");
        if (c.freelookToggle) {
            if (edge && inGame) CameraControl.toggleFreelook(mc);
        } else {
            if (inGame && held) CameraControl.startFreelook(mc);
            else CameraControl.stopFreelook(mc);
        }

        CameraControl.tickStart(mc);
    }

    private static void endTick(MinecraftClient mc) {
        Config c = Config.I;
        Sfx.pump();
        tickCounter++;

        // Zoom: smooth FOV is applied in GameRendererMixin; here we only toggle it and calm the mouse.
        // It can only be active while the key is physically held with no screen open - it cannot get stuck.
        boolean wantZoom = c.zoomEnabled && mc.currentScreen == null && mc.player != null && ModuleKeys.down("Zoom");
        ZoomControl.setActive(wantZoom);
        if (wantZoom && !sensSaved) {
            savedSens = mc.options.getMouseSensitivity().getValue();
            mc.options.getMouseSensitivity().setValue(savedSens * c.zoomSens / 100.0);
            sensSaved = true;
        } else if (!wantZoom && sensSaved) {
            restoreSens(mc);
        }

        // Fullbright: client-side night vision (purely visual, the server never sees it)
        ClientPlayerEntity p = mc.player;
        if (p == null) {
            nightVisionByUs = false;
        } else if (c.fullbright) {
            StatusEffectInstance e = p.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (e == null || e.getDuration() < 300) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1200, 0, false, false, false));
                nightVisionByUs = true;
            }
        } else if (nightVisionByUs) {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            nightVisionByUs = false;
        }

        if (c.clearWeather && mc.world != null) {
            mc.world.setRainGradient(0f);
            mc.world.setThunderGradient(0f);
        }

        if (tickCounter % 20 == 0) Ui.updateBiome(mc);
        Fx.tick(mc);
        GunFx.tick(mc);
        DonutTracker.tick(mc);
        Auction.tick(mc);
    }

    private static void restoreSens(MinecraftClient mc) {
        if (!sensSaved) return;
        mc.options.getMouseSensitivity().setValue(savedSens);
        sensSaved = false;
    }
}
