package nz.ac.vuw.aebs.core.iface;

import nz.ac.vuw.aebs.core.fault.SystemMode;
import nz.ac.vuw.aebs.core.threat.ThreatLevel;

/**
 * DriverInterface manages everything the driver sees and hears from the AEBS.
 *
 * Every 50ms, the control loop calls update() with the latest system state.
 * DriverInterface then decides what to show on the display and what sound
 * to play based on three inputs:
 *   1. SystemMode        — is the system healthy, degraded, or shut down?
 *   2. ThreatLevel       — is there an obstacle warning or emergency?
 *   3. brakeFailureActive — did the brakes fail after all retry attempts?
 *
 * The driver can also interact through two controls:
 *   - toggle()         : turn AEBS on or off manually (REQ-014)
 *   - setSensitivity() : adjust how early warnings trigger (REQ-017)
 *
 * Priority order for display updates (highest to lowest):
 *   1. INACTIVE    — driver turned off AEBS
 *   2. SHUTDOWN    — critical system failure
 *   3. BRAKE_FAILURE — brakes failed 3 times
 *   4. EMERGENCY   — TTC < 1.5s
 *   5. WARNING     — TTC < warning threshold
 *   6. DEGRADED    — sensor failure but still running
 *   7. READY       — all good, monitoring normally
 *
 * REQ-014: AEBS enable/disable toggle.
 * REQ-015: visual alerts for all system states.
 * REQ-016: distinct auditory alerts per state.
 * REQ-017: sensitivity configuration.
 * REQ-018: system readiness indicator.
 * Power of Ten Rule 1: simple control flow, no recursion.
 * Power of Ten Rule 4: all methods <= 60 lines.
 * Power of Ten Rule 5: >= 2 assertions per method.
 */
public final class DriverInterface {

    /** What is currently shown on the driver's display. REQ-015, REQ-018 */
    private DisplayState displayState;

    /** The auditory alert currently being emitted. REQ-016 */
    private AlertType currentAlert;

    /** The driver's current sensitivity setting. REQ-017 */
    private SensitivityConfig sensitivityConfig;

    /** Whether AEBS is currently enabled by the driver. REQ-014 */
    private boolean aesbEnabled;

    /**
     * Constructs a DriverInterface in the default startup state.
     * AEBS starts enabled with default sensitivity (3 second warning threshold).
     * Display shows READY to indicate system is healthy and monitoring.
     * REQ-014, REQ-018.
     */
    public DriverInterface() {
        this.aesbEnabled       = true;
        this.displayState      = DisplayState.READY;
        this.currentAlert      = AlertType.NONE;
        this.sensitivityConfig = new SensitivityConfig();

        assert displayState != null      : "Post: displayState must not be null";
        assert currentAlert != null      : "Post: currentAlert must not be null";
        assert sensitivityConfig != null : "Post: sensitivityConfig must not be null";
    }

    /**
     * Updates the display and alert based on the latest system state.
     * Called every 50ms by ControlLoop after braking is processed.
     * REQ-015, REQ-016, REQ-018.
     *
     * @param mode             current system operating mode — must not be null
     * @param threatLevel      current threat classification — must not be null
     * @param brakeFailureActive true if brake failure has been escalated
     */
    public void update(
            final SystemMode mode,
            final ThreatLevel threatLevel,
            final boolean brakeFailureActive) {
        assert mode != null        : "Pre: SystemMode must not be null";
        assert threatLevel != null : "Pre: ThreatLevel must not be null";

        // Driver disabled AEBS — show INACTIVE and silence everything
        if (!aesbEnabled || mode == SystemMode.INACTIVE) {
            displayState = DisplayState.INACTIVE;
            currentAlert = AlertType.NONE;
            return;
        }

        // Critical failure — system shut down, driver must take over
        if (mode == SystemMode.SHUTDOWN) {
            displayState = DisplayState.FAULT;
            currentAlert = AlertType.TRIPLE_BEEP;
            return;
        }

        // Brake actuator failed all retry attempts
        if (brakeFailureActive) {
            displayState = DisplayState.BRAKE_FAILURE;
            currentAlert = AlertType.TRIPLE_BEEP;
            return;
        }

        // No critical failures — update based on threat and mode
        updateForThreatAndMode(mode, threatLevel);

        assert displayState != null : "Post: displayState must not be null";
        assert currentAlert != null : "Post: currentAlert must not be null";
    }

