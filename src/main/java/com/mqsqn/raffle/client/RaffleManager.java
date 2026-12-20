package com.mqsqn.raffle.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** Holds the state of the current giveaway. Only touched from the client thread. */
public final class RaffleManager {
    public enum State { IDLE, RUNNING, ENDED }

    public static final RaffleManager INSTANCE = new RaffleManager();
    public static final long WINNER_HUD_MS = 20_000;

    private final Map<String, String> entrants = new LinkedHashMap<>();
    private final Set<String> pastWinners = new HashSet<>();
    private State state = State.IDLE;
    private long endAtMs;
    private long endedAtMs;
    private long totalMs;
    private String prize = "";
    private String keyword = "";
    private String winner = "";
    public Consumer<String> winnerListener = w -> {};

    private RaffleManager() {}

    public State state() { return state; }
    public String prize() { return prize; }
    public String keyword() { return keyword; }
    public String winner() { return winner; }
    public int entrantCount() { return entrants.size(); }
    public long totalMs() { return totalMs; }

    public long remainingMs() {
        return state == State.RUNNING ? Math.max(0, endAtMs - System.currentTimeMillis()) : 0;
    }

    /** True while the HUD should be on screen (running, or shortly after the end so the winner is visible). */
    public boolean hudActive() {
        if (state == State.RUNNING) return true;
        return state == State.ENDED && System.currentTimeMillis() - endedAtMs < WINNER_HUD_MS;
    }

    public List<String> entrantsNewestFirst() {
        List<String> list = new ArrayList<>(entrants.values());
        java.util.Collections.reverse(list);
        return list;
    }

    public void start(long durationMs, String prizeText, String keywordText) {
        entrants.clear();
        pastWinners.clear();
        winner = "";
        prize = prizeText;
        keyword = keywordText;
        totalMs = durationMs;
        endAtMs = System.currentTimeMillis() + durationMs;
        state = State.RUNNING;
    }

    /** Called once per client tick. */
    public void tick() {
        if (state == State.RUNNING && System.currentTimeMillis() >= endAtMs) {
            end(RaffleConfig.autoPick);
        }
    }

    /** Ends the entry window now. Optionally draws a winner. */
    public void end(boolean pick) {
        if (state != State.RUNNING) return;
        state = State.ENDED;
        endedAtMs = System.currentTimeMillis();
        if (pick) pickWinner();
    }

    /** Draws a winner who has not already won this giveaway. Works only after the entry window closed. */
    public boolean pickWinner() {
        if (state != State.ENDED) return false;
        List<String> pool = new ArrayList<>();
        for (Map.Entry<String, String> e : entrants.entrySet()) {
            if (!pastWinners.contains(e.getKey())) pool.add(e.getKey());
        }
        if (pool.isEmpty()) {
            winner = "";
            return false;
        }
        String key = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        pastWinners.add(key);
        winner = entrants.get(key);
        endedAtMs = System.currentTimeMillis(); // keep the winner on the HUD for a fresh 20 seconds
        winnerListener.accept(winner);
        return true;
    }

    public void cancel() {
        entrants.clear();
        pastWinners.clear();
        winner = "";
        state = State.IDLE;
    }

    /** Returns true if this chat message counted as a new entry. */
    public boolean offer(String username, String comment) {
        if (state != State.RUNNING || username == null || comment == null) return false;
        String user = username.trim();
        if (user.isEmpty() || user.length() > 40 || !matches(comment)) return false;
        String key = user.toLowerCase(Locale.ROOT);
        if (entrants.containsKey(key)) return false;
        entrants.put(key, user);
        return true;
    }

    private boolean matches(String comment) {
        String kw = keyword.toLowerCase(Locale.ROOT);
        String c = comment.trim().toLowerCase(Locale.ROOT);
        if (c.equals(kw)) return true;
        for (String token : c.split("\\s+")) {
            if (token.equals(kw)) return true;
        }
        return false;
    }
}
