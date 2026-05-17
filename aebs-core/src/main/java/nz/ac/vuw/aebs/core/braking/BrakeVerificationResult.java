package nz.ac.vuw.aebs.core.braking;

/**
 * BrakeVerificationResult holds the outcome of checking whether a brake
 * command was actually executed correctly by the vehicle's braking system.
 *
 * After BrakingController sends a BrakeCommand to the actuator, it must
 * verify by checking wheel speed sensors — if the car is slowing down at
 * the expected rate, braking was successful. If not, something went wrong.
 *
 * This verification happens within 50ms of sending the command (REQ-010).
 * If verification fails, BrakingController retries up to 2 more times (REQ-011).
 * After 3 failed attempts, a BRAKE FAILURE alert is raised to the driver.
 *
 * The tolerance for success is +/-5% of expected deceleration (REQ-010).
 *
 * This class is immutable — the result of a verification never changes.
 *
 * REQ-010: verify brake execution via wheel speed within 50ms, +/-5% tolerance.
 * REQ-011: used by BrakingController to decide whether to retry.
 * Power of Ten Rule 6: immutable, no shared mutable state.
 */
public final class BrakeVerificationResult {

    /** Whether braking was verified as successful. REQ-010 */
    private final boolean success;

    /**
     * Expected deceleration as a percentage of maximum deceleration.
     * HIGH=100%, MEDIUM=60%, LOW=20%.
     */
    private final double expectedDecelerationPct;

    /**
     * Actual deceleration measured from wheel speed sensors.
     * Calculated as: (speedBefore - speedAfter) / speedBefore * 100.
     */
    private final double actualDecelerationPct;

    /**
     * Which attempt number this result came from.
     * 1 = first attempt, 2 = first retry, 3 = second (final) retry.
     * REQ-011
     */
    private final int attemptNumber;

    /**
     * Constructs a BrakeVerificationResult.
     *
     * @param success                true if braking verified within +/-5% tolerance
     * @param expectedDecelerationPct expected deceleration percentage (>= 0)
     * @param actualDecelerationPct   actual deceleration from wheel speed (>= 0)
     * @param attemptNumber           which attempt — must be 1, 2, or 3
     */
    public BrakeVerificationResult(
            final boolean success,
            final double expectedDecelerationPct,
            final double actualDecelerationPct,
            final int attemptNumber) {
        assert attemptNumber >= 1 && attemptNumber <= 3
                : "Pre: attemptNumber must be 1, 2, or 3";
        assert expectedDecelerationPct >= 0.0 : "Pre: expected decel must be non-negative";
        assert actualDecelerationPct >= 0.0   : "Pre: actual decel must be non-negative";

        this.success                 = success;
        this.expectedDecelerationPct = expectedDecelerationPct;
        this.actualDecelerationPct   = actualDecelerationPct;
        this.attemptNumber           = attemptNumber;

        assert this.attemptNumber >= 1 : "Post: attemptNumber not assigned";
    }

    /**
     * Returns whether braking was successfully verified.
     * True = actual deceleration within +/-5% of expected.
     * False = braking did not work as expected — retry or escalate.
     *
     * @return true if successful
     */
    public boolean isSuccess() { return success; }

    /**
     * Returns the expected deceleration percentage.
     * HIGH=100%, MEDIUM=60%, LOW=20%.
     *
     * @return expected deceleration as a percentage (>= 0)
     */
    public double getExpectedDecelerationPct() { return expectedDecelerationPct; }

    /**
     * Returns the actual deceleration measured from wheel speed sensors.
     *
     * @return actual deceleration as a percentage (>= 0)
     */
    public double getActualDecelerationPct() { return actualDecelerationPct; }

    /**
     * Returns which attempt number this result is from (1, 2, or 3).
     * BrakingController uses this to know when to stop retrying.
     *
     * @return 1, 2, or 3
     */
    public int getAttemptNumber() { return attemptNumber; }

    @Override
    public String toString() {
        return "BrakeVerificationResult{success=" + success
                + ", expected=" + expectedDecelerationPct
                + "%, actual=" + actualDecelerationPct
                + "%, attempt=" + attemptNumber + "}";
    }
}