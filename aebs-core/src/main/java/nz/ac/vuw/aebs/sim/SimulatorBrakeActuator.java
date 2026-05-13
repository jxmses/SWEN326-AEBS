package nz.ac.vuw.aebs.sim;

import nz.ac.vuw.aebs.core.braking.BrakeCommand;
import nz.ac.vuw.aebs.core.interfaces.IBrakeActuator;

/**
 * Simulated brake actuator for AEBS testing.
 * Records all brake commands issued by the AEBS for inspection.
 * Implements IBrakeActuator — called by BrakingController each tick.
 * REQ-009, REQ-010
 *
 * Power of Ten Rule 3: command log pre-allocated to MAX_LOG_SIZE.
 * Power of Ten Rule 6: no shared mutable state outside this class.
 */
public final class SimulatorBrakeActuator implements IBrakeActuator {

    /** Maximum number of brake commands to store. Power of Ten Rule 3. */
    private static final int MAX_LOG_SIZE = 10000;

    /** Simulated actuator failure rate — set to >0.0 to test failure handling. */
    private static final double FAILURE_RATE = 0.0;

    private final BrakeCommand[] commandLog;
    private int logCount;
    private int failureCount;

    /** Constructs the actuator with a pre-allocated command log. */
    public SimulatorBrakeActuator() {
        this.commandLog = new BrakeCommand[MAX_LOG_SIZE];
        this.logCount = 0;
        this.failureCount = 0;
        assert this.commandLog.length == MAX_LOG_SIZE : "Post: log not pre-allocated correctly";
    }

    /**
     * Receives and logs a brake command from the AEBS.
     * Returns false at the configured failure rate to simulate actuator faults.
     * REQ-009, REQ-010
     *
     * @param command the brake command to apply
     * @return true if actuator acknowledged, false on simulated failure
     */
    @Override
    public boolean applyBrake(final BrakeCommand command) {
        assert command != null : "Pre: BrakeCommand must not be null";

        if (logCount < MAX_LOG_SIZE) {
            commandLog[logCount] = command;
            logCount++;
        }

        final boolean failed = FAILURE_RATE > 0.0 && Math.random() < FAILURE_RATE;

        if (failed) {
            failureCount++;
            System.out.printf("[SIM] Brake actuator FAILED to apply command (simulated fault)%n");
            return false;
        }

        System.out.printf("[SIM] Brake applied — intensity: %.2f%n", command.getIntensity());
        return true;
    }

    /**
     * Prints a summary of all brake commands received.
     * Call this after the simulation run to inspect AEBS behaviour.
     */
    public void dumpLog() {
        System.out.println("[SIM] Brake actuator log (" + logCount + " commands):");

        // Power of Ten Rule 2: bounded by logCount
        for (int i = 0; i < logCount; i++) {
            final BrakeCommand cmd = commandLog[i];
            System.out.printf("  [%d] intensity=%.2f%n", i, cmd.getIntensity());
        }

        System.out.println("[SIM] Simulated failures: " + failureCount);
    }

    /** @return number of brake commands received */
    public int getCommandCount() { return logCount; }

    /** @return number of simulated actuator failures */
    public int getFailureCount() { return failureCount; }

    /**
     * Returns the brake command at the given log index.
     *
     * @param index must be in range [0, logCount)
     * @return the brake command
     */
    public BrakeCommand getCommand(final int index) {
        assert index >= 0 && index < logCount : "Pre: index out of range";
        return commandLog[index];
    }
}
