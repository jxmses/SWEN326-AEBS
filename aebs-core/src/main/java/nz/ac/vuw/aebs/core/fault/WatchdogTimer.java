package nz.ac.vuw.aebs.core.fault;

/**
 * Monitors liveness of the main control loop.
 * If reset() is not called within the timeout window, isExpired() returns true.
 * REQ-022
 */
public final class WatchdogTimer {

    /** Loop stall threshold in milliseconds. REQ-022 */
    public static final long TIMEOUT_MS = 200L;

    private long lastResetMs;

    /**
     * Constructs a WatchdogTimer with the given initial timestamp.
     *
     * @param nowMs the current time in milliseconds
     */
    public WatchdogTimer(final long nowMs) {
        assert nowMs >= 0 : "Pre: initial timestamp must be non-negative";
        this.lastResetMs = nowMs;
        assert this.lastResetMs == nowMs : "Post: lastResetMs not set";
    }

    /**
     * Resets the watchdog. Must be called at the end of each control loop tick.
     * REQ-022
     *
     * @param nowMs the current time in milliseconds
     */
    public void reset(final long nowMs) {
        assert nowMs >= lastResetMs : "Pre: time must not go backwards";
        this.lastResetMs = nowMs;
        assert this.lastResetMs == nowMs : "Post: lastResetMs not updated";
    }

    /**
     * Returns true if the watchdog has expired (loop stalled beyond TIMEOUT_MS).
     * REQ-022
     *
     * @param nowMs the current time in milliseconds
     * @return true if expired
     */
    public boolean isExpired(final long nowMs) {
        assert nowMs >= 0 : "Pre: nowMs must be non-negative";
        final boolean expired = (nowMs - lastResetMs) > TIMEOUT_MS;
        assert (expired == ((nowMs - lastResetMs) > TIMEOUT_MS)) : "Post: expired inconsistent";
        return expired;
    }

    /** @return the timestamp of the last reset */
    public long getLastResetMs() { return lastResetMs; }
}
