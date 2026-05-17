package nz.ac.vuw.aebs.sim;

import nz.ac.vuw.aebs.core.ControlLoop;
import nz.ac.vuw.aebs.core.braking.BrakeCommand;
import nz.ac.vuw.aebs.core.braking.BrakingController;
import nz.ac.vuw.aebs.core.fault.FaultLog;
import nz.ac.vuw.aebs.core.fault.FaultManager;
import nz.ac.vuw.aebs.core.fault.SystemMode;
import nz.ac.vuw.aebs.core.fault.WatchdogTimer;
import nz.ac.vuw.aebs.core.iface.DisplayState;
import nz.ac.vuw.aebs.core.iface.DriverInterface;
import nz.ac.vuw.aebs.core.interfaces.IBrakeActuator;
import nz.ac.vuw.aebs.core.interfaces.ISensorSource;
import nz.ac.vuw.aebs.core.sensor.SensorInputManager;
import nz.ac.vuw.aebs.core.sensor.SensorReading;
import nz.ac.vuw.aebs.core.sensor.SensorType;
import nz.ac.vuw.aebs.core.threat.ThreatAssessor;
import nz.ac.vuw.aebs.core.validation.SensorValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * System / Scenario tests — run the full AEBS pipeline against scripted scenarios.
 * ST-001, ST-002, ST-003, ST-004, ST-005, ST-006, ST-007, ST-008
 * REQ-008, REQ-009, REQ-010, REQ-011, REQ-019, REQ-020, REQ-023, REQ-024, REQ-025
 */
class AEBSSystemTest {

    /** Number of ticks to run for multi-tick scenario tests. */
    private static final int TICKS = 10;

    /** Base timestamp — all readings use System.currentTimeMillis() to avoid staleness. */
    private static final long TICK = System.currentTimeMillis();

    // ── Shared components ─────────────────────────────────────────────

    private FaultLog faultLog;
    private WatchdogTimer watchdog;
    private FaultManager faultManager;
    private DriverInterface driverInterface;
    private ThreatAssessor threatAssessor;
    private SensorValidator sensorValidator;
    private CountingActuator brakeActuator;

    // ── Stub implementations ──────────────────────────────────────────

    /** Configurable stub sensor source with updatable readings per tick. */
    private static class ScriptedSensorSource implements ISensorSource {

        private double radarDistM = 200.0;
        private double radarSpeedKph = 0.0;
        private double lidarDistM = 200.0;
        private double lidarSpeedKph = 0.0;
        private boolean radarDropped = false;
        private boolean lidarDropped = false;
        private long timestampOffset = 0L;

        /** Set radar and lidar to same distance and speed (typical case). */
        public void setDistance(final double distM, final double speedKph) {
            radarDistM = distM;
            radarSpeedKph = speedKph;
            lidarDistM = distM;
            lidarSpeedKph = speedKph;
        }

        /** Drop both radar channels (fault injection). */
        public void dropRadar() { radarDropped = true; }

        /** Drop both lidar channels (fault injection). */
        public void dropLidar() { lidarDropped = true; }

        /** Make radar readings stale by using an old timestamp. */
        public void makeRadarStale(final long staleOffsetMs) {
            timestampOffset = staleOffsetMs;
        }

        @Override
        public SensorReading getLatestReading(final SensorType type, final int channelIndex) {
            assert type != null : "Pre: type must not be null";
            assert channelIndex == 0 || channelIndex == 1 : "Pre: invalid channel";

            final long ts = System.currentTimeMillis();

            if (type == SensorType.RADAR) {
                if (radarDropped) { return null; }
                final long radarTs = ts - timestampOffset;
                return new SensorReading(type, channelIndex, radarTs,
                        new double[]{radarDistM, radarSpeedKph});
            }
            if (type == SensorType.LIDAR) {
                if (lidarDropped) { return null; }
                return new SensorReading(type, channelIndex, ts,
                        new double[]{lidarDistM, lidarSpeedKph});
            }
            if (type == SensorType.CAMERA) {
                return new SensorReading(type, channelIndex, ts, new double[]{1.0});
            }
            if (type == SensorType.WHEEL_SPEED) {
                return new SensorReading(type, channelIndex, ts,
                        new double[]{530.0, 530.0, 530.0, 530.0});
            }
            return null;
        }
    }

    /** Actuator stub that always fails — simulates brake hardware failure. */
    private static class AlwaysFailActuator implements IBrakeActuator {

        private int callCount = 0;

