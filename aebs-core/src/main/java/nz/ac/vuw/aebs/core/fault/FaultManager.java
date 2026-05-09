package nz.ac.vuw.aebs.core.fault;

import nz.ac.vuw.aebs.core.braking.BrakeVerificationResult;
import nz.ac.vuw.aebs.core.interfaces.IFaultLogger;
import nz.ac.vuw.aebs.core.sensor.SensorType;
import nz.ac.vuw.aebs.core.validation.SensorFault;
import nz.ac.vuw.aebs.core.validation.ValidationReport;

/**
 * Aggregates fault signals from validation and braking, manages SystemMode transitions,
 * runs the watchdog check, and logs all fault events.
 * Power of Ten compliant: no recursion, fixed logic, assertions throughout.
 * REQ-019, REQ-020, REQ-021, REQ-022
 */
public final class FaultManager {

    private SystemMode currentMode;
    private final IFaultLogger logger;
    private final WatchdogTimer watchdog;
    private boolean brakeFailureActive;

    /**
     * Constructs a FaultManager in NORMAL mode.
     *
     * @param logger   the fault logger implementation
     * @param watchdog the watchdog timer
     */
    public FaultManager(final IFaultLogger logger, final WatchdogTimer watchdog) {
        assert logger != null : "Pre: IFaultLogger must not be null";
        assert watchdog != null : "Pre: WatchdogTimer must not be null";
        this.logger = logger;
        this.watchdog = watchdog;
        this.currentMode = SystemMode.NORMAL;
        this.brakeFailureActive = false;
        assert currentMode == SystemMode.NORMAL : "Post: initial mode must be NORMAL";
    }

    /**
     * Updates system mode based on validation report, braking result, and watchdog.
     * Called once per control loop tick. REQ-019, REQ-020, REQ-021, REQ-022
     *
     * @param report      the validation report from this tick
     * @param brakeResult the braking verification result (may be null if no command issued)
     * @param tickMs      the current tick timestamp
     */
    public void update(
            final ValidationReport report,
            final BrakeVerificationResult brakeResult,
            final long tickMs) {
        assert report != null : "Pre: ValidationReport must not be null";
        assert tickMs >= 0 : "Pre: tick timestamp must be non-negative";

        if (currentMode == SystemMode.INACTIVE) { return; }

        checkWatchdog(tickMs);
        if (currentMode == SystemMode.SHUTDOWN) { return; }

        checkSensorFaults(report, tickMs);
        checkBrakeFailure(brakeResult, tickMs);

        assert currentMode != null : "Post: mode must not be null";
    }

    /** @return the current system mode */
    public SystemMode getCurrentMode() { return currentMode; }

    /** @return true if a brake failure alert is active */
    public boolean isBrakeFailureActive() { return brakeFailureActive; }

    /**
     * Transitions to INACTIVE mode when driver deactivates AEBS. REQ-014
     *
     * @param tickMs current tick timestamp
     */
    public void enterInactiveMode(final long tickMs) {
        assert tickMs >= 0 : "Pre: tick timestamp must be non-negative";
        logTransition("Driver deactivated AEBS", tickMs);
        currentMode = SystemMode.INACTIVE;
        assert currentMode == SystemMode.INACTIVE : "Post: mode not INACTIVE";
    }

    /**
     * Transitions back to NORMAL mode when driver reactivates AEBS. REQ-014
     *
     * @param tickMs current tick timestamp
     */
    public void enterNormalMode(final long tickMs) {
        assert tickMs >= 0 : "Pre: tick timestamp must be non-negative";
        logTransition("Driver activated AEBS — returning to NORMAL", tickMs);
        currentMode = SystemMode.NORMAL;
        brakeFailureActive = false;
        assert currentMode == SystemMode.NORMAL : "Post: mode not NORMAL";
    }

    // ── Private helpers ───────────────────────────────────────────────

    private void checkWatchdog(final long tickMs) {
        assert tickMs >= 0 : "Pre: tick timestamp must be non-negative";
        if (watchdog.isExpired(tickMs)) {
            logTransition("WATCHDOG TIMEOUT — control loop stalled > 200ms", tickMs);
            currentMode = SystemMode.SHUTDOWN;
        }
    }

    private void checkSensorFaults(final ValidationReport report, final long tickMs) {
        assert report != null : "Pre: report must not be null";

        final boolean primaryDistanceLost =
                !report.isRadarAvailable() && !report.isLidarAvailable();

        if (primaryDistanceLost) {
            logTransition("CRITICAL: both radar and lidar unavailable — SHUTDOWN", tickMs);
            currentMode = SystemMode.SHUTDOWN;
            return;
        }

        final boolean singleSensorFault = report.hasFaults()
                && report.hasFaultFor(SensorFault.CHANNEL_DROPOUT, SensorType.RADAR)
                || report.hasFaultFor(SensorFault.CHANNEL_DROPOUT, SensorType.LIDAR)
                || report.hasFaultFor(SensorFault.CHANNEL_DROPOUT, SensorType.CAMERA)
                || report.hasFaultFor(SensorFault.STALE_DATA, SensorType.RADAR)
                || report.hasFaultFor(SensorFault.STALE_DATA, SensorType.LIDAR);

        if (singleSensorFault && currentMode == SystemMode.NORMAL) {
            logTransition("Single sensor fault detected — entering DEGRADED mode", tickMs);
            currentMode = SystemMode.DEGRADED;
        }

        logAllFaults(report, tickMs);
    }

    private void checkBrakeFailure(
            final BrakeVerificationResult brakeResult, final long tickMs) {
        if (brakeResult == null) {
            brakeFailureActive = false;
            return;
        }
        if (!brakeResult.isSuccess()) {
            brakeFailureActive = true;
            logger.log(new FaultEntry(tickMs,
                    "BRAKE FAILURE: actual decel="
                            + brakeResult.getActualDecelerationPct()
                            + " expected=" + brakeResult.getExpectedDecelerationPct(),
                    currentMode));
        } else {
            brakeFailureActive = false;
        }
    }

    private void logAllFaults(final ValidationReport report, final long tickMs) {
        // Power of Ten Rule 2: bounded loop
        for (int i = 0; i < report.getFaultCount(); i++) {
            logger.log(new FaultEntry(tickMs,
                    report.getFault(i) + " on " + report.getFaultSensor(i),
                    currentMode));
        }
    }

    private void logTransition(final String description, final long tickMs) {
        assert description != null : "Pre: description must not be null";
        logger.log(new FaultEntry(tickMs, description, currentMode));
    }
}
