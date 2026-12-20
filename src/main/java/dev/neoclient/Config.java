package dev.neoclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("neoclient.json");
    public static Config I = new Config();
    private static final int VERSION = 4;

    /** Position/scale/visibility of one HUD element. ax/ay are 0..1 fractions of the free screen space. */
    public static class HudPos {
        public float ax, ay, scale = 1f;
        public boolean enabled;
        public HudPos() {}
        public HudPos(float ax, float ay, float scale, boolean enabled) {
            this.ax = ax; this.ay = ay; this.scale = scale; this.enabled = enabled;
        }
    }

    /** Per-item gun cosmetic settings. */
    public static class GunCfg {
        public String gun = "vanta_p9";
        public int preset = 0;
        public int drawMs = 450;
        public float rot = 18f;
        public float ox = 0f, oy = 0f, scale = 1f;
        public boolean cock = true, inspect = true, sound = true;
        public int volume = 100;
    }

    public int ver = 0;
    public Map<String, HudPos> hud = new LinkedHashMap<>();
    /** Module name -> GLFW key code (0 = explicitly unbound, absent = default). */
    public Map<String, Integer> binds = new LinkedHashMap<>();
    public Map<String, GunCfg> guns = new LinkedHashMap<>();

    public HudPos hud(String id) {
        HudPos p = hud.get(id);
        if (p == null) { p = new HudPos(); hud.put(id, p); }
        return p;
    }

    // ---- general / appearance ----
    public int accent = 0;
    public boolean accentCustom = false;
    public int accentR = 77, accentG = 157, accentB = 255;
    public int accentAnim = 0;              // 0 static, 1 breathing, 2 rainbow
    public int theme = 0;
    public int uiFont = 0;                  // 0 Inter (bundled), 1 Minecraft
    public boolean layoutCompact = false;
    public boolean chatEdit = true;         // drag HUD elements while chat is open
    public boolean animations = true;
    public float animSpeed = 1f;

    // ---- sounds ----
    public boolean sfxEnabled = true, sfxToggle = true, sfxMenu = true, sfxPay = true;
    public int sfxVolume = 80;

    // ---- glass UI ----
    public boolean glassEnabled = true, glassBlur = true, glassHud = true;
    public int glassOpacity = 170;
    public boolean crystalHud = false;
    public boolean liquidPanels = false;
    public float liquidSpeed = 1f;

    // ---- HUD elements ----
    public boolean showFps = true, showCoords = true, showFacing = true, chroma = true;
    public int infoBg = 144;
    public float chromaSpeed = 1f;
    public boolean keysMouse = true, keysSpace = true, keysSmooth = true;
    public boolean showClock = true, showSession = true, clock24 = true, clockSeconds = true;
    public int wpListMax = 4;

    // ---- visuals ----
    public boolean zoomEnabled = true;
    public int zoomFov = 30, zoomSpeed = 12, zoomSens = 40;
    public boolean zoomScroll = true;
    public boolean fullbright = false, clearWeather = false, cinematic = false;
    public int cinemaSize = 11;
    public int tint = 0, tintIntensity = 50;

    // ---- visual effects modules ----
    public boolean prismTrail = false;
    public int prismLength = 40, prismStyle = 0;
    public boolean biomeTheme = false;
    public boolean dynamicAccent = false;
    public boolean impactRings = false;
    public float impactSize = 1f;
    public boolean blockRipple = false;
    public boolean atmosphere = false;
    public int atmHaze = 25, atmVignette = 30, atmWarmth = 0, atmColor = 0;
    public boolean damageNumbers = false, dmgSelf = true;
    public float dmgScale = 1f;
    public boolean motionLines = false;
    public int motionThreshold = 8, motionIntensity = 60;
    public boolean crystalParticles = false;
    public int crystalDensity = 50, crystalShape = 3, crystalColor = 0;
    public boolean horizon = false, horizonStars = false;
    public int horizonGlow = 50, horizonColor = 0, horizonStarCount = 120;
    public int feedMax = 6;
    public boolean feedDamage = true, feedPayments = true, feedModules = true;
    public boolean targetBlocks = true;
    public boolean pulsePing = true;

    // ---- freecam ----
    public boolean freecamEnabled = true;
    public float freecamSpeed = 1.0f, freecamSens = 1.0f;
    public int freecamBoost = 3;
    public boolean freecamScroll = true, freecamInvertY = false;
    public boolean freecamSmoothMove = false;       // instant by default
    public int freecamAccel = 14;
    public boolean freecamSmoothMouse = false;      // raw mouse by default
    public int freecamMouseSmooth = 18;

    // ---- freelook ----
    public boolean freelookEnabled = true;
    public float freelookSens = 1.0f, freelookDistance = 4.0f;
    public int freelookTurn = 0;                    // 0 = character keeps facing (default), 1 smooth, 2 instant
    public boolean freelookToggle = false, freelookFront = false, freelookInvertY = false;
    public boolean freelookSmoothMouse = false;
    public int freelookMouseSmooth = 18;
    public boolean freelookThroughBlocks = false;   // camera may pass through blocks
    public boolean freelookSmoothReturn = true;     // ease back to the original view on release

    // ---- Spotify ----
    public boolean showCover = true, showTitle = true, showArtist = true, showAlbum = false, showProgress = true;
    public boolean showLyrics = false;
    public boolean spotMarquee = true, spotEq = true;
    public boolean spotControls = true, spotSeek = true;    // click controls (open chat to use the mouse)
    public int coverSize = 48, bgOpacity = 140, lyricOffsetMs = 0;
    public String spotifyClientId = "";
    public String refreshToken = "";

    // ---- floating lyrics ----
    public int lyricsBefore = 1, lyricsAfter = 1;
    public boolean lyricAnim = true;
    public int lyricStyle = 0;                  // 0 slide, 1 fade, 2 pop, 3 typewriter
    public boolean lyricKaraoke = true;         // word-by-word highlight
    public boolean lyricWordPop = true;         // pop on each new word
    public boolean lyricGlow = true, lyricPill = false;
    public int lyricColor = 0;

    // ---- waypoints ----
    public boolean wpMarkers = true, wpShowDistance = true, wpNetherHint = true, wpPulse = true, wpLabels = true;
    public int wpStyle = 0, wpMaxRange = 0;

    // ---- donut tracker / donations / auction ----
    public int donutPeriodIdx = 4, donutKeyword = 0;
    public boolean donationEnabled = true;
    public int donationMin = 1, donationSeconds = 6, donationParticles = 100;
    public boolean donationFlash = true, donationShake = true;
    public float donationScale = 1.0f;
    public int auctionBidMode = 0;

    // ---- gun cosmetics ----
    public boolean gunsEnabled = true;

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) I = c;
            }
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not read config, using defaults", e);
        }
        I.fix();
        save();
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(I));
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not save config", e);
        }
    }

    /** Reset everything except the Spotify login, gun assignments and waypoints. */
    public static void resetAll() {
        Config n = new Config();
        n.spotifyClientId = I.spotifyClientId;
        n.refreshToken = I.refreshToken;
        n.guns = I.guns;
        I = n;
        I.fix();
        save();
    }

    private void def(String id, float ax, float ay, float scale, boolean on) {
        if (!hud.containsKey(id)) hud.put(id, new HudPos(ax, ay, scale, on));
    }

    private void bind(String module, int key) { binds.putIfAbsent(module, key); }

    private static float cl(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private static int cl(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    void fix() {
        if (hud == null) hud = new LinkedHashMap<>();
        if (binds == null) binds = new LinkedHashMap<>();
        if (guns == null) guns = new LinkedHashMap<>();

        // one-time migrations from older versions
        if (ver < VERSION) {
            freecamSmoothMove = false;      // freecam moves instantly unless you turn smoothing on yourself
            freecamSmoothMouse = false;
            freelookTurn = 0;               // freelook never turns the character by default
            zoomFov = Math.max(10, zoomFov);
            if (binds.containsKey("Menu Key") == false) { /* default added below */ }
            ver = VERSION;
        }

        def("info", 0f, 0f, 1f, true);
        def("keys", 0f, 0.55f, 1f, false);
        def("clock", 0f, 0.3f, 1f, false);
        def("wplist", 1f, 0.55f, 1f, false);
        def("spotify", 1f, 0f, 1f, true);
        def("lyrics", 0.5f, 0.8f, 1.5f, true);
        def("donut", 1f, 0.3f, 1f, false);
        def("auction", 0.5f, 0.02f, 1f, true);
        def("target", 0.5f, 0.3f, 1f, false);
        def("pulse", 0f, 0.75f, 1f, false);
        def("feed", 0f, 0.62f, 1f, false);

        // default keybinds (editable in the menu; 0 = deliberately unbound)
        bind("Menu Key", GLFW.GLFW_KEY_RIGHT_SHIFT);
        bind("Freecam", GLFW.GLFW_KEY_F6);
        bind("Freelook", GLFW.GLFW_KEY_LEFT_ALT);
        bind("Zoom", GLFW.GLFW_KEY_C);
        bind("Waypoints", GLFW.GLFW_KEY_B);
        bind("Gun Cosmetics", GLFW.GLFW_KEY_V);

        for (HudPos p : hud.values()) {
            p.ax = cl(p.ax, 0f, 1f); p.ay = cl(p.ay, 0f, 1f);
            p.scale = cl(Math.round(p.scale * 2f) / 2f, 0.5f, 4f);   // whole/half steps keep text crisp
        }
        accent = cl(accent, 0, Ui.ACCENTS.length - 1);
        accentR = cl(accentR, 0, 255); accentG = cl(accentG, 0, 255); accentB = cl(accentB, 0, 255);
        accentAnim = cl(accentAnim, 0, 2);
        theme = cl(theme, 0, Ui.THEME_NAMES.length - 1);
        uiFont = cl(uiFont, 0, 1);
        animSpeed = cl(animSpeed, 0.4f, 2.5f);
        sfxVolume = cl(sfxVolume, 0, 100);
        zoomFov = cl(zoomFov, 10, 110);
        zoomSpeed = cl(zoomSpeed, 3, 40);
        zoomSens = cl(zoomSens, 10, 100);
        cinemaSize = cl(cinemaSize, 4, 25);
        tint = cl(tint, 0, Hud.TINTS.length - 1);
        tintIntensity = cl(tintIntensity, 5, 100);
        freecamSpeed = cl(freecamSpeed, 0.05f, 12f);
        freecamSens = cl(freecamSens, 0.1f, 3f);
        freelookSens = cl(freelookSens, 0.1f, 3f);
        freelookDistance = cl(freelookDistance, 1.5f, 10f);
        freecamBoost = cl(freecamBoost, 1, 8);
        freecamAccel = cl(freecamAccel, 3, 40);
        freecamMouseSmooth = cl(freecamMouseSmooth, 4, 40);
        freelookMouseSmooth = cl(freelookMouseSmooth, 4, 40);
        freelookTurn = cl(freelookTurn, 0, 2);
        coverSize = cl(coverSize, 16, 96);
        bgOpacity = cl(bgOpacity, 0, 255);
        infoBg = cl(infoBg, 0, 255);
        chromaSpeed = cl(chromaSpeed, 0.2f, 4f);
        glassOpacity = cl(glassOpacity, 60, 240);
        liquidSpeed = cl(liquidSpeed, 0.2f, 4f);
        wpListMax = cl(wpListMax, 1, 8);
        lyricsBefore = cl(lyricsBefore, 0, 3);
        lyricsAfter = cl(lyricsAfter, 0, 3);
        lyricColor = cl(lyricColor, 0, 2);
        lyricStyle = cl(lyricStyle, 0, 3);
        wpStyle = cl(wpStyle, 0, 2);
        prismLength = cl(prismLength, 10, 120);
        prismStyle = cl(prismStyle, 0, 1);
        impactSize = cl(impactSize, 0.5f, 3f);
        atmHaze = cl(atmHaze, 0, 80); atmVignette = cl(atmVignette, 0, 90); atmWarmth = cl(atmWarmth, -60, 60);
        atmColor = cl(atmColor, 0, Fx.ATM_NAMES.length - 1);
        dmgScale = cl(dmgScale, 0.6f, 2.5f);
        motionThreshold = cl(motionThreshold, 3, 40); motionIntensity = cl(motionIntensity, 10, 100);
        crystalDensity = cl(crystalDensity, 5, 100); crystalShape = cl(crystalShape, 0, 3); crystalColor = cl(crystalColor, 0, 2);
        horizonGlow = cl(horizonGlow, 0, 100); horizonColor = cl(horizonColor, 0, Fx.HORIZON_NAMES.length - 1);
        horizonStarCount = cl(horizonStarCount, 20, 400);
        feedMax = cl(feedMax, 2, 10);
        donutPeriodIdx = cl(donutPeriodIdx, 0, DonutTracker.PERIOD_MIN.length - 1);
        donutKeyword = cl(donutKeyword, 0, DonutTracker.KEYWORDS.length - 1);
        donationMin = cl(donationMin, 0, DonationScene.MIN.length - 1);
        donationSeconds = cl(donationSeconds, 3, 15);
        donationParticles = cl(donationParticles, 0, 200);
        donationScale = cl(donationScale, 0.6f, 2f);
        auctionBidMode = cl(auctionBidMode, 0, 1);
        wpMaxRange = cl(wpMaxRange, 0, 100000);
        if (spotifyClientId == null) spotifyClientId = "";
        if (refreshToken == null) refreshToken = "";
    }
}
