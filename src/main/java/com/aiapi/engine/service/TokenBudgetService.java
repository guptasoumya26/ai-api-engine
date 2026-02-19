package com.aiapi.engine.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.function.Consumer;

/**
 * Tracks OpenAI token usage against two rolling windows:
 *  - 20,000 tokens per minute
 *  - 400,000 tokens per day
 *
 * Before each LLM HTTP call, {@link #checkAndWait} is invoked. If the per-minute
 * window is exhausted it sleeps in 1-second increments until the window resets,
 * reporting a live countdown through the provided status callback. This prevents
 * 429 rate-limit errors without requiring any manual retry from the user.
 */
public class TokenBudgetService {

    public static final int MINUTE_LIMIT = 20_000;
    public static final int DAY_LIMIT    = 400_000;

    private int       minuteTokens     = 0;
    private int       dayTokens        = 0;
    private Instant   minuteWindowStart = Instant.now();
    private LocalDate dayDate           = LocalDate.now();

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Call this BEFORE sending an HTTP request to OpenAI.
     * Resets stale windows, then blocks (with countdown) if the minute limit
     * has been reached. Thread-safe.
     *
     * @param statusCallback receives live status strings (e.g. "Rate limit — waiting 42s…")
     *                       on the calling thread; may be null.
     */
    public void checkAndWait(Consumer<String> statusCallback) throws InterruptedException {
        synchronized (this) {
            resetStaleWindows();
        }

        // Busy-wait with 1-second sleep increments until the window clears.
        while (true) {
            synchronized (this) {
                resetStaleWindows();
                if (minuteTokens < MINUTE_LIMIT) return; // OK to proceed
            }

            // Calculate remaining seconds in the minute window.
            long elapsed  = Instant.now().toEpochMilli() - minuteWindowStart.toEpochMilli();
            long remaining = Math.max(0, 60_000L - elapsed);
            long secs     = (remaining / 1000) + 1;

            if (statusCallback != null) {
                statusCallback.accept("Rate limit reached — waiting " + secs + "s for window to reset…");
            }

            Thread.sleep(1_000);
        }
    }

    /**
     * Call this AFTER receiving a successful OpenAI response.
     * Adds {@code tokens} to both the minute and day counters.
     */
    public synchronized void recordUsage(int tokens) {
        resetStaleWindows();
        minuteTokens += tokens;
        dayTokens    += tokens;
    }

    // ── Getters (for UI display) ───────────────────────────────────────────

    public synchronized int getMinuteTokens() { resetStaleWindows(); return minuteTokens; }
    public synchronized int getDayTokens()    { resetStaleWindows(); return dayTokens;    }
    public int getMinuteLimit()               { return MINUTE_LIMIT; }
    public int getDayLimit()                  { return DAY_LIMIT;    }

    // ── Internal ──────────────────────────────────────────────────────────────

    /** Must be called inside a synchronized block. */
    private void resetStaleWindows() {
        Instant  now     = Instant.now();
        LocalDate today  = LocalDate.now();

        // Reset the minute window if 60 seconds have passed since it started.
        long elapsedMs = now.toEpochMilli() - minuteWindowStart.toEpochMilli();
        if (elapsedMs >= 60_000) {
            minuteTokens      = 0;
            minuteWindowStart = now;
        }

        // Reset the day window at midnight.
        if (!today.equals(dayDate)) {
            dayTokens = 0;
            dayDate   = today;
        }
    }
}
