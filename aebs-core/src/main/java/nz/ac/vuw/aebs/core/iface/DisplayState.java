package nz.ac.vuw.aebs.core.iface;

/**
 * DisplayState represents what is currently shown on the driver's display panel.
 *
 * The DriverInterface updates this state every 50ms based on:
 *   - The current SystemMode (NORMAL / DEGRADED / SHUTDOWN / INACTIVE)
 *   - The current ThreatLevel (NONE / WARNING / EMERGENCY)
 *   - Whether a brake failure has been detected
 *
 * The display must always show an accurate and unambiguous state to the driver.
 * A driver glancing at the display for a split second must immediately understand
 * what the system is doing — this is why states are kept simple and distinct.
 *
 * REQ-015: visual alerts for AEBS active, obstacle warning, emergency braking,
 *          sensor degraded, and AEBS deactivated.
 * REQ-018: readiness states READY / DEGRADED / FAULT shown on startup and changes.
 */
public enum DisplayState {

    /** AEBS manually turned off by driver. No detection or braking happening. REQ-014 */
    INACTIVE,

    /** AEBS active, all sensors healthy, no threat detected. Normal state. REQ-018 */
    READY,

    /** Obstacle detected within warning range. TTC < warning threshold. REQ-015 */
    WARNING,

    /** Emergency braking engaged. TTC < 1.5s. Maximum braking active. REQ-015 */
    EMERGENCY,

    /**
     * One or more sensors failed but AEBS still operating on remaining sensors.
     * Driver alerted so they are aware of reduced capability. REQ-015, REQ-018
     */
    DEGRADED,

    /**
     * Critical failure — AEBS has shut itself down.
     * Happens when both primary sensors fail or watchdog timer expires.
     * Driver must take manual control immediately. REQ-018
     */
    FAULT,

    /**
     * Brake actuator failure after all 3 attempts exhausted.
     * Driver must take over manually. REQ-011
     */
    BRAKE_FAILURE,

    /**
     * Driver pressed the override/cancel button during active braking.
     * Braking cancelled at driver's request. REQ-013
     */
    DRIVER_OVERRIDE
}