package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Data model behind the menu: modules (cards) and their settings. Only real, working settings are listed. */
public final class Modules {
    public static final String[] CATS = {"HUD", "Visuals", "Camera", "Music", "Tools", "Cosmetics", "Colors", "Settings"};

    public abstract static class Setting {
        public final String name;
        Setting(String name) { this.name = name; }
    }

    public static final class Toggle extends Setting {
        public final BooleanSupplier get; public final Consumer<Boolean> set;
        Toggle(String n, BooleanSupplier g, Consumer<Boolean> s) { super(n); get = g; set = s; }
    }

    public static final class Slider extends Setting {
        public final double min, max, step; public final String fmt;
        public final DoubleSupplier get; public final DoubleConsumer set;
        Slider(String n, double min, double max, double step, String fmt, DoubleSupplier g, DoubleConsumer s) {
            super(n); this.min = min; this.max = max; this.step = step; this.fmt = fmt; get = g; set = s;
        }
    }

    public static final class Cycle extends Setting {
        public final String[] opts; public final IntSupplier get; public final IntConsumer set;
        Cycle(String n, String[] o, IntSupplier g, IntConsumer s) { super(n); opts = o; get = g; set = s; }
    }

    public static final class Action extends Setting {
        public final Consumer<Screen> run; public final String confirm;
        Action(String label, String confirm, Consumer<Screen> r) { super(label); this.run = r; this.confirm = confirm; }
    }

    public static final class Note extends Setting {
        public final Supplier<String> text;
        Note(Supplier<String> t) { super(""); text = t; }
    }

    public static final class Module {
        public final String cat, name, desc;
        public BooleanSupplier on;
        public Consumer<Boolean> setOn;
        public Runnable press;          // custom key action (default: toggle `on`)
        public boolean hold;            // key is "hold" style (zoom / freelook); read via ModuleKeys.down()
        public boolean clientIdField;
        public final List<Setting> settings = new ArrayList<>();

        Module(String cat, String name, String desc) { this.cat = cat; this.name = name; this.desc = desc; }

        public boolean bindable() { return on != null || press != null || hold; }

        Module enable(BooleanSupplier g, Consumer<Boolean> s) { on = g; setOn = s; return this; }
        Module hudEnable(String id) {
            return enable(() -> Config.I.hud(id).enabled, v -> Config.I.hud(id).enabled = v);
        }
        Module onPress(Runnable r) { press = r; return this; }
        Module holdKey() { hold = true; return this; }
        Module toggle(String n, BooleanSupplier g, Consumer<Boolean> s) { settings.add(new Toggle(n, g, s)); return this; }
        Module slider(String n, double min, double max, double step, String fmt, DoubleSupplier g, DoubleConsumer s) {
            settings.add(new Slider(n, min, max, step, fmt, g, s)); return this;
        }
        Module scale(String id) {
            return slider("Scale", 0.5, 3.0, 0.5, "%.1fx", () -> Config.I.hud(id).scale, v -> Config.I.hud(id).scale = (float) v);
        }
        Module cycle(String n, String[] o, IntSupplier g, IntConsumer s) { settings.add(new Cycle(n, o, g, s)); return this; }
        Module action(String label, Consumer<Screen> r) { settings.add(new Action(label, null, r)); return this; }
        Module confirmAction(String label, String confirm, Consumer<Screen> r) { settings.add(new Action(label, confirm, r)); return this; }
        Module note(Supplier<String> t) { settings.add(new Note(t)); return this; }
    }

    public static final List<Module> ALL = new ArrayList<>();
    private static final String[] PREVIEW_NAMES = {"Steve", "Alex", "Notch", "Herobrine"};

    private Modules() {}

    private static Module add(String cat, String name, String desc) {
        Module m = new Module(cat, name, desc);
        ALL.add(m);
        return m;
    }

    public static int count(String cat) {
        int n = 0;
        for (Module m : ALL) if (m.cat.equals(cat)) n++;
        return n;
    }

