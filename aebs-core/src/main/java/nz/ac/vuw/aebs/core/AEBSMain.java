package nz.ac.vuw.aebs.core;

import nz.ac.vuw.aebs.core.braking.BrakingController;
import nz.ac.vuw.aebs.core.fault.FaultLog;
import nz.ac.vuw.aebs.core.fault.FaultManager;
import nz.ac.vuw.aebs.core.fault.WatchdogTimer;
import nz.ac.vuw.aebs.core.iface.DriverInterface;
import nz.ac.vuw.aebs.core.interfaces.IBrakeActuator;
import nz.ac.vuw.aebs.core.interfaces.ISensorSource;
import nz.ac.vuw.aebs.core.sensor.SensorInputManager;
import nz.ac.vuw.aebs.core.threat.ThreatAssessor;
import nz.ac.vuw.aebs.core.validation.SensorValidator;

/**
 * Entry point for the AEBS core system.
 * Wires all components together and starts the control loop.
 * The ISensorSource and IBrakeActuator are injected from outside —
 * in testing this is the simulator; in deployment this would be hardware drivers.
 *
 * Power of Ten Rule 1: simple control flow — just wiring and a single run() call.
 * REQ-001 through REQ-022
 */
public final class AEBSMain {

    /** Maximum ticks to run. Set to Long.MAX_VALUE for indefinite operation. */
    private static final long MAX_TICKS = Long.MAX_VALUE;

    private AEBSMain() { /* prevent instantiation of entry point class */ }

    /**
     * Starts the AEBS with the given sensor source and brake actuator.
     * All components are pre-allocated before the loop starts (Power of Ten Rule 3).
     *
     * @param sensorSource   the sensor data provider
     * @param brakeActuator  the brake actuator
     */
    public static void start(
            final ISensorSource sensorSource,
            final IBrakeActuator brakeActuator) {
        assert sensorSource != null : "Pre: ISensorSource must not be null";
        assert brakeActuator != null : "Pre: IBrakeActuator must not be null";

        // Pre-allocate all components — Power of Ten Rule 3
        final long startMs = System.currentTimeMillis();
        final FaultLog faultLog = new FaultLog();
        final WatchdogTimer watchdog = new WatchdogTimer(startMs);
        final SensorInputManager sensorInputManager = new SensorInputManager(sensorSource);
        final SensorValidator sensorValidator = new SensorValidator();
        final ThreatAssessor threatAssessor = new ThreatAssessor();
        final BrakingController brakingController = new BrakingController(brakeActuator);
        final FaultManager faultManager = new FaultManager(faultLog, watchdog);
        final DriverInterface driverInterface = new DriverInterface();

        final ControlLoop loop = new ControlLoop(
                sensorInputManager,
                sensorValidator,
                threatAssessor,
                brakingController,
                faultManager,
                driverInterface,
                watchdog);

        System.out.println("[AEBS] System starting — all components initialised.");
        loop.run(MAX_TICKS);

        // Post-run: dump fault log for diagnostics — REQ-021
        System.out.println("[AEBS] System stopped. Fault log:");
        faultLog.dump();
    }

    /**
     * Main method — expects an ISensorSource and IBrakeActuator to be wired in.
     * In a real deployment, these would be hardware driver instances.
     * For testing, the simulator provides both.
     *
     * @param args unused
     */
    public static void main(final String[] args) {
        System.out.println("[AEBS] No sensor source provided via main().");
        System.out.println("[AEBS] Use AEBSMain.start(sensorSource, brakeActuator) from the simulator.");
    }
}
