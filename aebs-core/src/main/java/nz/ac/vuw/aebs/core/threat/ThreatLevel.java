package nz.ac.vuw.aebs.core.threat;

/**
 * ThreatLevel represents how dangerous the current driving situation is,
 * based on the Time-to-Collision (TTC) calculated by ThreatAssessor.
 *
 * The system checks TTC every 50ms and assigns one of these three levels:
 *   - NONE      : plenty of time, no action needed
 *   - WARNING   : getting close, alert the driver
 *   - EMERGENCY : about to crash, brake immediately
 *
 * REQ-008: TTC < warningThreshold (default 3s) => WARNING
 *          TTC < 1.5s              => EMERGENCY
 */
public enum ThreatLevel {
    NONE,
    WARNING,
    EMERGENCY
}