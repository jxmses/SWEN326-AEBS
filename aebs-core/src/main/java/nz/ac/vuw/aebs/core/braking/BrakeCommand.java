package nz.ac.vuw.aebs.core.braking;

import nz.ac.vuw.aebs.core.threat.BrakingLevel;

/**
 * BrakeCommand represents a single instruction sent to the brake actuator.
 *
 * Every time BrakingController decides to brake, it creates a BrakeCommand
 * and passes it to the IBrakeActuator (simulator in testing, real hardware
 * in deployment).
 *
 * The command carries two things:
 *   1. level      — how hard to brake (LOW / MEDIUM / HIGH)
 *   2. issuedAtMs — the exact timestamp when this command was sent
 *
 * The timestamp is important for safety tracing — if we need to investigate
 * an incident, we can see exactly when each braking command was issued.
 *
 * This class is immutable — once created it cannot be modified.
 *
 * REQ-009: brake commands issued at >= 20Hz (every 50ms) during braking.
 * REQ-012: carries the BrakingLevel (LOW / MEDIUM / HIGH).
 * Power of Ten Rule 6: immutable value object, no shared mutable state.
 */
public final class BrakeCommand {

    /** How hard to brake — LOW, MEDIUM, or HIGH. REQ-012 */
    private final BrakingLevel level;

    /**
     * The timestamp in milliseconds when this command was created.
     * Used for fault logging and verifying the 50ms response window.
     * REQ-009
     */
    private final long issuedAtMs;

    /**
     * Constructs a BrakeCommand.
     *
     * @param level      how hard to brake — must not be null
     * @param issuedAtMs when this command was issued (ms) — must be >= 0
     */
    public BrakeCommand(final BrakingLevel level, final long issuedAtMs) {
        assert level != null   : "Pre: BrakingLevel must not be null";
        assert issuedAtMs >= 0 : "Pre: issuedAtMs must be non-negative";

        this.level      = level;
        this.issuedAtMs = issuedAtMs;

        assert this.level != null : "Post: level was not assigned correctly";
    }

    /**
     * Returns the braking force level for this command.
     *
     * @return LOW, MEDIUM, or HIGH — never null
     */
    public BrakingLevel getLevel() { return level; }

    /**
     * Returns the timestamp when this command was issued in milliseconds.
     *
     * @return monotonic timestamp in ms (>= 0)
     */
    public long getIssuedAtMs() { return issuedAtMs; }

    @Override
    public String toString() {
        return "BrakeCommand{level=" + level + ", issuedAt=" + issuedAtMs + "ms}";
    }
}