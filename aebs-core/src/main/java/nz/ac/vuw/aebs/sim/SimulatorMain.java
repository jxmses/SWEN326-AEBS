package nz.ac.vuw.aebs.sim;

import nz.ac.vuw.aebs.core.AEBSMain;

/**
 * Entry point for running the AEBS with the simulator.
 * Wires SimulatorSensorSource and SimulatorBrakeActuator into AEBSMain.
 *
 * Runs all 7 scenarios in sequence (100 ticks each = 5 seconds per scenario at 20 Hz).
 * Total run: 700 ticks (~35 seconds).
 *
 * Power of Ten Rule 1: simple control flow — just wiring and a single start() call.
 */
public final class SimulatorMain {

    /** Total ticks to run: 7 scenarios * 100 ticks each. */
    private static final long TOTAL_TICKS = 700L;

    private SimulatorMain() { /* prevent instantiation */ }

    /**
     * Starts the AEBS with simulated sensor and brake components.
     *
     * @param args unused
     */
    public static void main(final String[] args) {
        System.out.println("[SIM] Starting AEBS simulation — 7 scenarios, 100 ticks each.");

        final SimulatorSensorSource sensorSource = new SimulatorSensorSource();
        final SimulatorBrakeActuator brakeActuator = new SimulatorBrakeActuator();

        // Hand off to AEBS — it runs the control loop and calls back into our simulator
        // via ISensorSource and IBrakeActuator on each tick
        runLimitedTicks(sensorSource, brakeActuator);

        System.out.println("[SIM] Simulation complete.");
        brakeActuator.dumpLog();
    }

    /**
     * Runs the AEBS for TOTAL_TICKS by passing our simulator components in.
     * AEBSMain.start() runs indefinitely, so we use a thread with a tick-counted
     * sensor source that stops producing new scenarios after TOTAL_TICKS.
     *
     * @param sensorSource  the simulated sensor source
     * @param brakeActuator the simulated brake actuator
     */
    private static void runLimitedTicks(
            final SimulatorSensorSource sensorSource,
            final SimulatorBrakeActuator brakeActuator) {

        // Run on a separate thread so we can interrupt after TOTAL_TICKS
        final Thread aebsThread = new Thread(() ->
                AEBSMain.start(sensorSource, brakeActuator));

        aebsThread.setDaemon(true);
        aebsThread.start();

        // Wait for the sim to complete all scenarios
        // Each tick is 50ms; TOTAL_TICKS * 50ms = total runtime
        final long waitMs = TOTAL_TICKS * 50L + 500L; // +500ms buffer
        try {
            aebsThread.join(waitMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        aebsThread.interrupt();
    }
}