    public static void init() {
        if (!ALL.isEmpty()) return;
        MinecraftClient mc = MinecraftClient.getInstance();

        // ================================================================ HUD
        add("HUD", "Info HUD", "FPS, coordinates and facing direction in a compact panel.").hudEnable("info")
                .toggle("Show FPS", () -> Config.I.showFps, v -> Config.I.showFps = v)
                .toggle("Show coordinates", () -> Config.I.showCoords, v -> Config.I.showCoords = v)
                .toggle("Show facing", () -> Config.I.showFacing, v -> Config.I.showFacing = v)
                .toggle("Rainbow text", () -> Config.I.chroma, v -> Config.I.chroma = v)
                .slider("Rainbow speed", 0.2, 4.0, 0.1, "%.1fx", () -> Config.I.chromaSpeed, v -> Config.I.chromaSpeed = (float) v)
                .slider("Background", 0, 255, 5, "%.0f", () -> Config.I.infoBg, v -> Config.I.infoBg = (int) v)
                .scale("info")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("HUD", "Keystrokes", "WASD, space and mouse buttons that light up as you press.").hudEnable("keys")
                .toggle("Show mouse buttons", () -> Config.I.keysMouse, v -> Config.I.keysMouse = v)
                .toggle("Show space bar", () -> Config.I.keysSpace, v -> Config.I.keysSpace = v)
                .toggle("Smooth press fade", () -> Config.I.keysSmooth, v -> Config.I.keysSmooth = v)
                .scale("keys")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("HUD", "Clock & Session", "Real-world time and how long you've been playing.").hudEnable("clock")
                .toggle("Show clock", () -> Config.I.showClock, v -> Config.I.showClock = v)
                .toggle("24-hour clock", () -> Config.I.clock24, v -> Config.I.clock24 = v)
                .toggle("Show seconds", () -> Config.I.clockSeconds, v -> Config.I.clockSeconds = v)
                .toggle("Show session timer", () -> Config.I.showSession, v -> Config.I.showSession = v)
                .scale("clock")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("HUD", "Waypoint List", "Your nearest waypoints and their distance, on screen.").hudEnable("wplist")
                .slider("Max entries", 1, 8, 1, "%.0f", () -> Config.I.wpListMax, v -> Config.I.wpListMax = (int) v)
                .scale("wplist")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        // ================================================================ Visuals
        add("Visuals", "Glass UI", "Frosted-glass menu and HUD panels over a blurred background.")
                .enable(() -> Config.I.glassEnabled, v -> Config.I.glassEnabled = v)
                .toggle("Blur behind menu", () -> Config.I.glassBlur, v -> Config.I.glassBlur = v)
                .toggle("Glass HUD panels", () -> Config.I.glassHud, v -> Config.I.glassHud = v)
                .slider("Glass opacity", 60, 240, 5, "%.0f", () -> Config.I.glassOpacity, v -> Config.I.glassOpacity = (int) v)
                .note(() -> "Blur strength: Video Settings");

        add("Visuals", "Zoom", "Smooth hold-to-zoom with scroll wheel fine-tuning.")
                .enable(() -> Config.I.zoomEnabled, v -> Config.I.zoomEnabled = v).holdKey()
                .slider("Zoom FOV", 10, 90, 1, "%.0f", () -> Config.I.zoomFov, v -> Config.I.zoomFov = (int) v)
                .slider("Smoothness", 3, 30, 1, "%.0f", () -> Config.I.zoomSpeed, v -> Config.I.zoomSpeed = (int) v)
                .slider("Mouse sensitivity", 10, 100, 5, "%.0f%%", () -> Config.I.zoomSens, v -> Config.I.zoomSens = (int) v)
                .toggle("Scroll adjusts zoom", () -> Config.I.zoomScroll, v -> Config.I.zoomScroll = v)
                .note(() -> "Hold the key to zoom (default C)");

        add("Visuals", "Fullbright", "Client-side night vision so caves and nights stay bright.")
                .enable(() -> Config.I.fullbright, v -> Config.I.fullbright = v)
                .note(() -> "Some servers disallow this");

        add("Visuals", "Clear Weather", "Hides rain and thunder on your screen.")
                .enable(() -> Config.I.clearWeather, v -> Config.I.clearWeather = v);

        add("Visuals", "Cinematic Bars", "Letterbox bars that slide in for clips and screenshots.")
                .enable(() -> Config.I.cinematic, v -> Config.I.cinematic = v)
                .slider("Bar size", 4, 25, 1, "%.0f%%", () -> Config.I.cinemaSize, v -> Config.I.cinemaSize = (int) v);

        add("Visuals", "Screen Tint", "A soft color overlay across the whole screen.")
                .enable(() -> Config.I.tint > 0, v -> Config.I.tint = v ? Math.max(1, Config.I.tint) : 0)
                .cycle("Color", Hud.TINT_NAMES, () -> Config.I.tint, v -> Config.I.tint = v)
                .slider("Intensity", 5, 100, 5, "%.0f%%", () -> Config.I.tintIntensity, v -> Config.I.tintIntensity = (int) v);

        add("Visuals", "Prism Trail", "A rainbow trail that follows your movement.")
                .enable(() -> Config.I.prismTrail, v -> Config.I.prismTrail = v)
                .slider("Length", 10, 120, 5, "%.0f", () -> Config.I.prismLength, v -> Config.I.prismLength = (int) v)
                .cycle("Style", new String[]{"Dots", "Ribbon"}, () -> Config.I.prismStyle, v -> Config.I.prismStyle = v)
                .note(() -> "Best seen in third person / freelook");

        add("Visuals", "Crystal HUD", "Faceted crystal borders with a moving shine on HUD panels.")
                .enable(() -> Config.I.crystalHud, v -> Config.I.crystalHud = v)
                .note(() -> "Uses your accent color");

        add("Visuals", "Biome Theme", "HUD accent color shifts with the biome you're in.")
                .enable(() -> Config.I.biomeTheme, v -> Config.I.biomeTheme = v)
                .note(() -> "Blends smoothly between biomes");

        add("Visuals", "Impact Rings", "A shockwave ring when you land from a fall.")
                .enable(() -> Config.I.impactRings, v -> Config.I.impactRings = v)
                .slider("Size", 0.5, 3.0, 0.1, "%.1fx", () -> Config.I.impactSize, v -> Config.I.impactSize = (float) v);

        add("Visuals", "Block Ripple", "Expanding rings around every block you place.")
                .enable(() -> Config.I.blockRipple, v -> Config.I.blockRipple = v);

        add("Visuals", "Target Card", "Name, health, armor and distance of what you're aiming at.").hudEnable("target")
                .toggle("Show blocks too", () -> Config.I.targetBlocks, v -> Config.I.targetBlocks = v)
                .scale("target")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("Visuals", "Session Pulse", "Live FPS and ping graphs.").hudEnable("pulse")
                .toggle("Show ping graph", () -> Config.I.pulsePing, v -> Config.I.pulsePing = v)
                .scale("pulse")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("Visuals", "Atmosphere", "Haze, vignette and color grading over the world.")
                .enable(() -> Config.I.atmosphere, v -> Config.I.atmosphere = v)
                .cycle("Haze color", Fx.ATM_NAMES, () -> Config.I.atmColor, v -> Config.I.atmColor = v)
                .slider("Haze", 0, 80, 5, "%.0f%%", () -> Config.I.atmHaze, v -> Config.I.atmHaze = (int) v)
                .slider("Vignette", 0, 90, 5, "%.0f%%", () -> Config.I.atmVignette, v -> Config.I.atmVignette = (int) v)
                .slider("Warmth", -60, 60, 5, "%.0f", () -> Config.I.atmWarmth, v -> Config.I.atmWarmth = (int) v)
                .note(() -> "Screen overlay - not real fog distance");

        add("Visuals", "Damage Numbers", "Floating numbers for damage you deal and take.")
                .enable(() -> Config.I.damageNumbers, v -> Config.I.damageNumbers = v)
                .slider("Size", 0.6, 2.5, 0.1, "%.1fx", () -> Config.I.dmgScale, v -> Config.I.dmgScale = (float) v)
                .toggle("Show damage you take", () -> Config.I.dmgSelf, v -> Config.I.dmgSelf = v);

        add("Visuals", "Motion Lines", "Speed lines rush past the screen edges when you move fast.")
                .enable(() -> Config.I.motionLines, v -> Config.I.motionLines = v)
                .slider("Start speed", 3, 40, 1, "%.0f b/s", () -> Config.I.motionThreshold, v -> Config.I.motionThreshold = (int) v)
                .slider("Intensity", 10, 100, 5, "%.0f%%", () -> Config.I.motionIntensity, v -> Config.I.motionIntensity = (int) v);

        add("Visuals", "Crystal Particles", "Shaped crystal sparks that drift around you.")
                .enable(() -> Config.I.crystalParticles, v -> Config.I.crystalParticles = v)
                .cycle("Shape", new String[]{"Diamond", "Star", "Triangle", "Mixed"}, () -> Config.I.crystalShape, v -> Config.I.crystalShape = v)
                .cycle("Color", new String[]{"Accent", "Rainbow", "Ice"}, () -> Config.I.crystalColor, v -> Config.I.crystalColor = v)
                .slider("Density", 5, 100, 5, "%.0f%%", () -> Config.I.crystalDensity, v -> Config.I.crystalDensity = (int) v);

        add("Visuals", "Dynamic Accent", "Accent color changes with your health.")
                .enable(() -> Config.I.dynamicAccent, v -> Config.I.dynamicAccent = v)
                .note(() -> "Green > yellow > red as you get hurt");

        add("Visuals", "Action Feed", "Recent hits, payments, bids and module toggles.").hudEnable("feed")
                .slider("Max lines", 2, 10, 1, "%.0f", () -> Config.I.feedMax, v -> Config.I.feedMax = (int) v)
                .toggle("Damage events", () -> Config.I.feedDamage, v -> Config.I.feedDamage = v)
                .toggle("Payments & bids", () -> Config.I.feedPayments, v -> Config.I.feedPayments = v)
                .toggle("Module toggles", () -> Config.I.feedModules, v -> Config.I.feedModules = v)
                .scale("feed")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        add("Visuals", "Liquid Panels", "Flowing translucent color across HUD panels.")
                .enable(() -> Config.I.liquidPanels, v -> Config.I.liquidPanels = v)
                .slider("Flow speed", 0.2, 4.0, 0.1, "%.1fx", () -> Config.I.liquidSpeed, v -> Config.I.liquidSpeed = (float) v);

        add("Visuals", "Horizon", "A glowing horizon band and optional star field.")
                .enable(() -> Config.I.horizon, v -> Config.I.horizon = v)
                .cycle("Glow color", Fx.HORIZON_NAMES, () -> Config.I.horizonColor, v -> Config.I.horizonColor = v)
                .slider("Glow", 0, 100, 5, "%.0f%%", () -> Config.I.horizonGlow, v -> Config.I.horizonGlow = (int) v)
                .toggle("Stars", () -> Config.I.horizonStars, v -> Config.I.horizonStars = v)
                .slider("Star count", 20, 400, 10, "%.0f", () -> Config.I.horizonStarCount, v -> Config.I.horizonStarCount = (int) v)
                .note(() -> "Overlay - cannot replace the real sky");

        // ================================================================ Camera
        add("Camera", "Freecam", "Fly a detached camera while your body stays put. Default key F6.")
                .enable(() -> Config.I.freecamEnabled, v -> Config.I.freecamEnabled = v)
                .onPress(() -> CameraControl.toggleFreecam(mc))
                .toggle("Smooth movement", () -> Config.I.freecamSmoothMove, v -> Config.I.freecamSmoothMove = v)
                .slider("Acceleration", 3, 40, 1, "%.0f", () -> Config.I.freecamAccel, v -> Config.I.freecamAccel = (int) v)
                .toggle("Smooth mouse", () -> Config.I.freecamSmoothMouse, v -> Config.I.freecamSmoothMouse = v)
                .slider("Mouse smoothing", 4, 40, 1, "%.0f", () -> Config.I.freecamMouseSmooth, v -> Config.I.freecamMouseSmooth = (int) v)
                .slider("Speed", 0.1, 5.0, 0.05, "%.2f", () -> Config.I.freecamSpeed, v -> Config.I.freecamSpeed = (float) v)
                .slider("Sprint boost", 1, 8, 1, "%.0fx", () -> Config.I.freecamBoost, v -> Config.I.freecamBoost = (int) v)
                .slider("Sensitivity", 0.25, 2.0, 0.05, "%.2f", () -> Config.I.freecamSens, v -> Config.I.freecamSens = (float) v)
                .toggle("Scroll changes speed", () -> Config.I.freecamScroll, v -> Config.I.freecamScroll = v)
                .toggle("Invert Y", () -> Config.I.freecamInvertY, v -> Config.I.freecamInvertY = v)
                .note(() -> "WASD, Space/Shift, Sprint = boost")
                .note(() -> "Your body stays put and can be hit!");

        add("Camera", "Freelook", "Look around while your character keeps facing forward. Default key Left Alt.")
                .enable(() -> Config.I.freelookEnabled, v -> Config.I.freelookEnabled = v).holdKey()
                .toggle("Camera goes through blocks", () -> Config.I.freelookThroughBlocks, v -> Config.I.freelookThroughBlocks = v)
                .toggle("Ease back on release", () -> Config.I.freelookSmoothReturn, v -> Config.I.freelookSmoothReturn = v)
                .cycle("Turn character", new String[]{"Never", "Toward movement", "Instantly"}, () -> Config.I.freelookTurn, v -> Config.I.freelookTurn = v)
                .slider("Distance", 2, 8, 0.5, "%.1f", () -> Config.I.freelookDistance, v -> Config.I.freelookDistance = (float) v)
                .slider("Sensitivity", 0.25, 2.0, 0.05, "%.2f", () -> Config.I.freelookSens, v -> Config.I.freelookSens = (float) v)
                .toggle("Smooth mouse", () -> Config.I.freelookSmoothMouse, v -> Config.I.freelookSmoothMouse = v)
                .slider("Mouse smoothing", 4, 40, 1, "%.0f", () -> Config.I.freelookMouseSmooth, v -> Config.I.freelookMouseSmooth = (int) v)
                .cycle("Key mode", new String[]{"Hold", "Toggle"}, () -> Config.I.freelookToggle ? 1 : 0, v -> Config.I.freelookToggle = v == 1)
                .cycle("View", new String[]{"Behind", "In front"}, () -> Config.I.freelookFront ? 1 : 0, v -> Config.I.freelookFront = v == 1)
                .toggle("Invert Y", () -> Config.I.freelookInvertY, v -> Config.I.freelookInvertY = v)
                .note(() -> "Scroll while active = distance");

        // ================================================================ Music
        Module sp = add("Music", "Spotify", "Now-playing card with cover art, controls and progress seeking.").hudEnable("spotify")
                .toggle("Album cover", () -> Config.I.showCover, v -> Config.I.showCover = v)
                .toggle("Song title", () -> Config.I.showTitle, v -> Config.I.showTitle = v)
                .toggle("Artist name", () -> Config.I.showArtist, v -> Config.I.showArtist = v)
                .toggle("Album name", () -> Config.I.showAlbum, v -> Config.I.showAlbum = v)
                .toggle("Progress bar", () -> Config.I.showProgress, v -> Config.I.showProgress = v)
                .toggle("Cover buttons (chat open)", () -> Config.I.spotControls, v -> Config.I.spotControls = v)
                .toggle("Click bar to seek", () -> Config.I.spotSeek, v -> Config.I.spotSeek = v)
                .toggle("Scrolling long text", () -> Config.I.spotMarquee, v -> Config.I.spotMarquee = v)
                .toggle("Equalizer bars", () -> Config.I.spotEq, v -> Config.I.spotEq = v)
                .toggle("Lyrics in card", () -> Config.I.showLyrics, v -> Config.I.showLyrics = v)
                .cycle("Cover size", new String[]{"32", "48", "64"},
                        () -> Config.I.coverSize <= 32 ? 0 : Config.I.coverSize <= 48 ? 1 : 2,
                        v -> Config.I.coverSize = new int[]{32, 48, 64}[v])
                .slider("Background", 0, 255, 5, "%.0f", () -> Config.I.bgOpacity, v -> Config.I.bgOpacity = (int) v)
                .note(() -> "Status: " + SpotifyClient.status)
                .action("Connect / Disconnect", s -> {
                    if (Config.I.refreshToken.isEmpty()) SpotifyClient.connect(); else SpotifyClient.disconnect();
                    Config.save();
                })
                .note(() -> "Redirect: 127.0.0.1:8888/callback")
                .note(() -> "Controls need Premium - reconnect once");
        sp.clientIdField = true;

        add("Music", "Floating Lyrics", "Big synced lyrics, highlighted word by word as they're sung.").hudEnable("lyrics")
                .toggle("Word-by-word highlight", () -> Config.I.lyricKaraoke, v -> Config.I.lyricKaraoke = v)
                .toggle("Pop on each word", () -> Config.I.lyricWordPop, v -> Config.I.lyricWordPop = v)
                .slider("Previous lines", 0, 3, 1, "%.0f", () -> Config.I.lyricsBefore, v -> Config.I.lyricsBefore = (int) v)
                .slider("Upcoming lines", 0, 3, 1, "%.0f", () -> Config.I.lyricsAfter, v -> Config.I.lyricsAfter = (int) v)
                .cycle("Line style", new String[]{"Slide", "Fade", "Pop", "Typewriter"}, () -> Config.I.lyricStyle, v -> Config.I.lyricStyle = v)
                .toggle("Glow", () -> Config.I.lyricGlow, v -> Config.I.lyricGlow = v)
                .toggle("Glass pill behind", () -> Config.I.lyricPill, v -> Config.I.lyricPill = v)
                .toggle("Animation", () -> Config.I.lyricAnim, v -> Config.I.lyricAnim = v)
                .cycle("Color", new String[]{"White", "Accent", "Rainbow"}, () -> Config.I.lyricColor, v -> Config.I.lyricColor = v)
                .slider("Timing offset", -1500, 1500, 50, "%.0f ms", () -> Config.I.lyricOffsetMs, v -> Config.I.lyricOffsetMs = (int) v)
                .scale("lyrics")
                .note(() -> "Word timing is estimated from line times")
                .action("Edit HUD layout", s -> mc.setScreen(new HudEditorScreen(s)));

        // ================================================================ Tools
        add("Tools", "Waypoints", "Saved coordinates with on-screen markers and Nether distance.")
                .enable(() -> Config.I.wpMarkers, v -> Config.I.wpMarkers = v)
                .onPress(() -> mc.setScreen(new WaypointScreen(null)))
                .cycle("Marker style", new String[]{"Square", "Diamond", "Ring"}, () -> Config.I.wpStyle, v -> Config.I.wpStyle = v)
                .toggle("Pulse animation", () -> Config.I.wpPulse, v -> Config.I.wpPulse = v)
                .toggle("Show names", () -> Config.I.wpLabels, v -> Config.I.wpLabels = v)
                .toggle("Show distance", () -> Config.I.wpShowDistance, v -> Config.I.wpShowDistance = v)
                .toggle("Nether distance hint", () -> Config.I.wpNetherHint, v -> Config.I.wpNetherHint = v)
                .slider("Max range", 0, 5000, 100, "%.0f", () -> Config.I.wpMaxRange, v -> Config.I.wpMaxRange = (int) v)
                .action("Open waypoint manager", s -> mc.setScreen(new WaypointScreen(s)))
                .note(() -> "Key opens the manager (default B)");

        add("Tools", "Donut Tracker", "Tracks how much money you earn over a chosen period.").hudEnable("donut")
                .cycle("Period", DonutTracker.PERIOD_NAMES, () -> Config.I.donutPeriodIdx, v -> Config.I.donutPeriodIdx = v)
                .cycle("Balance line", DonutTracker.KEYWORDS, () -> Config.I.donutKeyword, v -> Config.I.donutKeyword = v)
                .scale("donut")
                .note(DonutTracker::status)
                .confirmAction("Reset tracker", "Click again to confirm", s -> DonutTracker.reset());

        add("Tools", "Donation Alerts", "A big animated scene when someone pays you.")
                .enable(() -> Config.I.donationEnabled, v -> Config.I.donationEnabled = v)
                .cycle("Minimum amount", DonationScene.MIN_NAMES, () -> Config.I.donationMin, v -> Config.I.donationMin = v)
                .slider("Duration", 3, 15, 1, "%.0f s", () -> Config.I.donationSeconds, v -> Config.I.donationSeconds = (int) v)
                .slider("Particles", 0, 200, 10, "%.0f%%", () -> Config.I.donationParticles, v -> Config.I.donationParticles = (int) v)
                .slider("Scene size", 0.6, 2.0, 0.1, "%.1fx", () -> Config.I.donationScale, v -> Config.I.donationScale = (float) v)
                .toggle("Screen flash", () -> Config.I.donationFlash, v -> Config.I.donationFlash = v)
                .toggle("Screen shake (10M+)", () -> Config.I.donationShake, v -> Config.I.donationShake = v)
                .action("Preview $100K", s -> DonationScene.push(PREVIEW_NAMES[0], 100_000, null))
                .action("Preview $1M", s -> DonationScene.push(PREVIEW_NAMES[1], 1_000_000, null))
                .action("Preview $10M", s -> DonationScene.push(PREVIEW_NAMES[2], 10_000_000, null))
                .action("Preview $100M", s -> DonationScene.push(PREVIEW_NAMES[3], 100_000_000, null))
                .note(() -> "Last: " + DonationScene.lastDonation())
                .note(() -> "Matched: " + (Payments.lastMatch.isEmpty() ? "nothing yet" : Payments.lastMatch))
                .note(() -> "Last $ chat line: " + (Payments.lastDollarLine.isEmpty() ? "none" : Payments.lastDollarLine));

        add("Tools", "Auction", "Auction any item. Every payment you receive counts as a bid.").hudEnable("auction")
                .onPress(() -> mc.setScreen(new AuctionScreen(null)))
                .cycle("Bid counting", Auction.MODE_NAMES, () -> Config.I.auctionBidMode, v -> Config.I.auctionBidMode = v)
                .action("Open auction setup", s -> mc.setScreen(new AuctionScreen(s)))
                .action("End auction now", s -> Auction.endNow())
                .confirmAction("Clear auction", "Click again to confirm", s -> Auction.clear())
                .scale("auction")
                .note(() -> Auction.S.active ? "Running: " + Auction.S.itemName : Auction.S.ended ? "Ended: " + Auction.S.itemName : "No auction yet");

        // ================================================================ Cosmetics
        add("Cosmetics", "Gun Cosmetics", "Give inventory items an animated, original gun look. Client-side only.")
                .enable(() -> Config.I.gunsEnabled, v -> Config.I.gunsEnabled = v)
                .onPress(GunFx::inspectLive)
                .action("Open gun selector", s -> mc.setScreen(new GunScreen(s)))
                .note(() -> "Key = inspect the gun you're holding")
                .note(() -> "Assigned items: " + Config.I.guns.size())
                .note(() -> "Draws over the held item (it can't be hidden)");

        // ================================================================ Colors
        add("Colors", "Color Scheme", "Pick the base theme and accent color for the whole client.")
                .cycle("Theme", Ui.THEME_NAMES, () -> Config.I.theme, v -> { Config.I.theme = v; Ui.applyTheme(); })
                .cycle("Accent", Ui.ACCENT_NAMES, () -> Config.I.accent, v -> { Config.I.accent = v; Config.I.accentCustom = false; })
                .toggle("Use custom accent", () -> Config.I.accentCustom, v -> Config.I.accentCustom = v)
                .note(() -> "Design your own in Accent Studio");

        add("Colors", "Accent Studio", "Mix your own accent color and animate it.")
                .enable(() -> Config.I.accentCustom, v -> Config.I.accentCustom = v)
                .slider("Red", 0, 255, 5, "%.0f", () -> Config.I.accentR, v -> Config.I.accentR = (int) v)
                .slider("Green", 0, 255, 5, "%.0f", () -> Config.I.accentG, v -> Config.I.accentG = (int) v)
                .slider("Blue", 0, 255, 5, "%.0f", () -> Config.I.accentB, v -> Config.I.accentB = (int) v)
                .cycle("Animation", new String[]{"Static", "Breathing", "Rainbow"}, () -> Config.I.accentAnim, v -> Config.I.accentAnim = v)
                .note(() -> String.format("Preview: #%06X", Ui.accent() & 0xFFFFFF));

        // ================================================================ Settings
        add("Settings", "Menu Key", "The key that opens this menu.")
                .onPress(() -> mc.setScreen(new SettingsScreen()));

        add("Settings", "Client", "Layout, font and general behaviour.")
                .cycle("Menu layout", new String[]{"Detailed", "Compact"}, () -> Config.I.layoutCompact ? 1 : 0, v -> Config.I.layoutCompact = v == 1)
                .cycle("UI font", new String[]{"Inter (clean)", "Minecraft"}, () -> Config.I.uiFont, v -> Config.I.uiFont = v)
                .toggle("Drag HUD while chat is open", () -> Config.I.chatEdit, v -> Config.I.chatEdit = v)
                .toggle("Animations", () -> Config.I.animations, v -> Config.I.animations = v)
                .slider("Animation speed", 0.4, 2.5, 0.1, "%.1fx", () -> Config.I.animSpeed, v -> Config.I.animSpeed = (float) v)
                .action("Reset camera, zoom & sensitivity", s -> CameraControl.hardReset(mc))
                .note(() -> "Compact = every module grouped by section");

        add("Settings", "Sounds", "Sound effects for toggles, menus and payments.")
                .enable(() -> Config.I.sfxEnabled, v -> Config.I.sfxEnabled = v)
                .slider("Volume", 0, 100, 5, "%.0f%%", () -> Config.I.sfxVolume, v -> Config.I.sfxVolume = (int) v)
                .toggle("Module on/off sounds", () -> Config.I.sfxToggle, v -> Config.I.sfxToggle = v)
                .toggle("Menu click sounds", () -> Config.I.sfxMenu, v -> Config.I.sfxMenu = v)
                .toggle("Payment & auction sounds", () -> Config.I.sfxPay, v -> Config.I.sfxPay = v)
                .action("Test: module ON", s -> Sfx.toggle(true))
                .action("Test: module OFF", s -> Sfx.toggle(false))
                .action("Test: payment jingle ($1M)", s -> Sfx.payment(2));

        add("Settings", "HUD Editor", "Drag, scale and hide every HUD element.")
                .onPress(() -> mc.setScreen(new HudEditorScreen(null)))
                .action("Open HUD editor", s -> mc.setScreen(new HudEditorScreen(s)));

        add("Settings", "Reset", "Restore all defaults (keeps Spotify login and gun assignments).")
                .confirmAction("Reset all settings", "Click again to confirm", s -> { Config.resetAll(); Ui.applyTheme(); });
    }
}
