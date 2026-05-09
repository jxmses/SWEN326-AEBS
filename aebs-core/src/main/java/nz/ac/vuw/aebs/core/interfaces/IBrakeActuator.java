package nz.ac.vuw.aebs.core.interfaces;

import nz.ac.vuw.aebs.core.braking.BrakeCommand;

/**
 * Interface implemented by the simulator (and real brake hardware in deployment).
 * BrakingController calls this to issue brake commands.
 * REQ-009, REQ-010
 */
public interface IBrakeActuator {

    /**
     * Applies the given brake command to the actuator.
     *
     * @param command the brake command to apply
     * @return true if the actuator acknowledged the command, false on failure
     */
    boolean applyBrake(BrakeCommand command);
}