        @Override
        public boolean applyBrake(final BrakeCommand cmd) {
            assert cmd != null : "Pre: cmd must not be null";
            callCount++;
            return false;
        }

        /** @return total number of brake attempts made */
        public int getCallCount() { return callCount; }
    }

    /** Actuator stub that counts successful brake commands. */
    private static class CountingActuator implements IBrakeActuator {

        private int callCount = 0;

        @Override
        public boolean applyBrake(final BrakeCommand cmd) {
            assert cmd != null : "Pre: cmd must not be null";
            callCount++;
            return true;
        }

        /** @return total number of brake commands received */
        public int getCallCount() { return callCount; }

        /** Resets the counter. */
        public void reset() { callCount = 0; }
    }

    // ── Helper methods ────────────────────────────────────────────────

    /** Builds a ControlLoop wired with all real components and the given source. */
    private ControlLoop buildLoop(final ISensorSource source) {
        final SensorInputManager sim = new SensorInputManager(source);
        final BrakingController bc = new BrakingController(brakeActuator);
        return new ControlLoop(
                sim, sensorValidator, threatAssessor,
                bc, faultManager, driverInterface, watchdog);
    }

    /** Builds a ControlLoop with a custom actuator. */
    private ControlLoop buildLoop(final ISensorSource source, final IBrakeActuator actuator) {
        final SensorInputManager sim = new SensorInputManager(source);
        final BrakingController bc = new BrakingController(actuator);
        return new ControlLoop(
                sim, sensorValidator, threatAssessor,
                bc, faultManager, driverInterface, watchdog);
    }

    /** Runs N ticks on the loop, advancing timestamp each tick. */
    private void runTicks(final ControlLoop loop, final int n) {
        assert n > 0 : "Pre: must run at least one tick";
        for (int i = 0; i < n; i++) {
            loop.tick(System.currentTimeMillis());
        }
    }

    @BeforeEach
    void setUp() {
        faultLog = new FaultLog();
        watchdog = new WatchdogTimer(System.currentTimeMillis());
        faultManager = new FaultManager(faultLog, watchdog);
        driverInterface = new DriverInterface();
        threatAssessor = new ThreatAssessor();
        sensorValidator = new SensorValidator();
        brakeActuator = new CountingActuator();
    }

    // ── System / Scenario Tests ───────────────────────────────────────

    @Test
    void st001NormalCruiseNoThreatThroughout() {
        // ST-001 — REQ-023: normal cruise, no obstacle, AEBS stays in NONE threat state
        final ScriptedSensorSource source = new ScriptedSensorSource();
        source.setDistance(200.0, 0.0); // clear road, 200m to object, not closing
        final ControlLoop loop = buildLoop(source);

        // Act: run TICKS ticks of normal driving
        runTicks(loop, TICKS);

        // Assert: no braking, system stays NORMAL, display stays READY
        assertEquals(SystemMode.NORMAL, faultManager.getCurrentMode());
        assertEquals(DisplayState.READY, driverInterface.getDisplayState());
        assertEquals(0, brakeActuator.getCallCount());
    }

    @Test
    void st002ObstacleClosingTtcCrossesThresholdsInSequence() {
        // ST-002 — REQ-008, REQ-023, REQ-024
        // Phase 1: TTC > 3s — no threat, no braking
        final ScriptedSensorSource source = new ScriptedSensorSource();
        source.setDistance(200.0, 10.0); // TTC = 200/(10/3.6) = 72s → NONE
        final ControlLoop loop = buildLoop(source);
        loop.tick(System.currentTimeMillis());
        assertEquals(0, brakeActuator.getCallCount());
        assertEquals(DisplayState.READY, driverInterface.getDisplayState());

        // Phase 2: TTC between 1.5s and 3s — WARNING, braking attempted
        source.setDistance(40.0, 72.0); // TTC = 40/20 = 2s → WARNING
        brakeActuator.reset();
        loop.tick(System.currentTimeMillis());
        assertTrue(brakeActuator.getCallCount() > 0);

        // Phase 3: TTC < 1.5s — EMERGENCY, more braking
        source.setDistance(20.0, 72.0); // TTC = 20/20 = 1s → EMERGENCY
        brakeActuator.reset();
        loop.tick(System.currentTimeMillis());
        assertTrue(brakeActuator.getCallCount() > 0);
    }

