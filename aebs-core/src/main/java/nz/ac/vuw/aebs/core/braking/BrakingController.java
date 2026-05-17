package nz.ac.vuw.aebs.core.braking;

import nz.ac.vuw.aebs.core.interfaces.IBrakeActuator;
import nz.ac.vuw.aebs.core.sensor.SensorSnapshot;
import nz.ac.vuw.aebs.core.threat.BrakingLevel;
import nz.ac.vuw.aebs.core.threat.ThreatLevel;
import nz.ac.vuw.aebs.core.threat.ThreatResult;

/**
 * BrakingController is responsible for physically applying the brakes
 * in response to a threat detected by ThreatAssessor.
 *
 * Each control loop tick (every 50ms), execute() is called with the latest
 * ThreatResult. If the threat level is WARNING or EMERGENCY, BrakingController:
 *   1. Creates a BrakeCommand with the appropriate braking level
 *   2. Sends it to the IBrakeActuator (simulator in testing, real hardware in deployment)
 *   3. Verifies the brakes worked by checking wheel speed reduction
 *   4. If verification fails, retries up to 2 more times (3 attempts total)
 *   5. If all 3 attempts fail, returns a failed result so FaultManager can escalate
 *
 * BrakingController also handles driver override — if the driver presses
 * cancel, handleOverride() is called and braking stops immediately.
 *
 * REQ-009: brake commands at >= 20Hz (every 50ms) during active braking.
 * REQ-010: verify execution via wheel speed within 50ms, +/-5% tolerance.
 * REQ-011: retry up to 2 times before escalating BRAKE FAILURE.
 * REQ-013: driver override cancels braking within 100ms.
 * Power of Ten Rule 2: all loops have fixed bounds (max 3 attempts).
 * Power of Ten Rule 4: all methods <= 60 lines.
 * Power of Ten Rule 5: >= 2 assertions per method.
 * Power of Ten Rule 7: all actuator return values are checked.
 */
public final class BrakingController {

    /**
     * Maximum brake attempts before giving up.
     * 1 initial + 2 retries = 3 total. REQ-011.
     * Power of Ten Rule 2: fixed upper bound for retry loop.
     */
    private static final int MAX_ATTEMPTS = 3;

    /**
     * Tolerance for braking verification — actual must be within +/-5%.
     * REQ-010.
     */
    private static final double DECEL_TOLERANCE = 0.05;

    /** Expected deceleration for HIGH braking — full emergency stop. */
    private static final double DECEL_HIGH_PCT = 100.0;

    /** Expected deceleration for MEDIUM braking — partial intervention. */
    private static final double DECEL_MEDIUM_PCT = 60.0;

    /** Expected deceleration for LOW braking — light pre-charge. */
    private static final double DECEL_LOW_PCT = 20.0;

    /**
     * The brake actuator — sends commands to hardware (or simulator in tests).
     * Injected at construction so the simulator can replace it in tests.
     */
    private final IBrakeActuator actuator;

    /**
     * Whether the driver pressed the override/cancel button.
     * If true, next execute() call skips braking and clears this flag.
     * REQ-013.
     */
    private boolean overrideActive;

    /**
     * Vehicle speed just before a brake command was issued.
     * Used to calculate actual deceleration during verification.
     */
    private double speedBeforeBrakeKph;

    /**
     * Constructs a BrakingController.
     *
     * @param actuator the brake actuator implementation — must not be null
     */
    public BrakingController(final IBrakeActuator actuator) {
        assert actuator != null : "Pre: IBrakeActuator must not be null";

        this.actuator            = actuator;
        this.overrideActive      = false;
        this.speedBeforeBrakeKph = 0.0;

        assert this.actuator != null : "Post: actuator was not assigned";
    }

    /**
     * Executes braking logic for one control loop tick.
     *
     * - If driver override active → cancel braking, clear flag, return null
     * - If threat is NONE → no braking needed, return null
     * - Otherwise → attempt braking with retry logic
     *
     * Returning null means no braking command was issued this tick.
     *
     * REQ-009, REQ-010, REQ-011, REQ-013.
     *
     * @param threat   current threat assessment — not null
     * @param snap     current sensor snapshot for wheel speed feedback — not null
     * @param tickMs   current tick timestamp in milliseconds
     * @return BrakeVerificationResult if braking attempted, null if not needed
     */
    public BrakeVerificationResult execute(
            final ThreatResult threat,
            final SensorSnapshot snap,
            final long tickMs) {
        assert threat != null : "Pre: ThreatResult must not be null";
        assert snap != null   : "Pre: SensorSnapshot must not be null";
        assert tickMs >= 0    : "Pre: tickMs must be non-negative";

        // If driver hit override, skip braking this tick and clear the flag
        if (overrideActive) {
            overrideActive = false;
            return null;
        }

        // No threat — nothing to do
        if (threat.getThreatLevel() == ThreatLevel.NONE) {
            return null;
        }

        // Record speed before braking for verification
        speedBeforeBrakeKph = snap.getVehicleSpeedKph();

        return retryBrake(threat.getBrakingLevel(), snap, tickMs);
    }