    /**
     * Toggles AEBS on or off when driver presses the button.
     * When OFF: display shows INACTIVE, alerts silenced.
     * When ON: display returns to READY.
     * REQ-014.
     */
    public void toggle() {
        aesbEnabled = !aesbEnabled;

        if (!aesbEnabled) {
            displayState = DisplayState.INACTIVE;
            currentAlert = AlertType.NONE;
        } else {
            displayState = DisplayState.READY;
        }

        assert displayState != null : "Post: displayState must not be null";
    }

    /**
     * Updates the TTC warning threshold based on driver's preference.
     * Creates a new SensitivityConfig with the new threshold.
     * REQ-017: threshold must be between 2.0 and 5.0 seconds.
     *
     * @param ttcWarningThresholdSeconds driver's chosen threshold in seconds
     */
    public void setSensitivity(final double ttcWarningThresholdSeconds) {
        assert ttcWarningThresholdSeconds >= SensitivityConfig.MIN_TTC_WARNING_S
                && ttcWarningThresholdSeconds <= SensitivityConfig.MAX_TTC_WARNING_S
                : "Pre: sensitivity must be between 2 and 5 seconds — REQ-017";

        sensitivityConfig = new SensitivityConfig(ttcWarningThresholdSeconds);

        assert sensitivityConfig != null : "Post: sensitivityConfig must not be null";
    }

    /**
     * Prints the current display state and alert to console.
     * Simulates the visual dashboard output for testing purposes.
     * REQ-015.
     */
    public void render() {
        assert displayState != null : "Pre: displayState must not be null";
        assert currentAlert != null : "Pre: currentAlert must not be null";

        System.out.println("[AEBS Display] "
                + "State: " + displayState
                + " | Alert: " + currentAlert
                + " | Sensitivity: "
                + sensitivityConfig.getTtcWarningThresholdSeconds() + "s");
    }

    /**
     * Returns current sensitivity configuration.
     * Called by ControlLoop each tick to pass to ThreatAssessor.
     *
     * @return current SensitivityConfig — never null
     */
    public SensitivityConfig getSensitivityConfig() { return sensitivityConfig; }

    /**
     * Returns current display state.
     * Used by tests to verify correct state shown for each scenario.
     *
     * @return current DisplayState — never null
     */
    public DisplayState getDisplayState() { return displayState; }

    /**
     * Returns current auditory alert type.
     * Used by tests to verify correct alert triggered for each scenario.
     *
     * @return current AlertType — never null
     */
    public AlertType getCurrentAlert() { return currentAlert; }

    /**
     * Returns whether AEBS is currently enabled.
     *
     * @return true if AEBS is enabled, false if manually disabled
     */
    public boolean isAesbEnabled() { return aesbEnabled; }

    // ── Private helpers ───────────────────────────────────────────────

    /**
     * Updates display and alert based on threat level and system mode.
     * Called only when no critical failure exists.
     * Priority: EMERGENCY > WARNING > DEGRADED > READY.
     * REQ-015, REQ-016.
     *
     * @param mode        current system mode
     * @param threatLevel current threat classification
     */
    private void updateForThreatAndMode(
            final SystemMode mode, final ThreatLevel threatLevel) {
        assert mode != null        : "Pre: mode must not be null";
        assert threatLevel != null : "Pre: threatLevel must not be null";

        switch (threatLevel) {
            case EMERGENCY:
                // Highest priority — full emergency state
                displayState = DisplayState.EMERGENCY;
                currentAlert = AlertType.CONTINUOUS_TONE;
                break;

            case WARNING:
                // Obstacle in warning range — alert driver
                displayState = DisplayState.WARNING;
                currentAlert = AlertType.SINGLE_BEEP;
                break;

            default:
                // No threat — check if system is degraded
                if (mode == SystemMode.DEGRADED) {
                    displayState = DisplayState.DEGRADED;
                    currentAlert = AlertType.TRIPLE_BEEP;
                } else {
                    displayState = DisplayState.READY;
                    currentAlert = AlertType.NONE;
                }
                break;
        }
    }
}