    @Test
    void st003SuddenPedestrianTriggerEmergencyBraking() {
        // ST-003 — REQ-008, REQ-012, REQ-024
        // Pedestrian at 15m, closing at 72 km/h → TTC = 15/20 = 0.75s → EMERGENCY
        final ScriptedSensorSource source = new ScriptedSensorSource();
        source.setDistance(15.0, 72.0);
        final ControlLoop loop = buildLoop(source);

        loop.tick(System.currentTimeMillis());

        // Assert: EMERGENCY → HIGH braking → actuator called MAX_ATTEMPTS times
        assertTrue(brakeActuator.getCallCount() > 0);
        // 3 attempts expected (all fail verification due to same-snapshot limitation)
        assertEquals(3, brakeActuator.getCallCount());
    }

    @Test
    void st004VehicleAheadBrakesSuddenlyGraduatedResponse() {
        // ST-004 — REQ-008, REQ-012, REQ-024
        // First WARNING (farther away), then EMERGENCY (sudden close)
        final ScriptedSensorSource source = new ScriptedSensorSource();
        final ControlLoop loop = buildLoop(source);

        // Tick 1: WARNING range — MEDIUM braking
        source.setDistance(40.0, 72.0); // TTC = 2s → WARNING
        loop.tick(System.currentTimeMillis());
        final int afterWarning = brakeActuator.getCallCount();
        assertTrue(afterWarning > 0);

        // Tick 2: EMERGENCY — more braking attempts
        brakeActuator.reset();
        source.setDistance(15.0, 72.0); // TTC = 0.75s → EMERGENCY
        loop.tick(System.currentTimeMillis());
        assertTrue(brakeActuator.getCallCount() > 0);
    }

    @Test
    void st005FullStopScenarioAebsBrakesRepeatedly() {
        // ST-005 — REQ-009, REQ-010, REQ-024
        // Very close obstacle — EMERGENCY braking attempted each tick
        final ScriptedSensorSource source = new ScriptedSensorSource();
        source.setDistance(5.0, 60.0); // TTC = 5/16.67 = 0.3s → EMERGENCY
        final ControlLoop loop = buildLoop(source);

        // Run multiple ticks — braking should be attempted each tick
        runTicks(loop, 3);

        // Assert: actuator called multiple times across ticks
        assertTrue(brakeActuator.getCallCount() > 3);
    }

    @Test
    void st006FaultInjectionRadarStaleDegradedModeAlert() {
        // ST-006 — REQ-002, REQ-019, REQ-025
        // Inject stale radar data — DEGRADED mode, system continues on lidar
        final ScriptedSensorSource source = new ScriptedSensorSource();
        source.setDistance(200.0, 0.0);
        // Make radar stale — timestamp 300ms old (> 200ms threshold)
        source.makeRadarStale(300L);
        final ControlLoop loop = buildLoop(source);

        loop.tick(System.currentTimeMillis());

        // Assert: stale radar triggers DEGRADED — system continues with lidar
        assertEquals(SystemMode.DEGRADED, faultManager.getCurrentMode());
        assertEquals(DisplayState.DEGRADED, driverInterface.getDisplayState());
    }

    @Test
    void st007FaultInjectionBothRadarChannelsFailShutdown() {
        // ST-007 — REQ-020, REQ-025
        // Both radar AND lidar fail — critical loss of distance data → SHUTDOWN
        final ScriptedSensorSource source = new ScriptedSensorSource();
        source.dropRadar();
        source.dropLidar();
        final ControlLoop loop = buildLoop(source);

        loop.tick(System.currentTimeMillis());

        // Assert: SHUTDOWN — no braking commands issued
        assertEquals(SystemMode.SHUTDOWN, faultManager.getCurrentMode());
        assertEquals(0, brakeActuator.getCallCount());
        assertEquals(DisplayState.FAULT, driverInterface.getDisplayState());
    }

    @Test
    void st008FaultInjectionBrakeActuatorFailureEscalates() {
        // ST-008 — REQ-011, REQ-025
        // Brake actuator always fails — 3 attempts then BRAKE FAILURE alert to driver
        final AlwaysFailActuator failingActuator = new AlwaysFailActuator();
        final ScriptedSensorSource source = new ScriptedSensorSource();
        source.setDistance(15.0, 72.0); // EMERGENCY threat — braking triggered
        final ControlLoop loop = buildLoop(source, failingActuator);

        loop.tick(System.currentTimeMillis());

        // Assert: 3 attempts made, BRAKE_FAILURE escalated to driver
        assertEquals(3, failingActuator.getCallCount());
        assertTrue(faultManager.isBrakeFailureActive());
        assertEquals(DisplayState.BRAKE_FAILURE, driverInterface.getDisplayState());
    }
}