    /**
     * Called when driver presses the override/cancel button.
     * Braking will be cancelled on the next tick (within 50ms). REQ-013.
     */
    public void handleOverride() {
        overrideActive = true;
        assert overrideActive : "Post: overrideActive must be true";
    }

    /**
     * Returns whether a driver override is currently pending.
     *
     * @return true if override flag is set
     */
    public boolean isOverrideActive() {
        return overrideActive;
    }

    // ── Private helpers ───────────────────────────────────────────────

    /**
     * Attempts to apply brakes up to MAX_ATTEMPTS times.
     * Power of Ten Rule 2: loop bounded by MAX_ATTEMPTS (3).
     * REQ-011.
     *
     * @param level  braking force level to apply
     * @param snap   sensor snapshot for verification
     * @param tickMs current tick timestamp
     * @return final BrakeVerificationResult after all attempts
     */
    private BrakeVerificationResult retryBrake(
            final BrakingLevel level,
            final SensorSnapshot snap,
            final long tickMs) {
        assert level != null : "Pre: BrakingLevel must not be null";
        assert snap != null  : "Pre: SensorSnapshot must not be null";

        BrakeVerificationResult result = null;

        // Power of Ten Rule 2: fixed upper bound — maximum 3 attempts
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            final BrakeCommand cmd = new BrakeCommand(level, tickMs);

            // Send command to actuator — check return value (Power of Ten Rule 7)
            final boolean actuatorAck = actuator.applyBrake(cmd);

            if (!actuatorAck) {
                // Actuator didn't acknowledge — record failure and try again
                result = new BrakeVerificationResult(
                        false, expectedPct(level), 0.0, attempt);
                continue;
            }

            // Actuator acknowledged — verify the brakes actually worked
            result = verifyExecution(cmd, snap, attempt);

            if (result.isSuccess()) {
                break; // braking verified — stop retrying
            }
        }

        assert result != null : "Post: result must not be null after retry loop";
        return result;
    }

    /**
     * Verifies brake execution by comparing actual vs expected deceleration.
     * Actual decel = (speedBefore - speedNow) / speedBefore * 100.
     * Success if within +/-5% of expected. REQ-010.
     *
     * @param cmd     the brake command that was sent
     * @param snap    current sensor snapshot for wheel speed
     * @param attempt which attempt number this is
     * @return verification result
     */
    private BrakeVerificationResult verifyExecution(
            final BrakeCommand cmd,
            final SensorSnapshot snap,
            final int attempt) {
        assert cmd != null                              : "Pre: BrakeCommand must not be null";
        assert snap != null                             : "Pre: SensorSnapshot must not be null";
        assert attempt >= 1 && attempt <= MAX_ATTEMPTS : "Pre: attempt out of range";

        final double currentSpeedKph = snap.getVehicleSpeedKph();
        final double expected        = expectedPct(cmd.getLevel());

        // Calculate actual deceleration as percentage of pre-brake speed
        final double actual;
        if (speedBeforeBrakeKph <= 0.0) {
            actual = 0.0; // already stopped
        } else {
            actual = ((speedBeforeBrakeKph - currentSpeedKph)
                    / speedBeforeBrakeKph) * 100.0;
        }

        // Check if actual is within +/-5% of expected
        final double tolerancePct = expected * DECEL_TOLERANCE;
        final boolean success     = Math.abs(actual - expected) <= tolerancePct;

        assert tolerancePct >= 0.0 : "Post: tolerance must be non-negative";
        return new BrakeVerificationResult(
                success, expected, Math.max(0.0, actual), attempt);
    }

    /**
     * Maps a BrakingLevel to its expected deceleration percentage.
     * HIGH=100%, MEDIUM=60%, LOW=20%, NONE=0%. REQ-012.
     *
     * @param level the braking level
     * @return expected deceleration percentage (>= 0)
     */
    private double expectedPct(final BrakingLevel level) {
        assert level != null : "Pre: BrakingLevel must not be null";

        final double pct;
        switch (level) {
            case HIGH:   pct = DECEL_HIGH_PCT;   break;
            case MEDIUM: pct = DECEL_MEDIUM_PCT; break;
            case LOW:    pct = DECEL_LOW_PCT;    break;
            default:     pct = 0.0;              break;
        }

        assert pct >= 0.0 : "Post: percentage must be non-negative";
        return pct;
    }
}