package nz.ac.vuw.aebs.core.fault;

import nz.ac.vuw.aebs.core.interfaces.IFaultLogger;

/**
 * Fixed-capacity fault log. Pre-allocated at construction — no dynamic allocation.
 * Power of Ten Rule 3. REQ-021
 */
public final class FaultLog implements IFaultLogger {

    /** Maximum number of fault entries stored. Power of Ten Rule 3. */
    public static final int MAX_ENTRIES = 256;

    private final FaultEntry[] entries;
    private int count;

    /** Constructs an empty FaultLog. */
    public FaultLog() {
        this.entries = new FaultEntry[MAX_ENTRIES];
        this.count = 0;
        assert entries.length == MAX_ENTRIES : "Post: array not allocated";
    }

    /**
     * Logs a fault entry. If the log is full, the oldest entry is overwritten (ring buffer).
     * REQ-021
     *
     * @param entry the fault entry to log
     */
    @Override
    public void log(final FaultEntry entry) {
        assert entry != null : "Pre: entry must not be null";
        final int index = count % MAX_ENTRIES;
        entries[index] = entry;
        count++;
        assert entries[index] != null : "Post: entry not stored";
    }

    /** @return number of entries logged (may exceed MAX_ENTRIES if ring-wrapped) */
    public int getCount() { return count; }

    /**
     * Returns the entry at the given logical index (0 = oldest in current window).
     *
     * @param index must be in [0, min(count, MAX_ENTRIES))
     * @return the fault entry
     */
    public FaultEntry getEntry(final int index) {
        final int available = Math.min(count, MAX_ENTRIES);
        assert index >= 0 && index < available : "Pre: index out of range";
        return entries[index];
    }

    /** Prints all stored entries to stdout. For diagnostics. REQ-021 */
    public void dump() {
        final int available = Math.min(count, MAX_ENTRIES);
        // Power of Ten Rule 2: bounded loop
        for (int i = 0; i < available; i++) {
            if (entries[i] != null) {
                System.out.println(entries[i]);
            }
        }
    }
}
