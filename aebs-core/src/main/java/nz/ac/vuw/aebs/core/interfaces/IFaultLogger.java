package nz.ac.vuw.aebs.core.interfaces;

import nz.ac.vuw.aebs.core.fault.FaultEntry;

/**
 * Interface for persisting fault log entries.
 * REQ-021
 */
public interface IFaultLogger {

    /**
     * Logs a fault entry. Implementations may write to file, memory, or stdout.
     *
     * @param entry the fault entry to log
     */
    void log(FaultEntry entry);
}
