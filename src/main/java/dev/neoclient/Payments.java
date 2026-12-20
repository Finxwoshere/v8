package dev.neoclient;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detects "X paid you $Y" style server messages (passive: it only reads chat the server already sent you) and
 * hands them to the donation scene and the auction.
 */
public final class Payments {
    public interface Listener { void onPayment(String name, double amount); }

    private static final List<Listener> LISTENERS = new ArrayList<>();
    /** Last chat line that contained a '$' amount (shown in the module panel to help tune detection). */
    public static volatile String lastDollarLine = "";
    public static volatile String lastMatch = "";

    // {pattern, nameGroup, amountGroup}
    private static final Object[][] PATTERNS = {
            {Pattern.compile("(?i)\\b([A-Za-z0-9_]{3,16})\\b(?: has)? (?:paid|sent|gave|transferred) you \\$?\\s?([\\d.,]+\\s?[kmbt]?)"), 1, 2},
            {Pattern.compile("(?i)you (?:have )?(?:received|got) \\$?\\s?([\\d.,]+\\s?[kmbt]?) from \\b([A-Za-z0-9_]{3,16})\\b"), 2, 1},
            {Pattern.compile("(?i)\\$\\s?([\\d.,]+\\s?[kmbt]?) (?:was |has been )?(?:paid|sent|received) (?:to you )?by \\b([A-Za-z0-9_]{3,16})\\b"), 2, 1},
    };

    private static String lastRaw = "";
    private static long lastRawAt;

    private Payments() {}

    public static void listen(Listener l) { LISTENERS.add(l); }

    public static void init() {
        listen(DonationScene::onPayment);
        listen(Auction::onPayment);
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> handle(message.getString()));
    }

    static void handle(String raw) {
        if (raw == null || raw.isEmpty()) return;
        if (raw.contains("$")) lastDollarLine = raw;

        long now = System.currentTimeMillis();
        if (raw.equals(lastRaw) && now - lastRawAt < 800) return; // some servers send the same line twice
        lastRaw = raw;
        lastRawAt = now;

        for (Object[] p : PATTERNS) {
            Matcher m = ((Pattern) p[0]).matcher(raw);
            if (!m.find()) continue;
            String name = m.group((Integer) p[1]);
            double amount = Money.parse(m.group((Integer) p[2]));
            if (Double.isNaN(amount) || amount <= 0) continue;
            lastMatch = name + " -> " + Ui.money(amount);
            emit(name, amount);
            return;
        }
    }

    public static void emit(String name, double amount) {
        if (Config.I.feedPayments) Feed.push("+" + Ui.money(amount) + " from " + name, Ui.GOOD);
        for (Listener l : LISTENERS) l.onPayment(name, amount);
    }
}
