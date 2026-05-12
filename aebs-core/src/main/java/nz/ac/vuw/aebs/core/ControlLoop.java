package nz.ac.vuw.aebs.core;

import nz.ac.vuw.aebs.core.braking.BrakeVerificationResult;
import nz.ac.vuw.aebs.core.braking.BrakingController;
import nz.ac.vuw.aebs.core.fault.FaultManager;
import nz.ac.vuw.aebs.core.fault.SystemMode;
import nz.ac.vuw.aebs.core.fault.WatchdogTimer;
import nz.ac.vuw.aebs.core.iface.DriverInterface;
import nz.ac.vuw.aebs.core.sensor.SensorInputManager;
import nz.ac.vuw.aebs.core.sensor.SensorSnapshot;
import nz.ac.vuw.aebs.core.threat.ThreatAssessor;
import nz.ac.vuw.aebs.core.threat.ThreatResult;
import nz.ac.vuw.aebs.core.validation.SensorValidator;
import nz.ac.vuw.aebs.core.validation.ValidationReport;

/**
 * Orchestrates the AEBS control loop pipeline at 20 Hz (50 ms per tick).
 * Pipeline per tick: sense → validate → fault check → assess → brake → display → watchdog reset.
 * Power of Ten Rule 1: simple control flow, single main loop, no goto or recursion.
 * Power of Ten Rule 2: loop runs for a fixed maximum number of iterations (maxTicks).
 * REQ-009, REQ-022
 */
public final class ControlLoop {

    /** Target tick period in milliseconds. REQ-009 */
    public static final long TICK_MS = 50L;

    private final SensorInputManager sensorInputManager;
    private final SensorValidator sensorValidator;
    private final ThreatAssessor threatAssessor;
    private final BrakingController brakingController;
    private final FaultManager faultManager;
    private final DriverInterface driverInterface;
    private final WatchdogTimer watchdog;

    /**
     * Constructs the ControlLoop with all pre-wired components.
     * All components are pre-allocated — no new inside the loop (Power of Ten Rule 3).
     */
    public ControlLoop(
            final SensorInputManager sensorInputManager,
            final SensorValidator sensorValidator,
            final ThreatAssessor threatAssessor,
            final BrakingController brakingController,
            final FaultManager faultManager,
            final DriverInterface driverInterface,
            final WatchdogTimer watchdog) {
        assert sensorInputManager != null : "Pre: SensorInputManager must not be null";
        assert sensorValidator != null : "Pre: SensorValidator must not be null";
        assert threatAssessor != null : "Pre: ThreatAssessor must not be null";
        assert brakingController != null : "Pre: BrakingController must not be null";
        assert faultManager != null : "Pre: FaultManager must not be null";
        assert driverInterface != null : "Pre: DriverInterface must not be null";
        assert watchdog != null : "Pre: WatchdogTimer must not be null";

        this.sensorInputManager = sensorInputManager;
        this.sensorValidator = sensorValidator;
        this.threatAssessor = threatAssessor;
        this.brakingController = brakingController;
        this.faultManager = faultManager;
        this.driverInterface = driverInterface;
        this.watchdog = watchdog;

        assert this.sensorInputManager != null : "Post: sensorInputManager not assigned";
    }

    /**
     * Runs the control loop for up to maxTicks iterations.
     * Power of Ten Rule 2: loop bound is the maxTicks parameter.
     * Power of Ten Rule 1: single while loop, no goto, no recursion.
     *
     * @param maxTicks maximum number of ticks to run (use Long.MAX_VALUE for indefinite)
     */
    public void run(final long maxTicks) {
        assert maxTicks > 0 : "Pre: maxTicks must be positive";

        long tickCount = 0;

        // Power of Ten Rule 2: bounded by maxTicks
        while (tickCount < maxTicks) {
            final long tickStart = System.currentTimeMillis();

            tick(tickStart);

            tickCount++;

            sleepUntilNextTick(tickStart);
        }

        assert tickCount <= maxTicks : "Post: ran more ticks than allowed";
    }

    /**
     * Executes one tick of the control pipeline. Exposed for unit testing.
     * REQ-009, REQ-022
     *
     * @param tickMs the timestamp for this tick
     */
    public void tick(final long tickMs) {
        assert tickMs >= 0 : "Pre: tick timestamp must be non-negative";

        // Step 1: Sense
        final SensorSnapshot snapshot = sensorInputManager.collectSnapshot(tickMs);

        // Step 2: Validate
        final ValidationReport report = sensorValidator.validate(snapshot, tickMs);

        // Step 3: Fault management (includes watchdog check)
        faultManager.update(report, null, tickMs);

        // Step 4: Only proceed with threat assessment if not shutdown
        ThreatResult threat = null;
        BrakeVerificationResult brakeResult = null;

        if (faultManager.getCurrentMode() != SystemMode.SHUTDOWN
                && faultManager.getCurrentMode() != SystemMode.INACTIVE) {
            // Step 4: Assess threat
            threat = threatAssessor.assess(snapshot, driverInterface.getSensitivityConfig());

            // Step 5: Execute braking
            brakeResult = brakingController.execute(threat, snapshot, tickMs);

            // Step 5b: Update fault manager with brake result
            faultManager.update(report, brakeResult, tickMs);
        }

        // Step 6: Update driver interface
        final SystemMode mode = faultManager.getCurrentMode();
        driverInterface.update(
                mode,
                threat != null ? threat.getThreatLevel()
                               : nz.ac.vuw.aebs.core.threat.ThreatLevel.NONE,
                faultManager.isBrakeFailureActive());

        // Step 7: Render display (prints to stdout)
        driverInterface.render();

        // Step 8: Reset watchdog — confirms tick completed
        watchdog.reset(tickMs);

        assert faultManager.getCurrentMode() != null : "Post: system mode must not be null";
    }

    /**
     * Sleeps the thread until the next tick boundary.
     * Clamps to 0 if the tick already overran.
     */
    private void sleepUntilNextTick(final long tickStart) {
        final long elapsed = System.currentTimeMillis() - tickStart;
        final long sleepMs = TICK_MS - elapsed;
        if (sleepMs > 0) {
            try {
                Thread.sleep(sleepMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
