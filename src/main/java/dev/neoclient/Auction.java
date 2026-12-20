package dev.neoclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Item auction: every payment you receive while it runs counts as a bid. State survives restarts. */
public final class Auction {
    public static final class Bid {
        public String name;
        public double amount;
        public long time;
    }

    public static final class State {
        public String itemId = "";
        public String itemName = "";
        public double startPrice;
        public long startedAt, endAt;
        public boolean active, ended;
        public int mode;                       // 0 cumulative per player, 1 highest single payment
        public List<Bid> bids = new ArrayList<>();
        public String winner = "";
        public double winAmount;
    }

    public static final String[] MODE_NAMES = {"Cumulative per player", "Highest single payment"};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("neoclient_auction.json");

    public static State S = new State();
    /** nanoTime of the last accepted bid, for the HUD "new bid" flash. */
    public static long lastBidNs;

    private Auction() {}

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                State s = GSON.fromJson(Files.readString(FILE), State.class);
                if (s != null) S = s;
                if (S.bids == null) S.bids = new ArrayList<>();
            }
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not read auction", e);
        }
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(S));
        } catch (Exception e) {
            NeoClient.LOG.warn("Could not save auction", e);
        }
    }

    public static boolean exists() { return S.active || S.ended; }

    public static void start(String itemId, String itemName, double price, int minutes) {
        State s = new State();
        s.itemId = itemId;
        s.itemName = itemName;
        s.startPrice = price;
        s.startedAt = System.currentTimeMillis();
        s.endAt = s.startedAt + minutes * 60_000L;
        s.active = true;
        s.mode = Config.I.auctionBidMode;
        S = s;
        save();
        Sfx.newBid();
    }

    public static void endNow() { if (S.active) finish(); }

    public static void clear() {
        S = new State();
        save();
    }

    public static long remainingMs() { return Math.max(0, S.endAt - System.currentTimeMillis()); }

    public static void onPayment(String name, double amount) {
        if (!S.active) return;
        Bid b = new Bid();
        b.name = name;
        b.amount = amount;
        b.time = System.currentTimeMillis();
        S.bids.add(b);
        lastBidNs = System.nanoTime();
        save();
        Sfx.newBid();
        if (Config.I.feedPayments) Feed.push("Bid " + Ui.money(amount) + " by " + name, 0xFFFFC83D);
    }

    public static void tick(MinecraftClient mc) {
        if (S.active && System.currentTimeMillis() >= S.endAt) finish();
    }

    private static void finish() {
        S.active = false;
        S.ended = true;
        String[] top = top();
        if (top != null) {
            S.winner = top[0];
            S.winAmount = Double.parseDouble(top[1]);
        }
        boolean sold = top != null && S.winAmount >= S.startPrice;
        if (!sold) { S.winner = ""; S.winAmount = 0; }
        save();
        Sfx.auctionEnd(sold);
        if (Config.I.feedPayments) Feed.push(sold ? "SOLD to " + S.winner + " for " + Ui.money(S.winAmount) : "Auction ended - no winner", sold ? 0xFFFFC83D : Ui.MUTED);
        if (sold) DonationScene.push(S.winner, S.winAmount, "AUCTION SOLD");
    }

    /** {name, amount} of the leading bidder, or null when there are no bids. */
    public static String[] top() {
        if (S.bids.isEmpty()) return null;
        Map<String, Double> totals = new LinkedHashMap<>();
        for (Bid b : S.bids) {
            if (S.mode == 0) totals.merge(b.name, b.amount, Double::sum);
            else totals.merge(b.name, b.amount, Math::max);
        }
        String best = null;
        double bv = -1;
        for (Map.Entry<String, Double> e : totals.entrySet()) {
            if (e.getValue() > bv) { bv = e.getValue(); best = e.getKey(); }
        }
        return new String[]{best, String.valueOf(bv)};
    }

    public static double totalReceived() {
        double t = 0;
        for (Bid b : S.bids) t += b.amount;
        return t;
    }

    public static boolean leaderValid() {
        String[] t = top();
        return t != null && Double.parseDouble(t[1]) >= S.startPrice;
    }

    public static String announcement(String me) {
        long mins = Math.max(1, Math.round((S.endAt - S.startedAt) / 60000.0));
        return String.format(Locale.ROOT, "AUCTION: %s | start %s | ends in %d min | /pay %s <amount> to bid!",
                S.itemName, Ui.money(S.startPrice), mins, me);
    }
}
