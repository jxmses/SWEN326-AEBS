package nz.ac.vuw.aebs.core.threat;

/**
 * BrakingLevel defines how hard the AEBS applies the brakes.
 *
 * Rather than going straight to full braking (which could cause accidents
 * on its own), the system uses graduated braking levels. This mirrors
 * how a careful human driver would react — first a light brake, then
 * harder if needed.
 *
 * The level is chosen by ThreatAssessor based on the ThreatLevel:
 *   - NONE threat      => NONE braking    (do nothing)
 *   - WARNING threat   => MEDIUM braking  (partial intervention)
 *   - EMERGENCY threat => HIGH braking    (full emergency stop)
 *
 * REQ-012: the system must support at least three braking force levels.
 */
public enum BrakingLevel {
    /** No braking applied. Used when ThreatLevel is NONE. */
    NONE,

    /** Light brake pre-charge. Available for future use. REQ-012 */
    LOW,

    /** Partial braking. Applied when ThreatLevel is WARNING. REQ-012 */
    MEDIUM,

    /** Full emergency stop. Applied when ThreatLevel is EMERGENCY. REQ-012 */
    HIGH
}