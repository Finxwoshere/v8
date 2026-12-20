package dev.neoclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Reads the visible text lines of the sidebar scoreboard (passive: only reads what the server already shows). */
public final class Sidebar {
    private Sidebar() {}

    public static List<String> lines(MinecraftClient mc) {
        List<String> out = new ArrayList<>();
        if (mc.world == null) return out;
        try {
            Scoreboard sb = mc.world.getScoreboard();
            ScoreboardObjective obj = sb.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
            if (obj == null) return out;
            for (ScoreboardEntry e : sb.getScoreboardEntries(obj)) {
                Team team = sb.getScoreHolderTeam(e.owner());
                Text base = e.display() != null ? e.display() : Text.literal(e.owner());
                out.add(Team.decorateName(team, base).getString());
            }
        } catch (Exception ignored) {
            // scoreboard not ready yet
        }
        return out;
    }
}
