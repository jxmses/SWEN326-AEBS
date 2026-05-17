package nz.ac.vuw.aebs.core.iface;

/**
 * SensitivityConfig stores the driver's chosen AEBS sensitivity setting.
 *
 * The sensitivity controls how early the system starts warning the driver.
 * Specifically, it sets the TTC (Time-to-Collision) warning threshold —
 * the number of seconds before impact at which a WARNING alert is triggered.
 *
 * A higher threshold means warnings happen earlier (more sensitive).
 * A lower threshold means warnings happen later (less sensitive).
 *
 * For example:
 *   - Threshold = 5s: system warns when 5 seconds from impact (cautious)
 *   - Threshold = 2s: system warns when 2 seconds from impact (sporty)
 *
 * The driver can adjust this between 2 and 5 seconds via DriverInterface.
 * The default is 3 seconds — a balanced middle ground.
 *
 * Note: the EMERGENCY threshold (1.5s) is always fixed and cannot be changed.
 * Only the WARNING threshold is configurable by the driver.
 *
 * This class is immutable — once created the threshold cannot be changed.
 * To change sensitivity, a new SensitivityConfig replaces the old one.
 *
 * REQ-017: driver can adjust TTC warning threshold within [2, 5] seconds.
 * Power of Ten Rule 6: immutable value object, no shared mutable state.
 */
public final class SensitivityConfig {

    /**
     * Default TTC warning threshold in seconds.
     * Used when driver has not changed the sensitivity setting.
     * REQ-008
     */
    public static final double DEFAULT_TTC_WARNING_S = 3.0;

    /**
     * Minimum allowed TTC warning threshold in seconds.
     * Cannot go below 2s — too little gap between WARNING and EMERGENCY.
     * REQ-017
     */
    public static final double MIN_TTC_WARNING_S = 2.0;

    /**
     * Maximum allowed TTC warning threshold in seconds.
     * Cannot go above 5s — warnings would trigger too often on normal roads.
     * REQ-017
     */
    public static final double MAX_TTC_WARNING_S = 5.0;

    /**
     * The configured TTC warning threshold in seconds.
     * ThreatAssessor compares computed TTC against this value each tick.
     */
    private final double ttcWarningThresholdSeconds;

    /**
     * Constructs a SensitivityConfig with the default threshold (3 seconds).
     * Used at system startup before driver adjusts anything.
     */
    public SensitivityConfig() {
        this.ttcWarningThresholdSeconds = DEFAULT_TTC_WARNING_S;

        assert ttcWarningThresholdSeconds >= MIN_TTC_WARNING_S
                && ttcWarningThresholdSeconds <= MAX_TTC_WARNING_S
                : "Post: default threshold is outside valid [2, 5] second range";
    }

    /**
     * Constructs a SensitivityConfig with a custom threshold.
     * Called by DriverInterface.setSensitivity() when driver adjusts setting.
     *
     * REQ-017: threshold must be within [2.0, 5.0] seconds.
     *
     * @param ttcWarningThresholdSeconds driver's chosen threshold in seconds
     */
    public SensitivityConfig(final double ttcWarningThresholdSeconds) {
        assert ttcWarningThresholdSeconds >= MIN_TTC_WARNING_S
                && ttcWarningThresholdSeconds <= MAX_TTC_WARNING_S
                : "Pre: threshold must be within [2, 5] seconds — REQ-017";

        this.ttcWarningThresholdSeconds = ttcWarningThresholdSeconds;

        assert this.ttcWarningThresholdSeconds == ttcWarningThresholdSeconds
                : "Post: threshold was not stored correctly";
    }

    /**
     * Returns the configured TTC warning threshold in seconds.
     * ThreatAssessor calls this each tick to know when to trigger WARNING.
     *
     * @return TTC warning threshold in seconds (always between 2.0 and 5.0)
     */
    public double getTtcWarningThresholdSeconds() {
        return ttcWarningThresholdSeconds;
    }

    @Override
    public String toString() {
        return "SensitivityConfig{ttcWarning=" + ttcWarningThresholdSeconds + "s}";
    }
}