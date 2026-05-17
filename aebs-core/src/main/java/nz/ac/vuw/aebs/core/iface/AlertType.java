package nz.ac.vuw.aebs.core.iface;

/**
 * AlertType defines the auditory (sound) alerts emitted by the driver interface.
 *
 * Auditory alerts supplement the visual display because a driver's eyes
 * should be on the road — not the dashboard. Different sound patterns
 * convey different urgency levels so the driver can react appropriately
 * without needing to look at the screen.
 *
 * Each alert maps to a distinct sound pattern:
 *   NONE            → silence       (normal operation, no threat)
 *   SINGLE_BEEP     → one beep      (warning — obstacle getting close)
 *   CONTINUOUS_TONE → sustained tone (emergency — braking happening now)
 *   TRIPLE_BEEP     → three beeps   (fault — something wrong with system)
 *
 * REQ-016: the three alert types must be immediately distinguishable from
 *          each other so the driver knows what is happening without looking.
 */
public enum AlertType {

    /** No alert active. Normal driving, no threats or faults detected. */
    NONE,

    /**
     * Single short beep — obstacle detected within warning range.
     * ThreatLevel is WARNING (TTC < warning threshold but > 1.5s).
     * REQ-016
     */
    SINGLE_BEEP,

    /**
     * Continuous sustained alarm — emergency braking is active.
     * ThreatLevel is EMERGENCY (TTC < 1.5 seconds).
     * Most urgent alert — highest priority.
     * REQ-016
     */
    CONTINUOUS_TONE,

    /**
     * Three short beeps — system fault detected.
     * Triggered when system enters DEGRADED or SHUTDOWN mode,
     * or when brake failure occurs after all 3 retry attempts fail.
     * REQ-016
     */
    TRIPLE_BEEP
}