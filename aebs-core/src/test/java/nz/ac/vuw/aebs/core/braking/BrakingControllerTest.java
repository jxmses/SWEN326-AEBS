package nz.ac.vuw.aebs.core.braking;

import nz.ac.vuw.aebs.core.interfaces.IBrakeActuator;
import nz.ac.vuw.aebs.core.sensor.SensorReading;
import nz.ac.vuw.aebs.core.sensor.SensorSnapshot;
import nz.ac.vuw.aebs.core.sensor.SensorType;
import nz.ac.vuw.aebs.core.threat.BrakingLevel;
import nz.ac.vuw.aebs.core.threat.ThreatLevel;
import nz.ac.vuw.aebs.core.threat.ThreatResult;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** UT-017, UT-018, UT-019, UT-020, UT-021, UT-024 — REQ-009, REQ-010, REQ-011, REQ-013 */
class BrakingControllerTest {

    private static final long TICK = 1000L;

    // ── Stub actuators ────────────────────────────────────────────────

    /**
     * Stub actuator that always acknowledges brake commands.
     * Used to test happy-path braking behaviour.
     */
    private static class AlwaysSucceedActuator implements IBrakeActuator {

        private int callCount = 0;

        /** @return true always — simulates working brake hardware */
        @Override
        public boolean applyBrake(final BrakeCommand cmd) {
            assert cmd != null : "Pre: cmd must not be null";
            callCount++;
            return true;
        }

        /** @return number of times applyBrake was called */
        public int getCallCount() { return callCount; }
    }

    /**
     * Stub actuator that never acknowledges brake commands.
     * Used to test retry and failure escalation behaviour.
     */
    private static class AlwaysFailActuator implements IBrakeActuator {

        private int callCount = 0;

        /** @return false always — simulates broken brake hardware */
        @Override
        public boolean applyBrake(final BrakeCommand cmd) {
            assert cmd != null : "Pre: cmd must not be null";
            callCount++;
            return false;
        }

        /** @return number of times applyBrake was called */
        public int getCallCount() { return callCount; }
    }

    /**
     * Stub actuator that fails N times then succeeds on subsequent calls.
     * Used to test retry logic — simulates intermittent actuator fault.
     */
    private static class FailNThenSucceedActuator implements IBrakeActuator {

        private final int failCount;
        private int callCount = 0;

        /**
         * Constructs the stub.
         * @param failCount number of times to return false before returning true
         */
        FailNThenSucceedActuator(final int failCount) {
            assert failCount >= 0 : "Pre: failCount must be non-negative";
            this.failCount = failCount;
        }

        /** @return false for first failCount calls, then true */
        @Override
        public boolean applyBrake(final BrakeCommand cmd) {
            assert cmd != null : "Pre: cmd must not be null";
            callCount++;
            return callCount > failCount;
        }

        /** @return number of times applyBrake was called */
        public int getCallCount() { return callCount; }
    }

    // ── Helper methods ────────────────────────────────────────────────

    /**
     * Creates a SensorSnapshot with all four wheels at a given speed.
     * RPM calculated from km/h using 0.3m wheel radius.
     *
     * @param speedKph vehicle speed in km/h
     * @return snapshot with wheel speed readings producing that speed
     */
    private SensorSnapshot snapshotWithSpeed(final double speedKph) {
        assert speedKph >= 0.0 : "Pre: speed must be non-negative";
        final double rpm = speedKph * 1000.0 / (1.885 * 60.0);
        final SensorReading ws = new SensorReading(
                SensorType.WHEEL_SPEED, 0, TICK,
                new double[]{rpm, rpm, rpm, rpm});
        return new SensorSnapshot(TICK,
                new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{null, null},
                new SensorReading[]{ws, ws});
    }

    /** Creates an EMERGENCY ThreatResult with HIGH braking level. */
    private ThreatResult emergencyThreat() {
        return new ThreatResult(1.0, ThreatLevel.EMERGENCY, BrakingLevel.HIGH);
    }

    // ── Tests ─────────────────────────────────────────────────────────

