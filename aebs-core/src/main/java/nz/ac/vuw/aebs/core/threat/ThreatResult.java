package nz.ac.vuw.aebs.core.threat;

/**
 * ThreatResult is the output produced by ThreatAssessor at the end of each
 * control loop tick (every 50ms).
 *
 * It bundles together three pieces of information into one object:
 *   1. ttcSeconds   — the raw Time-to-Collision number in seconds
 *   2. threatLevel  — the classification (NONE / WARNING / EMERGENCY)
 *   3. brakingLevel — what braking force should be applied (NONE / MEDIUM / HIGH)
 *
 * This object is then passed to BrakingController, which uses it to
 * decide whether and how hard to brake.
 *
 * This class is immutable — once created, its values never change.
 *
 * REQ-008: TTC computation and threat classification.
 * REQ-012: BrakingLevel selection.
 * Power of Ten Rule 6: immutable, no shared mutable state.
 */
public final class ThreatResult {

    /**
     * Sentinel value used when TTC cannot be meaningfully computed.
     * This happens when the object ahead is not closing or no sensor data available.
     * When TTC is TTC_UNDEFINED, threat level will always be NONE.
     */
    public static final double TTC_UNDEFINED = Double.MAX_VALUE;

    private final double ttcSeconds;
    private final ThreatLevel threatLevel;
    private final BrakingLevel brakingLevel;

    /**
     * Constructs a ThreatResult with all three values.
     *
     * @param ttcSeconds   time-to-collision in seconds (>= 0, or TTC_UNDEFINED)
     * @param threatLevel  the assessed danger level (must not be null)
     * @param brakingLevel the selected braking response (must not be null)
     */
    public ThreatResult(
            final double ttcSeconds,
            final ThreatLevel threatLevel,
            final BrakingLevel brakingLevel) {
        assert ttcSeconds >= 0.0 || ttcSeconds == TTC_UNDEFINED
                : "Pre: ttcSeconds must be non-negative or TTC_UNDEFINED";
        assert threatLevel != null  : "Pre: threatLevel must not be null";
        assert brakingLevel != null : "Pre: brakingLevel must not be null";

        this.ttcSeconds   = ttcSeconds;
        this.threatLevel  = threatLevel;
        this.brakingLevel = brakingLevel;

        assert this.threatLevel != null  : "Post: threatLevel was not assigned";
        assert this.brakingLevel != null : "Post: brakingLevel was not assigned";
    }

    /** @return TTC in seconds, or TTC_UNDEFINED if not computable */
    public double getTtcSeconds() { return ttcSeconds; }

    /** @return NONE, WARNING, or EMERGENCY — never null */
    public ThreatLevel getThreatLevel() { return threatLevel; }

    /** @return NONE, LOW, MEDIUM, or HIGH — never null */
    public BrakingLevel getBrakingLevel() { return brakingLevel; }

    @Override
    public String toString() {
        return "ThreatResult{ttc=" + ttcSeconds
                + "s, threat=" + threatLevel
                + ", braking=" + brakingLevel + "}";
    }
}