package nz.ac.vuw.aebs.core.fault;

/** An immutable record of a single fault event. REQ-021 */
public final class FaultEntry {
    private final long timestampMs;
    private final String description;
    private final SystemMode modeAtFault;

    public FaultEntry(
            final long timestampMs,
            final String description,
            final SystemMode modeAtFault) {
        assert timestampMs >= 0 : "Pre: timestamp must be non-negative";
        assert description != null : "Pre: description must not be null";
        assert modeAtFault != null : "Pre: mode must not be null";
        this.timestampMs = timestampMs;
        this.description = description;
        this.modeAtFault = modeAtFault;
        assert this.description != null : "Post: description not set";
    }

    public long getTimestampMs() { return timestampMs; }
    public String getDescription() { return description; }
    public SystemMode getModeAtFault() { return modeAtFault; }

    @Override
    public String toString() {
        return "[" + timestampMs + "ms] " + modeAtFault + ": " + description;
    }
}