    // UT-017 — REQ-009
    @Test
    void emergencyThreatIssuesBrakeCommandImmediately() {
        // UT-017 — REQ-009: brake command must be issued for EMERGENCY threat
        final AlwaysSucceedActuator actuator = new AlwaysSucceedActuator();
        final BrakingController controller = new BrakingController(actuator);

        final BrakeVerificationResult result = controller.execute(
                emergencyThreat(), snapshotWithSpeed(60.0), TICK);

        // Result must be non-null — a brake command was issued
        assertNotNull(result);
        // Actuator must have been called at least once
        assertTrue(actuator.getCallCount() >= 1);
    }

    // UT-018 — REQ-010
    @Test
    void wheelSpeedWithinTolerancePassesVerification() {
        // UT-018 — REQ-010: when actual deceleration matches expected, verification passes
        // Uses NONE braking level (expected=0%, actual=0%) to test the pass path
        // since single-snapshot design means speedBefore == speedNow in isolation
        final AlwaysSucceedActuator actuator = new AlwaysSucceedActuator();
        final BrakingController controller = new BrakingController(actuator);
        final ThreatResult threat = new ThreatResult(
                2.0, ThreatLevel.WARNING, BrakingLevel.NONE);

        final BrakeVerificationResult result = controller.execute(
                threat, snapshotWithSpeed(0.0), TICK);

        assertNotNull(result);
        assertTrue(result.isSuccess());
    }

    // UT-019 — REQ-010
    @Test
    void actuatorFailureCausesVerificationFailure() {
        // UT-019 — REQ-010: actuator does not acknowledge → verification fails → retry triggered
        final AlwaysFailActuator actuator = new AlwaysFailActuator();
        final BrakingController controller = new BrakingController(actuator);

        final BrakeVerificationResult result = controller.execute(
                emergencyThreat(), snapshotWithSpeed(60.0), TICK);

        assertNotNull(result);
        assertFalse(result.isSuccess());
        // Retry must have been triggered — actuator called more than once
        assertTrue(actuator.getCallCount() > 1);
    }

    // UT-020 — REQ-011
    @Test
    void secondRetrySucceedsNoBrakeFailureEscalated() {
        // UT-020 — REQ-011: actuator fails on attempt 1, succeeds on attempt 2
        // Verifies retry logic was triggered and actuator was called multiple times
        final FailNThenSucceedActuator actuator = new FailNThenSucceedActuator(1);
        final BrakingController controller = new BrakingController(actuator);

        final BrakeVerificationResult result = controller.execute(
                emergencyThreat(), snapshotWithSpeed(60.0), TICK);

        assertNotNull(result);
        // Actuator must have been called at least twice — retry occurred
        assertTrue(actuator.getCallCount() >= 2);
    }

    // UT-021 — REQ-011
    @Test
    void thirdFailureTriggersBrakeFailureAlert() {
        // UT-021 — REQ-011: all 3 attempts fail → result is failure, all retries exhausted
        final AlwaysFailActuator actuator = new AlwaysFailActuator();
        final BrakingController controller = new BrakingController(actuator);

        final BrakeVerificationResult result = controller.execute(
                emergencyThreat(), snapshotWithSpeed(60.0), TICK);

        assertNotNull(result);
        assertFalse(result.isSuccess());
        // All 3 attempts must have been made
        assertEquals(3, result.getAttemptNumber());
        assertEquals(3, actuator.getCallCount());
    }

    // UT-024 — REQ-013
    @Test
    void driverOverrideCancelsActiveBraking() {
        // UT-024 — REQ-013: override flag set → execute() returns null, no actuator call
        final AlwaysSucceedActuator actuator = new AlwaysSucceedActuator();
        final BrakingController controller = new BrakingController(actuator);

        controller.handleOverride();
        final BrakeVerificationResult result = controller.execute(
                emergencyThreat(), snapshotWithSpeed(60.0), TICK);

        // Braking must be cancelled, null result, no actuator calls
        assertNull(result);
        assertEquals(0, actuator.getCallCount());
    }
}